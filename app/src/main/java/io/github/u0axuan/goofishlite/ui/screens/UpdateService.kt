package io.github.u0axuan.goofishlite.ui.screens
import io.github.u0axuan.goofishlite.ui.localized

import android.app.*
import android.content.Intent
import androidx.compose.runtime.mutableStateOf
import io.github.u0axuan.goofishlite.MainActivity
import io.github.u0axuan.goofishlite.data.update.AppUpdateManager
import kotlinx.coroutines.*

class UpdateService : Service() {
    companion object {
        internal val state = mutableStateOf<UpdateUiState>(UpdateUiState.Idle)
        private const val CHANNEL = "updates"
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (job?.isActive == true) return START_NOT_STICKY
        val update = (state.value as? UpdateUiState.Downloading)?.update
        if (update == null) { stopSelf(); return START_NOT_STICKY }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, localized("应用更新","App updates"), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        fun note(percent: Int, label: String) = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Goofish Lite " + update.versionName).setContentText(label)
            .setContentIntent(open).setOnlyAlertOnce(true).setAutoCancel(percent < 0)
            .setProgress(if (percent < 0) 0 else 100, percent.coerceAtLeast(0), false).build()
        startForeground(60, note(0, localized("正在下载","Downloading")))
        job = scope.launch {
            try {
                val file = AppUpdateManager(applicationContext).download(update) { progress ->
                    withContext(Dispatchers.Main.immediate) {
                        state.value = UpdateUiState.Downloading(update, progress)
                        if (manager.areNotificationsEnabled()) manager.notify(60, note(progress, localized("下载中 $progress%","Downloading $progress%")))
                    }
                }
                state.value = UpdateUiState.Ready(update, file)
            } catch (e: Exception) {
                state.value = UpdateUiState.Failed(e.message ?: localized("下载失败，请重试","Download failed. Try again."))
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                if (manager.areNotificationsEnabled()) {
                    val text = if (state.value is UpdateUiState.Ready) localized("校验通过，请到「我的」安装","Verified. Install from Profile.") else localized("下载失败，请到「我的」重试","Download failed. Retry in Profile.")
                    manager.notify(61, note(-1, text))
                }
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }
    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
