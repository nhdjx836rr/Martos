package com.martos.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.martos.settings.VolumeStyle
import com.martos.volume.VolumeHud
import com.martos.volume.VolumeHudState

/** Pantalla propia de la barra de volumen, con una vista previa que se puede tocar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VolumeSettingsScreen(
    settings: IslandSettings,
    onChange: ((IslandSettings) -> IslandSettings) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Volver") }
        }
        Text("Volumen", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Section("Usar") {
            SwitchRow("Barra de Martos en vez de la de Android", settings.volumeEnabled) { v -> onChange { it.copy(volumeEnabled = v) } }
            Text("Pulsa los botones de volumen para verla. Mantén pulsada la barra para Sonido, Vibración o Silencio, y arrástrala para cambiar el volumen.", style = MaterialTheme.typography.bodySmall)
        }
        VolumePreview(settings)
        Section("Estilo") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VolumeStyle.entries.forEach { st ->
                    FilterChip(selected = settings.volumeStyle == st, onClick = { onChange { it.copy(volumeStyle = st) } }, label = { Text(st.label) })
                }
            }
        }
        Section("Color") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                IslandSettings.VOLUME_COLORS.forEach { (name, argb) ->
                    val on = settings.volumeColorArgb == argb
                    Box(
                        Modifier.size(40.dp).background(Color(argb), CircleShape)
                            .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.12f), CircleShape)
                            .clickable(onClickLabel = name) { onChange { it.copy(volumeColorArgb = argb) } }
                            .semantics { contentDescription = name },
                    )
                }
            }
            SwitchRow("Fondo negro (apagado: blanco)", settings.volumeDarkBg) { v -> onChange { it.copy(volumeDarkBg = v) } }
        }
        Section("Forma") {
            SliderRow("Grosor", settings.volumeThicknessDp, 4f..16f) { v -> onChange { it.copy(volumeThicknessDp = v) } }
            SliderRow("Largo", settings.volumeLengthDp, 140f..300f) { v -> onChange { it.copy(volumeLengthDp = v) } }
            SwitchRow("A la izquierda", settings.volumeLeft) { v -> onChange { it.copy(volumeLeft = v) } }
            SwitchRow("Mostrar icono", settings.volumeShowIcon) { v -> onChange { it.copy(volumeShowIcon = v) } }
            SwitchRow("Mostrar porcentaje (también en la isla)", settings.showPercent) { v -> onChange { it.copy(showPercent = v) } }
        }
        Section("Comportamiento") {
            SliderRow("Pulsaciones de silencio a tope", settings.volumePresses, 5f..25f) { v -> onChange { it.copy(volumePresses = v) } }
            SliderRow("Esconder tras", (settings.volumeHideMs / 1000).toInt(), 1f..6f, suffix = " s") { v -> onChange { it.copy(volumeHideMs = v * 1000L) } }
            Text("En llamada se usa la barra de Android. Para Silencio, Android pide el permiso No molestar.", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun VolumePreview(settings: IslandSettings) {
    val state = remember {
        VolumeHudState().apply {
            visible = true; percent = 60
            // Muestra del panel de mantener pulsado (en el móvil salen los volúmenes de verdad).
            streams = com.martos.volume.VolumeLogic.STREAMS.zip(listOf(70, 50, 40, 80, 60)) { d, p -> com.martos.volume.StreamLevel(d, p) }
        }
    }
    Box(
        Modifier.fillMaxWidth().height(400.dp).clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2B3550), Color(0xFF3A2238)))),
    ) {
        // Cámara de mentira para el estilo Isla.
        Box(Modifier.align(Alignment.TopCenter).padding(top = 14.dp).size(14.dp).background(Color.Black, CircleShape))
        Box(Modifier.fillMaxSize().padding(top = 0.dp)) {
            VolumeHud(
                state = state, settings = settings,
                onPercent = { state.percent = it },
                onRinger = { state.ringer = it },
                onTouch = {},
                onDismiss = { state.menuOpen = false },
                onStream = { d, p -> state.streams = state.streams.map { if (it.def == d) it.copy(percent = p) else it } },
            )
        }
        Text(
            "Vista previa: arrástrala o mantenla pulsada", Modifier.align(Alignment.BottomStart).padding(14.dp),
            color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelMedium,
        )
    }
}
