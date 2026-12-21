package io.github.u0axuan.goofishlite
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.u0axuan.goofishlite.data.repository.GoofishRepository
import io.github.u0axuan.goofishlite.ui.GoofishLiteApp
import io.github.u0axuan.goofishlite.ui.theme.GoofishLiteTheme

class MainActivity : ComponentActivity() {
    private lateinit var repository: GoofishRepository

    private val alert = androidx.compose.runtime.mutableStateOf<String?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        alert.value = intent.getStringExtra(io.github.u0axuan.goofishlite.data.WatchWorker.TARGET)
    }

    override fun onDestroy() {
        if (::repository.isInitialized) repository.im.disconnect()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        if (::repository.isInitialized) lifecycleScope.launch { repository.restoreSession() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        io.github.u0axuan.goofishlite.ui.screens.PhoneLogin.cleanup(applicationContext)
        io.github.u0axuan.goofishlite.ui.Language.english = getSharedPreferences("settings",0).getBoolean("english",false)
        alert.value = intent.getStringExtra(io.github.u0axuan.goofishlite.data.WatchWorker.TARGET)
        enableEdgeToEdge()
        repository = GoofishRepository(applicationContext)
        setContent {
            GoofishLiteTheme {
                GoofishLiteApp(repository, alert.value) {
                    alert.value = null
                    intent.removeExtra(io.github.u0axuan.goofishlite.data.WatchWorker.TARGET)
                }
            }
        }
    }
}
