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
}
