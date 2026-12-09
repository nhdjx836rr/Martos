package com.martos.sources

import org.junit.Assert.assertEquals
import org.junit.Test

class TorchLevelsTest {
    @Test fun full_slider_is_max_level() { assertEquals(5, TorchLevels.toLevel(1f, max = 5)) }
    @Test fun empty_slider_is_still_on_at_level_1() { assertEquals(1, TorchLevels.toLevel(0f, max = 5)) }
    @Test fun middle_rounds() { assertEquals(3, TorchLevels.toLevel(0.5f, max = 5)) }
    @Test fun level_back_to_slider() { assertEquals(0.5f, TorchLevels.toFraction(3, max = 5)) }
    @Test fun single_level_torch_is_full() { assertEquals(1f, TorchLevels.toFraction(1, max = 1)) }
}
