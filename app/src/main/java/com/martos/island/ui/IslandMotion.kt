package com.martos.island.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import com.martos.settings.AnimStyle

/** Curvas de la maqueta: Resorte, Suave y Rápida, escaladas por la velocidad elegida. */
fun <T> animationSpecFor(style: AnimStyle, speed: Float): FiniteAnimationSpec<T> = when (style) {
    AnimStyle.SPRING -> spring(dampingRatio = 0.62f, stiffness = 320f * speed * speed)
    AnimStyle.SMOOTH -> tween((420 / speed).toInt(), easing = FastOutSlowInEasing)
    AnimStyle.SNAPPY -> spring(dampingRatio = 0.85f, stiffness = 900f * speed * speed)
    AnimStyle.ELASTIC -> spring(dampingRatio = 0.42f, stiffness = 260f * speed * speed)
    AnimStyle.GENTLE -> spring(dampingRatio = 0.9f, stiffness = 110f * speed * speed)
    AnimStyle.JELLY -> spring(dampingRatio = 0.62f, stiffness = 320f * speed * speed)
}

/** Gelatina: además del tamaño, la isla se aplasta y estira al abrirse y cerrarse. */
fun squishesOnResize(style: AnimStyle): Boolean = style == AnimStyle.JELLY

