package com.martos.island.ui

import com.martos.island.model.IslandActivity
import com.martos.island.model.IslandState
import org.junit.Assert.assertEquals
import org.junit.Test

class SwapSelectionTest {
    private val media = IslandActivity.Media("media", 0, null, "t", null, null, true, 0, 1)
    private val charge = IslandActivity.Charging("charging", 0, null, 50, true, null, null)
    private val call = IslandActivity.Call("call", 0, null, "Contacto", null)
    private val timer = IslandActivity.Timer("timer", 0, null, "Cronómetro", 0L, false, true, true)

    private val three = IslandState(media, charge, listOf(timer))

    @Test fun no_choice_shows_state_as_is() {
        assertEquals(IslandState(media, charge), SwapSelection.shown(IslandState(media, charge), choice = null))
    }

    @Test fun choosing_secondary_swaps() {
        assertEquals(IslandState(charge, media), SwapSelection.shown(IslandState(media, charge), SwapSelection.Choice("media", "charging")))
    }

    @Test fun incoming_call_after_swap_is_not_pushed_into_bubble() {
        assertEquals(IslandState(call, media), SwapSelection.shown(IslandState(call, media), SwapSelection.Choice("media", "charging")))
    }

    @Test fun choice_is_forgotten_when_something_new_takes_the_island() {
        val withCall = IslandState(call, media, listOf(charge))
        assertEquals(withCall, SwapSelection.shown(withCall, SwapSelection.Choice("media", "charging")))
    }

    @Test fun roulette_goes_round_every_activity_and_back() {
        var choice: SwapSelection.Choice? = null
        val seen = mutableListOf<String>()
        repeat(4) {
            val s = SwapSelection.shown(three, choice)
            seen += s.primary!!.key
            choice = SwapSelection.next(three, s)
        }
        assertEquals(listOf("media", "charging", "timer", "media"), seen)
    }

    @Test fun bubble_always_shows_the_one_that_comes_next() {
        val s = SwapSelection.shown(three, SwapSelection.Choice("media", "charging"))
        assertEquals("timer", s.secondary?.key)
        assertEquals(listOf("media"), s.more.map { it.key })
    }
}
