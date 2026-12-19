package io.github.u0axuan.goofishlite.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import io.github.u0axuan.goofishlite.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AppUpdate(
    val tagName: String,
    val versionName: String,
    val releaseUrl: String,
    val apkUrl: String,
    val sha256: String,
    val releaseNotes: String
)

class AppUpdateManager(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .build()

    suspend fun checkForUpdate(): AppUpdate? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(RELEASES_API)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "Goofish-Lite/${BuildConfig.VERSION_NAME}")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("检查更新失败（HTTP ${response.code}）")
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) throw IOException("更新服务器返回了空内容")
            val releases = JSONArray(body)
            for (index in 0 until releases.length()) {
                val release = releases.optJSONObject(index) ?: continue
                if (release.optBoolean("draft", true)) continue
                val tag = release.optString("tag_name").trim()
                val version = tag.removePrefix("v")
                if (!AppVersion.isEligibleUpdate(version, BuildConfig.VERSION_NAME, release.optBoolean("prerelease", false))) continue

                val assets = release.optJSONArray("assets") ?: continue
                var apkAsset: org.json.JSONObject? = null
                for (assetIndex in 0 until assets.length()) {
                    val asset = assets.optJSONObject(assetIndex) ?: continue
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true) && name.startsWith("Goofish-Lite-")) {
                        apkAsset = asset
                        break
                    }
                }
                val asset = apkAsset ?: continue
                val apkUrl = asset.optString("browser_download_url")
                if (!apkUrl.startsWith("https://github.com/")) continue
                val digest = parseDigest(asset.optString("digest"), release.optString("body"))
                    ?: throw IOException("版本 $tag 缺少 SHA-256 校验值，已停止下载")
                return@withContext AppUpdate(
                    tagName = tag,
                    versionName = version,
                    releaseUrl = release.optString("html_url"),
                    apkUrl = apkUrl,
                    sha256 = digest,
                    releaseNotes = release.optString("body").take(900)
                )
            }
            null
        }
    }

    suspend fun download(update: AppUpdate, onProgress: suspend (Int) -> Unit): File = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "updates").apply { mkdirs() }
        val safeVersion = update.versionName.replace(Regex("[^0-9A-Za-z.-]"), "_")
        val destination = File(directory, "Goofish-Lite-$safeVersion.apk")
        val temporary = File(directory, "Goofish-Lite-$safeVersion.apk.part")
        if (destination.exists() && sha256(destination) == update.sha256) {
            verifyInstallableApk(destination)
            return@withContext destination
        }
        destination.delete()
        temporary.delete()

        try {
            val request = Request.Builder()
                .url(update.apkUrl)
                .header("User-Agent", "Goofish-Lite/${BuildConfig.VERSION_NAME}")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("下载失败（HTTP ${response.code}）")
                val body = response.body ?: throw IOException("下载内容为空")
                val total = body.contentLength()
                if (total <= 0L || total > MAX_APK_BYTES) throw IOException("安装包大小异常，已停止下载")
                body.byteStream().use { input ->
                    temporary.outputStream().buffered().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var downloaded = 0L
                        var lastProgress = -1
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            downloaded += count
                            val progress = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                            if (progress != lastProgress) {
                                onProgress(progress)
                                lastProgress = progress
                            }
                        }
                        output.flush()
                        if (downloaded != total) throw IOException("安装包未完整下载")
                    }
                }
            }

            val actualDigest = sha256(temporary)
            if (!actualDigest.equals(update.sha256, ignoreCase = true)) {
                throw IOException("SHA-256 校验失败，文件可能已损坏")
            }
            verifyInstallableApk(temporary)
            if (!temporary.renameTo(destination)) throw IOException("无法保存已验证的安装包")
            destination
        } catch (error: Exception) {
            temporary.delete()
            throw error
        }
    }

    fun canInstallUnknownApps(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun install(apk: File) {
        verifyInstallableApk(apk)
        val uri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            apk
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun verifyInstallableApk(apk: File) {
        if (!apk.isFile || apk.length() <= 0L) throw IOException("安装包文件不存在")
        @Suppress("DEPRECATION")
        val archive = context.packageManager.getPackageArchiveInfo(
            apk.absolutePath,
            PackageManager.GET_SIGNING_CERTIFICATES
        ) ?: throw IOException("无法读取安装包信息")
        if (archive.packageName != BuildConfig.APPLICATION_ID) {
            throw IOException("安装包应用标识不匹配，已停止安装")
        }
        if (archive.longVersionCode <= BuildConfig.VERSION_CODE.toLong()) {
            throw IOException("安装包版本不高于当前版本")
        }
        val archiveSigners = archive.signingInfo?.apkContentsSigners
            ?.map { sha256(it.toByteArray()) }?.toSet().orEmpty()
        val installed = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_SIGNING_CERTIFICATES
        )
        val installedSigners = installed.signingInfo?.apkContentsSigners
            ?.map { sha256(it.toByteArray()) }?.toSet().orEmpty()
        if (archiveSigners.isEmpty() || installedSigners.isEmpty() || archiveSigners != installedSigners) {
            throw IOException("新版本签名与当前安装版本不一致。为保护账号数据，已阻止覆盖安装。")
        }
    }

    private fun parseDigest(assetDigest: String, releaseBody: String): String? {
        val apiDigest = assetDigest.removePrefix("sha256:").trim()
        if (apiDigest.matches(Regex("(?i)^[a-f0-9]{64}$"))) return apiDigest.lowercase(Locale.ROOT)
        val match = Regex("(?i)SHA-?256[:：]\\s*`?([a-f0-9]{64})").find(releaseBody)
        return match?.groupValues?.getOrNull(1)?.lowercase(Locale.ROOT)
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().toHexString()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()

    private fun ByteArray.toHexString(): String =
        joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private companion object {
        const val RELEASES_API = "https://api.github.com/repos/U0Axuan/goofish-lite/releases?per_page=20"
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        const val MAX_APK_BYTES = 250L * 1024L * 1024L
    }
}
