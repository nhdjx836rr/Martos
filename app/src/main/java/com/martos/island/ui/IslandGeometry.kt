package com.martos.island.ui

import com.martos.island.model.IslandActivity
import com.martos.settings.IslandSettings

/** Tamaño final de la isla (ancho, alto en dp) para cada modo. El contenido se dibuja ya a este tamaño. */
object IslandGeometry {
    fun size(mode: Mode, a: IslandActivity?, s: IslandSettings, screenWidthDp: Int): Pair<Int, Int> = when {
        mode == Mode.EXPANDED && a != null -> (screenWidthDp - 30) to expandedHeightDp(a)
        mode == Mode.COMPACT -> s.compactWidthDp() to s.heightDp
        else -> s.widthDp to s.heightDp
    }

    /** Lo más pequeña que puede quedar durante el rebote: un círculo de su altura, que tapa la cámara. */
    fun floor(s: IslandSettings): Pair<Int, Int> = s.heightDp to s.heightDp
}
