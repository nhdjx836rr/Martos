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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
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

private val Pop = spring<Float>(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)

/**
 * La barra de arriba de Martos: dos píldoras, una a cada lado de la isla, del mismo alto que ella.
 * Cuando la isla crece, las píldoras se encogen con un muelle y lo que ya no cabe se desvanece;
 * si no queda sitio, la píldora se esfuma. Iconos gorditos, todos del mismo tamaño.
 */
@Composable
fun StatusBarHost(
    state: StatusBarState,
    s: IslandSettings,
    /** Centro de la isla y ancho que se ve ahora, en dp desde el borde izquierdo. Ancho 0 = sin isla. */
    islandCenterDp: Float,
    islandWidthDp: Float,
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
    var iconsW by remember { mutableFloatStateOf(0f) }
    var rightW by remember { mutableFloatStateOf(0f) }
    val icons = if (s.barNotifIcons) StatusBarFormat.visibleIcons(state.notifIcons, s.barMaxNotifIcons) else emptyList()
    val ic = (18f * s.barTextSp / 13f).dp
    val barColor = Color(s.barColorArgb)

    BoxWithConstraints(modifier.background(if (s.barPills) Color.Transparent else barColor)) {
        val screenW = maxWidth.value
        val pad = s.barSidePaddingDp.toFloat()
        // Sin isla, las píldoras guardan su forma como si estuviera en reposo.
        val iw = if (islandWidthDp > 0f) islandWidthDp else s.widthDp.toFloat()
        val l = islandCenterDp - iw / 2
        val r = islandCenterDp + iw / 2
        val leftRoom = StatusBarLayout.available(screenW, pad, l, r, leftSide = true)
        val rightRoom = StatusBarLayout.available(screenW, pad, l, r, leftSide = false)

        val pillSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 420f)
        val leftPill by animateFloatAsState(StatusBarLayout.pillWidth(leftRoom), pillSpring, label = "pillL")
        val rightPill by animateFloatAsState(StatusBarLayout.pillWidth(rightRoom), pillSpring, label = "pillR")
        val inner = 12f
        // Dentro de una píldora cuenta su hueco interior; en la barra entera, el sitio hasta la isla.
        val leftSpace = if (s.barPills) StatusBarLayout.pillWidth(leftRoom) - 2 * inner + StatusBarLayout.GAP_DP else leftRoom
        val rightSpace = if (s.barPills) StatusBarLayout.pillWidth(rightRoom) - 2 * inner + StatusBarLayout.GAP_DP else rightRoom
        val left = StatusBarLayout.fit(leftSpace, clockW + (if (icons.isEmpty()) 0f else iconsW), clockW)
        val right = StatusBarLayout.fit(rightSpace, rightW, rightW)

        val spec = tween<Float>(StatusBarLayout.FADE_MS)
        val leftA by animateFloatAsState(if (left.compact) 1f else 0f, spec, label = "left")
        val iconsA by animateFloatAsState(if (left.full) 1f else 0f, spec, label = "icons")
        val rightA by animateFloatAsState(if (right.full) 1f else 0f, spec, label = "right")

        val pillH = min((s.heightDp).dp, maxHeight - 2.dp)
        fun Modifier.pill(widthDp: Float) = if (s.barPills) this.width(widthDp.coerceAtLeast(0f).dp).height(pillH).clip(CircleShape).background(barColor) else this

        // Izquierda: hora (y fecha) + iconos de avisos.
        Box(
            Modifier.align(Alignment.CenterStart).padding(start = pad.dp).pill(leftPill)
                .graphicsLayer { alpha = if (s.barPills && leftPill < 1f) 0f else 1f },
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                Modifier.padding(horizontal = if (s.barPills) inner.dp else 0.dp)
                    .graphicsLayer { alpha = leftA; val k = 0.8f + 0.2f * leftA; scaleX = k; scaleY = k; transformOrigin = TransformOrigin(0f, 0.5f) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val clock = StatusBarFormat.time(now, is24h, s.barSeconds) + if (s.barDate) " · " + StatusBarFormat.date(now) else ""
                Text(clock, Modifier.onSizeChanged { clockW = it.width / density }, color = tint, fontSize = s.barTextSp.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                if (icons.isNotEmpty()) Row(
                    Modifier.onSizeChanged { iconsW = it.width / density }.padding(start = 8.dp)
                        .graphicsLayer { alpha = iconsA; val k = 0.7f + 0.3f * iconsA; scaleX = k; scaleY = k; transformOrigin = TransformOrigin(0f, 0.5f) },
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    icons.forEach { n -> key(n.key) { NotifDot(n, tint, ic) } }
                }
            }
        }

        // Derecha: sonido, cobertura, wifi y batería, todos del mismo tamaño.
        Box(
            Modifier.align(Alignment.CenterEnd).padding(end = pad.dp).pill(rightPill)
                .graphicsLayer { alpha = if (s.barPills && rightPill < 1f) 0f else 1f },
            contentAlignment = Alignment.CenterEnd,
        ) {
            Row(
                Modifier.padding(horizontal = if (s.barPills) inner.dp else 0.dp).onSizeChanged { rightW = it.width / density }
                    .graphicsLayer { alpha = rightA; val k = 0.8f + 0.2f * rightA; scaleX = k; scaleY = k; transformOrigin = TransformOrigin(1f, 0.5f) },
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Appear(s.barRinger && state.ringer != Ringer.SOUND) {
                    Icon(if (state.ringer == Ringer.SILENT) IslandIcons.SilentBold else IslandIcons.VibrateBold, null, Modifier.size(ic), tint = tint)
                }
                Appear(s.barCell && state.cellLevel != null) { CellBars(state.cellLevel ?: 0, tint, ic) }
                Appear(s.barWifi && state.wifiLevel != null) { WifiFan(state.wifiLevel ?: 0, tint, ic) }
                Appear(state.battery != null) { BatteryGlyph(state.battery ?: 0, state.charging, s.barBatteryPercent, tint, barColor, ic) }
            }
        }
    }
}

/** Cada icono entra con un pequeño rebote y sale encogiéndose. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.Appear(visible: Boolean, content: @Composable () -> Unit) =
    AnimatedVisibility(visible, enter = scaleIn(Pop, initialScale = 0.4f) + fadeIn(tween(160)), exit = scaleOut(tween(160), targetScale = 0.4f) + fadeOut(tween(160))) { content() }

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

/** Cuatro barras gorditas que suben; las que faltan, en tenue. */
@Composable
fun CellBars(level: Int, tint: Color, size: Dp) = Canvas(Modifier.size(size)) {
    val gap = this.size.width * 0.08f
    val w = (this.size.width - 3 * gap) / 4
    for (i in 0 until 4) {
        val h = this.size.height * (0.4f + 0.6f * (i + 1) / 4f) * 0.88f
        drawRoundRect(
            if (i < level) tint else tint.copy(alpha = 0.28f),
            topLeft = Offset(i * (w + gap), this.size.height * 0.94f - h), size = Size(w, h), cornerRadius = CornerRadius(w / 2.2f),
        )
    }
}

/** Wifi en abanico relleno: el abanico entero en tenue y la parte llena según la señal. */
@Composable
fun WifiFan(level: Int, tint: Color, size: Dp) = Canvas(Modifier.size(size)) {
    val c = Offset(this.size.width / 2, this.size.height * 0.9f)
    val full = this.size.height * 0.84f
    fun fan(radius: Float, color: Color) = drawArc(
        color, startAngle = 225f, sweepAngle = 90f, useCenter = true,
        topLeft = Offset(c.x - radius, c.y - radius), size = Size(radius * 2, radius * 2),
    )
    fan(full, tint.copy(alpha = 0.28f))
    if (level > 0) fan(full * (0.35f + 0.65f * level.coerceIn(0, 4) / 4f), tint)
}

/** Pila en píldora que se llena (verde cargando, roja con poca); con el % dentro si se quiere. */
@Composable
fun BatteryGlyph(percent: Int, charging: Boolean, showPercent: Boolean, tint: Color, bg: Color, size: Dp) {
    val fillTo by animateFloatAsState(percent.coerceIn(0, 100) / 100f, tween(600), label = "bat")
    val fill = when {
        charging -> Color(0xFF4ADE80)
        percent <= 15 -> Color(0xFFFF5A5F)
        else -> tint
    }
    val w = if (showPercent) size * 1.9f else size * 1.45f
    Box(Modifier.size(w, size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(w, size)) {
            val h = this.size.height * 0.74f
            val top = (this.size.height - h) / 2
            val capW = this.size.width * 0.07f
            val bodyW = this.size.width - capW - 1.dp.toPx()
            val r = CornerRadius(h / 2.6f)
            drawRoundRect(tint.copy(alpha = 0.3f), Offset(0f, top), Size(bodyW, h), r)
            drawRoundRect(fill, Offset(0f, top), Size(bodyW * fillTo, h), r)
            drawRoundRect(tint.copy(alpha = 0.3f), Offset(bodyW + 1.dp.toPx(), top + h * 0.3f), Size(capW, h * 0.4f), CornerRadius(capW / 2))
        }
        if (showPercent) Text(
            "$percent", Modifier.padding(end = size * 0.12f),
            // Sobre la parte llena, el número va en el color del fondo para que se lea.
            color = if (fillTo >= 0.55f) (if (fill.lum() > 0.5f) Color.Black else Color.White) else tint,
            fontSize = (size.value * 0.52f).sp, fontWeight = FontWeight.Black, maxLines = 1,
        )
    }
}

private fun Color.lum(): Float = 0.299f * red + 0.587f * green + 0.114f * blue
