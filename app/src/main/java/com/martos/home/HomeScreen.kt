package com.martos.home

import androidx.compose.foundation.layout.size

import androidx.compose.foundation.background

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.martos.permissions.PermissionState

data class PermissionRow(val title: String, val why: String, val granted: Boolean, val onGrant: () -> Unit)

@Composable
fun HomeScreen(
    permissions: PermissionState,
    rows: List<PermissionRow>,
    islandOn: Boolean,
    onToggleIsland: (Boolean) -> Unit,
    onCustomize: () -> Unit,
    onStopwatch: () -> Unit,
    onRestricted: () -> Unit,
    diagnostics: List<String>,
    onTestIsland: () -> Unit,
    crash: String? = null,
    onCopyCrash: () -> Unit = {},
    onClearCrash: () -> Unit = {},
    onCopyReport: () -> Unit = {},
) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            MartosLogo(Modifier.size(56.dp))
            Text("Martos", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        }
        Text("Tu isla dinámica para el Pixel 9.", style = MaterialTheme.typography.bodyLarge)
        Text("Versión ${com.martos.BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium)

        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Isla activada", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (permissions.canRunIsland) "Se muestra encima de todas las apps."
                        else "Antes activa Martos en Accesibilidad.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Switch(checked = islandOn, onCheckedChange = onToggleIsland, enabled = permissions.canRunIsland)
            }
        }

        Text("Permisos", style = MaterialTheme.typography.titleMedium)
        if (permissions.missing.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("¿Sale en gris o como \"ajuste restringido\"?", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Android bloquea estos permisos en apps instaladas desde un APK. Abre la info de Martos, " +
                            "toca ⋮ arriba a la derecha → \"Permitir ajustes restringidos\" y vuelve aquí.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    FilledTonalButton(onClick = onRestricted) { Text("Abrir info de Martos") }
                }
            }
        }
        rows.forEach { row ->
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (row.granted) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.errorContainer,
                ),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(row.title, style = MaterialTheme.typography.titleSmall)
                        Text(row.why, style = MaterialTheme.typography.bodySmall)
                    }
                    if (row.granted) Text("Listo", style = MaterialTheme.typography.labelLarge)
                    else FilledTonalButton(onClick = row.onGrant) { Text("Conceder") }
                }
            }
        }

        if (crash != null) {
            Card(Modifier.fillMaxWidth(), colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("La isla se cerró por un fallo", style = MaterialTheme.typography.titleSmall)
                    Text("Pulsa Copiar y pégaselo a Claude, o hazle una captura.", style = MaterialTheme.typography.bodySmall)
                    Text(crash, style = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 10.sp), maxLines = 18)
                    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onCopyCrash) { Text("Copiar") }
                        androidx.compose.material3.OutlinedButton(onClick = onClearCrash) { Text("Borrar") }
                    }
                }
            }
        }
        FilledTonalButton(onClick = onTestIsland, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Probar la isla") }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Diagnóstico", style = MaterialTheme.typography.titleSmall)
                diagnostics.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                FilledTonalButton(onClick = onCopyReport, modifier = Modifier.fillMaxWidth()) { Text("Copiar informe") }
                Text("Si algo no sale en la isla (cronómetro, grabadora…), ábrelo, vuelve aquí, pulsa Copiar informe y pégaselo a Claude.", style = MaterialTheme.typography.bodySmall)
            }
        }
        Button(onClick = onCustomize, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Personalizar la isla") }
        FilledTonalButton(onClick = onStopwatch, modifier = Modifier.fillMaxWidth().height(52.dp), enabled = islandOn) {
            Text("Iniciar cronómetro en la isla")
        }
    }
}

/** El logo de Martos: la M blanca sobre negro, igual que el icono de la app. */
@Composable
fun MartosLogo(modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Box(
        modifier.background(androidx.compose.ui.graphics.Color.Black, androidx.compose.foundation.shape.RoundedCornerShape(percent = 24)),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(com.martos.R.drawable.ic_launcher_foreground),
            contentDescription = "Martos",
            modifier = Modifier.fillMaxSize(),
        )
    }
}
