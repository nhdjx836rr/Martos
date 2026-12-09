package com.martos.island.ui

import com.martos.island.model.IslandActivity

object IslandFormat {
    fun clock(ms: Long, tenths: Boolean): String {
        val v = ms.coerceAtLeast(0)
        val h = v / 3_600_000
        val m = (v / 60_000) % 60
        val s = (v / 1000) % 60
        val base = if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
        return if (tenths && h == 0L) "$base,${(v / 100) % 10}" else base
    }

    /** Nunca negativo: justo al arrancar el reloj de la isla puede ir unos ms por detrás. */
    fun timerMillis(t: IslandActivity.Timer, now: Long): Long = when {
        t.countDown && !t.running -> t.pausedElapsedMs
        t.countDown -> t.baseElapsed - now
        t.running -> t.pausedElapsedMs + (now - t.baseElapsed)
        else -> t.pausedElapsedMs
    }.coerceAtLeast(0)

    fun mediaPosition(m: IslandActivity.Media, now: Long): Long {
        val p = if (m.isPlaying) m.positionMs + (now - m.updatedAt) else m.positionMs
        return if (m.durationMs > 0) p.coerceIn(0, m.durationMs) else p.coerceAtLeast(0)
    }
}
