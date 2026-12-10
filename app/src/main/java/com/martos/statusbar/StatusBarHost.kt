package com.martos.statusbar

import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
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
            if (state.battery != null) add(Slot.BATTERY to batteryWidth(ic, showPct, state.charging))
            if (s.barWifi && state.wifiLevel != null) add(Slot.WIFI to ic * Glyphs.WIFI_W)
            if (s.barCell && state.cellLevel != null) add(Slot.CELL to ic * Glyphs.CELL_W)
            if (s.barRinger && state.ringer != Ringer.SOUND) add(Slot.RINGER to ic * if (state.ringer == Ringer.SILENT) Glyphs.BELL_W else Glyphs.VIBRATE_W)
        }
        val gap = 6f
        val keepR = StatusBarLayout.keepFitting(items.map { it.second }, gap, rightPill - 2 * inner)
        val shown = items.take(keepR).map { it.first }.toSet()

        // Avisos: el icono de cada app (hasta tres, montados uno sobre otro), el más reciente delante.
        val notifApps = if (s.barNotifIcons) state.notifIcons.sortedByDescending { it.postedAt }.distinctBy { it.pkg }.take(3) else emptyList()
        val keepL = StatusBarLayout.keepFitting(if (notifApps.isNotEmpty()) listOf(notifAppsWidth(notifApps.size, ic)) else emptyList(), 5f, leftPill - 2 * inner - clockW - 8f)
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
                    color = tint, fontSize = (s.barTextSp + 2).sp, fontWeight = FontWeight.Bold, fontFamily = com.martos.launcher.Sora, maxLines = 1, softWrap = false,
                    letterSpacing = (-0.3).sp,
                )
                Appear(keepL > 0) { NotifApps(notifApps, barColor, ic, Modifier.padding(start = 7.dp)) }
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
                    val silent = state.ringer == Ringer.SILENT
                    Canvas(
                        Modifier.size(((if (silent) Glyphs.BELL_W else Glyphs.VIBRATE_W) * ic).dp, ic.dp)
                            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen },
                    ) { with(Glyphs) { if (silent) bell(tint, slashed = true) else vibrate(tint) } }
                }
                Appear(Slot.CELL in shown) { CellBars(state.cellLevel ?: 0, tint, ic) }
                Appear(Slot.WIFI in shown) { WifiFan(state.wifiLevel ?: 0, tint, ic) }
                Appear(Slot.BATTERY in shown) { BatteryGlyph(state.battery ?: 0, state.charging, showPct, tint, ic) }
            }
        }
    }
}

private enum class Slot { BATTERY, WIFI, CELL, RINGER }

private fun batteryWidth(ic: Float, @Suppress("UNUSED_PARAMETER") showPct: Boolean, charging: Boolean = false): Float {
    val hb = ic * BAT_H
    return hb * (BAT_RATIO + 0.07f + 0.1f) + if (charging) hb * (0.22f + 0.53f) else 0f
}

/** Cada icono entra con un pequeño rebote y sale encogiéndose. */
@Composable
private fun RowScope.Appear(visible: Boolean, content: @Composable () -> Unit) =
    AnimatedVisibility(visible, enter = scaleIn(Pop, initialScale = 0.3f) + fadeIn(tween(160)), exit = scaleOut(tween(160), targetScale = 0.3f) + fadeOut(tween(140))) { content() }

private fun notifAppsWidth(n: Int, ic: Float): Float = if (n == 0) 0f else ic * 0.86f * (1 + (n - 1) * 0.7f)

/** Iconos de las apps con avisos: redonditos, montados un poco uno sobre otro, con borde del color de la barra. */
@Composable
private fun NotifApps(apps: List<NotifIcon>, ring: Color, ic: Float, modifier: Modifier = Modifier) {
    val d = ic * 0.86f
    Box(modifier.width(notifAppsWidth(apps.size, ic).dp).height(ic.dp)) {
        // El de atrás primero: el más reciente queda encima y a la izquierda.
        apps.withIndex().reversed().forEach { (i, a) ->
            val bmp = a.icon as? android.graphics.Bitmap
            androidx.compose.runtime.key(a.pkg) {
                Box(
                    Modifier.align(Alignment.CenterStart).offset(x = (i * d * 0.7f).dp).size(d.dp)
                        .clip(CircleShape).background(ring).padding(1.2.dp).clip(CircleShape),
                ) {
                    if (bmp != null) androidx.compose.foundation.Image(
                        bmp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    ) else Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.8f)))
                }
            }
        }
    }
}

/** Cobertura: cuatro barras redondeadas que suben; cada una crece con un muelle al cambiar la señal. */
@Composable
fun CellBars(level: Int, tint: Color, ic: Float) {
    val bars = (0 until 4).map { i ->
        animateFloatAsState(if (i < level) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 300f + i * 60f), label = "bar$i").value
    }
    Canvas(Modifier.size((ic * Glyphs.CELL_W).dp, ic.dp)) { with(Glyphs) { cell(bars, tint) } }
}

/** Wifi estilo iOS: cuña y dos bandas gordas que se encienden por orden. */
@Composable
fun WifiFan(level: Int, tint: Color, ic: Float) {
    val lit = animateFloatAsState(level.coerceIn(0, 4) * 0.75f, spring(dampingRatio = 0.7f, stiffness = 220f), label = "wifi").value
    Canvas(Modifier.size((ic * Glyphs.WIFI_W).dp, ic.dp)) { with(Glyphs) { wifi(lit, tint) } }
}

/**
 * Batería estilo iOS: cuerpo relleno tenue, nivel que se llena con un muelle y el número centrado de verdad
 * (oscuro sobre lo lleno, claro sobre lo vacío). Verde con rayo cargando y roja con poca batería.
 */
@Composable
fun BatteryGlyph(percent: Int, charging: Boolean, showPercent: Boolean, tint: Color, ic: Float) {
    val fillTo by animateFloatAsState(percent.coerceIn(0, 100) / 100f, spring(dampingRatio = 0.8f, stiffness = 120f), label = "bat")
    val low = percent <= 15 && !charging
    val fill = when {
        charging -> ChargeGreen
        low -> LowRed
        else -> tint
    }
    val light = 0.299f * tint.red + 0.587f * tint.green + 0.114f * tint.blue > 0.5f
    // Como en iOS: el número va recortado en oscuro encima de todo (claro si la batería está en rojo).
    val numColor = if (low || !light) Color.White else Color.Black
    val paint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, 800, false)
        textAlign = android.graphics.Paint.Align.CENTER
    } }
    Canvas(Modifier.size((batteryWidth(ic, showPercent, charging)).dp, ic.dp)) {
        val hb = size.height * BAT_H
        val bw = hb * BAT_RATIO
        val top = (size.height - hb) / 2
        val capW = hb * 0.1f
        val gap = hb * 0.07f
        val radius = CornerRadius(hb * 0.33f)
        drawRoundRect(tint.copy(alpha = tint.alpha * 0.38f), Offset(0f, top), Size(bw, hb), radius)
        val body = Path().apply { addRoundRect(RoundRect(0f, top, bw, top + hb, radius)) }
        clipPath(body) { drawRect(fill, Offset(0f, top), Size(bw * fillTo, hb)) }
        // Polo: medio óvalo pegado al cuerpo.
        drawArc(tint.copy(alpha = tint.alpha * 0.42f), -90f, 180f, true, Offset(bw + gap - capW, top + hb * 0.3f), Size(capW * 2, hb * 0.4f))
        if (showPercent) {
            // Número grande como en iOS, centrado por la caja real de las cifras; si es "100" se encoge para caber.
            paint.textSize = hb * 0.98f
            paint.textSize = kotlin.math.min(paint.textSize, paint.textSize * (bw * 0.86f) / paint.measureText("$percent").coerceAtLeast(1f))
            paint.color = numColor.toArgb()
            val txt = "$percent"
            val r = android.graphics.Rect()
            paint.getTextBounds(txt, 0, txt.length, r)
            drawContext.canvas.nativeCanvas.drawText(txt, bw / 2, top + hb / 2 - r.exactCenterY(), paint)
        }
        if (charging) {
            val bh = hb * 1.05f
            with(Glyphs) { bolt(Offset(bw + gap + capW + hb * 0.22f + bh * 0.25f, size.height / 2), bh, tint) }
        }
    }
}

private const val BAT_H = 0.64f
private const val BAT_RATIO = 1.95f
