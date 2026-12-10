package com.martos.launcher

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.martos.settings.HomeClockStyle
import com.martos.settings.HomeDockStyle
import com.martos.settings.HomeIconShape
import com.martos.settings.HomeIconStyle
import com.martos.settings.HomeMotion
import com.martos.settings.IslandSettings
import kotlin.math.roundToInt

/** Qué hoja está abierta en el inicio. */
sealed interface HomeSheetKind {
    data object Customize : HomeSheetKind
    data object Widgets : HomeSheetKind
    data class App(val key: String) : HomeSheetKind
    data class Widget(val id: String) : HomeSheetKind
}

private val Red = Color(0xFFFF5C5C)

@Composable
fun SwitchLine(text: String, on: Boolean, accent: Color, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Switch(on, onChange, colors = SwitchDefaults.colors(checkedTrackColor = accent, checkedThumbColor = Color.White))
    }
}

/** Deslizador que solo guarda al soltar (así no se repintan los iconos en cada milímetro). */
@Composable
fun SliderLine(label: String, value: Int, range: IntRange, suffix: String, accent: Color, onDone: (Int) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text("${v.roundToInt()}$suffix", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
    }
    Slider(
        v, { v = it }, valueRange = range.first.toFloat()..range.last.toFloat(), steps = (range.last - range.first - 1).coerceAtLeast(0),
        onValueChangeFinished = { onDone(v.roundToInt()) },
        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = accent, inactiveTrackColor = Color.White.copy(alpha = 0.15f), activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SwatchRow(colors: List<Pair<String, Long>>, selected: Long, onPick: (Long) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        colors.forEach { (_, argb) ->
            val ring by animateDpAsState(if (selected == argb) 3.dp else 0.dp, motion(), label = "anillo")
            Box(
                Modifier.size(40.dp).tapScale(pressed = 0.85f) { onPick(argb) }
                    .border(ring, Color.White, CircleShape).padding(5.dp).clip(CircleShape).background(Color(argb)),
            )
        }
    }
}

/** Todo lo del inicio en una hoja: iconos, reloj, widgets, dock, color y animaciones. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomizeSheet(s: IslandSettings, onUpdate: ((IslandSettings) -> IslandSettings) -> Unit, onReset: () -> Unit) {
    val accent = Color(s.homeAccentArgb)
    SheetTitle("Personalizar")
    SheetLabel("Forma de los iconos")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeIconShape.entries.forEach { v -> Chip(v.label, s.homeIconShape == v, accent) { onUpdate { it.copy(homeIconShape = v) } } }
    }
    SheetLabel("Estilo de los iconos")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeIconStyle.entries.forEach { v -> Chip(v.label, s.homeIconStyle == v, accent) { onUpdate { it.copy(homeIconStyle = v) } } }
    }
    if (s.homeIconStyle == HomeIconStyle.THEMED) Text("Tintados usa el dibujo temático de cada app (si lo tiene) en tu color.", color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
    SliderLine("Tamaño de los iconos", s.homeIconSizeDp, 44..76, " dp", accent) { v -> onUpdate { it.copy(homeIconSizeDp = v) } }
    SheetLabel("Columnas")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (3..6).forEach { n -> Chip("$n", s.homeColumns == n, accent) { onUpdate { it.copy(homeColumns = n) } } }
    }
    SwitchLine("Nombres debajo de los iconos", s.homeLabels, accent) { v -> onUpdate { it.copy(homeLabels = v) } }
    SheetLabel("Reloj")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeClockStyle.entries.filter { it != HomeClockStyle.HIDDEN }.forEach { v -> Chip(v.label, s.homeClockStyle == v, accent) { onUpdate { it.copy(homeClockStyle = v) } } }
    }
    SheetLabel("Fondo de los widgets")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeDockStyle.entries.forEach { v -> Chip(v.label, s.homeCardStyle == v, accent) { onUpdate { it.copy(homeCardStyle = v) } } }
    }
    SheetLabel("Dock")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeDockStyle.entries.forEach { v -> Chip(v.label, s.homeDockStyle == v, accent) { onUpdate { it.copy(homeDockStyle = v) } } }
    }
    SheetLabel("Color")
    SwatchRow(IslandSettings.VOLUME_COLORS, s.homeAccentArgb) { c -> onUpdate { it.copy(homeAccentArgb = c) } }
    SheetLabel("Animaciones")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeMotion.entries.forEach { v -> Chip(v.label, s.homeMotion == v, accent) { onUpdate { it.copy(homeMotion = v) } } }
    }
    Spacer(Modifier.height(8.dp))
    var sure by remember { mutableStateOf(false) }
    LaunchedEffect(sure) { if (sure) { kotlinx.coroutines.delay(3000); sure = false } }
    SheetButton(if (sure) "¿Seguro? Toca otra vez" else "Restablecer el inicio", color = Red) { if (sure) { sure = false; onReset() } else sure = true }
}

/** Galería de widgets: vista previa en directo y tamaños; tocar un tamaño lo añade. */
@Composable
fun WidgetGallery(s: IslandSettings, repo: LauncherRepository, apps: List<AppEntry>, onAdd: (WidgetKind, Int, Int) -> Unit) {
    val accent = Color(s.homeAccentArgb)
    SheetTitle("Widgets")
    Text("Toca un tamaño para ponerlo en el inicio. Luego puedes moverlo y estirarlo.", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
    WidgetKind.entries.forEach { kind ->
        val sizes = kind.sizes(s.homeColumns)
        if (sizes.isEmpty()) return@forEach
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.06f)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val pv = sizes.firstOrNull { it.first == 2 && it.second == 2 } ?: sizes.first()
            Box(Modifier.size(112.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF2A2933))) {
                WidgetView(HomeItem.Widget("preview", kind, pv.first, pv.second), s, repo, apps)
            }
            Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(kind.label, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sizes.forEach { (c, r) -> Chip("$c×$r", false, accent) { onAdd(kind, c, r) } }
                }
            }
        }
    }
}

/** Una app: cambiarle el nombre, dock, inicio, información y desinstalar. */
@Composable
fun AppSheet(
    app: AppEntry, label: String, s: IslandSettings, repo: LauncherRepository,
    onHome: Boolean, inDock: Boolean, dockFull: Boolean,
    onRename: (String) -> Unit, onToggleHome: () -> Unit, onToggleDock: () -> Unit,
) {
    val accent = Color(s.homeAccentArgb)
    Row(verticalAlignment = Alignment.CenterVertically) {
        AppIconImage(repo, app.key, s, 64)
        Column(Modifier.padding(start = 14.dp)) {
            Text(label, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(app.pkg, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
        }
    }
    SheetLabel("Nombre")
    var name by remember(app.key) { mutableStateOf(label) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            name, { name = it }, singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 16.sp), cursorBrush = SolidColor(accent),
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.1f)).padding(horizontal = 16.dp, vertical = 13.dp),
        )
        if (name != label) Box(Modifier.padding(start = 8.dp)) { Chip("Guardar", true, accent) { onRename(name) } }
    }
    if (label != app.label) Text("Toca Guardar con el nombre vacío para volver a \"${app.label}\".", color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
    Spacer(Modifier.height(4.dp))
    if (inDock || !dockFull) SheetButton(if (inDock) "Quitar del dock" else "Poner en el dock", onClick = onToggleDock)
    SheetButton(if (onHome) "Quitar del inicio" else "Añadir al inicio", onClick = onToggleHome)
    SheetButton("Información de la app") { repo.openInfo(app.key) }
    SheetButton("Desinstalar", color = Red) { repo.uninstall(app.pkg) }
}

/** Un widget: tamaño, estilo (el reloj) y quitarlo. */
@Composable
fun WidgetSheet(w: HomeItem.Widget, s: IslandSettings, onResize: (Int, Int) -> Unit, onUpdate: ((IslandSettings) -> IslandSettings) -> Unit, onRemove: () -> Unit) {
    val accent = Color(s.homeAccentArgb)
    SheetTitle(w.kind.label)
    SheetLabel("Tamaño")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        w.kind.sizes(s.homeColumns).forEach { (c, r) -> Chip("$c×$r", w.cols == c && w.rows == r, accent) { onResize(c, r) } }
    }
    Text("También puedes estirarlo o encogerlo arrastrando su esquina mientras editas el inicio.", color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
    if (w.kind == WidgetKind.CLOCK) {
        SheetLabel("Estilo")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HomeClockStyle.entries.filter { it != HomeClockStyle.HIDDEN }.forEach { v -> Chip(v.label, s.homeClockStyle == v, accent) { onUpdate { it.copy(homeClockStyle = v) } } }
        }
    }
    SheetLabel("Fondo")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeDockStyle.entries.forEach { v -> Chip(v.label, s.homeCardStyle == v, accent) { onUpdate { it.copy(homeCardStyle = v) } } }
    }
    Spacer(Modifier.height(4.dp))
    SheetButton("Quitar widget", color = Red, onClick = onRemove)
}
