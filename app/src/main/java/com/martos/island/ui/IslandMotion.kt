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

/**
 * Al cerrarse la isla va directa y suave desde donde esté hasta su sitio, sin rebotar:
 * un resorte que rebota al encoger choca contra el tamaño mínimo y hace "tac, tac".
 */
fun <T> closeSpecFor(style: AnimStyle, speed: Float): FiniteAnimationSpec<T> = when (style) {
    AnimStyle.SMOOTH -> tween((420 / speed).toInt(), easing = FastOutSlowInEasing)
    else -> {
        val open = animationSpecFor<T>(style, speed) as androidx.compose.animation.core.SpringSpec<T>
        spring(dampingRatio = 1f, stiffness = maxOf(open.stiffness, 380f * speed * speed))
    }
}

/** Gelatina: además del tamaño, la isla se aplasta y estira (solo al abrirse; al cerrarse va suave). */
fun squishesOnResize(style: AnimStyle, opening: Boolean = true): Boolean = style == AnimStyle.JELLY && opening

