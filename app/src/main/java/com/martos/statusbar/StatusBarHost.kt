package com.martos.statusbar

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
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
import androidx.compose.ui.unit.sp
import com.martos.island.ui.IslandIcons
import com.martos.settings.IslandSettings
import com.martos.volume.Ringer
import kotlinx.coroutines.delay

/**
 * La barra de arriba de Martos. Va debajo de la isla y se aparta de ella: lo que la isla
 * va a tapar se desvanece y encoge, y vuelve igual al dejarle sitio.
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

    BoxWithConstraints(modifier.background(Color(s.barColorArgb))) {
        val screenW = maxWidth.value
        val pad = s.barSidePaddingDp.toFloat()
        val l = islandCenterDp - islandWidthDp / 2
        val r = islandCenterDp + islandWidthDp / 2
        val noIsland = islandWidthDp <= 0f
        val left = if (noIsland) SideFit(true, true)
        else StatusBarLayout.fit(StatusBarLayout.available(screenW, pad, l, r, leftSide = true), clockW + (if (icons.isEmpty()) 0f else iconsW), clockW)
        val right = if (noIsland) SideFit(true, true)
        else StatusBarLayout.fit(StatusBarLayout.available(screenW, pad, l, r, leftSide = false), rightW, rightW)

        val spec = tween<Float>(StatusBarLayout.FADE_MS)
        val leftA by animateFloatAsState(if (left.compact) 1f else 0f, spec, label = "left")
        val iconsA by animateFloatAsState(if (left.full) 1f else 0f, spec, label = "icons")
        val rightA by animateFloatAsState(if (right.full) 1f else 0f, spec, label = "right")
        val iconDp = (s.barTextSp * 1.15f).dp

        Row(
            Modifier.align(Alignment.CenterStart).padding(start = pad.dp)
                .graphicsLayer { alpha = leftA; val k = 0.85f + 0.15f * leftA; scaleX = k; scaleY = k; transformOrigin = TransformOrigin(0f, 0.5f) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val clock = StatusBarFormat.time(now, is24h, s.barSeconds) + if (s.barDate) "  " + StatusBarFormat.date(now) else ""
            Text(clock, Modifier.onSizeChanged { clockW = it.width / density }, color = tint, fontSize = s.barTextSp.sp, fontWeight = FontWeight.SemiBold)
            if (icons.isNotEmpty()) Row(
                Modifier.onSizeChanged { iconsW = it.width / density }.padding(start = 8.dp)
                    .graphicsLayer { alpha = iconsA; val k = 0.8f + 0.2f * iconsA; scaleX = k; scaleY = k; transformOrigin = TransformOrigin(0f, 0.5f) },
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                icons.forEach { ic ->
                    val bmp = ic.icon as? android.graphics.Bitmap
                    if (bmp != null) Image(bmp.asImageBitmap(), null, Modifier.size(iconDp), colorFilter = ColorFilter.tint(tint))
                }
            }
        }

        Row(
            Modifier.align(Alignment.CenterEnd).padding(end = pad.dp).onSizeChanged { rightW = it.width / density }
                .graphicsLayer { alpha = rightA; val k = 0.85f + 0.15f * rightA; scaleX = k; scaleY = k; transformOrigin = TransformOrigin(1f, 0.5f) },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (s.barRinger && state.ringer != Ringer.SOUND) {
                Icon(if (state.ringer == Ringer.SILENT) IslandIcons.Silent else IslandIcons.Vibrate, null, Modifier.size(iconDp * 0.9f), tint = tint)
            }
            if (s.barCell) state.cellLevel?.let { CellBars(it, tint, iconDp) }
            if (s.barWifi) state.wifiLevel?.let { WifiFan(it, tint, iconDp) }
            state.battery?.let { b ->
                if (s.barBatteryPercent) Text("$b%", color = tint, fontSize = (s.barTextSp - 1).sp, fontWeight = FontWeight.SemiBold)
                BatteryGlyph(b, state.charging, tint, iconDp)
            }
        }
    }
}

/** Cuatro barras que suben; las que faltan, en tenue. */
@Composable
fun CellBars(level: Int, tint: Color, size: Dp) = Canvas(Modifier.size(size)) {
    val w = this.size.width / 4.6f
    for (i in 0 until 4) {
        val h = this.size.height * (0.35f + 0.65f * (i + 1) / 4f)
        drawRoundRect(
            if (i < level) tint else tint.copy(alpha = 0.3f),
            topLeft = Offset(i * w * 1.2f, this.size.height - h), size = Size(w, h), cornerRadius = CornerRadius(w / 3),
        )
    }
}

/** Abanico del wifi: tres arcos y un punto. */
@Composable
fun WifiFan(level: Int, tint: Color, size: Dp) = Canvas(Modifier.size(size)) {
    val c = Offset(this.size.width / 2, this.size.height * 0.92f)
    val stroke = this.size.width / 9
    drawCircle(tint, stroke * 0.9f, c)
    for (i in 1..3) {
        val rad = this.size.height * 0.28f * i
        drawArc(
            if (level >= i + 1 || (i == 1 && level >= 1)) tint else tint.copy(alpha = 0.3f),
            startAngle = 225f, sweepAngle = 90f, useCenter = false,
            topLeft = Offset(c.x - rad, c.y - rad), size = Size(rad * 2, rad * 2),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}

/** Pila tumbada que se llena; verde cargando y roja con poca batería. */
@Composable
fun BatteryGlyph(percent: Int, charging: Boolean, tint: Color, size: Dp) = Canvas(Modifier.size(size * 1.6f, size)) {
    val h = this.size.height * 0.62f
    val top = (this.size.height - h) / 2
    val bodyW = this.size.width * 0.9f
    val r = CornerRadius(h / 3.5f)
    val fill = when {
        charging -> Color(0xFF4ADE80)
        percent <= 15 -> Color(0xFFFF5A5F)
        else -> tint
    }
    drawRoundRect(tint.copy(alpha = 0.35f), Offset(0f, top), Size(bodyW, h), r)
    drawRoundRect(fill, Offset(0f, top), Size(bodyW * percent.coerceIn(0, 100) / 100f, h), r)
    drawRoundRect(tint.copy(alpha = 0.35f), Offset(bodyW + h * 0.08f, top + h * 0.3f), Size(this.size.width - bodyW - h * 0.08f, h * 0.4f), CornerRadius(h / 8))
}
