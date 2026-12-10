package com.martos.island.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class TorchLookTest {
    @Test fun beam_grows_with_brightness() {
        assertEquals(0.35f, TorchLook.beam(0f), 0.001f)
        assertEquals(1f, TorchLook.beam(1f), 0.001f)
        assertEquals(0.675f, TorchLook.beam(0.5f), 0.001f)
    }

    @Test fun beam_never_leaves_its_range() {
        assertEquals(0.35f, TorchLook.beam(-3f), 0.001f)
        assertEquals(1f, TorchLook.beam(7f), 0.001f)
    }

    @Test fun brightness_from_touch_is_clamped() {
        assertEquals(0.05f, TorchLook.levelAt(-20f, 200f), 0.001f)
        assertEquals(1f, TorchLook.levelAt(260f, 200f), 0.001f)
        assertEquals(0.5f, TorchLook.levelAt(100f, 200f), 0.001f)
    }
}
