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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.martos.island.model.Kind
import com.martos.settings.AnimStyle
import com.martos.settings.IslandSettings
import kotlin.math.roundToInt

fun Kind.labelEs(): String = when (this) {
    Kind.CALL -> "Llamadas"; Kind.ALARM -> "Alarmas"; Kind.TIMER -> "Cronómetros"; Kind.NAVIGATION -> "Navegación"
    Kind.MEDIA -> "Música"; Kind.CHARGING -> "Carga"; Kind.DOWNLOAD -> "Descargas"; Kind.RECORDING -> "Grabación"
    Kind.NOTIFICATION -> "Notificaciones"; Kind.SYSTEM -> "Sistema"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: IslandSettings,
    onChange: ((IslandSettings) -> IslandSettings) -> Unit,
    onOpenApps: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Volver") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { onChange { IslandSettings() } }) { Text("Restablecer") }
        }
        Text("Isla", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        LivePreview(settings)

        Section("Forma") {
            SliderRow("Ancho", settings.widthDp, 60f..140f) { v -> onChange { it.copy(widthDp = v) } }
            SliderRow("Alto", settings.heightDp, 24f..40f) { v -> onChange { it.copy(heightDp = v) } }
            SliderRow("Esquinas", settings.cornerPercent, 0f..50f, suffix = "%") { v -> onChange { it.copy(cornerPercent = v) } }
            SliderRow("Mover horizontal", settings.offsetXDp, -40f..40f) { v -> onChange { it.copy(offsetXDp = v) } }
            SliderRow("Mover vertical", settings.offsetYDp, -20f..40f) { v -> onChange { it.copy(offsetYDp = v) } }
            Text("Compacta mide como mucho ${IslandSettings.SAFE_ZONE_DP} dp para no tapar la hora ni los iconos.", style = MaterialTheme.typography.bodySmall)
        }

        Section("Color") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                IslandSettings.PALETTE.forEach { (name, argb) ->
                    val selected = !settings.useMaterialYou && settings.colorArgb == argb
                    Box(
                        Modifier.size(44.dp)
                            .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                            .padding(if (selected) 5.dp else 0.dp)
                            .background(Color(argb), CircleShape)
                            .border(1.dp, Color.Black.copy(alpha = 0.08f), CircleShape)
                            .clickable(onClickLabel = name) { onChange { it.copy(colorArgb = argb, useMaterialYou = false) } }
                            .semantics { contentDescription = name },
                    )
                }
            }
            Text("Color del símbolo de la música", style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                IslandSettings.MEDIA_COLORS.forEach { (name, argb) ->
                    val on = settings.mediaColorArgb == argb
                    Box(
                        Modifier.size(36.dp).background(Color(argb), CircleShape)
                            .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.12f), CircleShape)
                            .clickable(onClickLabel = name) { onChange { it.copy(mediaColorArgb = argb) } }
                            .semantics { contentDescription = name },
                    )
                }
            }
            SwitchRow("Mostrar porcentajes (volumen, linterna, descargas)", settings.showPercent) { v -> onChange { it.copy(showPercent = v) } }
            SwitchRow("Siempre visible (apagado: se esconde en la cámara si no hay nada)", settings.alwaysVisible) { v -> onChange { it.copy(alwaysVisible = v) } }
            SwitchRow("Colores de tu fondo (Material You)", settings.useMaterialYou) { v -> onChange { it.copy(useMaterialYou = v) } }
            SliderRowF("Opacidad", settings.alpha, 0.2f..1f) { v -> onChange { it.copy(alpha = v) } }
            SwitchRow("Borde brillante", settings.glow) { v -> onChange { it.copy(glow = v) } }
            if (settings.glow) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(0xFF8B7CFF, 0xFF4ADE80, 0xFF6EA8FF, 0xFFFFB366, 0xFFFF5A8A, 0xFFFFFFFF).forEach { c ->
                        Box(
                            Modifier.size(36.dp).background(Color(c), CircleShape)
                                .then(if (settings.glowColorArgb == c) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                                .clickable(onClickLabel = "Color del brillo") { onChange { it.copy(glowColorArgb = c) } },
                        )
                    }
                }
            }
        }

        Section("Cuándo se activa") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Kind.entries.forEach { k ->
                    FilterChip(
                        selected = k in settings.enabledKinds,
                        onClick = { onChange { s -> s.copy(enabledKinds = if (k in s.enabledKinds) s.enabledKinds - k else s.enabledKinds + k) } },
                        label = { Text(k.labelEs()) },
                    )
                }
            }
            OutlinedButton(onClick = onOpenApps, modifier = Modifier.fillMaxWidth()) {
                Text(if (settings.blockedPackages.isEmpty()) "Elegir apps que no aparecen" else "Apps bloqueadas: ${settings.blockedPackages.size}")
            }
        }

        Section("Animación") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnimStyle.entries.forEach { st ->
                    FilterChip(selected = settings.animStyle == st, onClick = { onChange { it.copy(animStyle = st) } }, label = { Text(st.label) })
                }
            }
            SliderRowF("Velocidad", settings.animSpeed, 0.5f..2f, format = { "×%.1f".format(it) }) { v -> onChange { it.copy(animSpeed = v) } }
            SliderRow("Contraer sola tras", (settings.collapseAfterMs / 1000).toInt(), 1f..15f, suffix = " s") { v -> onChange { it.copy(collapseAfterMs = v * 1000L) } }
            SwitchRow("Vibración al tocar", settings.haptics) { v -> onChange { it.copy(haptics = v) } }
        }

        Spacer(Modifier.height(40.dp))
    }
}

@Composable
internal fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title.uppercase(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        content()
    }
}

@Composable
internal fun SliderRow(label: String, value: Int, range: ClosedFloatingPointRange<Float>, suffix: String = "", onValue: (Int) -> Unit) {
    Column {
        Text("$label · $value$suffix", style = MaterialTheme.typography.bodyMedium)
        Slider(value = value.toFloat(), onValueChange = { onValue(it.roundToInt()) }, valueRange = range)
    }
}

@Composable
internal fun SliderRowF(label: String, value: Float, range: ClosedFloatingPointRange<Float>, format: (Float) -> String = { "${(it * 100).roundToInt()}%" }, onValue: (Float) -> Unit) {
    Column {
        Text("$label · ${format(value)}", style = MaterialTheme.typography.bodyMedium)
        Slider(value = value, onValueChange = onValue, valueRange = range)
    }
}

@Composable
internal fun SwitchRow(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}
