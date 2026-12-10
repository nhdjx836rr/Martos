package com.martos.launcher

import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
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

/** Colores para el fondo (o el tinte) del icono de una app. */
private val IconColors = listOf(
    "Negro" to 0xFF111114, "Blanco" to 0xFFF4F4F6, "Gris" to 0xFF3A3A42, "Rojo" to 0xFFFF453A, "Naranja" to 0xFFFF9F0A,
    "Amarillo" to 0xFFFFD60A, "Verde" to 0xFF30D158, "Azul" to 0xFF0A84FF, "Morado" to 0xFFBF5AF2, "Rosa" to 0xFFFF375F,
)

/** Tamaño de widget dibujado (en vez de "2×2"): todos los botones iguales. */
@Composable
private fun SizeTile(c: Int, r: Int, selected: Boolean, onPick: () -> Unit) {
    PreviewTile(selected, Modifier.size(width = 58.dp, height = 46.dp), onClick = onPick) {
        SizeGlyph(c, r, 4, 3, Modifier.size(width = 36.dp, height = 27.dp))
    }
}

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
                    .border(ring, Color.White, CircleShape).padding(5.dp).clip(CircleShape)
                    .then(if (argb == 0L) Modifier.border(2.dp, Color.White.copy(alpha = 0.5f), CircleShape) else Modifier.background(Color(argb))),
            ) {
                if (argb == 0L) androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    drawLine(Color.White.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(size.width * 0.25f, size.height * 0.75f), androidx.compose.ui.geometry.Offset(size.width * 0.75f, size.height * 0.25f), 3f)
                }
            }
        }
    }
}

/** Fila de opciones con dibujo, repartidas a lo ancho y todas del mismo tamaño. */
@Composable
private fun <T> TileRow(options: List<T>, selected: T, label: (T) -> String?, onPick: (T) -> Unit, height: Int = 84, content: @Composable (T) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { o ->
            Box(Modifier.weight(1f)) {
                PreviewTile(o == selected, Modifier.fillMaxWidth().height(height.dp), label(o), onClick = { onPick(o) }) { content(o) }
            }
        }
    }
}

/** Todo lo del inicio en una hoja, con dibujos de cómo queda cada opción (no nombres). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomizeSheet(s: IslandSettings, repo: LauncherRepository, sampleKeys: List<String>, onUpdate: ((IslandSettings) -> IslandSettings) -> Unit, onReset: () -> Unit) {
    val accent = Color(s.homeAccentArgb)
    val sampleKey = sampleKeys.firstOrNull()
    SheetTitle("Personalizar")
    // Tu inicio en pequeño: cada cambio se ve aquí al momento, antes de cerrar.
    HomePreview(s, repo, sampleKeys)
    // Un icono de muestra (el primero del dock) pintado con cada opción, tal cual quedaría.
    @Composable fun Sample(o: IslandSettings, size: Int = 44) {
        if (sampleKey != null) AppIconImage(repo, sampleKey, o.copy(homeIconLooks = ""), size)
        else Box(Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.3f).dp)).background(Color.White.copy(alpha = 0.4f)))
    }
    SheetSection("Iconos")
    SheetLabel("Forma")
    TileRow(HomeIconShape.entries, s.homeIconShape, { it.label }, { v -> onUpdate { it.copy(homeIconShape = v) } }) { v -> Sample(s.copy(homeIconShape = v)) }
    SheetLabel("Estilo")
    TileRow(HomeIconStyle.entries, s.homeIconStyle, { it.label }, { v -> onUpdate { it.copy(homeIconStyle = v) } }) { v -> Sample(s.copy(homeIconStyle = v)) }
    SheetLabel("Tamaño")
    TileRow(listOf(48, 60, 72), listOf(48, 60, 72).minBy { kotlin.math.abs(it - s.homeIconSizeDp) }, { null }, { v -> onUpdate { it.copy(homeIconSizeDp = v) } }, height = 96) { v ->
        Sample(s, (v * 0.8f).toInt())
    }
    SheetSection("Inicio")
    SheetLabel("Columnas")
    TileRow((3..6).toList(), s.homeColumns, { null }, { n -> onUpdate { it.copy(homeColumns = n) } }, height = 64) { n ->
        SizeGlyph(n, 2, n, 2, Modifier.size(width = 44.dp, height = 24.dp))
    }
    SheetLabel("Nombres")
    TileRow(listOf(true, false), s.homeLabels, { null }, { v -> onUpdate { it.copy(homeLabels = v) } }, height = 90) { on ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Sample(s, 40)
            if (on) Box(Modifier.padding(top = 7.dp).size(width = 34.dp, height = 5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.7f)))
        }
    }
    SheetLabel("Reloj")
    TileRow(HomeClockStyle.entries.filter { it != HomeClockStyle.HIDDEN }, s.homeClockStyle, { null }, { v -> onUpdate { it.copy(homeClockStyle = v) } }, height = 84) { v ->
        Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp), contentAlignment = if (v == HomeClockStyle.CENTER) Alignment.Center else Alignment.CenterStart) {
            Text(
                "9:41", color = Color.White, fontSize = 30.sp, fontFamily = Sora, letterSpacing = (-1).sp,
                fontWeight = if (v == HomeClockStyle.BOLD) FontWeight.ExtraBold else FontWeight.Light,
            )
        }
    }
    SheetSection("Fondo y cristal")
    SheetLabel("Fondo de pantalla")
    WallpaperPicker()
    SheetLabel("Fondo de los widgets")
    TileRow(HomeDockStyle.entries, s.homeCardStyle, { null }, { v -> onUpdate { it.copy(homeCardStyle = v) } }, height = 74) { v ->
        Box(Modifier.size(width = 54.dp, height = 40.dp).glass(v, 12.dp).border(if (v == HomeDockStyle.NONE) 1.dp else 0.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(12.dp)))
    }
    SheetLabel("Dock")
    TileRow(HomeDockStyle.entries, s.homeDockStyle, { null }, { v -> onUpdate { it.copy(homeDockStyle = v) } }, height = 74) { v ->
        Box(
            Modifier.size(width = 66.dp, height = 28.dp).glass(v, 14.dp)
                .border(if (v == HomeDockStyle.NONE) 1.dp else 0.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) { Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { repeat(4) { Box(Modifier.size(9.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.85f))) } } }
    }
    SheetSection("Color y movimiento")
    SheetLabel("Color")
    SwatchRow(IslandSettings.VOLUME_COLORS, s.homeAccentArgb) { c -> onUpdate { it.copy(homeAccentArgb = c) } }
    SheetLabel("Animaciones")
    TileRow(HomeMotion.entries, s.homeMotion, { it.label }, { v -> onUpdate { it.copy(homeMotion = v) } }, height = 64) { v -> MotionDot(v) }
    Spacer(Modifier.height(8.dp))
    var sure by remember { mutableStateOf(false) }
    LaunchedEffect(sure) { if (sure) { kotlinx.coroutines.delay(3000); sure = false } }
    SheetButton(if (sure) "¿Seguro? Toca otra vez" else "Restablecer el inicio", color = Red) { if (sure) { sure = false; onReset() } else sure = true }
}

/** Una bolita que va y viene con el muelle de cada tipo de animación: se ve la diferencia. */
@Composable
private fun MotionDot(m: HomeMotion) {
    val x = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(m) {
        while (true) {
            x.animateTo(1f, androidx.compose.animation.core.spring(m.damping, m.stiffness)); kotlinx.coroutines.delay(500)
            x.animateTo(0f, androidx.compose.animation.core.spring(m.damping, m.stiffness)); kotlinx.coroutines.delay(500)
        }
    }
    Box(Modifier.size(width = 56.dp, height = 14.dp)) {
        Box(Modifier.align(Alignment.Center).fillMaxWidth().height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)))
        Box(Modifier.offset { androidx.compose.ui.unit.IntOffset((x.value * 42.dp.roundToPx()).toInt(), 0) }.size(14.dp).clip(CircleShape).background(Color.White))
    }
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    sizes.forEach { (c, r) -> SizeTile(c, r, false) { onAdd(kind, c, r) } }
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
    onRename: (String) -> Unit, onLook: (IconLook) -> Unit, onToggleHome: () -> Unit, onToggleDock: () -> Unit,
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
            textStyle = TextStyle(color = Color.White, fontSize = 16.sp, fontFamily = Sora), cursorBrush = SolidColor(accent),
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.1f)).padding(horizontal = 16.dp, vertical = 13.dp),
        )
        if (name != label) Box(Modifier.padding(start = 8.dp)) { Chip("Guardar", true, accent) { onRename(name) } }
    }
    if (label != app.label) Text("Toca Guardar con el nombre vacío para volver a \"${app.label}\".", color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
    // Su icono, solo para esta app: forma, estilo y color (lo que no toques sigue lo general).
    val look = IconLooks.cachedDecode(s.homeIconLooks)[app.key] ?: IconLook(null, null, null)
    val plain = s.copy(homeIconLooks = "")
    SheetLabel("Forma del icono")
    TileRow(HomeIconShape.entries, look.shape ?: s.homeIconShape, { null }, { v -> onLook(look.copy(shape = v)) }, height = 70) { v ->
        AppIconImage(repo, app.key, plain.copy(homeIconShape = v, homeIconStyle = look.style ?: s.homeIconStyle), 42)
    }
    SheetLabel("Estilo del icono")
    TileRow(HomeIconStyle.entries, look.style ?: s.homeIconStyle, { null }, { v -> onLook(look.copy(style = v)) }, height = 70) { v ->
        AppIconImage(repo, app.key, plain.copy(homeIconShape = look.shape ?: s.homeIconShape, homeIconStyle = v), 42)
    }
    SheetLabel("Color del icono")
    SwatchRow(listOf("Normal" to 0L) + IconColors, look.color ?: 0L) { c -> onLook(look.copy(color = c.takeIf { it != 0L })) }
    if (!look.isDefault) SheetButton("Volver al icono normal") { onLook(IconLook(null, null, null)) }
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
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        w.kind.sizes(s.homeColumns).forEach { (c, r) -> SizeTile(c, r, w.cols == c && w.rows == r) { onResize(c, r) } }
    }
    Text("También puedes estirarlo o encogerlo arrastrando su esquina mientras editas el inicio.", color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
    if (w.kind == WidgetKind.CLOCK) {
        SheetLabel("Estilo")
        TileRow(HomeClockStyle.entries.filter { it != HomeClockStyle.HIDDEN }, s.homeClockStyle, { null }, { v -> onUpdate { it.copy(homeClockStyle = v) } }, height = 72) { v ->
            Text("9:41", color = Color.White, fontSize = 26.sp, fontFamily = Sora, fontWeight = if (v == HomeClockStyle.BOLD) FontWeight.ExtraBold else FontWeight.Light)
        }
    }
    SheetLabel("Fondo")
    TileRow(HomeDockStyle.entries, s.homeCardStyle, { null }, { v -> onUpdate { it.copy(homeCardStyle = v) } }, height = 70) { v ->
        Box(Modifier.size(width = 50.dp, height = 36.dp).glass(v, 11.dp).border(if (v == HomeDockStyle.NONE) 1.dp else 0.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(11.dp)))
    }
    Spacer(Modifier.height(4.dp))
    SheetButton("Quitar widget", color = Red, onClick = onRemove)
}


/**
 * Fondo de pantalla: el del móvil o una foto tuya (selector de fotos de Android, sin permisos).
 * Con foto propia el cristal líquido refleja y dobla tu fondo de verdad.
 */
@Composable
private fun WallpaperPicker() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val backdrop by BackdropRepo.state.collectAsState()
    val bounds = remember { (ctx as? android.app.Activity)?.windowManager?.currentWindowMetrics?.bounds }
    val w = bounds?.width() ?: ctx.resources.displayMetrics.widthPixels
    val h = bounds?.height() ?: ctx.resources.displayMetrics.heightPixels
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { BackdropRepo.setPhoto(ctx, uri, w, h) }
    }
    val own = backdrop?.photo != null
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.weight(1f)) {
            PreviewTile(!own, Modifier.fillMaxWidth().height(110.dp), "Del móvil", onClick = { if (own) scope.launch { BackdropRepo.clearPhoto(ctx, w, h) } }) {
                Box(Modifier.size(width = 50.dp, height = 84.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(width = 30.dp, height = 7.dp).liquidGlass(4.dp))
                }
            }
        }
        Box(Modifier.weight(1f)) {
            PreviewTile(own, Modifier.fillMaxWidth().height(110.dp), if (own) "Tu foto" else "Elegir foto", onClick = {
                pick.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) {
                val photo = backdrop?.photo
                if (photo != null) androidx.compose.foundation.Image(
                    photo, null, Modifier.size(width = 50.dp, height = 84.dp).clip(RoundedCornerShape(10.dp)),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                ) else Text("+", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light)
            }
        }
    }
    if (backdrop == null) Text(
        "Tu móvil no deja a otras apps ver el fondo: elige una foto para que el cristal líquido la refleje.",
        color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp,
    )
}


/** Título de grupo dentro de Personalizar: separa iconos, inicio, fondo y color. */
@Composable
private fun SheetSection(text: String) {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, fontFamily = Sora)
        Box(Modifier.padding(start = 12.dp).weight(1f).height(1.dp).background(Color.White.copy(alpha = 0.12f)))
    }
}

/**
 * Vista previa en directo del inicio: fondo, reloj, iconos con su forma, estilo, tamaño y nombres,
 * y el dock con su cristal. Los cambios se animan con el muelle elegido.
 */
@Composable
private fun HomePreview(s: IslandSettings, repo: LauncherRepository, keys: List<String>) {
    val backdrop by BackdropRepo.state.collectAsState()
    val spring = androidx.compose.animation.core.spring<Float>(s.homeMotion.damping, s.homeMotion.stiffness)
    val icon by androidx.compose.animation.core.animateFloatAsState(s.homeIconSizeDp * 0.5f, spring, label = "icon")
    val cols = s.homeColumns.coerceIn(3, 6)
    Box(
        Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(28.dp))
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF3A3F66), Color(0xFF1B1D2E)))),
    ) {
        backdrop?.photo?.let { androidx.compose.foundation.Image(it, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
        Column(Modifier.fillMaxSize().padding(14.dp)) {
            if (s.homeClockStyle != HomeClockStyle.HIDDEN) Text(
                "9:41", color = Color.White, fontSize = 34.sp, fontFamily = Sora, letterSpacing = (-1).sp,
                fontWeight = if (s.homeClockStyle == HomeClockStyle.BOLD) FontWeight.ExtraBold else FontWeight.Light,
                modifier = Modifier.fillMaxWidth(),
                textAlign = if (s.homeClockStyle == HomeClockStyle.CENTER) androidx.compose.ui.text.style.TextAlign.Center else androidx.compose.ui.text.style.TextAlign.Start,
            )
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                keys.drop(4).take(cols).forEach { k ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(icon.dp), contentAlignment = Alignment.Center) { AppIconImage(repo, k, s, s.homeIconSizeDp / 2) }
                        if (s.homeLabels) Box(Modifier.padding(top = 4.dp).size(width = 22.dp, height = 3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.75f)))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().height(50.dp).glass(s.homeDockStyle, 22.dp).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
            ) { keys.take(4).forEach { k -> AppIconImage(repo, k, s, 30) } }
        }
    }
}
