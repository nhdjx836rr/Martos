package com.martos.island.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import com.martos.island.model.ChargeEvent
import com.martos.island.model.IslandActivity

/** Título y subtítulo de la isla de batería abierta: el estado una vez y lo que queda, sin repetir. */
fun chargeTexts(a: IslandActivity.Charging): Pair<String, String> = when {
    a.event == ChargeEvent.LOW -> "Batería baja" to "Queda un ${a.percent}%"
    a.event == ChargeEvent.UNPLUGGED || !a.charging -> "Desconectado" to "Queda un ${a.percent}%"
    a.percent >= 100 -> "Carga completa" to "Ya puedes desconectarlo"
    a.minutesToFull != null -> "Cargando" to "Lleno en ${duration(a.minutesToFull)}"
    else -> "Cargando" to "Conectado"
}

private fun duration(min: Int) = if (min < 60) "$min min" else if (min % 60 == 0) "${min / 60} h" else "${min / 60} h ${min % 60} min"

/** Color de la batería: rojo si está baja, verde si no. */
fun batteryColor(a: IslandActivity.Charging): Color =
    if (a.event == ChargeEvent.LOW || (!a.charging && a.percent <= 20)) Color(0xFFFF5A5F) else batteryGreen

/** Pila pequeña para la isla cerrada: rayo + pila que se llena con el nivel. */
@Composable
fun BatteryGlyph(a: IslandActivity.Charging) {
    val c = batteryColor(a)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        if (a.charging) Icon(IslandIcons.Bolt, null, tint = c, modifier = Modifier.size(12.dp))
        Canvas(Modifier.size(width = 23.dp, height = 11.dp)) {
            val s = 1.2.dp.toPx(); val nub = 2.dp.toPx(); val r = 3.2.dp.toPx()
            val body = Size(size.width - nub - s, size.height - s)
            drawRoundRect(Color.White.copy(alpha = 0.42f), Offset(s / 2, s / 2), body, CornerRadius(r), style = Stroke(s))
            drawRoundRect(Color.White.copy(alpha = 0.42f), Offset(size.width - nub, size.height * 0.32f), Size(nub, size.height * 0.36f), CornerRadius(nub))
            val pad = s + 1.dp.toPx()
            val inner = Size(body.width - 2 * pad + s, body.height - 2 * pad + s)
            drawRoundRect(c, Offset(pad, pad), Size(inner.width * (a.percent / 100f).coerceIn(0.06f, 1f), inner.height), CornerRadius(r - pad / 2))
        }
    }
}

/** Barra de batería grande de la isla abierta; con un brillo que recorre la carga mientras carga. */
@Composable
fun BatteryBar(a: IslandActivity.Charging, modifier: Modifier = Modifier) {
    val c = batteryColor(a)
    val shine by rememberInfiniteTransition(label = "bat").animateFloat(
        -0.3f, 1.3f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "shine",
    )
    Canvas(modifier.fillMaxWidth().height(14.dp)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(Color.White.copy(alpha = 0.12f), cornerRadius = r)
        val w = size.width * (a.percent / 100f).coerceIn(0.04f, 1f)
        drawRoundRect(Brush.horizontalGradient(listOf(c.copy(alpha = 0.55f), c), endX = w), size = Size(w, size.height), cornerRadius = r)
        if (a.charging && a.percent < 100) clipRect(right = w) {
            val x = size.width * shine
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.45f), Color.Transparent), x - 60f, x + 60f))
        }
    }
}

/** Verde de la carga (pila, número y la línea que rodea la isla al enchufar). */
val batteryGreen = Color(0xFF4ADE80)
