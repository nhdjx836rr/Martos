package com.martos.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.martos.permissions.PermissionState

data class PermissionRow(val title: String, val why: String, val granted: Boolean, val optional: Boolean = false, val onGrant: () -> Unit)

/**
 * Inicio: arriba el interruptor grande de la isla; luego lo que falta (si falta algo);
 * dos accesos grandes, Isla y Volumen; y al final, plegado, la ayuda y el diagnóstico.
 */
@Composable
fun HomeScreen(
    permissions: PermissionState,
    rows: List<PermissionRow>,
    islandOn: Boolean,
    onToggleIsland: (Boolean) -> Unit,
    onCustomize: () -> Unit,
    onStopwatch: () -> Unit,
    diagnostics: List<String>,
    onTestIsland: () -> Unit,
    crash: String? = null,
    onCopyCrash: () -> Unit = {},
    onClearCrash: () -> Unit = {},
    onRestricted: () -> Unit = {},
    onCopyReport: () -> Unit = {},
    onVolume: () -> Unit = {},
    onBar: () -> Unit = {},
    onHome: () -> Unit = {},
    volumeOn: Boolean = true,
) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            MartosLogo(Modifier.size(52.dp))
            Column {
                Text("Martos", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Versión ${com.martos.BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // El interruptor principal, en negro como la isla.
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color.Black).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(width = 120.dp, height = 34.dp).clip(RoundedCornerShape(17.dp)).background(Color(0xFF1C1C20)))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Isla dinámica", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            !permissions.canRunIsland -> "Falta activarla en Accesibilidad"
                            islandOn -> "Encendida, encima de todas las apps"
                            else -> "Apagada"
                        },
                        color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Switch(
                    checked = islandOn, onCheckedChange = onToggleIsland, enabled = permissions.canRunIsland,
                    colors = SwitchDefaults.colors(checkedTrackColor = Color.White, checkedThumbColor = Color.Black),
                )
            }
        }

        val missing = rows.filter { !it.granted && !it.optional }
        if (missing.isNotEmpty()) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(if (missing.size == 1) "Falta un paso" else "Faltan ${missing.size} pasos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    missing.forEachIndexed { i, row ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("${i + 1}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Column(Modifier.weight(1f)) {
                                Text(row.title, style = MaterialTheme.typography.titleSmall)
                                Text(row.why, style = MaterialTheme.typography.bodySmall)
                            }
                            Button(onClick = row.onGrant) { Text("Activar") }
                        }
                    }
                    Text(
                        "¿Sale en gris o \"ajuste restringido\"? Abre la info de Martos, toca ⋮ arriba a la derecha → \"Permitir ajustes restringidos\" y vuelve.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedButton(onClick = onRestricted) { Text("Abrir info de Martos") }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigTile("Isla", "Forma, color y animación", Modifier.weight(1f), onCustomize) {
                Canvas(Modifier.size(width = 64.dp, height = 22.dp)) {
                    drawRoundRect(Color.Black, size = size, cornerRadius = CornerRadius(size.height / 2))
                    drawCircle(Color(0xFF3DDC84), size.height * 0.22f, Offset(size.width * 0.2f, size.height / 2))
                }
            }
            BigTile("Volumen", if (volumeOn) "Estilos y modos" else "Apagada", Modifier.weight(1f), onVolume) {
                Canvas(Modifier.size(width = 64.dp, height = 22.dp)) {
                    drawRoundRect(Color.Black, size = size, cornerRadius = CornerRadius(size.height / 2))
                    val y = size.height / 2
                    drawLine(Color.White.copy(alpha = 0.25f), Offset(size.width * 0.15f, y), Offset(size.width * 0.85f, y), 5.dp.toPx(), StrokeCap.Round)
                    drawLine(Color.White, Offset(size.width * 0.15f, y), Offset(size.width * 0.6f, y), 5.dp.toPx(), StrokeCap.Round)
                }
            }
        }

        BigTile("Barra y avisos", "Hora, iconos y mensajes en la isla", Modifier.fillMaxWidth(), onBar) {
            Canvas(Modifier.size(width = 64.dp, height = 22.dp)) {
                drawRoundRect(Color.Black, size = size, cornerRadius = CornerRadius(6.dp.toPx()))
                drawRoundRect(Color.White, Offset(size.width * 0.08f, size.height * 0.38f), androidx.compose.ui.geometry.Size(size.width * 0.18f, size.height * 0.24f), CornerRadius(2.dp.toPx()))
                drawRoundRect(Color(0xFF4ADE80), Offset(size.width * 0.72f, size.height * 0.36f), androidx.compose.ui.geometry.Size(size.width * 0.2f, size.height * 0.28f), CornerRadius(2.dp.toPx()))
            }
        }

        BigTile("Inicio", "Tu pantalla de inicio: reloj, apps y dock", Modifier.fillMaxWidth(), onHome) {
            Canvas(Modifier.size(width = 64.dp, height = 22.dp)) {
                drawRoundRect(Color(0xFF1C1B22), size = size, cornerRadius = CornerRadius(6.dp.toPx()))
                val d = size.height * 0.56f
                repeat(4) { i ->
                    drawRoundRect(
                        if (i == 0) Color(0xFF8B7CFF) else Color.White.copy(alpha = 0.85f),
                        Offset(size.width * 0.1f + i * size.width * 0.21f, (size.height - d) / 2),
                        androidx.compose.ui.geometry.Size(d, d), CornerRadius(d * 0.3f),
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilledTonalButton(onClick = onTestIsland, modifier = Modifier.weight(1f).height(52.dp)) { Text("Probar la isla") }
            FilledTonalButton(onClick = onStopwatch, modifier = Modifier.weight(1f).height(52.dp), enabled = islandOn) { Text("Cronómetro") }
        }

        rows.filter { it.optional && !it.granted }.forEach { row ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(row.title + " (opcional)", style = MaterialTheme.typography.titleSmall)
                        Text(row.why, style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(onClick = row.onGrant) { Text("Activar") }
                }
            }
        }

        if (crash != null) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("La isla se cerró por un fallo", style = MaterialTheme.typography.titleSmall)
                    Text("Pulsa Copiar y pégaselo a Claude, o hazle una captura.", style = MaterialTheme.typography.bodySmall)
                    Text(crash, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp), maxLines = 18)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onCopyCrash) { Text("Copiar") }
                        OutlinedButton(onClick = onClearCrash) { Text("Borrar") }
                    }
                }
            }
        }

        var open by rememberSaveable { mutableStateOf(false) }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Ayuda y diagnóstico", style = MaterialTheme.typography.titleSmall)
                        Text("Si algo no sale en la isla, mira aquí", style = MaterialTheme.typography.bodySmall)
                    }
                    val turn by animateFloatAsState(if (open) 90f else 0f, label = "chev")
                    Text("›", Modifier.rotate(turn), style = MaterialTheme.typography.headlineSmall)
                }
                AnimatedVisibility(open) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        diagnostics.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                        Spacer(Modifier.height(6.dp))
                        Button(onClick = onCopyReport, modifier = Modifier.fillMaxWidth()) { Text("Copiar informe") }
                        Text("Abre lo que no sale (cronómetro, grabadora…), vuelve aquí, pulsa Copiar informe y pégaselo a Claude.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BigTile(title: String, sub: String, modifier: Modifier, onClick: () -> Unit, art: @Composable () -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier.height(132.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            art()
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(sub, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** El logo de Martos: la M blanca sobre negro, igual que el icono de la app. */
@Composable
fun MartosLogo(modifier: Modifier = Modifier) {
    Box(modifier.background(Color.Black, RoundedCornerShape(percent = 24)), contentAlignment = Alignment.Center) {
        Image(painterResource(com.martos.R.drawable.ic_launcher_foreground), contentDescription = "Martos", modifier = Modifier.fillMaxSize())
    }
}
