package io.github.u0axuan.goofishlite.ui.screens

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.*

object PhoneLogin {
    const val PACKAGE = "com.taobao.idlefish"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private fun prefs(c: Context) = c.getSharedPreferences("temporary_qr", 0)
    fun intent(code: String): Intent? {
        val uri = Uri.parse(code)
        val host = uri.host?.lowercase() ?: return null
        if (uri.scheme != "https" || uri.userInfo != null || uri.port !in listOf(-1,443)) return null
        if (listOf("goofish.com", "taobao.com", "alibaba.com").none { host == it || host.endsWith(".$it") }) return null
        return Intent(Intent.ACTION_VIEW, uri).setPackage(PACKAGE).addCategory(Intent.CATEGORY_BROWSABLE)
    }

    fun cleanup(context: Context) {
        val app = context.applicationContext
        scope.launch { synchronized(lock) { remove(app) } }
    }
    private fun remove(c: Context) {
        val path = prefs(c).getString("uri", null) ?: return
        if (runCatching { c.contentResolver.delete(Uri.parse(path), null, null) }.isSuccess)
            prefs(c).edit().remove("uri").commit()
    }

    suspend fun temporary(c: Context, bitmap: Bitmap) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            remove(c)
            check(!prefs(c).contains("uri"))
            val resolver = c.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "Goofish-login-${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/GoofishLite")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
            try {
                check(prefs(c).edit().putString("uri", uri.toString()).commit())
                checkNotNull(resolver.openOutputStream(uri)).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                check(resolver.update(uri, values, null, null) == 1)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        }
    }
}
