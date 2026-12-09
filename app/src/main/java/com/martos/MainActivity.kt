package com.martos

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import com.martos.home.HomeScreen
import com.martos.home.PermissionRow
import com.martos.island.IslandService
import com.martos.permissions.PermissionState
import com.martos.ui.theme.MartosTheme

class MainActivity : ComponentActivity() {
    private var permissions by mutableStateOf(PermissionState(false, false, false))
    private var islandOn by mutableStateOf(false)
    private var screen by mutableStateOf(Screen.HOME)

    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MartosTheme {
                Surface(Modifier.fillMaxSize()) {
                    BackHandler(enabled = screen != Screen.HOME) { screen = Screen.HOME }
                    when (screen) {
                        Screen.HOME -> HomeScreen(
                            permissions = permissions,
                            rows = permissionRows(),
                            islandOn = islandOn,
                            onToggleIsland = { on -> if (on) IslandService.start(this) else IslandService.stop(this); islandOn = on && permissions.canRunIsland },
                            onCustomize = { screen = Screen.CUSTOMIZE },
                            onStopwatch = { IslandActions.startOwnStopwatch() },
                        )
                        Screen.CUSTOMIZE -> CustomizeEntry(onBack = { screen = Screen.HOME })
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        permissions = PermissionState.read(this)
        if (!permissions.canRunIsland && IslandService.running) IslandService.stop(this)
        islandOn = IslandService.running
    }

    private fun permissionRows() = listOf(
        PermissionRow("Mostrar sobre otras apps", "Para dibujar la isla encima de todo.", permissions.overlay) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        },
        PermissionRow("Acceso a notificaciones", "Música, llamadas, mensajes, Maps y Reloj. Nada sale del teléfono.", permissions.notificationListener) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        },
        PermissionRow("Notificaciones", "Para el aviso fijo que mantiene la isla viva.", permissions.postNotifications) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        },
    )

    enum class Screen { HOME, CUSTOMIZE }
}
