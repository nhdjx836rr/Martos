package com.martos.island.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.martos.island.model.ChargeEvent
import com.martos.island.model.IslandActivity

/**
 * Al enchufar el cargador: una línea verde sale de arriba y rodea la isla por los dos lados,
 * se junta abajo y luego se mete hacia dentro y se apaga. La isla se queda negra con sus números.
 */
object ChargeTrace {
    /** Tramo de la animación (0..1) en que la línea da la vuelta; el resto se mete dentro. */
    const val AROUND_END = 0.58f
    const val DURATION_MS = 1500

    /** around: cuánto contorno se ha dibujado (0..1). inset: cuánto se ha metido (0..1). alpha: lo que se ve. */
    data class Frame(val around: Float, val inset: Float, val alpha: Float)

    fun at(p: Float): Frame {
        val t = p.coerceIn(0f, 1f)
        if (t <= AROUND_END) {
            val a = t / AROUND_END
            // Arranca rápido y frena al juntarse abajo.
            return Frame(around = 1f - (1f - a) * (1f - a), inset = 0f, alpha = 1f)
        }
        val s = (t - AROUND_END) / (1f - AROUND_END)
        return Frame(around = 1f, inset = s * s * (3f - 2f * s), alpha = 1f - s)
    }

    /** Cada enchufada nueva trae su propia hora: con ella se lanza la animación una vez. */
    fun keyFor(a: IslandActivity?): Long? =
        (a as? IslandActivity.Charging)?.takeIf { it.event == ChargeEvent.PLUGGED }?.updatedAt
}

/** Dibuja la línea de carga encima de la isla. [corner]: radio de las esquinas de la isla, en píxeles. */
@Composable
fun Modifier.chargeTrace(plugKey: Long?, color: Color, corner: Float): Modifier {
    val progress = remember { Animatable(1f) }
    // Se recuerda la última enchufada: si la isla cambia de contenido a mitad, la animación termina igual.
    val last = remember { androidx.compose.runtime.mutableStateOf<Long?>(null) }
    if (plugKey != null) last.value = plugKey
    LaunchedEffect(last.value) {
        if (last.value == null) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(ChargeTrace.DURATION_MS, easing = LinearEasing))
    }
    return drawWithContent {
        drawContent()
        val p = progress.value
        if (p < 1f) drawTrace(ChargeTrace.at(p), color, corner)
    }
}

private fun DrawScope.drawTrace(f: ChargeTrace.Frame, color: Color, corner: Float) {
    val sw = 2.6f * density
    if (f.inset <= 0f) {
        val path = outline(sw / 2, minOf(corner, size.height / 2))
        val measure = PathMeasure().apply { setPath(path, false) }
        val len = measure.length
        val half = len / 2 * f.around
        val seg = Path()
        measure.getSegment(0f, half, seg, true)
        measure.getSegment(len - half, len, seg, true)
        // Brillo suave debajo y la línea nítida encima.
        drawPath(seg, color.copy(alpha = 0.28f), style = Stroke(sw * 3.2f, cap = StrokeCap.Round))
        drawPath(seg, color, style = Stroke(sw, cap = StrokeCap.Round))
        // Puntas que brillan más mientras dan la vuelta.
        if (f.around < 1f) {
            val ends = listOf(measure.getPosition(half), measure.getPosition(len - half))
            ends.forEach { drawCircle(Color.White.copy(alpha = 0.9f), sw * 0.9f, it); drawCircle(color.copy(alpha = 0.35f), sw * 2.4f, it) }
        }
    } else {
        // Se mete hacia dentro: el contorno se encoge hacia el centro y se apaga.
        val maxIn = minOf(size.width, size.height) * 0.42f
        val inset = sw / 2 + maxIn * f.inset
        val r = (minOf(corner, size.height / 2) - maxIn * f.inset).coerceAtLeast(sw)
        val rect = Size((size.width - inset * 2).coerceAtLeast(0f), (size.height - inset * 2).coerceAtLeast(0f))
        drawRoundRect(color.copy(alpha = 0.25f * f.alpha), Offset(inset, inset), rect, CornerRadius(r), style = Stroke(sw * 3f))
        drawRoundRect(color.copy(alpha = f.alpha), Offset(inset, inset), rect, CornerRadius(r), style = Stroke(sw))
    }
}

/** Contorno de la isla empezando arriba en el centro y dando la vuelta en el sentido del reloj. */
private fun DrawScope.outline(inset: Float, radius: Float): Path {
    val l = inset; val t = inset; val r = size.width - inset; val b = size.height - inset
    val rad = (radius - inset).coerceIn(0f, minOf(r - l, b - t) / 2)
    val cx = size.width / 2
    return Path().apply {
        moveTo(cx, t)
        lineTo(r - rad, t)
        arcTo(Rect(r - 2 * rad, t, r, t + 2 * rad), -90f, 90f, false)
        lineTo(r, b - rad)
        arcTo(Rect(r - 2 * rad, b - 2 * rad, r, b), 0f, 90f, false)
        lineTo(l + rad, b)
        arcTo(Rect(l, b - 2 * rad, l + 2 * rad, b), 90f, 90f, false)
        lineTo(l, t + rad)
        arcTo(Rect(l, t, l + 2 * rad, t + 2 * rad), 180f, 90f, false)
        lineTo(cx, t)
    }
}
