package com.martos.sources

import kotlin.math.roundToInt

/** Convierte la barra de la isla (0..1) en los niveles de brillo de la linterna (1..máximo) y al revés. */
object TorchLevels {
    fun toLevel(fraction: Float, max: Int): Int = (1 + fraction.coerceIn(0f, 1f) * (max - 1)).roundToInt().coerceIn(1, max)
    fun toFraction(level: Int, max: Int): Float = if (max <= 1) 1f else (level - 1).toFloat() / (max - 1)
}
