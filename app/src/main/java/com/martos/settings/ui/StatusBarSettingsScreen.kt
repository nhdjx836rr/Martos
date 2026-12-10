package com.martos.settings.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.martos.settings.IslandSettings
import com.martos.statusbar.StatusBarHost
import com.martos.statusbar.StatusBarState
import com.martos.volume.Ringer

/** Barra de arriba y avisos: todo lo que se puede cambiar, con una vista previa que se aparta de la isla. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatusBarSettingsScreen(
    settings: IslandSettings,
    onChange: ((IslandSettings) -> IslandSettings) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    shizukuStatus: String = "",
    canHideSystemIcons: Boolean = false,
    onConnectShizuku: () -> Unit = {},
    onCopyAdb: () -> Unit = {},
    onHideSystemIcons: (Boolean) -> Unit = {},
    onBack: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) { TextButton(onClick = onBack) { Text("‹ Volver") } }
        Text("Barra y avisos", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Section("Barra de arriba") {
            SwitchRow("Usar la barra de Martos", settings.barEnabled) { v -> onChange { it.copy(barEnabled = v) } }
            SwitchRow("Estilo píldoras (apagado: barra entera)", settings.barPills) { v -> onChange { it.copy(barPills = v) } }
            Text("Martos dibuja la hora y los iconos. Cuando la isla se abre, las píldoras se encogen y lo que no cabe se desvanece.", style = MaterialTheme.typography.bodySmall)
        }
        BarPreview(settings)
        Section("Quitar los iconos de Android (avanzado)") {
            Text(
                "Con la app Shizuku, Martos puede esconder la hora y los iconos de Android en todo el móvil y dejar solo los suyos. " +
                    "Solo hay que conectarlo una vez: el permiso se queda aunque reinicies.",
                style = MaterialTheme.typography.bodySmall,
            )
            Text("Estado: $shizukuStatus", style = MaterialTheme.typography.labelLarge)
            if (!canHideSystemIcons) {
                Text(
                    "1. Instala Shizuku y ábrelo.\n2. Arráncalo con \"Depuración inalámbrica\" (Shizuku te guía).\n3. Vuelve aquí y pulsa Conectar.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    androidx.compose.material3.Button(onClick = onConnectShizuku) { Text("Conectar con Shizuku") }
                    OutlinedButton(onClick = onCopyAdb) { Text("Copiar comando de PC") }
                }
            }
            SwitchRow("Esconder los iconos de Android", settings.hideSystemIcons && canHideSystemIcons) { v -> if (canHideSystemIcons) onHideSystemIcons(v) }
            Text(
                "Funciona muy bien en Pixel y Android limpios; en algunas marcas puede quedar algún icono. " +
                    "Si desinstalas Martos, apaga esto antes para que vuelvan los iconos de Android.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Section("Colores") {
            Text(if (settings.barPills) "Píldoras" else "Fondo", style = MaterialTheme.typography.labelLarge)
            Swatches(listOf("Negro" to 0xFF000000L) + IslandSettings.PALETTE.drop(1) + ("Blanco" to 0xFFFFFFFFL), settings.barColorArgb) { c -> onChange { it.copy(barColorArgb = c) } }
            Text("Iconos y hora", style = MaterialTheme.typography.labelLarge)
            Swatches(listOf("Negro" to 0xFF000000L) + IslandSettings.VOLUME_COLORS, settings.barIconColorArgb) { c -> onChange { it.copy(barIconColorArgb = c) } }
        }
        Section("Qué se ve") {
            SwitchRow("Segundos en la hora", settings.barSeconds) { v -> onChange { it.copy(barSeconds = v) } }
            SwitchRow("Fecha", settings.barDate) { v -> onChange { it.copy(barDate = v) } }
            SwitchRow("Porcentaje de batería", settings.barBatteryPercent) { v -> onChange { it.copy(barBatteryPercent = v) } }
            SwitchRow("Iconos de notificaciones", settings.barNotifIcons) { v -> onChange { it.copy(barNotifIcons = v) } }
            if (settings.barNotifIcons) SliderRow("Máximo de iconos", settings.barMaxNotifIcons, 1f..8f) { v -> onChange { it.copy(barMaxNotifIcons = v) } }
            SwitchRow("Wifi", settings.barWifi) { v -> onChange { it.copy(barWifi = v) } }
            SwitchRow("Cobertura", settings.barCell) { v -> onChange { it.copy(barCell = v) } }
            SwitchRow("Vibración / Silencio", settings.barRinger) { v -> onChange { it.copy(barRinger = v) } }
        }
        Section("Tamaño") {
            SliderRow("Letra", settings.barTextSp, 10f..18f, suffix = " sp") { v -> onChange { it.copy(barTextSp = v) } }
            SliderRow("Margen a los lados", settings.barSidePaddingDp, 4f..32f, suffix = " dp") { v -> onChange { it.copy(barSidePaddingDp = v) } }
        }
        Section("Avisos") {
            SwitchRow("Ocultar la ventanita de Android", settings.hideHeadsUp) { v -> onChange { it.copy(hideHeadsUp = v) } }
            Text(
                "Los mensajes salen en la isla con sus botones (responder, marcar como leído, borrar…) y siguen en el panel de notificaciones. " +
                    "Si en tu móvil aún asoma la ventanita, quítala a mano en los ajustes de Android.",
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(onClick = onOpenNotificationSettings) { Text("Ajustes de notificaciones de Android") }
        }
        Spacer(Modifier.height(40.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Swatches(colors: List<Pair<String, Long>>, selected: Long, onPick: (Long) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        colors.forEach { (name, argb) ->
            val on = selected == argb
            Box(
                Modifier.size(38.dp).background(Color(argb), CircleShape)
                    .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f), CircleShape)
                    .clickable(onClickLabel = name) { onPick(argb) }
                    .semantics { contentDescription = name },
            )
        }
    }
}

/** Barra de muestra con una isla: tócala para abrirla y ver cómo se apartan los iconos. */
@Composable
private fun BarPreview(settings: IslandSettings) {
    var open by remember { mutableStateOf(false) }
    val sample = remember { StatusBarState(battery = 76, wifiLevel = 3, cellLevel = 4, ringer = Ringer.VIBRATE) }
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2B3550), Color(0xFF3A2238)))),
    ) {
        val w = maxWidth.value
        val islandW by animateFloatAsState(if (open) w - 30f else settings.compactWidthDp().toFloat(), spring(0.8f, 380f), label = "isla")
        Box(Modifier.fillMaxWidth().height(34.dp)) {
            StatusBarHost(sample, settings, islandCenterDp = w / 2, islandWidthDp = islandW, islandOpen = open, modifier = Modifier.fillMaxSize())
        }
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = 2.dp).width(islandW.dp).height(if (open) 96.dp else 30.dp)
                .clip(RoundedCornerShape(if (open) 32.dp else 15.dp)).background(Color.Black)
                .clickable(onClickLabel = "Abrir o cerrar la isla") { open = !open },
        )
        Text(
            "Toca la isla para abrirla", Modifier.align(Alignment.BottomStart).padding(14.dp),
            color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelMedium,
        )
    }
}
