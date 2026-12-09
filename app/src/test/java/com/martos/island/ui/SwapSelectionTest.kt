package com.martos.island.ui

import com.martos.island.model.IslandActivity
import com.martos.island.model.IslandState
import org.junit.Assert.assertEquals
import org.junit.Test

class SwapSelectionTest {
    private val media = IslandActivity.Media("media", 0, null, "t", null, null, true, 0, 1)
    private val charge = IslandActivity.Charging("charging", 0, null, 50, true, null, null)
    private val call = IslandActivity.Call("call", 0, null, "Contacto", null)

    @Test fun no_choice_shows_state_as_is() {
        assertEquals(IslandState(media, charge), SwapSelection.shown(IslandState(media, charge), chosenKey = null))
    }

    @Test fun choosing_secondary_swaps() {
        assertEquals(IslandState(charge, media), SwapSelection.shown(IslandState(media, charge), chosenKey = "charging"))
    }

    @Test fun incoming_call_after_swap_is_not_pushed_into_bubble() {
        assertEquals(IslandState(call, media), SwapSelection.shown(IslandState(call, media), chosenKey = "charging"))
    }
}
