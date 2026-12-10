package com.martos.island.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Cuentas de la linterna, sin Android para poder probarlas. */
object TorchLook {
    /** Cuánto se alarga el haz (de 0,35 a 1) según el brillo. */
    fun beam(level: Float): Float = 0.35f + 0.65f * level.coerceIn(0f, 1f)

    /** Brillo para un toque en la barra: nunca 0 (eso sería apagarla; para eso está el botón). */
    fun levelAt(x: Float, width: Float): Float = (x / width.coerceAtLeast(1f)).coerceIn(0.05f, 1f)
}

/** Amarillo cálido de la linterna. */
val TorchColor = Color(0xFFFFD54A)

/**
 * Linterna tumbada que alumbra: cuerpo, cabeza y un haz que sale hacia la derecha.
 * El haz crece y brilla más cuanto más brillo, y respira un poco para que se vea viva.
 */
@Composable
fun TorchGlyph(level: Float, modifier: Modifier, color: Color = TorchColor) {
    val shown by animateFloatAsState(level, spring(0.8f, 300f), label = "torchLevel")
    val pulse by rememberInfiniteTransition(label = "torchPulse").animateFloat(
        0.82f, 1f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse",
    )
    Canvas(modifier) {
        val w = size.width; val h = size.height; val cy = h / 2
        // Haz: abanico que se abre hacia la derecha.
        val start = w * 0.46f
        val end = start + (w - start) * TorchLook.beam(shown)
        val beam = Path().apply {
            moveTo(start, cy - h * 0.16f)
            lineTo(end, cy - h * 0.5f)
            lineTo(end, cy + h * 0.5f)
            lineTo(start, cy + h * 0.16f)
            close()
        }
        drawPath(
            beam,
            Brush.horizontalGradient(
                listOf(color.copy(alpha = (0.55f + 0.4f * shown) * pulse), color.copy(alpha = 0f)),
                startX = start, endX = end,
            ),
        )
        // Cuerpo y cabeza, rellenos y gorditos.
        drawRoundRect(color, Offset(0f, cy - h * 0.18f), Size(w * 0.3f, h * 0.36f), CornerRadius(h * 0.1f))
        val head = Path().apply {
            moveTo(w * 0.28f, cy - h * 0.18f)
            lineTo(w * 0.44f, cy - h * 0.3f)
            lineTo(w * 0.47f, cy - h * 0.3f)
            lineTo(w * 0.47f, cy + h * 0.3f)
            lineTo(w * 0.44f, cy + h * 0.3f)
            lineTo(w * 0.28f, cy + h * 0.18f)
            close()
        }
        drawPath(head, color)
        // Botón del cuerpo.
        drawCircle(Color.Black.copy(alpha = 0.35f), h * 0.06f, Offset(w * 0.15f, cy))
    }
}

/**
 * Barra de brillo de la linterna: ancha, con el haz pintado dentro (de ámbar a blanco).
 * Tocar pone el brillo justo ahí y arrastrar lo cambia en directo.
 */
@Composable
fun TorchSlider(level: Float, showPercent: Boolean, onLevel: (Float) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val shown by animateFloatAsState(level, spring(0.9f, 600f), label = "torchSlider")
    val latest by rememberUpdatedState(onLevel)
    val done by rememberUpdatedState(onDone)
    Box(
        modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .pointerInput(Unit) {
                detectTapGestures { p -> latest(TorchLook.levelAt(p.x, size.width.toFloat())); done() }
            }
            .pointerInput(Unit) {
                detectDragGestures(onDragEnd = { done() }) { change, _ ->
                    change.consume()
                    latest(TorchLook.levelAt(change.position.x, size.width.toFloat()))
                }
            }
            .semantics { contentDescription = "Brillo de la linterna ${(level * 100).toInt()}%" },
    ) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(shown.coerceIn(0.05f, 1f)).clip(RoundedCornerShape(23.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFFFFA000), TorchColor, Color(0xFFFFF6D8)))),
        )
        TorchGlyph(1f, Modifier.align(Alignment.CenterStart).padding(start = 12.dp).size(width = 30.dp, height = 18.dp), color = if (shown > 0.18f) Color(0xFF3A2A00) else TorchColor)
        if (showPercent) Text(
            "${(level * 100).toInt()}%", Modifier.align(Alignment.CenterEnd).padding(end = 16.dp),
            color = if (shown > 0.85f) Color.Black else Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        )
    }
}
