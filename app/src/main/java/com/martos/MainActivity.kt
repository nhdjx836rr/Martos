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
import com.martos.permissions.PermissionSteps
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
    private val prompts by lazy { getSharedPreferences("martos_prompts", MODE_PRIVATE) }
    private var dnd by mutableStateOf(false)
    private var typesDone by mutableStateOf(false)
    private var dndAsked by mutableStateOf(false)
    private var later by mutableStateOf(emptySet<PermissionSteps.Step>())
    private var shizuku by mutableStateOf(com.martos.system.ShizukuBridge.Status.NOT_RUNNING)

    /** Shizuku ha respondido a nuestra petición de permiso: si dice que sí, Martos se da el permiso de los iconos. */
    private val shizukuResult = rikka.shizuku.Shizuku.OnRequestPermissionResultListener { _, result ->
        if (result == android.content.pm.PackageManager.PERMISSION_GRANTED) connectShizuku() else refreshShizuku()
    }

    private fun refreshShizuku() { shizuku = com.martos.system.ShizukuBridge.status(this) }

    private fun connectShizuku() {
        when (com.martos.system.ShizukuBridge.status(this)) {
            com.martos.system.ShizukuBridge.Status.NEEDS_PERMISSION -> com.martos.system.ShizukuBridge.requestPermission()
            com.martos.system.ShizukuBridge.Status.READY -> lifecycleScope.launch {
                val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.martos.system.ShizukuBridge.grantSecureSettings(this@MainActivity) }
                refreshShizuku()
                android.widget.Toast.makeText(this@MainActivity, if (ok) "¡Conectado! Ya puedes esconder los iconos de Android" else "No se pudo. Prueba con el comando de ordenador", android.widget.Toast.LENGTH_LONG).show()
            }
            com.martos.system.ShizukuBridge.Status.NOT_RUNNING -> openShizuku()
            com.martos.system.ShizukuBridge.Status.DONE -> Unit
        }
    }

    /** Abre Shizuku si está instalado; si no, su ficha en la tienda. */
    private fun openShizuku() {
        val launch = packageManager.getLaunchIntentForPackage(com.martos.system.ShizukuBridge.SHIZUKU_PACKAGE)
        runCatching { startActivity(launch ?: Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${com.martos.system.ShizukuBridge.SHIZUKU_PACKAGE}"))) }
            .onFailure { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/"))) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { rikka.shizuku.Shizuku.addRequestPermissionResultListener(shizukuResult) }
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
                            onBar = { screen = Screen.BAR },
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
                        Screen.BAR -> com.martos.settings.ui.StatusBarSettingsScreen(
                            settings = settings,
                            onChange = update,
                            shizukuStatus = shizuku.label,
                            canHideSystemIcons = shizuku == com.martos.system.ShizukuBridge.Status.DONE,
                            onConnectShizuku = { connectShizuku() },
                            onCopyAdb = {
                                val cm = getSystemService(android.content.ClipboardManager::class.java)
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("Comando", com.martos.system.ShizukuBridge.adbCommand(this@MainActivity)))
                                android.widget.Toast.makeText(this@MainActivity, "Comando copiado", android.widget.Toast.LENGTH_SHORT).show()
                            },
                            onHideSystemIcons = { on ->
                                update { it.copy(hideSystemIcons = on) }
                                if (!on) com.martos.system.SystemIcons.sync(this@MainActivity, hide = false)
                            },
                            onOpenNotificationSettings = {
                                runCatching { startActivity(Intent("android.settings.NOTIFICATION_SETTINGS")) }
                                    .onFailure { startActivity(Intent(Settings.ACTION_SETTINGS)) }
                            },
                            onBack = { screen = Screen.HOME },
                        )
                        Screen.APPS -> AppFilterScreen(
                            blocked = settings.blockedPackages,
                            onToggle = { pkg -> update { s -> s.copy(blockedPackages = if (pkg in s.blockedPackages) s.blockedPackages - pkg else s.blockedPackages + pkg) } },
                            onBack = { screen = Screen.CUSTOMIZE },
                        )
                    } }
                    // Pop-up de permisos: de uno en uno al abrir la app, y el siguiente al volver de Ajustes.
                    val step = if (splash || screen != Screen.HOME) null else PermissionSteps.next(permissions, dnd, typesDone, dndAsked, later)
                    if (step != null) com.martos.home.PermissionDialog(
                        step,
                        onGrant = { openFor(step) },
                        onLater = { later = later + step; if (step == PermissionSteps.Step.DND) markDndAsked() },
                        onDone = { markTypesDone() },
                        onRestricted = { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) },
                    )
                    androidx.compose.animation.AnimatedVisibility(splash, enter = androidx.compose.animation.EnterTransition.None, exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(300))) {
                        com.martos.home.SplashScreen(onDone = { splash = false })
                    }
                }
            }
        }
    }

    override fun onResume() {
        refreshShizuku()
        super.onResume()
        permissions = PermissionState.read(this)
        crash = CrashLog.read(this)
        // Tras actualizar la app, Android a veces deja el lector de notificaciones desconectado: lo reengancha.
        if (permissions.notificationListener) runCatching {
            android.service.notification.NotificationListenerService.requestRebind(
                android.content.ComponentName(this, com.martos.sources.IslandNotificationListener::class.java),
            )
        }
        dnd = dndGranted()
        typesDone = prompts.getBoolean("types_done", false)
        dndAsked = prompts.getBoolean("dnd_asked", false)
    }

    private fun markTypesDone() { prompts.edit().putBoolean("types_done", true).apply(); typesDone = true }
    private fun markDndAsked() { prompts.edit().putBoolean("dnd_asked", true).apply(); dndAsked = true }

    /** Abre la pantalla de Ajustes justa para cada permiso. */
    private fun openFor(step: PermissionSteps.Step) = when (step) {
        PermissionSteps.Step.ACCESSIBILITY -> startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        PermissionSteps.Step.NOTIFICATIONS -> openListenerSettings()
        PermissionSteps.Step.NOTIFICATION_TYPES -> { markTypesDone(); openListenerSettings() }
        PermissionSteps.Step.DND -> { markDndAsked(); startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
    }

    /** Directo a la ficha de Martos (con los tipos de notificación); si el móvil no la tiene, a la lista. */
    private fun openListenerSettings() {
        val me = android.content.ComponentName(this, com.martos.sources.IslandNotificationListener::class.java).flattenToString()
        val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, me)
        runCatching { startActivity(detail) }.onFailure { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
    }

    private fun permissionRows() = listOf(
        PermissionRow("Accesibilidad", "Para dibujar la isla encima de la barra de estado. No lee el contenido de otras apps.", permissions.accessibility) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        },
        PermissionRow("Acceso a notificaciones", "Música, llamadas, mensajes, Maps y Reloj. Nada sale del teléfono.", permissions.notificationListener) {
            openListenerSettings()
        },
        PermissionRow("No molestar", "Para poner el móvil en Silencio desde la barra de volumen.", dndGranted(), optional = true) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        },
    )

    private fun dndGranted() = runCatching {
        getSystemService(android.app.NotificationManager::class.java).isNotificationPolicyAccessGranted
    }.getOrDefault(false)

    override fun onDestroy() {
        runCatching { rikka.shizuku.Shizuku.removeRequestPermissionResultListener(shizukuResult) }
        super.onDestroy()
    }

    enum class Screen { HOME, CUSTOMIZE, VOLUME, APPS, BAR }
}
