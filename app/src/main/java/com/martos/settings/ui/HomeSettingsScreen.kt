package com.martos.settings.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.martos.settings.HomeClockStyle
import com.martos.settings.HomeDockStyle
import com.martos.settings.HomeIconShape
import com.martos.settings.IslandSettings

/** Inicio (el launcher de Martos): ponerlo como pantalla de inicio y cambiar cómo se ve. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeSettingsScreen(
    settings: IslandSettings,
    isDefault: Boolean,
    onChange: ((IslandSettings) -> IslandSettings) -> Unit,
    onMakeDefault: () -> Unit,
    onOpen: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) { TextButton(onClick = onBack) { Text("‹ Volver") } }
        Text("Inicio", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Section("Pantalla de inicio") {
            Text(
                if (isDefault) "Martos es tu pantalla de inicio. Pulsa el botón de inicio para verla."
                else "Pon Martos como pantalla de inicio para tener reloj, apps fijadas, dock y cajón con buscador.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!isDefault) Button(onClick = onMakeDefault) { Text("Usar Martos como inicio") }
                else OutlinedButton(onClick = onMakeDefault) { Text("Cambiar de inicio") }
                OutlinedButton(onClick = onOpen) { Text("Ver") }
            }
            Text("Desliza hacia arriba para ver todas tus apps, y hacia abajo para las notificaciones. Mantén pulsada una app para fijarla o ponerla en el dock.", style = MaterialTheme.typography.bodySmall)
        }
        Section("Iconos") {
            Text("Forma", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeIconShape.entries.forEach { v -> FilterChip(settings.homeIconShape == v, { onChange { it.copy(homeIconShape = v) } }, { Text(v.label) }) }
            }
            SliderRow("Tamaño", settings.homeIconSizeDp, 40f..72f, suffix = " dp") { v -> onChange { it.copy(homeIconSizeDp = v) } }
            SliderRow("Columnas", settings.homeColumns, 3f..6f) { v -> onChange { it.copy(homeColumns = v) } }
            SwitchRow("Nombres debajo", settings.homeLabels) { v -> onChange { it.copy(homeLabels = v) } }
        }
        Section("Reloj") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeClockStyle.entries.forEach { v -> FilterChip(settings.homeClockStyle == v, { onChange { it.copy(homeClockStyle = v) } }, { Text(v.label) }) }
            }
            Text("Color de la fecha", style = MaterialTheme.typography.labelLarge)
            Swatches(IslandSettings.VOLUME_COLORS, settings.homeAccentArgb) { c -> onChange { it.copy(homeAccentArgb = c) } }
        }
        Section("Dock") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeDockStyle.entries.forEach { v -> FilterChip(settings.homeDockStyle == v, { onChange { it.copy(homeDockStyle = v) } }, { Text(v.label) }) }
            }
            OutlinedButton(onClick = { onChange { it.copy(homeDock = null) } }, modifier = Modifier.fillMaxWidth()) { Text("Volver al dock de siempre") }
        }
        Spacer(Modifier.height(40.dp))
    }
}
