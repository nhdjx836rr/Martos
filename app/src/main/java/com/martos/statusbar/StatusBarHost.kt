package com.martos.statusbar

import androidx.compose.animation.AnimatedVisibility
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
        val leftPill by animateFloatAsState(if (s.barPills) StatusBarLayout.pillWidth(leftRoom) else leftRoom, pillSpring, label = "pillL")
        val rightPill by animateFloatAsState(if (s.barPills) StatusBarLayout.pillWidth(rightRoom) else rightRoom, pillSpring, label = "pillR")
        val inner = if (s.barPills) 12f else 0f
        val pillH = if (s.barPills) min(s.heightDp.dp, maxHeight - 2.dp) else maxHeight

        // Iconos de la derecha por importancia: batería, wifi, cobertura, sonido. Se quitan los últimos si no caben.
        val showPct = s.barBatteryPercent
        val items = buildList {
            if (state.battery != null) add(Slot.BATTERY to batteryWidth(ic, showPct))
            if (s.barWifi && state.wifiLevel != null) add(Slot.WIFI to ic * 1.3f)
            if (s.barCell && state.cellLevel != null) add(Slot.CELL to ic * 1.15f)
            if (s.barRinger && state.ringer != Ringer.SOUND) add(Slot.RINGER to ic)
        }
        val gap = 6f
        val keepR = StatusBarLayout.keepFitting(items.map { it.second }, gap, rightPill - 2 * inner)
        val shown = items.take(keepR).map { it.first }.toSet()

        val icons = if (s.barNotifIcons) StatusBarFormat.visibleIcons(state.notifIcons, s.barMaxNotifIcons) else emptyList()
        val keepL = StatusBarLayout.keepFitting(List(icons.size) { ic }, 5f, leftPill - 2 * inner - clockW - 8f)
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

        // Izquierda: hora (y fecha) + iconos de avisos.
        if (!s.barPills || leftPill >= 1f) Box(
            Modifier.align(Alignment.CenterStart).padding(start = pad.dp).merge(towardRight = true, leftPill).pill(leftPill),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                Modifier.padding(horizontal = inner.dp).wrapContentWidth(Alignment.Start, unbounded = true)
                    .graphicsLayer { alpha = contentA * (if (clockFits) 1f else 0f) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val clock = StatusBarFormat.time(now, is24h, s.barSeconds) + if (s.barDate) " · " + StatusBarFormat.date(now) else ""
                Text(
                    clock, Modifier.onSizeChanged { clockW = it.width / density },
                    color = tint, fontSize = (s.barTextSp + 2).sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
                    letterSpacing = (-0.3).sp,
                )
                if (keepL > 0) Row(Modifier.padding(start = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    icons.take(keepL).forEach { n -> key(n.key) { NotifDot(n, tint, ic.dp) } }
                }
            }
        }

        // Derecha: sonido, cobertura, wifi y batería.
        if (!s.barPills || rightPill >= 1f) Box(
            Modifier.align(Alignment.CenterEnd).padding(end = pad.dp).merge(towardRight = false, rightPill).pill(rightPill),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Row(
                Modifier.padding(horizontal = inner.dp).wrapContentWidth(Alignment.End, unbounded = true).graphicsLayer { alpha = contentA },
                horizontalArrangement = Arrangement.spacedBy(gap.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Appear(Slot.RINGER in shown) {
                    Icon(if (state.ringer == Ringer.SILENT) IslandIcons.SilentBold else IslandIcons.VibrateBold, null, Modifier.size(ic.dp), tint = tint)
                }
                Appear(Slot.CELL in shown) { CellBars(state.cellLevel ?: 0, tint, ic) }
                Appear(Slot.WIFI in shown) { WifiFan(state.wifiLevel ?: 0, tint, ic) }
                Appear(Slot.BATTERY in shown) { BatteryGlyph(state.battery ?: 0, state.charging, showPct, tint, ic) }
            }
        }
    }
}

private enum class Slot { BATTERY, WIFI, CELL, RINGER }

private fun batteryWidth(ic: Float, showPct: Boolean) = if (showPct) ic * 1.9f else ic * 1.6f

/** Cada icono entra con un pequeño rebote y sale encogiéndose. */
@Composable
private fun RowScope.Appear(visible: Boolean, content: @Composable () -> Unit) =
    AnimatedVisibility(visible, enter = scaleIn(Pop, initialScale = 0.3f) + fadeIn(tween(160)), exit = scaleOut(tween(160), targetScale = 0.3f) + fadeOut(tween(140))) { content() }

/** Icono de la app del aviso, que aparece con un "pop". */
@Composable
private fun NotifDot(n: NotifIcon, tint: Color, size: Dp) {
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, Pop) }
    val bmp = n.icon as? android.graphics.Bitmap ?: return
    Image(
        bmp.asImageBitmap(), null,
        Modifier.size(size).graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value.coerceIn(0f, 1f) },
        colorFilter = ColorFilter.tint(tint),
    )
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

/** Wifi: abanico de tres arcos gordos y un punto en cuña; los arcos se encienden por orden. */
@Composable
fun WifiFan(level: Int, tint: Color, ic: Float) {
    val lit = animateFloatAsState(level.coerceIn(0, 4).toFloat(), spring(dampingRatio = 0.7f, stiffness = 220f), label = "wifi").value
    Canvas(Modifier.size((ic * 1.3f).dp, ic.dp)) {
        // El abanico abre 90°: su ancho es 1,41 veces el radio, así que se limita para no salirse de su hueco.
        val rMax = minOf(size.width / 1.42f, size.height * 0.95f)
        val c = Offset(size.width / 2, size.height * 0.5f + rMax * 0.5f)
        val t = rMax * 0.15f
        fun colorFor(step: Int) = tint.copy(alpha = 0.28f + 0.72f * (lit - step + 1).coerceIn(0f, 1f))
        // Punto: cuña rellena; luego tres arcos gordos con puntas redondas.
        val r0 = rMax * 0.3f
        drawArc(colorFor(1), 225f, 90f, useCenter = true, topLeft = Offset(c.x - r0, c.y - r0), size = Size(r0 * 2, r0 * 2))
        listOf(0.52f, 0.73f, 0.93f).forEachIndexed { i, k ->
            val rr = rMax * k
            drawArc(
                colorFor(i + 2), 229f, 82f, useCenter = false,
                topLeft = Offset(c.x - rr, c.y - rr), size = Size(rr * 2, rr * 2), style = Stroke(t, cap = StrokeCap.Round),
            )
        }
    }
}

/**
 * Batería: contorno fino, relleno que se llena con un muelle y punta. Con su personalidad:
 * verde y con rayo cargando, roja con poca batería, y el número dentro si se quiere.
 */
@Composable
fun BatteryGlyph(percent: Int, charging: Boolean, showPercent: Boolean, tint: Color, ic: Float) {
    val fillTo by animateFloatAsState(percent.coerceIn(0, 100) / 100f, spring(dampingRatio = 0.8f, stiffness = 120f), label = "bat")
    val fill = when {
        charging -> ChargeGreen
        percent <= 15 -> LowRed
        else -> tint
    }
    val w = batteryWidth(ic, showPercent)
    Box(Modifier.size(w.dp, ic.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(w.dp, ic.dp)) {
            val h = size.height * 0.72f
            val top = (size.height - h) / 2
            val capW = size.width * 0.06f
            val bodyW = size.width - capW - 1.5.dp.toPx()
            val r = CornerRadius(h * 0.32f)
            val stroke = 1.2.dp.toPx()
            drawRoundRect(tint.copy(alpha = 0.4f), Offset(stroke / 2, top + stroke / 2), Size(bodyW - stroke, h - stroke), r, style = Stroke(stroke))
            val inset = 2.2.dp.toPx()
            val innerW = (bodyW - 2 * inset) * fillTo
            if (innerW > 0.5f) drawRoundRect(fill, Offset(inset, top + inset), Size(innerW, h - 2 * inset), CornerRadius((h - 2 * inset) * 0.3f))
            drawRoundRect(tint.copy(alpha = 0.4f), Offset(bodyW + 1.5.dp.toPx(), top + h * 0.32f), Size(capW, h * 0.36f), CornerRadius(capW))
            if (charging && !showPercent) {
                // Rayo en el centro, recortado en negro para que se lea sobre el verde.
                val cx = bodyW / 2; val cy = size.height / 2; val k = h * 0.36f
                val bolt = Path().apply {
                    moveTo(cx + k * 0.15f, cy - k); lineTo(cx - k * 0.45f, cy + k * 0.12f); lineTo(cx - k * 0.02f, cy + k * 0.12f)
                    lineTo(cx - k * 0.15f, cy + k); lineTo(cx + k * 0.45f, cy - k * 0.12f); lineTo(cx + k * 0.02f, cy - k * 0.12f); close()
                }
                drawPath(bolt, Color.Black)
            }
        }
        if (showPercent) Text(
            "$percent",
            Modifier.padding(end = (ic * 0.12f).dp),
            // Sobre la parte llena va en negro para que se lea; sobre el hueco, en el color de los iconos.
            color = if (fillTo >= 0.5f) (if (0.299f * fill.red + 0.587f * fill.green + 0.114f * fill.blue > 0.5f) Color.Black else Color.White) else tint,
            fontSize = (ic * 0.6f).sp, fontWeight = FontWeight.Black, maxLines = 1, letterSpacing = (-0.4).sp,
        )
    }
}
