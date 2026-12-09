package com.martos

import com.martos.sources.OwnStopwatch

/** Acciones que la app dispara sobre la isla. */
object IslandActions {
    fun startOwnStopwatch() = OwnStopwatch.shared.start()
}
