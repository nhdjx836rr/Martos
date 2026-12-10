package com.martos.volume

/**
 * Cómo entra y sale la barra de volumen. Sale por el mismo camino y a la misma velocidad que entra
 * (mismo muelle, sin rebote), y solo se desvanece al final, para que no parezca que desaparece de golpe.
 */
object VolumeMotion {
    const val SHOW_DAMPING = 0.82f
    const val SHOW_STIFFNESS = 520f
    /** Lo que tarda en salir: lo mismo que tarda en entrar con su muelle (unos 400 ms), suave al arrancar y al llegar. */
    const val HIDE_MS = 420
    const val HIDE_FADE_DELAY_MS = 290
    const val HIDE_FADE_MS = 140
    /** La ventana se ajusta de tamaño solo cuando la barra ya no se ve (si no, da un bote). */
    const val RESIZE_AFTER_HIDE_MS = 800L
}
