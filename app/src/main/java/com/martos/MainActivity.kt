package com.martos

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.martos.home.HomeScreen
import com.martos.home.PermissionRow
import com.martos.permissions.PermissionState
import com.martos.settings.IslandSettings
import com.martos.settings.SettingsStore
import com.martos.settings.ui.AppFilterScreen
import com.martos.settings.ui.SettingsScreen
import com.martos.ui.theme.MartosTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var permissions by mutableStateOf(PermissionState(false, false))
    private var screen by mutableStateOf(Screen.HOME)
    private var crash by mutableStateOf<String?>(null)
    private val store by lazy { SettingsStore(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MartosTheme {
                Surface(Modifier.fillMaxSize()) {
                    BackHandler(enabled = screen != Screen.HOME) { screen = if (screen == Screen.APPS) Screen.CUSTOMIZE else Screen.HOME }
                    var splash by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(savedInstanceState == null) }
                    val settings by store.settings.collectAsState(initial = IslandSettings())
                    val diag by com.martos.island.IslandDiagnostics.current.collectAsState()
                    val update: ((IslandSettings) -> IslandSettings) -> Unit = { f -> lifecycleScope.launch { store.update(f) } }
                    androidx.compose.animation.Crossfade(screen, label = "pantalla") { sc -> when (sc) {
                        Screen.HOME -> HomeScreen(
                            permissions = permissions,
                            rows = permissionRows(),
                            islandOn = settings.enabled && permissions.canRunIsland,
                            onToggleIsland = { on -> update { it.copy(enabled = on) } },
                            onCustomize = { screen = Screen.CUSTOMIZE },
                            onVolume = { screen = Screen.VOLUME },
                            volumeOn = settings.volumeEnabled,
                            onStopwatch = { IslandActions.startOwnStopwatch() },
                            diagnostics = diag.lines(),
                            onTestIsland = { IslandActions.testIsland() },
                            crash = crash,
                            onCopyCrash = {
                                val cm = getSystemService(android.content.ClipboardManager::class.java)
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("Fallo de Martos", crash))
                            },
                            onClearCrash = { CrashLog.clear(this@MainActivity); crash = null },
                            onCopyReport = {
                                val cm = getSystemService(android.content.ClipboardManager::class.java)
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("Informe de Martos", "Martos ${BuildConfig.VERSION_NAME}\n" + diag.report()))
                                android.widget.Toast.makeText(this@MainActivity, "Informe copiado", android.widget.Toast.LENGTH_SHORT).show()
                            },
                            onRestricted = {
                                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                            },
                        )
                        Screen.CUSTOMIZE -> SettingsScreen(
                            settings = settings,
                            onChange = update,
                            onOpenApps = { screen = Screen.APPS },
                            onBack = { screen = Screen.HOME },
                        )
                        Screen.VOLUME -> com.martos.settings.ui.VolumeSettingsScreen(
                            settings = settings,
                            onChange = update,
                            onBack = { screen = Screen.HOME },
                        )
                        Screen.APPS -> AppFilterScreen(
                            blocked = settings.blockedPackages,
                            onToggle = { pkg -> update { s -> s.copy(blockedPackages = if (pkg in s.blockedPackages) s.blockedPackages - pkg else s.blockedPackages + pkg) } },
                            onBack = { screen = Screen.CUSTOMIZE },
                        )
                    } }
                    androidx.compose.animation.AnimatedVisibility(splash, enter = androidx.compose.animation.EnterTransition.None, exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(300))) {
                        com.martos.home.SplashScreen(onDone = { splash = false })
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        permissions = PermissionState.read(this)
        crash = CrashLog.read(this)
    }

    private fun permissionRows() = listOf(
        PermissionRow("Accesibilidad", "Para dibujar la isla encima de la barra de estado. No lee el contenido de otras apps.", permissions.accessibility) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        },
        PermissionRow("Acceso a notificaciones", "Música, llamadas, mensajes, Maps y Reloj. Nada sale del teléfono.", permissions.notificationListener) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        },
        PermissionRow("No molestar", "Para poner el móvil en Silencio desde la barra de volumen.", dndGranted(), optional = true) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        },
    )

    private fun dndGranted() = runCatching {
        getSystemService(android.app.NotificationManager::class.java).isNotificationPolicyAccessGranted
    }.getOrDefault(false)

    enum class Screen { HOME, CUSTOMIZE, VOLUME, APPS }
}
