package com.martos.launcher

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.martos.island.IslandDiagnostics
import com.martos.island.openNotificationPanel
import com.martos.settings.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * La pantalla de inicio de Martos. Un lienzo en blanco sobre tu fondo de pantalla:
 * reloj, tus apps fijadas, el dock y el cajón de apps al deslizar hacia arriba.
 */
class HomeActivity : ComponentActivity() {
    private lateinit var repo: LauncherRepository
    /** Sube cada vez que se pulsa Inicio estando ya en el inicio: cierra el cajón. */
    private val homePressed = MutableStateFlow(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        repo = LauncherRepository(this).also { it.start() }
        val store = SettingsStore(this)
        setContent {
            val settings by store.settings.collectAsState(initial = null)
            val diag by IslandDiagnostics.current.collectAsState()
            val s = settings ?: return@setContent // sin parpadeo de ajustes por defecto
            // Lienzo en blanco: la barra de Android se esconde aquí, pero solo si la de Martos está puesta.
            val hideSystemBar = diag.connected && s.barEnabled
            LaunchedEffect(hideSystemBar) {
                val c = WindowCompat.getInsetsController(window, window.decorView)
                c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (hideSystemBar) c.hide(WindowInsetsCompat.Type.statusBars()) else c.show(WindowInsetsCompat.Type.statusBars())
            }
            MaterialTheme(colorScheme = darkColorScheme()) {
                HomeLauncher(
                    repo = repo,
                    s = s,
                    homePressed = homePressed,
                    root = window.decorView,
                    onUpdate = { f -> lifecycleScope.launch { store.update(f) } },
                    onNotifications = { openNotificationPanel(this) },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        homePressed.value++
    }

    override fun onDestroy() {
        repo.stop()
        super.onDestroy()
    }
}
