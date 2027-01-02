package io.github.u0axuan.goofishlite.ui.screens
import io.github.u0axuan.goofishlite.ui.localized
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.fillMaxSize

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import io.github.u0axuan.goofishlite.data.model.QrLoginSession
import io.github.u0axuan.goofishlite.data.model.QrLoginStatus
import io.github.u0axuan.goofishlite.data.model.UserProfile
import io.github.u0axuan.goofishlite.BuildConfig
import io.github.u0axuan.goofishlite.data.repository.GoofishRepository
import io.github.u0axuan.goofishlite.data.update.AppUpdate
import io.github.u0axuan.goofishlite.data.update.AppUpdateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlinx.coroutines.withContext

internal sealed class UpdateUiState {
    data object Idle : UpdateUiState()
    data object Checking : UpdateUiState()
    data object UpToDate : UpdateUiState()
    data class Available(val update: AppUpdate) : UpdateUiState()
    data class Downloading(val update: AppUpdate, val progress: Int) : UpdateUiState()
    data class Ready(val update: AppUpdate, val apk: File) : UpdateUiState()
    data class Failed(val message: String) : UpdateUiState()
}

@Composable
fun ProfileScreen(
    repository: GoofishRepository,
    user: UserProfile?,
    onUserChanged: (UserProfile?) -> Unit,
    onMyItemsClick: () -> Unit,
    onPublishClick: () -> Unit,
    modifier: Modifier = Modifier,
    pageScroll: androidx.compose.foundation.ScrollState = rememberScrollState()
) {
    var qrSession by remember { mutableStateOf<QrLoginSession?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var qrStatus by remember { mutableStateOf(localized("使用闲鱼官方 App 扫描二维码","Scan with the official Goofish app")) }
    var qrError by remember { mutableStateOf("") }
    var generating by remember { mutableStateOf(false) }
    var loginDialogVisible by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val sessionStatus by repository.sessionStatus.collectAsState()
    val quality by repository.local.qualityFilter.collectAsState()
    DisposableEffect(Unit) { onDispose {
        repository.cancelLogin()
        if (UpdateService.state.value is UpdateUiState.Checking) UpdateService.state.value = UpdateUiState.Idle
    } }
    val context = LocalContext.current
    val verified by repository.verified.collectAsState()
    val signedIn by repository.signedIn.collectAsState()
    fun time(ms: Long) = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(ms))
    var phoneHint by remember { mutableStateOf("") }
    var exporting by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var exportJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    DisposableEffect(qrSession, finished) {
        onDispose {
            exportJob?.cancel()
            PhoneLogin.cleanup(context)
        }
    }
    val updateManager = remember(context) { AppUpdateManager(context) }
    var updateState by UpdateService.state
    val notifications = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { }
    val pending = remember { mutableStateOf<AppUpdate?>(null) }

    fun checkForUpdate() {
        scope.launch {
            updateState = UpdateUiState.Checking
            runCatching { updateManager.checkForUpdate() }
                .onSuccess { update ->
                    updateState = if (update == null) UpdateUiState.UpToDate else UpdateUiState.Available(update)
                }
                .onFailure { error ->
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    updateState = UpdateUiState.Failed(error.message ?: localized("检查更新失败，请稍后重试。","Update check failed."))
                }
        }
    }

    fun downloadUpdate(update: AppUpdate) {
        pending.value = update
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            notifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        updateState = UpdateUiState.Downloading(update, 0)
        runCatching { context.startForegroundService(android.content.Intent(context, UpdateService::class.java)) }
            .onFailure { updateState = UpdateUiState.Failed(localized("无法启动下载，请回到前台重试。","Return to the app and retry.")) }
    }

    LaunchedEffect(Unit) {
        if (updateState is UpdateUiState.Idle || updateState is UpdateUiState.Checking) checkForUpdate()
    }

    fun startQrLogin() {
        scope.launch {
            phoneHint = ""
            finished = false
            exporting = false
            qrStatus = localized("正在准备登录…","Preparing sign-in…")
            repository.beginLogin()
            generating = true
            qrError = ""
            qrSession = null
            qrBitmap = null
            loginDialogVisible = true
            runCatching {
                val session = repository.api.createQrLogin()
                val bitmap = withContext(Dispatchers.Default) { createQrBitmap(session.codeContent) }
                session to bitmap
            }.onSuccess { (session, bitmap) ->
                qrSession = session
                qrBitmap = bitmap
                qrStatus = localized("等待扫码。请在闲鱼官方 App 内确认登录。","Scan and confirm in Goofish.")
            }.onFailure {
                qrError = it.message ?: localized("二维码生成失败，请稍后重试。","Cannot create QR code.")
            }
            generating = false
        }
    }

    LaunchedEffect(qrSession) {
        val session = qrSession ?: return@LaunchedEffect
        try {
        qrStatus = localized("等待扫码…","Waiting for scan…")
        var consecutiveErrors = 0
        repeat(60) {
            delay(3_000)
            val result = runCatching { repository.api.pollQrLogin(session) }
            if (result.isFailure) {
                val failure = result.exceptionOrNull()
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                consecutiveErrors++
                if (failure !is java.io.IOException || consecutiveErrors >= 3) {
                    qrError = localized("二维码状态无法查询，请检查网络或刷新二维码。","Check your connection or refresh the code.")
                    return@LaunchedEffect
                }
                qrError = localized("网络暂时不可用，正在有限重试…","Network unavailable. Retrying…")
                return@repeat
            }
            consecutiveErrors = 0
            qrError = ""
            when (result.getOrThrow()) {
                QrLoginStatus.NEW -> qrStatus = localized("等待使用闲鱼 App 扫码…","Scan with Goofish…")
                QrLoginStatus.SCANNED -> qrStatus = localized("已扫码，请在闲鱼 App 内确认登录。","Scanned. Confirm in Goofish.")
                QrLoginStatus.CONFIRMED -> {
                    qrStatus = localized("已确认，正在验证登录状态…","Verifying sign-in…")
                    runCatching { repository.completeLogin() }
                        .onSuccess { profile ->
                            onUserChanged(profile)
                            loginDialogVisible = false
                            qrSession = null
                        }
                        .onFailure { qrError = it.message ?: localized("登录验证失败，请重新扫码。","Verification failed. Scan again.") }
                    return@LaunchedEffect
                }
                QrLoginStatus.CANCELED -> {
                    qrError = localized("你已取消本次登录。","Sign-in canceled.")
                    return@LaunchedEffect
                }
                QrLoginStatus.EXPIRED -> {
                    qrError = localized("二维码已过期，请重新获取。","Code expired. Refresh to retry.")
                    return@LaunchedEffect
                }
                QrLoginStatus.ERROR -> {
                    qrError = localized("登录状态异常，请刷新二维码。","Refresh the code.")
                    return@LaunchedEffect
                }
            }
        }
        if (qrSession != null && qrError.isBlank()) qrError = localized("等待超时，请重新获取二维码。","Timed out. Get a new code.")
            } finally {
            if (qrSession == session) finished = true
        }
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(pageScroll).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(user?.nickname ?: localized("尚未登录","Signed out"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    if (user == null) localized("登录后可使用账号收藏、消息和商品管理功能。","Sign in to access saved items, chats and listings.") else localized("会话凭证仅在本机加密保存。","Session credentials are encrypted on this device."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(io.github.u0axuan.goofishlite.ui.statusLabel(sessionStatus), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (user != null && signedIn > 0) Text(localized("登录时间  ","Signed in  ") + time(signedIn), style = MaterialTheme.typography.bodySmall)
                if (verified > 0) Text(localized("最近验证成功  ","Last verified  ") + time(verified), style = MaterialTheme.typography.bodySmall)
                if (user != null) Text(localized("有效期由闲鱼决定，回到前台时自动检查。","Goofish determines expiration. We check when you return."), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { scope.launch { repository.restoreSession(force = true) } }) { Text(localized("重新验证登录状态","Verify session")) }
                Spacer(Modifier.height(4.dp))
                if (user == null) {
                    Button(shape = MaterialTheme.shapes.medium, onClick = { startQrLogin() }, modifier = Modifier.fillMaxWidth(), enabled = !generating) {
                        if (generating) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Text(localized("使用闲鱼登录","Sign in with Goofish"))
                    }
                } else {
                    Button(shape = MaterialTheme.shapes.medium, onClick = onPublishClick, modifier = Modifier.fillMaxWidth()) { Text(localized("发布闲置","Sell")) }
                    OutlinedButton(shape = MaterialTheme.shapes.medium, onClick = onMyItemsClick, modifier = Modifier.fillMaxWidth()) { Text(localized("我的商品","My listings")) }
                    OutlinedButton(shape = MaterialTheme.shapes.medium,
                        onClick = {
                            repository.logout()
                            onUserChanged(null)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(localized("退出登录","Sign out")) }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(localized("版本与更新","Updates"), style = MaterialTheme.typography.titleMedium)
                Text(localized("当前版本 ","Version ") + "${BuildConfig.VERSION_NAME.removeSuffix("-debug")}", style = MaterialTheme.typography.bodyMedium)
                when (val state = updateState) {
                    UpdateUiState.Idle -> Text(localized("可以手动检查最新正式版本。","Check for stable releases."), style = MaterialTheme.typography.bodySmall)
                    UpdateUiState.Checking -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(localized("正在检查更新…","Checking…"), style = MaterialTheme.typography.bodySmall)
                    }
                    UpdateUiState.UpToDate -> Text(localized("当前已是最新版本。","Up to date."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    is UpdateUiState.Available -> {
                        Text(localized("发现新版本 ${state.update.versionName}","Version ${state.update.versionName} available"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (state.update.releaseNotes.isNotBlank()) {
                            Text(state.update.releaseNotes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 8, overflow = TextOverflow.Ellipsis)
                        }
                        Button(shape = MaterialTheme.shapes.medium, onClick = { downloadUpdate(state.update) }, modifier = Modifier.fillMaxWidth()) {
                            Text(localized("下载更新","Download"))
                        }
                    }
                    is UpdateUiState.Downloading -> {
                        Text(localized("正在下载 ${state.update.versionName} · ${state.progress}%","Downloading ${state.update.versionName} · ${state.progress}%"), style = MaterialTheme.typography.bodySmall)
                        LinearProgressIndicator(progress = state.progress / 100f, modifier = Modifier.fillMaxWidth())
                    }
                    is UpdateUiState.Ready -> {
                        Text(localized("下载完成，SHA-256 与应用签名均已验证。","SHA-256 and signing certificate verified."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        Button(shape = MaterialTheme.shapes.medium,
                            onClick = {
                                if (!updateManager.canInstallUnknownApps()) {
                                    updateManager.openInstallPermissionSettings()
                                } else {
                                    runCatching { updateManager.install(state.apk) }
                                        .onFailure { error -> updateState = UpdateUiState.Failed(error.message ?: localized("无法启动安装程序。","Could not open installer.")) }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (updateManager.canInstallUnknownApps()) localized("安装更新","Install") else localized("授权安装并继续","Allow installation")) }
                        Text(localized("Android 会显示系统安装确认，这是系统安全要求。","Android will ask for confirmation."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    is UpdateUiState.Failed -> {
                        Text(state.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        pending.value?.let { retry -> TextButton(onClick = { downloadUpdate(retry) }) { Text(localized("重试下载","Retry download")) } }
                    }
                }
                if (updateState !is UpdateUiState.Checking && updateState !is UpdateUiState.Downloading && updateState !is UpdateUiState.Ready) {
                    OutlinedButton(shape = MaterialTheme.shapes.medium, onClick = { checkForUpdate() }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (updateState is UpdateUiState.Available) localized("重新检查","Check again") else localized("检查更新","Check for updates"))
                    }
                }
                Text(localized("更新包下载后会自动校验完整性和签名；安装由 Android 系统确认，不会静默安装。","The app verifies downloads and signatures. Android asks before installing."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                TextButton(onClick = {
                    val next = !io.github.u0axuan.goofishlite.ui.Language.english
                    context.getSharedPreferences("settings",0).edit().putBoolean("english",next).apply()
                    io.github.u0axuan.goofishlite.ui.Language.english = next
                }) { Text("简体中文 / English") }
                PreferencesPanel(user?.userId.orEmpty())
                Text(localized("内容偏好","Content preferences"), style = MaterialTheme.typography.titleMedium)
                QualityFilterBar(repository.local, quality)
            }
        }
        Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(localized("账号与隐私","Account & privacy"), style = MaterialTheme.typography.titleMedium)
                Text(localized("登录凭证通过 Android Keystore 加密保存在本机，不会上传到 Goofish Lite 的服务器。闲鱼接口由手机直接访问。","Android Keystore protects local credentials. Your phone connects directly to Goofish."), style = MaterialTheme.typography.bodyMedium)
                Text(localized("Goofish Lite 是非官方第三方客户端。第三方接口可能单独受限；官方 App 有验证提示时才在那里完成。不要向任何人提供 Cookie。","Unofficial client. Verify only in the official app. Never share cookies."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(localized("关于 Goofish Lite","About Goofish Lite"), style = MaterialTheme.typography.titleMedium)
                Text(localized("独立 Android 闲鱼轻客户端 · ","Independent Android client · ") + "${BuildConfig.VERSION_NAME.removeSuffix("-debug")}", style = MaterialTheme.typography.bodyMedium)
                Text(localized("支付、退款和担保交易请使用闲鱼官方 App。","Use the official app for payments, refunds and escrow."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (loginDialogVisible) {
        AlertDialog(
            onDismissRequest = {
                loginDialogVisible = false
                qrSession = null
                repository.cancelLogin()
            },
            title = { Text(localized("使用闲鱼登录","Sign in with Goofish")) },
            text = {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val session = qrSession
                    val bitmap = qrBitmap
                    if (!finished && session != null && bitmap != null) {
                        Button(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, enabled = !exporting,
                            onClick = {
                                phoneHint = if (runCatching {
                                    context.startActivity(requireNotNull(PhoneLogin.intent(session.codeContent)))
                                }.isSuccess) localized("请在闲鱼确认后返回。如只打开首页，请用下方相册方式。","Confirm in Goofish and return. If only the home page opens, use the album option.")
                                else localized("此版本未能打开授权链接，请使用相册方式或另一台设备扫码。","Try the album option or scan on another device.")
                            }) { Text(localized("用闲鱼打开授权链接","Open in Goofish")) }
                        Text(localized("若未出现确认页，可临时保存二维码，再到闲鱼「扫一扫 → 相册」选最新图片。","If prompted, open Scan in Goofish, then choose the latest photo."), style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, enabled = !exporting,
                            onClick = {
                                val launch = context.packageManager.getLaunchIntentForPackage(PhoneLogin.PACKAGE)
                                if (launch == null) phoneHint = localized("未找到闲鱼 App，请使用另一台设备扫码。","Goofish not installed. Scan on another device.")
                                else {
                                    exporting = true
                                    exportJob = scope.launch {
                                        try {
                                            PhoneLogin.temporary(context.applicationContext, bitmap)
                                            context.startActivity(launch)
                                            phoneHint = localized("打开闲鱼扫一扫，从相册选择最新二维码。","Select the latest QR image in Scan.")
                                        } catch (e: kotlinx.coroutines.CancellationException) {
                                            PhoneLogin.cleanup(context)
                                            throw e
                                        } catch (_: Exception) {
                                            PhoneLogin.cleanup(context)
                                            phoneHint = localized("暂时无法打开相册登录，请使用另一台设备扫码。","Album sign-in unavailable. Scan on another device.")
                                        } finally { exporting = false }
                                    }
                                }
                            }) { Text(localized("临时保存并打开闲鱼","Save temporarily and open Goofish")) }
                        Text(localized("临时图片会在登录结束后尝试删除，可能被相册同步。请勿分享。","We try to remove temporary images after sign-in. Albums may sync. Do not share."), style = MaterialTheme.typography.bodySmall)
                    }
                    if (phoneHint.isNotBlank() && !finished) Text(phoneHint, color = MaterialTheme.colorScheme.primary)
                    when {
                        generating -> CircularProgressIndicator()
                        finished -> Unit
                        qrBitmap != null -> QrBitmap(qrBitmap!!, Modifier.size(192.dp))
                        else -> Text(qrError.ifBlank { localized("正在准备二维码…","Preparing code…") })
                    }
                    if (!finished) Text(qrStatus, style = MaterialTheme.typography.bodyMedium)
                    if (qrError.isNotBlank()) Text(qrError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    Text(localized("请仅使用官方闲鱼 App 扫码，并核对登录确认提示。","Scan only with the official app and verify the prompt."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = { startQrLogin() }, enabled = !generating) { Text(localized("刷新二维码","Refresh QR")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    loginDialogVisible = false
                    qrSession = null
                    repository.cancelLogin()
                }) { Text(localized("取消","Cancel")) }
            }
        )
    }
}

private fun createQrBitmap(content: String): Bitmap {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 640, 640)
    val pixels = IntArray(matrix.width * matrix.height)
    for (y in 0 until matrix.height) {
        for (x in 0 until matrix.width) {
            pixels[y * matrix.width + x] = if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        }
    }
    return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
}
