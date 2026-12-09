package com.martos.island

import com.martos.settings.IslandSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IslandVisibilityTest {
    @Test fun enabled_island_is_never_hidden_even_with_fullscreen_setting_on() {
        assertNull(IslandVisibility.hiddenReason(IslandSettings(enabled = true, hideInFullscreen = true)))
    }

    @Test fun disabled_island_is_hidden() {
        assertEquals("desactivada en la app", IslandVisibility.hiddenReason(IslandSettings(enabled = false)))
    }
}
