package com.martos.island.ui

import com.martos.island.model.IslandActivity
import org.junit.Assert.assertEquals
import org.junit.Test

class IslandFormatTest {
    @Test fun clock_short_and_long() {
        assertEquals("00:12", IslandFormat.clock(12_400, tenths = false))
        assertEquals("00:12,4", IslandFormat.clock(12_400, tenths = true))
        assertEquals("1:02:03", IslandFormat.clock(3_723_000, tenths = false))
    }

    @Test fun clock_never_negative() {
        assertEquals("00:00", IslandFormat.clock(-500, tenths = false))
    }

    @Test fun running_own_timer_adds_paused_time() {
        val t = IslandActivity.Timer("own_timer", 0, null, "Cronómetro", baseElapsed = 1_000, countDown = false, running = true, own = true, pausedElapsedMs = 5_000)
        assertEquals(7_000, IslandFormat.timerMillis(t, now = 3_000))
    }

    @Test fun paused_timer_shows_paused_time() {
        val t = IslandActivity.Timer("own_timer", 0, null, "Cronómetro", baseElapsed = 1_000, countDown = false, running = false, own = true, pausedElapsedMs = 5_000)
        assertEquals(5_000, IslandFormat.timerMillis(t, now = 99_000))
    }

    @Test fun countdown_timer_shows_remaining() {
        val t = IslandActivity.Timer("clock", 0, null, "Temporizador", baseElapsed = 60_000, countDown = true, running = true, own = false)
        assertEquals(15_000, IslandFormat.timerMillis(t, now = 45_000))
    }

    @Test fun media_position_advances_only_while_playing_and_clamps() {
        val m = IslandActivity.Media("media", updatedAt = 1_000, sourcePackage = null, title = "t", artist = null, art = null, isPlaying = true, positionMs = 10_000, durationMs = 12_000)
        assertEquals(11_000, IslandFormat.mediaPosition(m, now = 2_000))
        assertEquals(12_000, IslandFormat.mediaPosition(m, now = 99_000))
        assertEquals(10_000, IslandFormat.mediaPosition(m.copy(isPlaying = false), now = 99_000))
    }

    @Test fun timer_just_started_with_stale_clock_is_zero_not_negative() {
        val t = IslandActivity.Timer("own_timer", 0, null, "Cronómetro", baseElapsed = 10_000, countDown = false, running = true, own = true)
        assertEquals(0L, IslandFormat.timerMillis(t, now = 9_800))
    }

    @Test fun finished_countdown_is_zero_not_negative() {
        val t = IslandActivity.Timer("clock", 0, null, "Temporizador", baseElapsed = 10_000, countDown = true, running = true, own = false)
        assertEquals(0L, IslandFormat.timerMillis(t, now = 12_000))
    }
}
