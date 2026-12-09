package com.martos.island.ui

import com.martos.island.model.IslandActivity
import com.martos.island.model.SystemType
import org.junit.Assert.assertEquals
import org.junit.Test

class CompactTextTest {
    @Test fun percentages_can_be_hidden_everywhere() {
        val torch = IslandActivity.SystemState(key = "t", updatedAt = 0, sourcePackage = "x", type = SystemType.FLASHLIGHT, label = "Linterna", level = 0.5f)
        assertEquals("50%", compactText(torch, 0))
        assertEquals("", compactText(torch, 0, showPercent = false))
    }

    private fun sys(type: SystemType, label: String) = IslandActivity.SystemState(key = "s", updatedAt = 0, sourcePackage = null, type = type, label = label)

    @Test fun ringer_and_headphones_use_short_words_that_fit_beside_the_camera() {
        assertEquals("Vibrar", compactText(sys(SystemType.VIBRATE, "Vibración"), 0))
        assertEquals("Silencio", compactText(sys(SystemType.SILENT, "Silencio"), 0))
        assertEquals("Cascos", compactText(sys(SystemType.HEADPHONES, "Pixel Buds Pro 2"), 0))
    }
}
