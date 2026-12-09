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
}

/**
 * Curva para el tamaño de la isla. Al crecer rebota como elegiste; al encogerse llega sin pasarse,
 * para que nunca quede más pequeña que la cámara ni bote a los lados.
 */
fun <T> dimSpecFor(style: AnimStyle, speed: Float, shrinking: Boolean): FiniteAnimationSpec<T> =
    if (!shrinking) animationSpecFor(style, speed) else when (style) {
        AnimStyle.SPRING -> spring(dampingRatio = 1f, stiffness = 380f * speed * speed)
        AnimStyle.SMOOTH -> tween((360 / speed).toInt(), easing = FastOutSlowInEasing)
        AnimStyle.SNAPPY -> spring(dampingRatio = 1f, stiffness = 900f * speed * speed)
    }
