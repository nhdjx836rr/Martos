package com.martos.island.ui

import com.martos.island.model.IslandActivity
import com.martos.island.model.IslandState
import org.junit.Assert.assertEquals
import org.junit.Test

class IslandUiStateTest {
    private var t = 0L
    private val ui = IslandUiState { t }
    private val media = IslandActivity.Media("media", 0, null, "Canción", null, null, true, 0, 1000)
    private val call = IslandActivity.Call("call", 0, null, "Contacto", null)

    @Test fun idle_when_no_activity() {
        ui.onState(IslandState(null, null))
        assertEquals(Mode.IDLE, ui.mode.value)
    }

    @Test fun tap_expands_then_collapses() {
        ui.onState(IslandState(media, null))
        assertEquals(Mode.COMPACT, ui.mode.value)
        ui.onTap(); assertEquals(Mode.EXPANDED, ui.mode.value)
        ui.onTap(); assertEquals(Mode.COMPACT, ui.mode.value)
    }

    @Test fun opening_an_app_collapses_the_island() {
        ui.onState(IslandState(media, null)); ui.onTap()
        ui.onOpenedApp()
        assertEquals(Mode.COMPACT, ui.mode.value)
    }

    @Test fun auto_collapses_after_timeout() {
        ui.onState(IslandState(media, null)); ui.onTap()
        t = 4001
        ui.tick(4000)
        assertEquals(Mode.COMPACT, ui.mode.value)
    }

    @Test fun interaction_resets_timeout() {
        ui.onState(IslandState(media, null)); ui.onTap()
        t = 3000; ui.onInteraction()
        t = 5000; ui.tick(4000)
        assertEquals(Mode.EXPANDED, ui.mode.value)
    }

    @Test fun losing_primary_while_expanded_goes_compact_or_idle() {
        ui.onState(IslandState(call, media)); ui.onTap()
        ui.onState(IslandState(media, null))
        assertEquals(Mode.COMPACT, ui.mode.value)
        ui.onTap()
        ui.onState(IslandState(null, null))
        assertEquals(Mode.IDLE, ui.mode.value)
    }

    @Test fun tap_when_idle_stays_idle() {
        ui.onTap()
        assertEquals(Mode.IDLE, ui.mode.value)
    }

    @Test fun urgent_activity_arrives_expanded() {
        ui.onState(IslandState(media, null))
        ui.onState(IslandState(call, media))
        assertEquals(Mode.EXPANDED, ui.mode.value)
    }

    @Test fun same_primary_updating_keeps_mode() {
        ui.onState(IslandState(media, null)); ui.onTap()
        ui.onState(IslandState(media.copy(positionMs = 500), null))
        assertEquals(Mode.EXPANDED, ui.mode.value)
    }

    @Test fun tap_outside_collapses_an_open_island() {
        ui.onState(IslandState(media, null)); ui.onTap()
        ui.onOutsideTap()
        assertEquals(Mode.COMPACT, ui.mode.value)
    }

    @Test fun tap_outside_leaves_a_compact_island_alone() {
        ui.onState(IslandState(media, null))
        ui.onOutsideTap()
        assertEquals(Mode.COMPACT, ui.mode.value)
    }
}
