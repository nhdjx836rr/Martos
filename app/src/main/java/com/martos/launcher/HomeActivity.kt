package com.martos.launcher

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.martos.island.IslandDiagnostics
import com.martos.island.openNotificationPanel
import com.martos.settings.SettingsStore
import com.martos.statusbar.StatusBarHost
import com.martos.statusbar.StatusBarRepository
import com.martos.ui.HighRefresh
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * La pantalla de inicio de Martos: un lienzo sobre tu fondo de pantalla, sin la barra de Android.
 * Manteniendo pulsado se edita todo (apps, widgets, reloj, iconos, colores y animaciones).
 */
class HomeActivity : ComponentActivity() {
    private lateinit var repo: LauncherRepository
    /** Sube cada vez que se pulsa Inicio estando ya en el inicio: cierra cajón, hojas y edición. */
    private val homePressed = MutableStateFlow(0)
    /** Sube cada vez que se vuelve al inicio: los widgets se ponen al día. */
    private val resumed = MutableStateFlow(0)

    @OptIn(ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        HighRefresh.apply(window)
        hideSystemBar()
        repo = LauncherRepository(this).also { it.start() }
        // El fondo que ve el cristal líquido (la foto elegida en Martos o, si Android deja, el del móvil).
        val b = windowManager.currentWindowMetrics.bounds
        lifecycleScope.launch { BackdropRepo.load(this@HomeActivity, b.width(), b.height()) }
        val store = SettingsStore(this)
        setContent {
            val settings by store.settings.collectAsState(initial = null)
            val diag by IslandDiagnostics.current.collectAsState()
            val s = settings ?: return@setContent // sin parpadeo de ajustes por defecto
            MaterialTheme(colorScheme = darkColorScheme(primary = androidx.compose.ui.graphics.Color(s.homeAccentArgb))) {
                Box(Modifier.fillMaxSize()) {
                    HomeLauncher(
                        repo = repo,
                        s = s,
                        homePressed = homePressed,
                        resumed = resumed,
                        root = window.decorView,
                        onUpdate = { f -> lifecycleScope.launch { store.update(f) } },
                        onNotifications = { openNotificationPanel(this@HomeActivity) },
                    )
                    // La barra de Android no sale aquí. Si la de Martos no está puesta (servicio apagado),
                    // el inicio pinta la suya propia con la hora y la batería.
                    if (!(diag.connected && s.barEnabled)) {
                        val flow = remember { batteryFlow(this@HomeActivity) }
                        val b by flow.collectAsState(initial = null)
                        val bar by StatusBarRepository.state.collectAsState()
                        val w = LocalConfiguration.current.screenWidthDp.toFloat()
                        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBarsIgnoringVisibility)) {
                            StatusBarHost(bar.copy(battery = b?.level ?: bar.battery, charging = b?.charging ?: bar.charging), s, w / 2f, 0f)
                        }
                    }
                }
            }
        }
    }

    /** Esconde las barras de Android en el inicio (se pueden asomar deslizando desde el borde). */
    private fun hideSystemBar() {
        val c = WindowCompat.getInsetsController(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        // También la de abajo: el inicio es todo de Martos (deslizar desde abajo abre el cajón).
        c.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
    }

    override fun onResume() {
        super.onResume()
        hideSystemBar()
        resumed.value++
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBar()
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
