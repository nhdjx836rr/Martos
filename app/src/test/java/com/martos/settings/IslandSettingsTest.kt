package com.martos.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class IslandSettingsTest {
    @Test fun settings_defaults_are_within_range() {
        val d = IslandSettings()
        assertEquals(d, d.clamped())
        assertEquals(84, d.widthDp)
        assertEquals(30, d.heightDp)
    }

    @Test fun settings_out_of_range_values_are_clamped() {
        val c = IslandSettings(widthDp = 9999, heightDp = 1, alpha = 0f, collapseAfterMs = 0, cornerPercent = -5, animSpeed = 9f).clamped()
        assertEquals(140, c.widthDp)
        assertEquals(24, c.heightDp)
        assertEquals(0.2f, c.alpha)
        assertEquals(1000L, c.collapseAfterMs)
        assertEquals(0, c.cornerPercent)
        assertEquals(2f, c.animSpeed)
    }

    @Test fun compact_width_never_exceeds_safe_zone() {
        assertEquals(148, IslandSettings(widthDp = 84).compactWidthDp())
        assertEquals(132, IslandSettings(widthDp = 60).compactWidthDp())
        assertEquals(IslandSettings.SAFE_ZONE_DP, IslandSettings(widthDp = 140).compactWidthDp())
    }

    @Test fun settings_nan_values_fall_back_to_defaults() {
        val c = IslandSettings(alpha = Float.NaN, animSpeed = Float.NaN).clamped()
        assertEquals(1f, c.alpha)
        assertEquals(1f, c.animSpeed)
    }

    @Test fun always_visible_is_on_by_default() {
        assertEquals(true, IslandSettings().alwaysVisible)
    }


    @Test fun music_symbol_is_white_by_default_and_the_old_purple_can_still_be_chosen() {
        org.junit.Assert.assertEquals(0xFFFFFFFF, IslandSettings().mediaColorArgb)
        org.junit.Assert.assertEquals(true, IslandSettings.MEDIA_COLORS.any { it.second == 0xFFA99CFF })
    }

    @Test fun top_bar_defaults() {
        val d = IslandSettings()
        assertEquals(true, d.barEnabled)
        assertEquals(0xFF000000, d.barColorArgb)
        assertEquals(4, d.barMaxNotifIcons)
        assertEquals(true, d.hideHeadsUp)
        assertEquals(true, d.barPills)
        assertEquals(8, d.barSidePaddingDp)
    }

    @Test fun top_bar_values_are_clamped() {
        val c = IslandSettings(barTextSp = 99, barMaxNotifIcons = -3, barSidePaddingDp = 100).clamped()
        assertEquals(18, c.barTextSp)
        assertEquals(0, c.barMaxNotifIcons)
        assertEquals(32, c.barSidePaddingDp)
    }

    @Test fun home_defaults() {
        val d = IslandSettings()
        assertEquals(60, d.homeIconSizeDp)
        assertEquals(null, d.homeLayout)
        assertEquals(HomeIconStyle.ORIGINAL, d.homeIconStyle)
        assertEquals(HomeMotion.BOUNCY, d.homeMotion)
        assertEquals(HomeDockStyle.LIQUID, d.homeCardStyle)
        assertEquals("", d.homeRenames)
        assertEquals(true, d.barCover)
        assertEquals(HomeIconShape.SQUIRCLE, d.homeIconShape)
        assertEquals(4, d.homeColumns)
        assertEquals(null, d.homeDock)
        assertEquals("", d.homePinned)
    }

    @Test fun home_values_are_clamped() {
        val c = IslandSettings(homeIconSizeDp = 200, homeColumns = 1).clamped()
        assertEquals(76, c.homeIconSizeDp)
        assertEquals(3, c.homeColumns)
    }
}
