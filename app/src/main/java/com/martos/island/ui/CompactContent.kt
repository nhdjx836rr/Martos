package com.martos.island.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.martos.island.model.ChargeEvent
import com.martos.island.model.IslandActivity
import com.martos.island.model.Kind
import com.martos.island.model.SystemType

private val Tabular = TextStyle(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold, color = Color.White)

/** Isla compacta: icono o carátula a la izquierda, dato clave a la derecha. La cámara queda en medio. */
@Composable
fun CompactContent(a: IslandActivity, heightDp: Int, now: Long, sideDp: Int, showPercent: Boolean = true, mediaColor: Color = Color.White) {
    // Izquierda | hueco de la cámara | derecha: nada queda tapado por la cámara.
    Row(Modifier.fillMaxSize().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        val tint = if (a is IslandActivity.Media) mediaColor else a.kind.tint()
        Box(Modifier.width(sideDp.dp).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
            when (a) {
                is IslandActivity.Media -> AlbumArt(a.art, (heightDp - 12).dp, corner = 5.dp)
                is IslandActivity.Notification -> AppIcon(a.appIcon, (heightDp - 10).dp)
                is IslandActivity.Charging -> BatteryGlyph(a)
                else -> if (a is IslandActivity.SystemState && a.type == SystemType.FLASHLIGHT) {
                    TorchGlyph(a.level ?: 1f, Modifier.size(width = 30.dp, height = 18.dp))
                } else Icon(leadingIcon(a), contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
            }
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.width(sideDp.dp).fillMaxHeight(), contentAlignment = Alignment.CenterEnd) {
            when (a) {
                is IslandActivity.Media -> Equalizer(playing = a.isPlaying, color = tint, barHeight = 15.dp)
                is IslandActivity.Charging -> Text(compactText(a, now), style = Tabular.copy(color = batteryColor(a)), fontSize = 13.sp, maxLines = 1, softWrap = false)
                else -> Text(
                    compactText(a, now, showPercent),
                    style = Tabular.copy(color = if (a is IslandActivity.SystemState && a.type == SystemType.FLASHLIGHT) TorchColor else tint),
                    fontSize = 12.sp, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, softWrap = false,
                )
            }
        }
    }
}

fun leadingIcon(a: IslandActivity) =
    if (a is IslandActivity.SystemState) IslandIcons.forSystem(a.type) else IslandIcons.forKind(a.kind)

fun compactText(a: IslandActivity, now: Long, showPercent: Boolean = true): String = when (a) {
    // La batería siempre lleva su número: sin él la isla de carga no dice nada.
    is IslandActivity.Charging -> "${a.percent}%"
    is IslandActivity.Download -> if (showPercent) a.progress?.let { "${(it * 100).toInt()}%" } ?: "…" else ""
    is IslandActivity.SystemState -> when {
        // La linterna siempre lleva su brillo, como la batería su carga.
        a.level != null -> "${Math.round(a.level * 100).coerceAtLeast(1)}%"
        // Al lado de la cámara caben unos 50 dp: palabras cortas, el nombre largo va en la isla abierta.
        a.type == SystemType.VIBRATE -> "Vibrar"
        a.type == SystemType.SILENT -> "Silencio"
        a.type == SystemType.HEADPHONES -> "Cascos"
        else -> a.label
    }
    is IslandActivity.Timer -> if (!a.timeKnown) (if (a.running) "En curso" else "Pausa") else IslandFormat.clock(IslandFormat.timerMillis(a, now), tenths = false)
    is IslandActivity.Call -> a.ongoingSince?.let { IslandFormat.clock(now - it, tenths = false) } ?: "Llamada"
    is IslandActivity.Alarm -> "Alarma"
    is IslandActivity.Navigation -> a.distance ?: "Ruta"
    is IslandActivity.Recording -> IslandFormat.clock(a.pausedAtMs ?: (now - a.since), tenths = false)
    is IslandActivity.Notification -> a.title
    is IslandActivity.Media -> a.title
}

/** Icono de la app que manda el mensaje; si no lo hay, un bocadillo verde. */
@Composable
fun AppIcon(icon: Any?, size: Dp) {
    val bmp = icon as? Bitmap
    if (bmp != null) {
        Image(bmp.asImageBitmap(), null, Modifier.size(size).clip(RoundedCornerShape(size * 0.27f)))
    } else {
        Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.27f)).background(Color(0xFF2B8A5E)), contentAlignment = Alignment.Center) {
            Icon(IslandIcons.Message, null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
        }
    }
}

/** Carátula real si la hay; si no, un disco de colores como en la maqueta. */
@Composable
fun AlbumArt(art: Any?, size: Dp, corner: Dp) {
    val bmp = art as? Bitmap
    if (bmp != null) {
        Image(bmp.asImageBitmap(), null, Modifier.size(size).clip(RoundedCornerShape(corner)), contentScale = ContentScale.Crop)
    } else {
        Box(
            Modifier.size(size).clip(RoundedCornerShape(corner)).background(
                Brush.sweepGradient(listOf(Color(0xFFFF7A59), Color(0xFFFFCF5C), Color(0xFF7C6CFF), Color(0xFF2BC0E4), Color(0xFFFF7A59)))
            ),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(size * 0.36f).clip(CircleShape).background(Color(0xFF16151C)))
        }
    }
}

@Composable
fun Equalizer(playing: Boolean, color: Color, barHeight: Dp, bars: Int = 4) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (playing) {
            // La animación infinita solo existe mientras suena: en pausa no se redibuja nada.
            val inf = rememberInfiniteTransition(label = "eq")
            repeat(bars) { i ->
                val s by inf.animateFloat(
                    initialValue = 0.3f, targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(450 + i * 70, delayMillis = i * 90, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                    label = "bar$i",
                )
                Bar(barHeight, color) { scaleY = s }
            }
        } else {
            repeat(bars) { Bar(barHeight, color) { scaleY = 0.35f } }
        }
    }
}

@Composable
private fun Bar(barHeight: Dp, color: Color, layer: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit) {
    Box(Modifier.width(3.dp).height(barHeight).graphicsLayer(layer).clip(RoundedCornerShape(2.dp)).background(color))
}

@Composable
fun Ring(progress: Float, color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = size.toPx() * 0.1f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        val inset = stroke.width / 2
        val arcSize = androidx.compose.ui.geometry.Size(this.size.width - stroke.width, this.size.height - stroke.width)
        val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
        drawArc(Color.White.copy(alpha = 0.15f), 0f, 360f, false, topLeft, arcSize, style = stroke)
        drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, topLeft, arcSize, style = stroke)
    }
}

