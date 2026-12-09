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
}
