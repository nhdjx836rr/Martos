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

    @Test fun hidden_in_landscape() {
        assertEquals("móvil en horizontal", IslandVisibility.hiddenReason(IslandSettings(enabled = true), landscape = true))
    }

    @Test fun shown_again_in_portrait() {
        assertNull(IslandVisibility.hiddenReason(IslandSettings(enabled = true), landscape = false))
    }
}
