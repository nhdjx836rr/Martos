package com.martos.volume

/**
 * Cómo entra y sale la barra de volumen. Sale por el mismo camino y a la misma velocidad que entra
 * (mismo muelle, sin rebote), y solo se desvanece al final, para que no parezca que desaparece de golpe.
 */
object VolumeMotion {
    const val SHOW_DAMPING = 0.82f
    const val SHOW_STIFFNESS = 520f
    const val HIDE_DAMPING = 1f
    const val HIDE_STIFFNESS = 520f
    /** Lo que tarda en salir del todo, más o menos. */
    const val HIDE_MS = 320
    const val HIDE_FADE_DELAY_MS = 190
    const val HIDE_FADE_MS = 140
    /** La ventana se ajusta de tamaño solo cuando la barra ya no se ve (si no, da un bote). */
    const val RESIZE_AFTER_HIDE_MS = 600L
}
