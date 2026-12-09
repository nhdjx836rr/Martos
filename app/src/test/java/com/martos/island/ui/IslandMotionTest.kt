package com.martos.island.ui

import androidx.compose.animation.core.SpringSpec
import com.martos.settings.AnimStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IslandMotionTest {
    @Test fun there_are_six_styles_to_choose() {
        assertEquals(listOf("Resorte", "Suave", "Rápida", "Elástica", "Lenta", "Gelatina"), AnimStyle.entries.map { it.label })
    }

    @Test fun elastic_bounces_more_than_spring() {
        val elastic = animationSpecFor<Float>(AnimStyle.ELASTIC, 1f) as SpringSpec<Float>
        val spring = animationSpecFor<Float>(AnimStyle.SPRING, 1f) as SpringSpec<Float>
        assertTrue(elastic.dampingRatio < spring.dampingRatio)
    }

    @Test fun only_jelly_squishes_on_open_and_close() {
        assertEquals(listOf(AnimStyle.JELLY), AnimStyle.entries.filter { squishesOnResize(it) })
    }

    @Test fun closing_glides_to_its_place_without_bouncing_in_every_style() {
        AnimStyle.entries.forEach { st ->
            val spec = closeSpecFor<Float>(st, 1f)
            if (spec is SpringSpec<Float>) assertTrue("$st rebota al cerrar", spec.dampingRatio >= 1f)
        }
    }

    @Test fun closing_is_not_slower_than_opening() {
        val open = animationSpecFor<Float>(AnimStyle.SPRING, 1f) as SpringSpec<Float>
        val close = closeSpecFor<Float>(AnimStyle.SPRING, 1f) as SpringSpec<Float>
        assertTrue(close.stiffness >= open.stiffness)
    }

    @Test fun jelly_squishes_only_when_opening_so_closing_stays_smooth() {
        assertTrue(squishesOnResize(AnimStyle.JELLY, opening = true))
        assertEquals(false, squishesOnResize(AnimStyle.JELLY, opening = false))
    }
}
