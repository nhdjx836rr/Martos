package com.martos.sources

import com.martos.island.IslandRepository
import com.martos.island.model.ActionIcon
import com.martos.island.model.IslandActivity
import com.martos.island.ui.IslandFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OwnStopwatchTest {
    private var t = 1_000L
    private val repo = IslandRepository { t }
    private val sw = OwnStopwatch(repo) { t }
    private fun timer() = repo.get("own_timer") as IslandActivity.Timer?

    @Test fun stopwatch_start_publishes_running_timer() {
        sw.start()
        val tm = timer()!!
        assertEquals(true, tm.running)
        assertEquals(true, tm.own)
        assertEquals(listOf(ActionIcon.RESET, ActionIcon.STOP), tm.actions.map { it.icon })
        t = 4_000
        assertEquals(3_000L, IslandFormat.timerMillis(tm, t))
    }

    @Test fun stopwatch_pause_keeps_elapsed() {
        sw.start(); t = 6_000; sw.pause()
        val tm = timer()!!
        assertEquals(false, tm.running)
        assertEquals(5_000L, IslandFormat.timerMillis(tm, 99_000))
        assertEquals(ActionIcon.START, tm.actions[1].icon)
        t = 10_000; sw.start(); t = 12_000
        assertEquals(7_000L, IslandFormat.timerMillis(timer()!!, t))
    }

    @Test fun stopwatch_reset_removes() {
        sw.start(); sw.reset()
        assertNull(timer())
        assertEquals(false, sw.running)
    }

    @Test fun stopwatch_actions_drive_it() {
        sw.start()
        timer()!!.actions.first { it.icon == ActionIcon.STOP }.run()
        assertEquals(false, sw.running)
    }
}
