package com.martos.island.ui

import androidx.compose.animation.core.SpringSpec
import com.martos.settings.AnimStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class IslandMotionTest {
    @Test fun growing_keeps_the_bounce() {
        val s = dimSpecFor<Float>(AnimStyle.SPRING, 1f, shrinking = false) as SpringSpec<Float>
        assertEquals(0.62f, s.dampingRatio)
    }

    @Test fun shrinking_never_overshoots_so_the_camera_stays_covered() {
        val spring = dimSpecFor<Float>(AnimStyle.SPRING, 1f, shrinking = true) as SpringSpec<Float>
        assertEquals(1f, spring.dampingRatio)
        val snappy = dimSpecFor<Float>(AnimStyle.SNAPPY, 1f, shrinking = true) as SpringSpec<Float>
        assertEquals(1f, snappy.dampingRatio)
    }
}
