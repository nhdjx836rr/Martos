package com.martos.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
        Section("Cómo se edita") {
            Text(
                "Todo se cambia desde el propio inicio: mantén pulsado un hueco vacío y todo empieza a temblar. " +
                    "Arrastra apps y widgets para moverlos, estira los widgets (también el reloj) desde su esquina, quita cosas con el \"–\", " +
                    "añade widgets con el \"+\" y toca \"Personalizar\" para iconos, colores, dock y animaciones.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(40.dp))
    }
}
