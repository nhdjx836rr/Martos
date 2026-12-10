package com.martos.island.ui

import com.martos.island.model.ChargeEvent
import com.martos.island.model.IslandActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChargeTraceTest {
    private fun charging(event: ChargeEvent?, at: Long = 7) =
        IslandActivity.Charging("battery", at, null, percent = 40, charging = true, minutesToFull = 60, event = event)

    @Test fun line_draws_around_the_pill_first() {
        assertEquals(0f, ChargeTrace.at(0f).around, 0.001f)
        assertEquals(1f, ChargeTrace.at(ChargeTrace.AROUND_END).around, 0.001f)
        assertEquals(1f, ChargeTrace.at(0f).alpha, 0.001f)
        assertEquals(0f, ChargeTrace.at(0f).inset, 0.001f)
    }

    @Test fun then_sinks_into_the_pill_and_disappears() {
        val mid = ChargeTrace.at((ChargeTrace.AROUND_END + 1f) / 2)
        assertTrue(mid.inset > 0f && mid.inset < 1f)
        assertTrue(mid.alpha > 0f && mid.alpha < 1f)
        assertEquals(0f, ChargeTrace.at(1f).alpha, 0.001f)
        assertEquals(1f, ChargeTrace.at(1f).inset, 0.001f)
    }

    @Test fun only_plugging_in_starts_it() {
        assertEquals(7L, ChargeTrace.keyFor(charging(ChargeEvent.PLUGGED)))
        assertNull(ChargeTrace.keyFor(charging(null)))
        assertNull(ChargeTrace.keyFor(charging(ChargeEvent.UNPLUGGED)))
        assertNull(ChargeTrace.keyFor(null))
    }
}
