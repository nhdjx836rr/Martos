package com.martos.volume

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeMotionTest {
    @Test fun hides_as_fast_as_it_shows() {
        assertEquals(VolumeMotion.SHOW_STIFFNESS, VolumeMotion.HIDE_STIFFNESS, 0f)
    }

    @Test fun fades_only_at_the_end_of_the_way_out() {
        assertTrue(VolumeMotion.HIDE_FADE_DELAY_MS + VolumeMotion.HIDE_FADE_MS >= VolumeMotion.HIDE_MS)
    }

    @Test fun window_is_resized_only_after_it_is_fully_gone() {
        assertTrue(VolumeMotion.RESIZE_AFTER_HIDE_MS > VolumeMotion.HIDE_MS + 100)
    }
}
