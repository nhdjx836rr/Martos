package com.martos.statusbar

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Iconos de Martos dibujados a mano: gorditos, de trazo uniforme y centrados en su caja,
 * para que la barra y el panel se vean igual de limpios en cualquier pantalla.
 */
object Glyphs {
    /**
     * Wifi al estilo iOS: cuña abajo y dos bandas gruesas encima. [lit] de 0 a 3 (con decimales al animar):
     * lo encendido va en el color; lo apagado, tenue.
     */
    fun DrawScope.wifi(lit: Float, tint: Color) {
        val r = min(size.height * 0.98f, size.width / 1.45f)
        val c = Offset(size.width / 2, (size.height + r) / 2)
        val t = r * 0.22f
        fun col(step: Int) = tint.copy(alpha = 0.3f + 0.7f * (lit - step + 1).coerceIn(0f, 1f))
        val r0 = r * 0.32f
        val dot = Path().apply {
            moveTo(c.x, c.y)
            arcTo(Rect(c, r0), 225f, 90f, false)
            close()
        }
        drawPath(dot, col(1))
        drawPath(dot, col(1), style = Stroke(r * 0.06f, join = StrokeJoin.Round)) // puntas suaves
        listOf(0.62f, 0.89f).forEachIndexed { i, k ->
            val rr = r * k
            val capDeg = ((t / 2) / rr * 180f / PI).toFloat()
            drawArc(
                col(i + 2), 225f + capDeg, 90f - 2 * capDeg, false,
                Offset(c.x - rr, c.y - rr), Size(rr * 2, rr * 2), style = Stroke(t, cap = StrokeCap.Round),
            )
        }
    }

    /** Rayo de carga centrado en [center] con alto [h]. */
    fun DrawScope.bolt(center: Offset, h: Float, color: Color) {
        val k = h / 2
        val p = Path().apply {
            moveTo(center.x + k * 0.2f, center.y - k)
            lineTo(center.x - k * 0.5f, center.y + k * 0.14f)
            lineTo(center.x - k * 0.02f, center.y + k * 0.14f)
            lineTo(center.x - k * 0.2f, center.y + k)
            lineTo(center.x + k * 0.5f, center.y - k * 0.14f)
            lineTo(center.x + k * 0.02f, center.y - k * 0.14f)
            close()
        }
        drawPath(p, color)
    }

    /** Campana (sonido); tachada si es silencio. */
    fun DrawScope.bell(tint: Color, slashed: Boolean) {
        val w = size.minDimension
        val o = Offset((size.width - w) / 2, (size.height - w) / 2)
        val body = Path().apply {
            moveTo(o.x + w * 0.2f, o.y + w * 0.72f)
            lineTo(o.x + w * 0.27f, o.y + w * 0.62f)
            lineTo(o.x + w * 0.27f, o.y + w * 0.42f)
            cubicTo(o.x + w * 0.27f, o.y + w * 0.12f, o.x + w * 0.73f, o.y + w * 0.12f, o.x + w * 0.73f, o.y + w * 0.42f)
            lineTo(o.x + w * 0.73f, o.y + w * 0.62f)
            lineTo(o.x + w * 0.8f, o.y + w * 0.72f)
            close()
        }
        drawPath(body, tint)
        drawCircle(tint, w * 0.08f, Offset(o.x + w * 0.5f, o.y + w * 0.8f))
        if (slashed) {
            drawLine(Color.Black.copy(alpha = 0.9f), Offset(o.x + w * 0.12f, o.y + w * 0.12f), Offset(o.x + w * 0.88f, o.y + w * 0.88f), w * 0.2f, StrokeCap.Round)
            drawLine(tint, Offset(o.x + w * 0.14f, o.y + w * 0.1f), Offset(o.x + w * 0.9f, o.y + w * 0.86f), w * 0.1f, StrokeCap.Round)
        }
    }

    /** Vibración: móvil con dos ondas a cada lado. */
    fun DrawScope.vibrate(tint: Color) {
        val w = size.minDimension
        val o = Offset((size.width - w) / 2, (size.height - w) / 2)
        drawRoundRect(tint, Offset(o.x + w * 0.33f, o.y + w * 0.12f), Size(w * 0.34f, w * 0.76f), CornerRadius(w * 0.09f))
        val s = w * 0.085f
        listOf(0.18f to 0.36f, 0.06f to 0.28f).forEach { (x, half) ->
            drawLine(tint, Offset(o.x + w * x, o.y + w * (0.5f - half * 0.6f)), Offset(o.x + w * x, o.y + w * (0.5f + half * 0.6f)), s, StrokeCap.Round)
            drawLine(tint, Offset(o.x + w * (1 - x), o.y + w * (0.5f - half * 0.6f)), Offset(o.x + w * (1 - x), o.y + w * (0.5f + half * 0.6f)), s, StrokeCap.Round)
        }
    }

    fun DrawScope.bluetooth(tint: Color) {
        val w = size.minDimension
        val o = Offset((size.width - w) / 2, (size.height - w) / 2)
        val p = Path().apply {
            moveTo(o.x + w * 0.28f, o.y + w * 0.32f)
            lineTo(o.x + w * 0.7f, o.y + w * 0.68f)
            lineTo(o.x + w * 0.5f, o.y + w * 0.86f)
            lineTo(o.x + w * 0.5f, o.y + w * 0.14f)
            lineTo(o.x + w * 0.7f, o.y + w * 0.32f)
            lineTo(o.x + w * 0.28f, o.y + w * 0.68f)
        }
        drawPath(p, tint, style = Stroke(w * 0.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    fun DrawScope.plane(tint: Color) {
        val w = size.minDimension
        val o = Offset((size.width - w) / 2, (size.height - w) / 2)
        fun pt(x: Float, y: Float) = Offset(o.x + w * x, o.y + w * y)
        val p = Path().apply {
            moveTo(pt(0.5f, 0.08f).x, pt(0.5f, 0.08f).y)
            cubicTo(pt(0.56f, 0.08f).x, pt(0.56f, 0.08f).y, pt(0.57f, 0.14f).x, pt(0.57f, 0.14f).y, pt(0.57f, 0.2f).x, pt(0.57f, 0.2f).y)
            lineTo(pt(0.57f, 0.4f).x, pt(0.57f, 0.4f).y); lineTo(pt(0.92f, 0.6f).x, pt(0.92f, 0.6f).y); lineTo(pt(0.92f, 0.68f).x, pt(0.92f, 0.68f).y)
            lineTo(pt(0.57f, 0.57f).x, pt(0.57f, 0.57f).y); lineTo(pt(0.57f, 0.78f).x, pt(0.57f, 0.78f).y); lineTo(pt(0.68f, 0.86f).x, pt(0.68f, 0.86f).y)
            lineTo(pt(0.68f, 0.92f).x, pt(0.68f, 0.92f).y); lineTo(pt(0.5f, 0.87f).x, pt(0.5f, 0.87f).y); lineTo(pt(0.32f, 0.92f).x, pt(0.32f, 0.92f).y)
            lineTo(pt(0.32f, 0.86f).x, pt(0.32f, 0.86f).y); lineTo(pt(0.43f, 0.78f).x, pt(0.43f, 0.78f).y); lineTo(pt(0.43f, 0.57f).x, pt(0.43f, 0.57f).y)
            lineTo(pt(0.08f, 0.68f).x, pt(0.08f, 0.68f).y); lineTo(pt(0.08f, 0.6f).x, pt(0.08f, 0.6f).y); lineTo(pt(0.43f, 0.4f).x, pt(0.43f, 0.4f).y)
            lineTo(pt(0.43f, 0.2f).x, pt(0.43f, 0.2f).y)
            cubicTo(pt(0.43f, 0.14f).x, pt(0.43f, 0.14f).y, pt(0.44f, 0.08f).x, pt(0.44f, 0.08f).y, pt(0.5f, 0.08f).x, pt(0.5f, 0.08f).y)
            close()
        }
        drawPath(p, tint)
    }

    fun DrawScope.torch(tint: Color, on: Boolean) {
        val w = size.minDimension
        val o = Offset((size.width - w) / 2, (size.height - w) / 2)
        val head = Path().apply {
            moveTo(o.x + w * 0.26f, o.y + w * 0.14f); lineTo(o.x + w * 0.74f, o.y + w * 0.14f)
            lineTo(o.x + w * 0.74f, o.y + w * 0.26f); lineTo(o.x + w * 0.62f, o.y + w * 0.42f)
            lineTo(o.x + w * 0.38f, o.y + w * 0.42f); lineTo(o.x + w * 0.26f, o.y + w * 0.26f); close()
        }
        drawPath(head, tint)
        drawRoundRect(tint, Offset(o.x + w * 0.38f, o.y + w * 0.44f), Size(w * 0.24f, w * 0.44f), CornerRadius(w * 0.06f))
        drawCircle(if (on) Color.Black.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.35f), w * 0.045f, Offset(o.x + w * 0.5f, o.y + w * 0.58f))
    }

    fun DrawScope.moon(tint: Color) {
        val w = size.minDimension
        val c = Offset(size.width / 2, size.height / 2)
        val outer = Path().apply { addOval(Rect(c, w * 0.36f)) }
        val cut = Path().apply { addOval(Rect(c + Offset(w * 0.2f, -w * 0.16f), w * 0.3f)) }
        drawPath(Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, outer, cut), tint)
    }

    /** Datos móviles: flecha arriba y flecha abajo. */
    fun DrawScope.arrows(tint: Color) {
        val w = size.minDimension
        val o = Offset((size.width - w) / 2, (size.height - w) / 2)
        val s = w * 0.1f
        drawLine(tint, Offset(o.x + w * 0.36f, o.y + w * 0.84f), Offset(o.x + w * 0.36f, o.y + w * 0.16f), s, StrokeCap.Round)
        drawLine(tint, Offset(o.x + w * 0.36f, o.y + w * 0.16f), Offset(o.x + w * 0.2f, o.y + w * 0.32f), s, StrokeCap.Round)
        drawLine(tint, Offset(o.x + w * 0.36f, o.y + w * 0.16f), Offset(o.x + w * 0.52f, o.y + w * 0.32f), s, StrokeCap.Round)
        drawLine(tint, Offset(o.x + w * 0.64f, o.y + w * 0.16f), Offset(o.x + w * 0.64f, o.y + w * 0.84f), s, StrokeCap.Round)
        drawLine(tint, Offset(o.x + w * 0.64f, o.y + w * 0.84f), Offset(o.x + w * 0.48f, o.y + w * 0.68f), s, StrokeCap.Round)
        drawLine(tint, Offset(o.x + w * 0.64f, o.y + w * 0.84f), Offset(o.x + w * 0.8f, o.y + w * 0.68f), s, StrokeCap.Round)
    }

    /** Ubicación: flecha de navegación. */
    fun DrawScope.location(tint: Color) {
        val w = size.minDimension
        val o = Offset((size.width - w) / 2, (size.height - w) / 2)
        val p = Path().apply {
            moveTo(o.x + w * 0.84f, o.y + w * 0.16f); lineTo(o.x + w * 0.16f, o.y + w * 0.46f)
            lineTo(o.x + w * 0.48f, o.y + w * 0.52f); lineTo(o.x + w * 0.54f, o.y + w * 0.84f); close()
        }
        drawPath(p, tint)
        drawPath(p, tint, style = Stroke(w * 0.06f, join = StrokeJoin.Round))
    }

    fun DrawScope.sun(tint: Color) {
        val w = size.minDimension
        val c = Offset(size.width / 2, size.height / 2)
        drawCircle(tint, w * 0.2f, c)
        for (i in 0 until 8) {
            val a = i * PI.toFloat() / 4
            drawLine(tint, c + Offset(cos(a), sin(a)) * (w * 0.33f), c + Offset(cos(a), sin(a)) * (w * 0.44f), w * 0.09f, StrokeCap.Round)
        }
    }

    fun DrawScope.speaker(tint: Color) {
        val w = size.minDimension
        val o = Offset((size.width - w) / 2, (size.height - w) / 2)
        val p = Path().apply {
            moveTo(o.x + w * 0.12f, o.y + w * 0.38f); lineTo(o.x + w * 0.3f, o.y + w * 0.38f); lineTo(o.x + w * 0.52f, o.y + w * 0.18f)
            lineTo(o.x + w * 0.52f, o.y + w * 0.82f); lineTo(o.x + w * 0.3f, o.y + w * 0.62f); lineTo(o.x + w * 0.12f, o.y + w * 0.62f); close()
        }
        drawPath(p, tint)
        drawPath(p, tint, style = Stroke(w * 0.06f, join = StrokeJoin.Round))
        val r = w * 0.2f
        drawArc(tint, -50f, 100f, false, Offset(o.x + w * 0.5f - r, o.y + w * 0.5f - r), Size(r * 2, r * 2), style = Stroke(w * 0.08f, cap = StrokeCap.Round))
        val r2 = w * 0.34f
        drawArc(tint, -50f, 100f, false, Offset(o.x + w * 0.5f - r2, o.y + w * 0.5f - r2), Size(r2 * 2, r2 * 2), style = Stroke(w * 0.08f, cap = StrokeCap.Round))
    }

    fun DrawScope.gear(tint: Color) {
        val w = size.minDimension
        val c = Offset(size.width / 2, size.height / 2)
        for (i in 0 until 8) {
            val a = i * PI.toFloat() / 4
            drawLine(tint, c, c + Offset(cos(a), sin(a)) * (w * 0.44f), w * 0.16f, StrokeCap.Round)
        }
        drawCircle(tint, w * 0.32f, c)
        drawCircle(Color.Black, w * 0.12f, c)
    }
}
