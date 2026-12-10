package com.martos.volume

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeMotionTest {
    @Test fun hides_at_the_same_pace_it_shows() {
        // Entrar con el muelle tarda unos 400 ms: salir, lo mismo (no de golpe).
        assertTrue(VolumeMotion.HIDE_MS in 380..480)
    }

    @Test fun fades_only_at_the_end_of_the_way_out() {
        assertTrue(VolumeMotion.HIDE_FADE_DELAY_MS + VolumeMotion.HIDE_FADE_MS >= VolumeMotion.HIDE_MS)
    }

    @Test fun window_is_resized_only_after_it_is_fully_gone() {
        assertTrue(VolumeMotion.RESIZE_AFTER_HIDE_MS > VolumeMotion.HIDE_MS + 100)
    }
}
