package com.martos.volume

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.runtime.remember
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.border
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.martos.settings.IslandSettings
import com.martos.settings.VolumeStyle

enum class Ringer { SOUND, VIBRATE, SILENT }

/** Lo que enseña la barra: lo actualiza el servicio. */
class VolumeHudState {
    var visible by mutableStateOf(false)
    var percent by mutableIntStateOf(0)
    var ringer by mutableStateOf(Ringer.SOUND)
    var menuOpen by mutableStateOf(false)
    /** Los demás volúmenes de Android (llamadas, tono, notificaciones, alarma, asistente) para el panel. */
    var streams by mutableStateOf(emptyList<StreamLevel>())
}

/**
 * Barra de volumen propia. Arrastrar cambia el volumen; mantener pulsado abre Sonido / Vibración / Silencio.
 * Ocupa la ventana entera que le da el servicio ([VolumeLogic.window]).
 */
@Composable
fun VolumeHud(
    state: VolumeHudState,
    settings: IslandSettings,
    onPercent: (Int) -> Unit,
    onRinger: (Ringer) -> Unit,
    onTouch: () -> Unit,
    /** Un toque fuera de la barra y del menú: se esconde todo. */
    onDismiss: () -> Unit = {},
    /** Tamaño real de la barra (y del menú si está abierto), en píxeles. */
    onContentSize: (Int, Int) -> Unit = { _, _ -> },
    /** Cambiar otro volumen desde el panel (mantener pulsada la barra). */
    onStream: (StreamDef, Int) -> Unit = { _, _ -> },
    /** Abre los ajustes de sonido del sistema (para lo que Android no deja tocar, como el asistente). */
    onSettings: () -> Unit = {},
) {
    val s = settings
    val place = VolumeLogic.window(s).place
    val fg = Color(s.volumeColorArgb)
    // Fondo opaco del todo: negro (o blanco si se elige fondo claro).
    val bg = if (s.volumeDarkBg) Color.Black else Color.White
    val ink = if (s.volumeDarkBg) Color.White else Color(0xFF16161A)
    val level by animateFloatAsState(state.percent / 100f, spring(0.8f, Spring.StiffnessMediumLow), label = "vol")
    val latestOnPercent by rememberUpdatedState(onPercent)
    val latestPercent by rememberUpdatedState(state.percent)
    val vertical = place == VolumeWindow.Place.SIDE
    val zones = remember { mutableMapOf<String, Rect>() }
    // Dónde está la pista de verdad dentro de la pieza: los toques y el arrastre cuentan sobre ella.
    val track = remember { arrayOfNulls<Rect>(1) }
    val tm = Modifier.onGloballyPositioned { track[0] = it.boundsInRoot() }

    val ring = s.volumeStyle == VolumeStyle.RING
    // Anillo: el volumen sigue el círculo (ángulo), no arriba y abajo.
    val ringAt = { px: Float, py: Float ->
        val piece = zones["bar"]; val t = track[0]
        if (piece != null && t != null) VolumeLogic.percentOnRing(piece.left + px - t.left, piece.top + py - t.top, t.width, t.height) else null
    }
    val gestures = Modifier
        .pointerInput(vertical, ring) {
            detectTapGestures(
                onPress = { onTouch() },
                onLongPress = { state.menuOpen = true; onTouch() },
                // Un toque pone el volumen justo donde tocas.
                onTap = { p ->
                    if (ring) { ringAt(p.x, p.y)?.let(latestOnPercent); onTouch(); return@detectTapGestures }
                    val piece = zones["bar"]
                    val t = track[0]
                    latestOnPercent(
                        if (piece != null && t != null) VolumeLogic.percentInTrack(piece.left + p.x, piece.top + p.y, t.left, t.top, t.width, t.height, vertical)
                        else VolumeLogic.percentAt(p.x, p.y, size.width.toFloat(), size.height.toFloat(), vertical),
                    )
                    onTouch()
                },
            )
        }
        .pointerInput(vertical, ring) {
            var acc = 0f
            detectDragGestures(onDragStart = { acc = latestPercent.toFloat(); onTouch() }) { change, d ->
                change.consume()
                if (ring) { ringAt(change.position.x, change.position.y)?.let(latestOnPercent); onTouch(); return@detectDragGestures }
                val t = track[0]
                val span = (if (t != null) (if (vertical) t.height else t.width) else (if (vertical) size.height else size.width).toFloat()).coerceAtLeast(1f)
                acc = (acc + (if (vertical) -d.y else d.x) / span * 100f).coerceIn(0f, 100f)
                latestOnPercent(acc.toInt())
                onTouch()
            }
        }

    val outer = when (place) {
        VolumeWindow.Place.SIDE -> if (s.volumeLeft) Alignment.CenterStart else Alignment.CenterEnd
        VolumeWindow.Place.BOTTOM -> Alignment.BottomCenter
        VolumeWindow.Place.TOP -> Alignment.TopCenter
    }
    // Dónde están la barra y el menú: un toque en cualquier otro sitio lo esconde todo.
    val latestDismiss by rememberUpdatedState(onDismiss)
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (zones.values.none { it.contains(down.position) }) latestDismiss()
            }
        },
        contentAlignment = outer,
    ) {
        val move = spring<IntOffset>(VolumeMotion.SHOW_DAMPING, VolumeMotion.SHOW_STIFFNESS)
        // Sale igual de rápido que entra: mismo muelle (sin rebote) y se desvanece solo al final.
        val back = tween<IntOffset>(VolumeMotion.HIDE_MS, easing = FastOutSlowInEasing)
        val fadeAway = fadeOut(tween(VolumeMotion.HIDE_FADE_MS, delayMillis = VolumeMotion.HIDE_FADE_DELAY_MS))
        val (enter, exit) = when (place) {
            VolumeWindow.Place.SIDE -> {
                val from = { w: Int -> if (s.volumeLeft) -w else w }
                (slideInHorizontally(move, from) + fadeIn(tween(160))) to (slideOutHorizontally(back, from) + fadeAway)
            }
            VolumeWindow.Place.BOTTOM ->
                (slideInVertically(move) { it } + fadeIn(tween(160))) to (slideOutVertically(back) { it } + fadeAway)
            VolumeWindow.Place.TOP -> {
                val origin = TransformOrigin(0.5f, 0f)
                (scaleIn(spring(0.7f, 420f), 0.4f, origin) + fadeIn(tween(140))) to
                    (scaleOut(tween(VolumeMotion.HIDE_MS, easing = FastOutSlowInEasing), 0.4f, origin) + fadeAway)
            }
        }
        // Empieza siempre escondida: así hasta la primera vez entra con su animación.
        val shown = remember { MutableTransitionState(false) }
        shown.targetState = state.visible
        if (!state.menuOpen) zones.remove("menu")
        AnimatedVisibility(
            shown,
            // Se mide a su tamaño natural aunque la ventana sea más pequeña: así la ventana crece para el menú.
            Modifier.wrapContentSize(outer, unbounded = true).onSizeChanged { onContentSize(it.width, it.height) },
            enter = enter, exit = exit,
        ) {
            val bar: @Composable () -> Unit = {
                Box(gestures.onGloballyPositioned { zones["bar"] = it.boundsInRoot() }) {
                    when (s.volumeStyle) {
                        VolumeStyle.PILL -> Pill(level, state, s, fg, bg, ink, tm)
                        VolumeStyle.LINE -> Line(level, state, s, fg, bg, ink, tm, glow = false)
                        VolumeStyle.NEON -> Line(level, state, s, fg, bg, ink, tm, glow = true)
                        VolumeStyle.CARD -> CardBar(level, state, s, fg, bg, ink, tm)
                        VolumeStyle.RING -> Ring(level, state, s, fg, bg, ink, tm)
                        VolumeStyle.SEG -> Segments(level, state, s, fg, bg, ink, tm)
                        VolumeStyle.BOTTOM, VolumeStyle.ISLAND -> Horizontal(level, state, s, fg, bg, ink, tm)
                    }
                }
            }
            val menu: @Composable () -> Unit = {
                // El menú ocupa siempre su sitio (invisible si está cerrado): la ventana no cambia de tamaño
                // al abrirlo o cerrarlo, y la barra no da tirones.
                val open = state.menuOpen
                // Se estira desde la barra: crece desde el borde que la toca, con un pelín de rebote.
                val grow by animateFloatAsState(if (open) 1f else 0f, if (open) spring(0.72f, 420f) else tween(VolumeMotion.HIDE_MS, easing = FastOutSlowInEasing), label = "panel")
                val fade by animateFloatAsState(if (open) 1f else 0f, tween(if (open) 120 else VolumeMotion.HIDE_FADE_MS, delayMillis = if (open) 0 else VolumeMotion.HIDE_FADE_DELAY_MS), label = "panelFade")
                val (ox, oy) = VolumeLogic.panelOrigin(place, s.volumeLeft)
                Box(
                    Modifier
                        .graphicsLayer {
                            alpha = fade
                            transformOrigin = TransformOrigin(ox, oy)
                            val g = grow
                            if (vertical) { scaleX = 0.15f + 0.85f * g; scaleY = 0.55f + 0.45f * g }
                            else { scaleX = 0.55f + 0.45f * g; scaleY = 0.15f + 0.85f * g }
                        }
                        .onGloballyPositioned { if (open) zones["menu"] = it.boundsInRoot() },
                ) {
                    VolumePanel(
                        state, vertical, s, bg, ink, fg, enabled = open,
                        onRinger = { onRinger(it); onTouch() },
                        onStream = { d, p -> onStream(d, p); onTouch() },
                        onSettings = { onSettings(); onTouch() },
                    )
                }
            }
            when (place) {
                VolumeWindow.Place.SIDE -> Row(
                    Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) { if (s.volumeLeft) { bar(); menu() } else { menu(); bar() } }
                VolumeWindow.Place.BOTTOM -> Column(
                    Modifier.padding(bottom = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) { menu(); bar() }
                VolumeWindow.Place.TOP -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) { bar(); menu() }
            }
        }
    }
}

@Composable
private fun Pill(level: Float, st: VolumeHudState, s: IslandSettings, fg: Color, bg: Color, ink: Color, tm: Modifier) {
    val w = (s.volumeThicknessDp * 4).dp.coerceAtLeast(30.dp)
    Box(tm.width(w).height(s.volumeLengthDp.dp).clip(RoundedCornerShape(w / 2)).background(bg)) {
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(level).background(fg))
        if (s.showPercent) Text("${st.percent}", Modifier.align(Alignment.TopCenter).padding(top = 10.dp), color = if (level > 0.88f) bg else ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        if (s.volumeShowIcon) Glyph(st, if (level > 0.12f) bg else ink, Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp).size(18.dp))
    }
}

@Composable
private fun Line(level: Float, st: VolumeHudState, s: IslandSettings, fg: Color, bg: Color, ink: Color, tm: Modifier, glow: Boolean) {
    val t = s.volumeThicknessDp.dp
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Sin porcentaje no se dibuja la burbuja: así no queda un cuadrado vacío.
        if (s.showPercent) Box(Modifier.clip(RoundedCornerShape(10.dp)).background(bg).padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text("${st.percent}", color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Canvas(tm.width(t + if (glow) 16.dp else 0.dp).height(s.volumeLengthDp.dp)) {
            val x = size.width / 2
            val sw = t.toPx()
            val top = sw / 2
            val bottom = size.height - sw / 2
            val y = bottom - (bottom - top) * level
            drawLine(if (glow) fg.copy(alpha = 0.18f) else bg, Offset(x, top), Offset(x, bottom), sw, StrokeCap.Round)
            if (glow) listOf(4f to 0.12f, 2.2f to 0.22f, 1.4f to 0.4f).forEach { (k, a) ->
                drawLine(fg.copy(alpha = a), Offset(x, y), Offset(x, bottom), sw * k, StrokeCap.Round)
            }
            drawLine(fg, Offset(x, y), Offset(x, bottom), sw, StrokeCap.Round)
        }
        if (s.volumeShowIcon) Glyph(st, if (glow) fg else ink, Modifier.size(18.dp))
    }
}

@Composable
private fun CardBar(level: Float, st: VolumeHudState, s: IslandSettings, fg: Color, bg: Color, ink: Color, tm: Modifier) {
    Column(
        Modifier.clip(RoundedCornerShape(22.dp)).background(bg).padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (s.volumeShowIcon) Glyph(st, ink, Modifier.size(20.dp))
        Box(tm.width(s.volumeThicknessDp.dp.coerceAtLeast(6.dp)).height((s.volumeLengthDp - 70).dp).clip(CircleShape).background(ink.copy(alpha = 0.15f))) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(level).clip(CircleShape).background(fg))
        }
        if (s.showPercent) Text("${st.percent}%", color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Ring(level: Float, st: VolumeHudState, s: IslandSettings, fg: Color, bg: Color, ink: Color, tm: Modifier) {
    Box(Modifier.size(112.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Canvas(tm.size(92.dp)) {
            val sw = s.volumeThicknessDp.dp.toPx()
            val inset = sw / 2
            val arcSize = Size(size.width - sw, size.height - sw)
            drawArc(ink.copy(alpha = 0.15f), 135f, 270f, false, Offset(inset, inset), arcSize, style = Stroke(sw, cap = StrokeCap.Round))
            drawArc(fg, 135f, 270f * level, false, Offset(inset, inset), arcSize, style = Stroke(sw, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (s.volumeShowIcon) Glyph(st, ink, Modifier.size(18.dp))
            if (s.showPercent) Text("${st.percent}", color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Segments(level: Float, st: VolumeHudState, s: IslandSettings, fg: Color, bg: Color, ink: Color, tm: Modifier) {
    val count = 15
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).background(bg).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (s.showPercent) Text("${st.percent}", color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Canvas(tm.width((s.volumeThicknessDp * 2 + 8).dp).height((s.volumeLengthDp - 70).dp)) {
            val gap = 3.dp.toPx()
            val h = (size.height - gap * (count - 1)) / count
            val lit = (level * count + 0.001f).toInt()
            for (i in 0 until count) {
                val y = size.height - (i + 1) * h - i * gap
                drawRoundRect(if (i < lit) fg else ink.copy(alpha = 0.14f), Offset(0f, y), Size(size.width, h),
                    androidx.compose.ui.geometry.CornerRadius(h / 2))
            }
        }
        if (s.volumeShowIcon) Glyph(st, ink, Modifier.size(18.dp))
    }
}

@Composable
private fun Horizontal(level: Float, st: VolumeHudState, s: IslandSettings, fg: Color, bg: Color, ink: Color, tm: Modifier) {
    val island = s.volumeStyle == VolumeStyle.ISLAND
    // Isla: la píldora sale de la cámara y la barra va debajo, así la cámara no tapa nada.
    Column(
        Modifier.width(s.volumeLengthDp.dp)
            .clip(RoundedCornerShape(if (island) 26.dp else 26.dp))
            .background(if (island) Color.Black else bg)
            .padding(start = 16.dp, end = 16.dp, top = if (island) 38.dp else 0.dp, bottom = if (island) 12.dp else 0.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().height(if (island) 26.dp else 52.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val c = if (island) Color.White else ink
            if (s.volumeShowIcon) Glyph(st, c, Modifier.size(18.dp))
            Box(tm.weight(1f).height(s.volumeThicknessDp.dp.coerceAtMost(if (island) 8.dp else 16.dp)).clip(CircleShape).background(c.copy(alpha = 0.18f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(level).clip(CircleShape).background(fg))
            }
            if (s.showPercent) Text("${st.percent}", color = c, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun RingerMenu(current: Ringer, vertical: Boolean, bg: Color, ink: Color, accent: Color, enabled: Boolean = true, iconsOnly: Boolean = false, onPick: (Ringer) -> Unit) {
    val items: @Composable () -> Unit = {
        listOf(Ringer.SOUND to "Sonido", Ringer.VIBRATE to "Vibración", Ringer.SILENT to "Silencio").forEach { (r, label) ->
            val on = r == current
            Row(
                Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) accent else Color.Transparent)
                    .clickable(enabled = enabled) { onPick(r) }.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val c = if (on) (if (accent.luminanceish() > 0.6f) Color.Black else Color.White) else ink
                RingerGlyph(r, c, Modifier.size(18.dp))
                if (!iconsOnly) Text(label, color = c, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
    val m = Modifier.clip(RoundedCornerShape(20.dp)).background(bg).padding(6.dp)
    if (vertical) Column(m, verticalArrangement = Arrangement.spacedBy(2.dp)) { items() }
    else Row(m, horizontalArrangement = Arrangement.spacedBy(2.dp)) { items() }
}

/**
 * Lo que sale al mantener pulsada la barra: el modo (Sonido, Vibración, Silencio), un botón a los ajustes
 * del sistema y un control por cada volumen, con la misma pinta que la barra elegida:
 * pildoritas, tarjetitas, líneas, neón, segmentos o anillos. De lado todo mide lo mismo que la barra;
 * arriba o abajo, botones en fila y barritas una debajo de otra, del mismo ancho.
 */
@Composable
private fun VolumePanel(
    st: VolumeHudState, vertical: Boolean, s: IslandSettings, bg: Color, ink: Color, accent: Color, enabled: Boolean,
    onRinger: (Ringer) -> Unit, onStream: (StreamDef, Int) -> Unit, onSettings: () -> Unit,
) {
    val style = s.volumeStyle
    val neon = style == VolumeStyle.NEON
    val onAccent = if (accent.luminanceish() > 0.6f) Color.Black else Color.White
    val btnShape = when (style) {
        VolumeStyle.SEG -> RoundedCornerShape(12.dp)
        VolumeStyle.CARD -> RoundedCornerShape(14.dp)
        else -> CircleShape
    }
    val button: @Composable (Boolean, Dp, () -> Unit, @Composable (Color) -> Unit) -> Unit = { on, size, click, glyph ->
        val m = Modifier.size(size).clip(btnShape)
        val styled = when {
            neon && on -> m.background(accent.copy(alpha = 0.22f)).border(1.5.dp, accent, btnShape)
            neon -> m.background(bg).border(1.dp, accent.copy(alpha = 0.35f), btnShape)
            on -> m.background(accent)
            else -> m.background(bg)
        }
        Box(styled.clickable(enabled = enabled, onClick = click), contentAlignment = Alignment.Center) {
            glyph(if (neon) accent else if (on) onAccent else ink)
        }
    }
    val buttons: @Composable (Dp) -> Unit = { size ->
        listOf(Ringer.SOUND, Ringer.VIBRATE, Ringer.SILENT).forEach { r ->
            button(r == st.ringer, size, { onRinger(r) }) { c -> RingerGlyph(r, c, Modifier.size(size * 0.45f)) }
        }
        button(false, size, onSettings) { c -> Canvas(Modifier.size(size * 0.45f)) { gear(c) } }
    }
    val one: @Composable (StreamLevel, Boolean) -> Unit = { lv, vert ->
        when (style) {
            VolumeStyle.RING -> MiniRing(lv, s, bg, ink, accent, enabled, onStream)
            VolumeStyle.LINE, VolumeStyle.NEON -> if (vert) MiniLine(lv, s, bg, ink, accent, enabled, neon, onStream)
                else MiniPill(lv, false, s, bg, ink, accent, enabled, Modifier.fillMaxWidth().height(30.dp), onStream)
            VolumeStyle.SEG -> MiniSeg(lv, s, bg, ink, accent, enabled, onStream)
            VolumeStyle.CARD -> MiniCard(lv, s, bg, ink, accent, enabled, onStream)
            else -> if (vert) MiniPill(lv, true, s, bg, ink, accent, enabled, Modifier.width(28.dp).height(s.volumeLengthDp.dp), onStream)
                else MiniPill(lv, false, s, bg, ink, accent, enabled, Modifier.fillMaxWidth().height(30.dp), onStream)
        }
    }
    when {
        style == VolumeStyle.RING -> {
            // Anillo: un bloque cuadrado; fila de 4 botones encima de 4 anillitos en 2x2.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { buttons(30.dp) }
                st.streams.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { pair.forEach { one(it, true) } }
                }
            }
        }
        vertical -> Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly) { buttons(38.dp) }
            st.streams.forEach { one(it, true) }
        }
        else -> Column(Modifier.width(s.volumeLengthDp.coerceAtLeast(260).dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { buttons(40.dp) }
            st.streams.forEach { one(it, false) }
        }
    }
}

/** Toque y arrastre sobre un control pequeño: el volumen va donde está el dedo. */
private fun Modifier.streamInput(enabled: Boolean, def: StreamDef, at: (Offset, Int, Int) -> Int, onStream: (StreamDef, Int) -> Unit): Modifier =
    if (!enabled) this else this
        .pointerInput(def) { detectTapGestures { p -> onStream(def, at(p, size.width, size.height)) } }
        .pointerInput(def) { detectDragGestures { change, _ -> change.consume(); onStream(def, at(change.position, size.width, size.height)) } }

@Composable
private fun streamLevel(lv: StreamLevel): Float {
    val l by animateFloatAsState(lv.percent / 100f, spring(0.8f, Spring.StiffnessMediumLow), label = "stream")
    return l
}

private val vAt = { p: Offset, w: Int, h: Int -> VolumeLogic.percentAt(p.x, p.y, w.toFloat(), h.toFloat(), true) }

/** Pildorita fina, como la píldora: tocar pone el volumen donde tocas y arrastrar lo mueve. */
@Composable
private fun MiniPill(
    lv: StreamLevel, vertical: Boolean, s: IslandSettings, bg: Color, ink: Color, accent: Color, enabled: Boolean,
    modifier: Modifier, onStream: (StreamDef, Int) -> Unit,
) {
    val level = streamLevel(lv)
    val latest by rememberUpdatedState(onStream)
    val def = lv.def
    val at = { p: Offset, w: Int, h: Int -> VolumeLogic.percentAt(p.x, p.y, w.toFloat(), h.toFloat(), vertical) }
    val onAccent = if (accent.luminanceish() > 0.6f) Color.Black else Color.White
    Box(
        modifier.clip(CircleShape).background(bg)
            .streamInput(enabled, def, at) { d, p -> latest(d, p) }
            .semantics { contentDescription = "${def.label} ${lv.percent}%" },
    ) {
        if (vertical) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(level).background(accent))
            if (s.showPercent) Text("${lv.percent}", Modifier.align(Alignment.TopCenter).padding(top = 8.dp), color = if (level > 0.9f) onAccent else ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            StreamGlyph(def.icon, if (level > 0.1f) onAccent else ink, Modifier.align(Alignment.BottomCenter).padding(bottom = 7.dp).size(14.dp))
        } else {
            Box(Modifier.fillMaxHeight().fillMaxWidth(level).background(accent))
            StreamGlyph(def.icon, if (level > 0.12f) onAccent else ink, Modifier.align(Alignment.CenterStart).padding(start = 10.dp).size(14.dp))
            Text(def.label, Modifier.align(Alignment.CenterStart).padding(start = 32.dp), color = if (level > 0.45f) onAccent else ink, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            if (s.showPercent) Text("${lv.percent}", Modifier.align(Alignment.CenterEnd).padding(end = 12.dp), color = if (level > 0.92f) onAccent else ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Tarjetita: como la tarjeta pero estrecha (icono, pista fina y número). */
@Composable
private fun MiniCard(lv: StreamLevel, s: IslandSettings, bg: Color, ink: Color, accent: Color, enabled: Boolean, onStream: (StreamDef, Int) -> Unit) {
    val level = streamLevel(lv)
    val latest by rememberUpdatedState(onStream)
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).background(bg).padding(horizontal = 8.dp, vertical = 14.dp)
            .semantics { contentDescription = "${lv.def.label} ${lv.percent}%" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StreamGlyph(lv.def.icon, ink, Modifier.size(16.dp))
        Box(
            Modifier.width(18.dp).height((s.volumeLengthDp - 70).dp).streamInput(enabled, lv.def, vAt) { d, p -> latest(d, p) },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.width(s.volumeThicknessDp.dp.coerceIn(4.dp, 10.dp)).fillMaxHeight().clip(CircleShape).background(ink.copy(alpha = 0.15f))) {
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(level).clip(CircleShape).background(accent))
            }
        }
        Text(if (s.showPercent) "${lv.percent}" else "", color = ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Línea fina (o neón con su brillo), con la burbuja del número encima y el icono debajo, como la barra. */
@Composable
private fun MiniLine(lv: StreamLevel, s: IslandSettings, bg: Color, ink: Color, accent: Color, enabled: Boolean, glow: Boolean, onStream: (StreamDef, Int) -> Unit) {
    val level = streamLevel(lv)
    val latest by rememberUpdatedState(onStream)
    val t = (s.volumeThicknessDp * 0.7f).dp.coerceIn(3.dp, 8.dp)
    Column(
        Modifier.semantics { contentDescription = "${lv.def.label} ${lv.percent}%" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (s.showPercent) Box(Modifier.clip(RoundedCornerShape(10.dp)).background(bg).padding(horizontal = 6.dp, vertical = 3.dp)) {
            Text("${lv.percent}", color = if (glow) accent else ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
        // La zona que se toca es más ancha que la línea, para que sea fácil de coger.
        Canvas(Modifier.width(26.dp).height(s.volumeLengthDp.dp).streamInput(enabled, lv.def, vAt) { d, p -> latest(d, p) }) {
            val x = size.width / 2
            val sw = t.toPx()
            val top = sw / 2
            val bottom = size.height - sw / 2
            val y = bottom - (bottom - top) * level
            drawLine(if (glow) accent.copy(alpha = 0.18f) else bg, Offset(x, top), Offset(x, bottom), sw, StrokeCap.Round)
            if (glow) listOf(4f to 0.12f, 2.2f to 0.22f, 1.4f to 0.4f).forEach { (k, a) ->
                drawLine(accent.copy(alpha = a), Offset(x, y), Offset(x, bottom), sw * k, StrokeCap.Round)
            }
            drawLine(accent, Offset(x, y), Offset(x, bottom), sw, StrokeCap.Round)
        }
        StreamGlyph(lv.def.icon, if (glow) accent else ink, Modifier.size(16.dp))
    }
}

/** Columna de segmentos, como la barra de segmentos pero estrecha. */
@Composable
private fun MiniSeg(lv: StreamLevel, s: IslandSettings, bg: Color, ink: Color, accent: Color, enabled: Boolean, onStream: (StreamDef, Int) -> Unit) {
    val level = streamLevel(lv)
    val latest by rememberUpdatedState(onStream)
    val count = 15
    Column(
        Modifier.clip(RoundedCornerShape(14.dp)).background(bg).padding(8.dp)
            .semantics { contentDescription = "${lv.def.label} ${lv.percent}%" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(if (s.showPercent) "${lv.percent}" else "", color = ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        Canvas(Modifier.width(18.dp).height((s.volumeLengthDp - 70).dp).streamInput(enabled, lv.def, vAt) { d, p -> latest(d, p) }) {
            val gap = 3.dp.toPx()
            val h = (size.height - gap * (count - 1)) / count
            val lit = (level * count + 0.001f).toInt()
            for (i in 0 until count) {
                val y = size.height - (i + 1) * h - i * gap
                drawRoundRect(if (i < lit) accent else ink.copy(alpha = 0.14f), Offset(0f, y), Size(size.width, h), androidx.compose.ui.geometry.CornerRadius(h / 2))
            }
        }
        StreamGlyph(lv.def.icon, ink, Modifier.size(16.dp))
    }
}

/** Anillito con su icono en el centro: tocar o arrastrar sigue el círculo, como el anillo grande. */
@Composable
private fun MiniRing(lv: StreamLevel, s: IslandSettings, bg: Color, ink: Color, accent: Color, enabled: Boolean, onStream: (StreamDef, Int) -> Unit) {
    val level = streamLevel(lv)
    val latest by rememberUpdatedState(onStream)
    val ringAt = { p: Offset, w: Int, h: Int -> VolumeLogic.percentOnRing(p.x, p.y, w.toFloat(), h.toFloat()) }
    Box(
        Modifier.size(64.dp).clip(CircleShape).background(bg).streamInput(enabled, lv.def, ringAt) { d, p -> latest(d, p) }
            .semantics { contentDescription = "${lv.def.label} ${lv.percent}%" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(52.dp)) {
            val sw = (s.volumeThicknessDp * 0.6f).coerceIn(3f, 6f).dp.toPx()
            val inset = sw / 2
            val arc = Size(size.width - sw, size.height - sw)
            drawArc(ink.copy(alpha = 0.15f), 135f, 270f, false, Offset(inset, inset), arc, style = Stroke(sw, cap = StrokeCap.Round))
            drawArc(accent, 135f, 270f * level, false, Offset(inset, inset), arc, style = Stroke(sw, cap = StrokeCap.Round))
        }
        StreamGlyph(lv.def.icon, ink, Modifier.size(16.dp))
    }
}

private fun DrawScope.gear(color: Color) {
    val w = size.width; val c = Offset(w / 2, size.height / 2); val sw = w * 0.1f
    for (i in 0 until 8) {
        val a = Math.toRadians(i * 45.0)
        val dx = kotlin.math.cos(a).toFloat(); val dy = kotlin.math.sin(a).toFloat()
        drawLine(color, Offset(c.x + dx * w * 0.3f, c.y + dy * w * 0.3f), Offset(c.x + dx * w * 0.44f, c.y + dy * w * 0.44f), sw * 1.4f, StrokeCap.Round)
    }
    drawCircle(color, w * 0.28f, c, style = Stroke(sw))
    drawCircle(color, w * 0.1f, c)
}

@Composable
private fun StreamGlyph(icon: StreamIcon, color: Color, modifier: Modifier) = Canvas(modifier) {
    val w = size.width; val h = size.height; val sw = w * 0.1f
    when (icon) {
        StreamIcon.RING -> bell(color, crossed = false)
        StreamIcon.CALL -> {
            val p = Path().apply {
                moveTo(w * 0.22f, h * 0.12f); lineTo(w * 0.38f, h * 0.12f); lineTo(w * 0.46f, h * 0.32f); lineTo(w * 0.36f, h * 0.42f)
                cubicTo(w * 0.44f, h * 0.56f, w * 0.5f, h * 0.62f, w * 0.6f, h * 0.66f)
                lineTo(w * 0.7f, h * 0.56f); lineTo(w * 0.9f, h * 0.64f); lineTo(w * 0.9f, h * 0.8f)
                cubicTo(w * 0.9f, h * 0.86f, w * 0.86f, h * 0.9f, w * 0.8f, h * 0.9f)
                cubicTo(w * 0.42f, h * 0.88f, w * 0.12f, h * 0.58f, w * 0.1f, h * 0.22f)
                cubicTo(w * 0.1f, h * 0.16f, w * 0.15f, h * 0.12f, w * 0.22f, h * 0.12f); close()
            }
            drawPath(p, color)
        }
        StreamIcon.NOTIFICATION -> {
            drawRoundRect(color, Offset(w * 0.14f, h * 0.2f), Size(w * 0.62f, h * 0.66f), androidx.compose.ui.geometry.CornerRadius(w * 0.14f), style = Stroke(sw))
            drawCircle(color, w * 0.15f, Offset(w * 0.76f, h * 0.22f))
        }
        StreamIcon.ALARM -> {
            drawCircle(color, w * 0.34f, Offset(w * 0.5f, h * 0.55f), style = Stroke(sw))
            drawLine(color, Offset(w * 0.5f, h * 0.55f), Offset(w * 0.5f, h * 0.36f), sw, StrokeCap.Round)
            drawLine(color, Offset(w * 0.5f, h * 0.55f), Offset(w * 0.64f, h * 0.64f), sw, StrokeCap.Round)
            drawLine(color, Offset(w * 0.12f, h * 0.2f), Offset(w * 0.28f, h * 0.08f), sw, StrokeCap.Round)
            drawLine(color, Offset(w * 0.88f, h * 0.2f), Offset(w * 0.72f, h * 0.08f), sw, StrokeCap.Round)
        }
    }
}

private fun Color.luminanceish() = 0.3f * red + 0.59f * green + 0.11f * blue

@Composable
private fun Glyph(st: VolumeHudState, color: Color, modifier: Modifier) {
    if (st.ringer != Ringer.SOUND && st.percent == 0) RingerGlyph(st.ringer, color, modifier)
    else Canvas(modifier) { speaker(color, if (st.percent == 0) 0 else if (st.percent < 50) 1 else 2) }
}

@Composable
private fun RingerGlyph(r: Ringer, color: Color, modifier: Modifier) = Canvas(modifier) {
    when (r) {
        Ringer.SOUND -> bell(color, crossed = false)
        Ringer.SILENT -> bell(color, crossed = true)
        Ringer.VIBRATE -> {
            val w = size.width; val h = size.height; val sw = w * 0.1f
            drawRoundRect(color, Offset(w * 0.32f, h * 0.12f), Size(w * 0.36f, h * 0.76f),
                androidx.compose.ui.geometry.CornerRadius(w * 0.08f), style = Stroke(sw))
            listOf(0.14f, 0.86f).forEach { x ->
                drawLine(color, Offset(w * x, h * 0.35f), Offset(w * x, h * 0.65f), sw, StrokeCap.Round)
            }
        }
    }
}

private fun DrawScope.speaker(color: Color, waves: Int) {
    val w = size.width; val h = size.height
    val p = Path().apply {
        moveTo(w * 0.1f, h * 0.38f); lineTo(w * 0.3f, h * 0.38f); lineTo(w * 0.52f, h * 0.16f)
        lineTo(w * 0.52f, h * 0.84f); lineTo(w * 0.3f, h * 0.62f); lineTo(w * 0.1f, h * 0.62f); close()
    }
    drawPath(p, color)
    val sw = w * 0.09f
    if (waves == 0) {
        drawLine(color, Offset(w * 0.66f, h * 0.36f), Offset(w * 0.92f, h * 0.64f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.92f, h * 0.36f), Offset(w * 0.66f, h * 0.64f), sw, StrokeCap.Round)
    }
    for (i in 1..waves) {
        val r = w * (0.14f + 0.16f * i)
        drawArc(color, -50f, 100f, false, Offset(w * 0.5f - r, h * 0.5f - r), Size(r * 2, r * 2), style = Stroke(sw, cap = StrokeCap.Round))
    }
}

private fun DrawScope.bell(color: Color, crossed: Boolean) {
    val w = size.width; val h = size.height
    val p = Path().apply {
        moveTo(w * 0.2f, h * 0.74f); lineTo(w * 0.8f, h * 0.74f); lineTo(w * 0.72f, h * 0.62f)
        lineTo(w * 0.72f, h * 0.42f)
        cubicTo(w * 0.72f, h * 0.2f, w * 0.28f, h * 0.2f, w * 0.28f, h * 0.42f)
        lineTo(w * 0.28f, h * 0.62f); close()
    }
    drawPath(p, color)
    drawCircle(color, w * 0.08f, Offset(w * 0.5f, h * 0.84f))
    if (crossed) drawLine(color, Offset(w * 0.12f, h * 0.1f), Offset(w * 0.88f, h * 0.9f), w * 0.09f, StrokeCap.Round)
}
