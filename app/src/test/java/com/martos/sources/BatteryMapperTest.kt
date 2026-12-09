package com.martos.sources

import com.martos.island.model.ChargeEvent
import com.martos.island.model.IslandActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryMapperTest {
    private fun charging(u: BatteryUpdate) = u.publish.filterIsInstance<IslandActivity.Charging>()

    @Test fun battery_plug_in_emits_plugged_event_and_charging() {
        val u = BatteryMapper.map(BatterySnapshot(50, false), BatterySnapshot(50, true), minutesToFull = 42, now = 1_000)
        val c = charging(u).single { it.key == "charging" }
        assertEquals(null, c.event)
        assertEquals(42, c.minutesToFull)
        assertEquals(null, c.expiresAt)
        // El aviso de "enchufado" es un evento corto, para que se vea aunque suene música.
        val e = charging(u).single { it.key == "charge_event" }
        assertEquals(ChargeEvent.PLUGGED, e.event)
        assertEquals(4_000L, e.expiresAt)
    }

    @Test fun battery_unplug_emits_unplugged_and_no_charging() {
        val u = BatteryMapper.map(BatterySnapshot(80, true), BatterySnapshot(80, false), null, now = 1_000)
        assertTrue("charging" in u.remove)
        val e = charging(u).single()
        assertEquals("charge_event", e.key)
        assertEquals(ChargeEvent.UNPLUGGED, e.event)
        assertEquals(4_000L, e.expiresAt)
    }

    @Test fun battery_crossing_15_down_emits_low_once() {
        val low = BatteryMapper.map(BatterySnapshot(16, false), BatterySnapshot(15, false), null, now = 0)
        assertEquals(ChargeEvent.LOW, charging(low).single().event)
        val again = BatteryMapper.map(BatterySnapshot(15, false), BatterySnapshot(14, false), null, now = 0)
        assertTrue(again.publish.isEmpty())
    }

    @Test fun battery_steady_charging_updates_percent() {
        val c = charging(BatteryMapper.map(BatterySnapshot(50, true), BatterySnapshot(51, true), 30, now = 0)).single()
        assertEquals(51, c.percent)
        assertEquals(null, c.event)
    }

    @Test fun battery_first_reading_while_charging_shows_charging_without_event() {
        val c = charging(BatteryMapper.map(null, BatterySnapshot(70, true), null, now = 0)).single()
        assertEquals(null, c.event)
    }
}
