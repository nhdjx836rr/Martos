package com.martos.launcher

import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.martos.settings.IslandSettings

/** Lo que hace falta para abrir una app creciendo desde su icono. */
fun boundsOf(c: LayoutCoordinates?): android.graphics.Rect? = c?.takeIf { it.isAttached }?.boundsInWindow()?.let {
    android.graphics.Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt())
}

/**
 * Cajón: sube desde abajo como una hoja, con un rebote, siguiendo el dedo. Con la lista arriba del todo,
 * tirar hacia abajo (desde cualquier sitio) lo cierra siempre. Mantener pulsada una app la saca al inicio.
 * [progress] se lee solo al dibujar: nada se recompone mientras se mueve.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun AppDrawer(
    apps: List<AppEntry>, s: IslandSettings, repo: LauncherRepository, root: android.view.View,
    progress: () -> Float, travel: Float, isOpen: Boolean, labelOf: (AppEntry) -> String,
    onDrag: (Float) -> Unit, onRelease: (Float) -> Unit, onLaunched: () -> Unit,
    onLongPress: (AppEntry, LayoutCoordinates?, Offset) -> Unit,
    onGroups: (Boolean) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    LaunchedEffect(isOpen) { if (!isOpen) query = "" }
    val shown = remember(apps, query) { AppSearch.filter(apps, query) }
    val groups = remember(apps) { AppCategories.group(apps) }
    val grouped = s.homeDrawerGroups && query.isBlank()
    val density = LocalDensity.current.density
    val drag by rememberUpdatedState(onDrag)
    val release by rememberUpdatedState(onRelease)
    val grid = rememberLazyGridState()
    val cols = s.homeColumns

    Box(
        Modifier.fillMaxSize()
            // Se mueve colocándolo (no solo al dibujar) para que el cristal líquido vea el fondo que tiene detrás en cada fotograma.
            .offset { IntOffset(0, ((1f - progress()) * travel).roundToInt()) }
            .graphicsLayer { alpha = (progress() * 3f).coerceIn(0f, 1f) }
            // Tirar hacia abajo con la lista arriba: el cajón baja con el dedo (aunque la lista viniera de un deslizamiento rápido).
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var taking = false
                    var pulled = 0f
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        tracker.addPosition(ch.uptimeMillis, ch.position)
                        if (!ch.pressed) {
                            if (taking) { ch.consume(); release(tracker.calculateVelocity().y / density) }
                            break
                        }
                        if (ch.isConsumed && !taking) break // otra cosa (arrastrar una app) se quedó el gesto
                        val dy = ch.position.y - ch.previousPosition.y
                        if (!taking) {
                            val atTop = grid.firstVisibleItemIndex == 0 && grid.firstVisibleItemScrollOffset == 0
                            pulled = if (atTop) (pulled + dy).coerceAtLeast(0f) else 0f
                            if (atTop && pulled > viewConfiguration.touchSlop) { taking = true; drag(pulled) }
                        } else drag(dy)
                        if (taking) ev.changes.forEach { it.consume() }
                    }
                }
            },
    ) {
        // La hoja: más alta que la pantalla para que el rebote no deje hueco abajo.
        Box(
            Modifier.fillMaxWidth().height((LocalDensity.current.run { travel.toDp() }) + 160.dp)
                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .padding(top = 10.dp)
                .liquidGlass(36.dp, dark = 0.55f),
        )
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).padding(top = 10.dp)) {
            // Asa.
            Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(width = 40.dp, height = 5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)))
            }
            // Buscador.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)
                    .height(50.dp).clip(RoundedCornerShape(25.dp)).background(Color.White.copy(alpha = 0.1f))
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.foundation.Canvas(Modifier.size(16.dp)) {
                    val w = size.width
                    drawCircle(Color.White.copy(alpha = 0.6f), w * 0.36f, Offset(w * 0.42f, w * 0.42f), style = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.14f))
                    drawLine(Color.White.copy(alpha = 0.6f), Offset(w * 0.68f, w * 0.68f), Offset(w * 0.95f, w * 0.95f), w * 0.14f, androidx.compose.ui.graphics.StrokeCap.Round)
                }
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    var focused by remember { mutableStateOf(false) }
                    if (query.isEmpty() && !focused) Text("Buscar", color = Color.White.copy(alpha = 0.5f), fontSize = 16.sp, fontWeight = FontWeight.Medium, fontFamily = Sora)
                    BasicTextField(
                        query, { query = it }, Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 16.sp, fontFamily = Sora, fontWeight = FontWeight.Medium),
                        cursorBrush = SolidColor(Color.White),
                    )
                }
            }
            // Categorías o A-Z: una píldora con el marcador que se desliza.
            Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                val pos by androidx.compose.animation.core.animateFloatAsState(if (s.homeDrawerGroups) 0f else 1f, motion(), label = "segmento")
                Box(Modifier.size(width = 236.dp, height = 36.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.08f))) {
                    Box(
                        Modifier.padding(3.dp).size(width = 115.dp, height = 30.dp)
                            .graphicsLayer { translationX = pos * 115.dp.toPx() }
                            .clip(RoundedCornerShape(15.dp)).background(Color.White.copy(alpha = 0.9f)),
                    )
                    Row(Modifier.matchParentSize()) {
                        listOf(true to "Categorías", false to "A–Z").forEach { (g, label) ->
                            Box(Modifier.weight(1f).fillMaxHeight().tapScale(pressed = 0.94f) { if (s.homeDrawerGroups != g) onGroups(g) }, contentAlignment = Alignment.Center) {
                                Text(label, color = if (s.homeDrawerGroups == g) Color.Black else Color.White.copy(alpha = 0.8f), fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = Sora)
                            }
                        }
                    }
                }
            }
            LazyVerticalGrid(
                GridCells.Fixed(cols),
                Modifier.fillMaxSize(),
                state = grid,
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 14.dp, bottom = 60.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                @Composable
                fun Tile(app: AppEntry, i: Int) {
                    val row = (i / cols).coerceAtMost(9)
                    Box(
                        Modifier.fillMaxWidth()
                            // Al abrir, las filas suben escalonadas y crecen un poco: entra con vida.
                            .graphicsLayer {
                                val q = 1f - progress().coerceIn(0f, 1f)
                                translationY = q * q * (60f + row * 34f) * density
                                val k = 1f - 0.12f * q
                                scaleX = k; scaleY = k
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
                        Column(
                            Modifier.onGloballyPositioned { coords[0] = it }
                                .tapScale(onLongPressAt = { at -> onLongPress(app, coords[0], at) }) {
                                    repo.launch(app.key, boundsOf(coords[0]), root)
                                    onLaunched()
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AppIconImage(repo, app.key, s, s.homeIconSizeDp)
                            AppLabel(labelOf(app), s.homeIconSizeDp + 22)
                        }
                    }
                }
                if (grouped) {
                    var n = 0
                    groups.forEach { (cat, list) ->
                        item(key = "h:${cat.name}", span = { GridItemSpan(maxLineSpan) }, contentType = "cabecera") {
                            Row(Modifier.fillMaxWidth().animateItem().padding(start = 10.dp, top = 8.dp), verticalAlignment = Alignment.Bottom) {
                                Text(cat.label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = Sora)
                                Spacer(Modifier.width(8.dp))
                                Text("${list.size}", color = Color.White.copy(alpha = 0.4f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = Sora, modifier = Modifier.padding(bottom = 2.dp))
                            }
                        }
                        val base = n
                        itemsIndexed(list, key = { _, a -> a.key }, contentType = { _, _ -> "app" }) { i, app -> Box(Modifier.animateItem()) { Tile(app, base + i) } }
                        n += list.size + cols
                    }
                } else itemsIndexed(shown, key = { _, a -> a.key }, contentType = { _, _ -> "app" }) { i, app -> Box(Modifier.animateItem()) { Tile(app, i) } }
            }
        }
    }
}
