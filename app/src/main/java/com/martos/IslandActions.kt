package com.martos

import com.martos.island.IslandRepository
import com.martos.island.model.IslandActivity
import com.martos.sources.OwnStopwatch

/** Acciones que la app dispara sobre la isla. */
object IslandActions {
    fun startOwnStopwatch() = OwnStopwatch.shared.start()

    /** Muestra un aviso de prueba 5 s, sin depender de ninguna otra app. */
    fun testIsland() {
        val now = System.currentTimeMillis()
        IslandRepository.shared.upsert(
            IslandActivity.Notification(
                key = "notif", updatedAt = now, expiresAt = now + 5_000, sourcePackage = null,
                appName = "Martos", title = "La isla funciona", text = "Esto es una prueba", onOpen = null,
            )
        )
    }
}
