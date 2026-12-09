package com.martos.sources

import com.martos.island.IslandRepository
import com.martos.island.model.ActionIcon
import com.martos.island.model.IslandAction
import com.martos.island.model.IslandActivity

/** Cronómetro propio de Martos, controlable desde la isla y desde la app. */
class OwnStopwatch(private val repo: IslandRepository, private val clock: () -> Long) {
    var running = false
        private set
    private var startedAt = 0L
    private var accumulated = 0L
    private var active = false

    @Synchronized fun start() {
        if (running) return
        startedAt = clock(); running = true; active = true
        publish()
    }

    @Synchronized fun pause() {
        if (!running) return
        accumulated += clock() - startedAt
        running = false
        publish()
    }

    @Synchronized fun reset() {
        running = false; active = false; accumulated = 0
        repo.remove(KEY)
    }

    private fun publish() {
        if (!active) return
        repo.upsert(
            IslandActivity.Timer(
                key = KEY, updatedAt = clock(), sourcePackage = null, label = "Cronómetro",
                baseElapsed = startedAt, countDown = false, running = running, own = true, pausedElapsedMs = accumulated,
                actions = listOf(
                    IslandAction("Reiniciar", ActionIcon.RESET) { reset() },
                    if (running) IslandAction("Pausar", ActionIcon.STOP) { pause() } else IslandAction("Seguir", ActionIcon.START) { start() },
                ),
            )
        )
    }

    companion object {
        const val KEY = "own_timer"
        val shared: OwnStopwatch by lazy { OwnStopwatch(IslandRepository.shared, System::currentTimeMillis) }
    }
}
