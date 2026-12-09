package com.martos.sources

import com.martos.island.model.ActionIcon
import com.martos.island.model.IslandAction
import com.martos.island.model.IslandActivity

data class MediaControls(val play: () -> Unit, val pause: () -> Unit, val prev: () -> Unit, val next: () -> Unit)

/** Convierte el estado de una sesión de música en la actividad de la isla. */
object MediaMapper {
    // Valores de android.media.session.PlaybackState, copiados para no depender de Android en los tests.
    const val STATE_PAUSED = 2
    const val STATE_PLAYING = 3
    private val PLAYING = setOf(STATE_PLAYING, 4, 5, 6, 10, 11) // reproduciendo, avance, retroceso, cargando, saltando
    private val PAUSED = setOf(STATE_PAUSED)

    fun toActivity(
        pkg: String, title: String?, artist: String?, art: Any?, playbackState: Int,
        positionMs: Long, durationMs: Long, controls: MediaControls, now: Long,
        onOpen: (() -> Unit)? = null,
    ): IslandActivity? {
        if (title.isNullOrBlank()) return null
        val playing = playbackState in PLAYING
        if (!playing && playbackState !in PAUSED) return null
        return IslandActivity.Media(
            key = "media", updatedAt = now, sourcePackage = pkg,
            title = title, artist = artist, art = art, isPlaying = playing,
            positionMs = positionMs, durationMs = durationMs, onOpen = onOpen,
            actions = listOf(
                IslandAction("Anterior", ActionIcon.PREV, controls.prev),
                if (playing) IslandAction("Pausar", ActionIcon.PAUSE, controls.pause) else IslandAction("Reproducir", ActionIcon.PLAY, controls.play),
                IslandAction("Siguiente", ActionIcon.NEXT, controls.next),
            ),
        )
    }
}
