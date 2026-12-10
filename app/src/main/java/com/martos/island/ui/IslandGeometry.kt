package com.martos.island.ui

import com.martos.island.model.IslandActivity
import com.martos.settings.IslandSettings

/** Tamaño final de la isla (ancho, alto en dp) para cada modo. El contenido se dibuja ya a este tamaño. */
object IslandGeometry {
    fun size(mode: Mode, a: IslandActivity?, s: IslandSettings, screenWidthDp: Int): Pair<Int, Int> = when {
        mode == Mode.EXPANDED && a != null -> (screenWidthDp - 30) to expandedHeightDp(a)
        mode == Mode.COMPACT -> s.compactWidthDp() to s.heightDp
        mode == Mode.IDLE && !s.alwaysVisible -> floor(s)
        else -> s.widthDp to s.heightDp
    }

    /** Ancho de cada lado de la isla compacta, dejando libre el hueco de la cámara en el centro. */
    fun compactSideDp(s: IslandSettings): Int = (s.compactWidthDp() - 2 * 9 - s.heightDp) / 2

    /** El rebote puede pasar las esquinas por debajo de 0, y una esquina negativa cierra la app. */
    fun corner(animatedDp: Float): Float = animatedDp.coerceAtLeast(0f)

    /** En reposo y sin "Siempre visible": la isla se mete en la cámara y desaparece. */
    fun hiddenAtRest(s: IslandSettings, mode: Mode): Boolean = !s.alwaysVisible && mode == Mode.IDLE

    /** Lo más pequeña que puede quedar durante el rebote: un círculo de su altura, que tapa la cámara. */
    fun floor(s: IslandSettings): Pair<Int, Int> = s.heightDp to s.heightDp

    /** La burbuja de la otra actividad va al lado de la isla cerrada; con la isla abierta (todo el ancho) se descentraría. */
    fun showsBubble(mode: Mode, hasSecondary: Boolean): Boolean = hasSecondary && mode != Mode.EXPANDED

    /** Al cambiar de actividad la isla se aplasta y estira un poco; poco, para que no asome la cámara. */
    const val SWAP_SQUASH = 0.95f
    const val SWAP_STRETCH = 1.04f

    /** Burbuja de la otra actividad: más pequeña que la isla y pegada a ella, para no tapar el wifi ni la batería. */
    /**
     * La burbuja (y el hueco igual al otro lado) solo entra cuando la isla ya deja sitio.
     * Si sale antes, con la isla aún a todo el ancho, la aprieta y la isla da un tirón a los lados.
     */
    fun bubbleFits(currentWidthDp: Float, islandHeightDp: Int, availableWidthDp: Int): Boolean =
        currentWidthDp + 2 * (bubbleDp(islandHeightDp) + BUBBLE_GAP_DP) <= availableWidthDp

    fun bubbleDp(islandHeightDp: Int): Int = Math.round(islandHeightDp * 0.7f).coerceAtLeast(20)
    const val BUBBLE_GAP_DP = 4
}
