package com.martos.statusbar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.martos.island.ui.IslandIcons
import com.martos.settings.IslandSettings
import com.martos.volume.Ringer
import kotlinx.coroutines.delay

private val Pop = spring<Float>(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
private val ChargeGreen = Color(0xFF4ADE80)
private val LowRed = Color(0xFFFF5A5F)

/**
 * La barra de arriba de Martos: una píldora a cada lado de la isla, del mismo alto y color.
 * Al abrirse la isla, las píldoras corren hacia ella, se estrechan y se funden dentro;
 * al cerrarse, vuelven a salir de la isla. Iconos de estilo limpio, todos a la misma altura.
 */
@Composable
fun StatusBarHost(
    state: StatusBarState,
    s: IslandSettings,
    /** Centro de la isla y ancho que se ve ahora, en dp desde el borde izquierdo. Ancho 0 = sin isla. */
    islandCenterDp: Float,
    islandWidthDp: Float,
    /** La isla está abierta: las píldoras se funden en ella. */
    islandOpen: Boolean = false,
    modifier: Modifier = Modifier.fillMaxSize(),
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current.density
    val tint = Color(s.barIconColorArgb)
    val is24h = remember { android.text.format.DateFormat.is24HourFormat(ctx) }

    // La hora se pone al día justo al cambiar de minuto (o de segundo), sin tics de más.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.barSeconds) {
        while (true) {
            now = System.currentTimeMillis()
            val step = if (s.barSeconds) 1_000L else 60_000L
            delay(step - now % step + 5)
        }
    }

    var clockW by remember { mutableFloatStateOf(0f) }
    // Ancho de la isla en reposo: con la isla abierta, las píldoras guardan su tamaño mientras se funden.
    var restW by remember { mutableFloatStateOf(s.widthDp.toFloat()) }
    if (!islandOpen && islandWidthDp > 0f) restW = islandWidthDp
    if (islandWidthDp <= 0f && !islandOpen) restW = s.widthDp.toFloat()

    val ic = (16f * s.barTextSp / 13f) // alto común de los iconos (dp)
    val barColor = Color(s.barColorArgb)
    val absorb by animateFloatAsState(StatusBarLayout.absorbTarget(islandOpen), spring(dampingRatio = 0.9f, stiffness = 260f), label = "absorb")

    BoxWithConstraints(modifier.background(if (s.barPills) Color.Transparent else barColor)) {
        val screenW = maxWidth.value
        val pad = s.barSidePaddingDp.toFloat()
        val l = islandCenterDp - restW / 2
        val r = islandCenterDp + restW / 2
        val leftRoom = StatusBarLayout.available(screenW, pad, l, r, leftSide = true)
        val rightRoom = StatusBarLayout.available(screenW, pad, l, r, leftSide = false)

        val pillSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 420f)
        // Las dos píldoras miden lo mismo: la barra queda simétrica a los lados de la isla.
        val same = minOf(StatusBarLayout.pillWidth(leftRoom), StatusBarLayout.pillWidth(rightRoom))
        val leftPill by animateFloatAsState(if (s.barPills) same else leftRoom, pillSpring, label = "pillL")
        val rightPill by animateFloatAsState(if (s.barPills) same else rightRoom, pillSpring, label = "pillR")
        val inner = if (s.barPills) 12f else 0f
        val pillH = if (s.barPills) min(s.heightDp.dp, maxHeight - 2.dp) else maxHeight

        // Iconos de la derecha por importancia: batería, wifi, cobertura, sonido. Se quitan los últimos si no caben.
        val showPct = s.barBatteryPercent
        val items = buildList {
            if (state.battery != null) add(Slot.BATTERY to batteryWidth(ic, showPct))
            if (s.barWifi && state.wifiLevel != null) add(Slot.WIFI to ic * 1.35f)
            if (s.barCell && state.cellLevel != null) add(Slot.CELL to ic * 1.15f)
            if (s.barRinger && state.ringer != Ringer.SOUND) add(Slot.RINGER to ic)
        }
        val gap = 6f
        val keepR = StatusBarLayout.keepFitting(items.map { it.second }, gap, rightPill - 2 * inner)
        val shown = items.take(keepR).map { it.first }.toSet()

        // Avisos: un contador redondo (más limpio que la fila de iconos de cada app).
        val notifCount = if (s.barNotifIcons) state.notifIcons.size else 0
        val keepL = StatusBarLayout.keepFitting(if (notifCount > 0) listOf(ic) else emptyList(), 5f, leftPill - 2 * inner - clockW - 8f)
        val clockFits = clockW <= leftPill - 2 * inner + 0.5f || clockW == 0f

        // Fundirse en la isla: corre hacia ella, se estrecha desde el lado de fuera y se apaga al final.
        val contentA = (1f - absorb * 2.2f).coerceIn(0f, 1f)
        fun Modifier.merge(towardRight: Boolean, room: Float): Modifier = graphicsLayer {
            val dir = if (towardRight) 1f else -1f
            translationX = dir * absorb * (StatusBarLayout.GAP_DP + room * 0.35f) * density
            scaleX = 1f - 0.7f * absorb
            scaleY = 1f - 0.15f * absorb
            transformOrigin = TransformOrigin(if (towardRight) 1f else 0f, 0.5f)
            alpha = 1f - ((absorb - 0.55f) / 0.45f).coerceIn(0f, 1f)
        }
        fun Modifier.pill(widthDp: Float) =
            if (s.barPills) this.width(widthDp.coerceAtLeast(0f).dp).height(pillH).clip(CircleShape).background(barColor) else this

        // Izquierda: hora (y fecha) + contador de avisos, centrados en su píldora.
        val inPill = if (s.barPills) Alignment.Center else Alignment.CenterStart
        if (!s.barPills || leftPill >= 1f) Box(
            Modifier.align(Alignment.CenterStart).padding(start = pad.dp).merge(towardRight = true, leftPill).pill(leftPill),
            contentAlignment = inPill,
        ) {
            Row(
                Modifier.padding(horizontal = inner.dp).wrapContentWidth(if (s.barPills) Alignment.CenterHorizontally else Alignment.Start, unbounded = true)
                    .graphicsLayer { alpha = contentA * (if (clockFits) 1f else 0f) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val clock = StatusBarFormat.time(now, is24h, s.barSeconds) + if (s.barDate) " · " + StatusBarFormat.date(now) else ""
                Text(
                    clock, Modifier.onSizeChanged { clockW = it.width / density },
                    color = tint, fontSize = (s.barTextSp + 2).sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                    letterSpacing = (-0.3).sp,
                )
                Appear(keepL > 0) { NotifCount(notifCount, tint, ic, Modifier.padding(start = 7.dp)) }
            }
        }

        // Derecha: sonido, cobertura, wifi y batería, centrados en su píldora.
        if (!s.barPills || rightPill >= 1f) Box(
            Modifier.align(Alignment.CenterEnd).padding(end = pad.dp).merge(towardRight = false, rightPill).pill(rightPill),
            contentAlignment = if (s.barPills) Alignment.Center else Alignment.CenterEnd,
        ) {
            Row(
                Modifier.padding(horizontal = inner.dp).wrapContentWidth(if (s.barPills) Alignment.CenterHorizontally else Alignment.End, unbounded = true).graphicsLayer { alpha = contentA },
                horizontalArrangement = Arrangement.spacedBy(gap.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Appear(Slot.RINGER in shown) {
                    Canvas(Modifier.size(ic.dp)) { with(Glyphs) { if (state.ringer == Ringer.SILENT) bell(tint, slashed = true) else vibrate(tint) } }
                }
                Appear(Slot.CELL in shown) { CellBars(state.cellLevel ?: 0, tint, ic) }
                Appear(Slot.WIFI in shown) { WifiFan(state.wifiLevel ?: 0, tint, ic) }
                Appear(Slot.BATTERY in shown) { BatteryGlyph(state.battery ?: 0, state.charging, showPct, tint, ic) }
            }
        }
    }
}

private enum class Slot { BATTERY, WIFI, CELL, RINGER }

private fun batteryWidth(ic: Float, showPct: Boolean) = if (showPct) ic * 2f else ic * 1.75f

/** Cada icono entra con un pequeño rebote y sale encogiéndose. */
@Composable
private fun RowScope.Appear(visible: Boolean, content: @Composable () -> Unit) =
    AnimatedVisibility(visible, enter = scaleIn(Pop, initialScale = 0.3f) + fadeIn(tween(160)), exit = scaleOut(tween(160), targetScale = 0.3f) + fadeOut(tween(140))) { content() }

/** Contador de avisos: círculo con el número, que rueda al cambiar. */
@Composable
private fun NotifCount(count: Int, tint: Color, ic: Float, modifier: Modifier = Modifier) {
    val onTint = if (0.299f * tint.red + 0.587f * tint.green + 0.114f * tint.blue > 0.5f) Color.Black else Color.White
    Box(modifier.size(ic.dp).clip(CircleShape).background(tint), contentAlignment = Alignment.Center) {
        AnimatedContent(
            count.coerceAtMost(99),
            transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) },
            label = "avisos",
        ) { n ->
            Text(
                "$n", color = onTint, fontSize = (ic * if (n > 9) 0.5f else 0.62f).sp, fontWeight = FontWeight.Black,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false), lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)),
            )
        }
    }
}

/** Cobertura: cuatro barras redondeadas que suben; cada una crece con un muelle al cambiar la señal. */
@Composable
fun CellBars(level: Int, tint: Color, ic: Float) {
    val bars = (0 until 4).map { i ->
        animateFloatAsState(if (i < level) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 300f + i * 60f), label = "bar$i").value
    }
    Canvas(Modifier.size((ic * 1.15f).dp, ic.dp)) {
        val gap = size.width * 0.09f
        val w = (size.width - 3 * gap) / 4
        val bottom = size.height * 0.9f
        for (i in 0 until 4) {
            val h = size.height * (0.32f + 0.2f * i) * 0.95f
            val top = bottom - h
            drawRoundRect(tint.copy(alpha = 0.28f), Offset(i * (w + gap), top), Size(w, h), CornerRadius(w * 0.35f))
            val fh = h * bars[i]
            if (fh > 0.5f) drawRoundRect(tint, Offset(i * (w + gap), bottom - fh), Size(w, fh), CornerRadius(w * 0.35f))
        }
    }
}

/** Wifi estilo iOS: cuña y dos bandas gordas que se encienden por orden. */
@Composable
fun WifiFan(level: Int, tint: Color, ic: Float) {
    val lit = animateFloatAsState(level.coerceIn(0, 4) * 0.75f, spring(dampingRatio = 0.7f, stiffness = 220f), label = "wifi").value
    Canvas(Modifier.size((ic * 1.35f).dp, ic.dp)) { with(Glyphs) { wifi(lit, tint) } }
}

/**
 * Batería estilo iOS: cuerpo relleno tenue, nivel que se llena con un muelle y el número centrado de verdad
 * (oscuro sobre lo lleno, claro sobre lo vacío). Verde con rayo cargando y roja con poca batería.
 */
@Composable
fun BatteryGlyph(percent: Int, charging: Boolean, showPercent: Boolean, tint: Color, ic: Float) {
    val fillTo by animateFloatAsState(percent.coerceIn(0, 100) / 100f, spring(dampingRatio = 0.8f, stiffness = 120f), label = "bat")
    val fill = when {
        charging -> ChargeGreen
        percent <= 15 -> LowRed
        else -> tint
    }
    val onFill = if (0.299f * fill.red + 0.587f * fill.green + 0.114f * fill.blue > 0.5f) Color.Black else Color.White
    val measurer = rememberTextMeasurer()
    val w = batteryWidth(ic, showPercent)
    Canvas(Modifier.size(w.dp, ic.dp)) {
        val h = size.height * 0.8f
        val top = (size.height - h) / 2
        val capW = size.width * 0.06f
        val gap = size.width * 0.03f
        val bodyW = size.width - capW - gap
        val body = Path().apply { addRoundRect(RoundRect(0f, top, bodyW, top + h, CornerRadius(h * 0.34f))) }
        drawPath(body, tint.copy(alpha = 0.35f))
        val fillEnd = bodyW * fillTo
        clipPath(body) { drawRect(fill, Offset(0f, top), Size(fillEnd, h)) }
        drawRoundRect(tint.copy(alpha = 0.4f), Offset(bodyW + gap, top + h * 0.3f), Size(capW, h * 0.4f), CornerRadius(capW * 0.6f))
        if (showPercent) {
            val layout = measurer.measure(
                "$percent",
                TextStyle(
                    fontSize = (h * 0.72f).toSp(), fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
                ),
            )
            val boltW = if (charging) h * 0.42f else 0f
            val total = layout.size.width + boltW
            val x0 = (bodyW - total) / 2
            val y0 = top + (h - layout.size.height) / 2
            fun group(c: Color) {
                drawText(layout, color = c, topLeft = Offset(x0, y0))
                if (charging) with(Glyphs) { bolt(Offset(x0 + layout.size.width + boltW * 0.55f, top + h / 2), h * 0.62f, c) }
            }
            clipRect(right = fillEnd) { group(onFill) }
            clipRect(left = fillEnd) { group(tint) }
        } else if (charging) {
            with(Glyphs) { bolt(Offset(bodyW / 2, top + h / 2), h * 0.7f, onFill) }
        }
    }
}
