package com.martos.island.ui

import com.martos.island.model.IslandActivity
import com.martos.settings.IslandSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class IslandGeometryTest {
    private val media = IslandActivity.Media("media", 0, null, "t", null, null, true, 0, 1)
    private val s = IslandSettings()

    @Test fun compact_music_has_compact_width_and_idle_height() {
        assertEquals(s.compactWidthDp() to s.heightDp, IslandGeometry.size(Mode.COMPACT, media, s, screenWidthDp = 412))
    }

    @Test fun expanded_music_fills_the_width_and_is_210_tall_for_the_big_buttons() {
        assertEquals(382 to 210, IslandGeometry.size(Mode.EXPANDED, media, s, screenWidthDp = 412))
    }

    @Test fun idle_is_the_resting_pill() {
        assertEquals(s.widthDp to s.heightDp, IslandGeometry.size(Mode.IDLE, null, s, screenWidthDp = 412))
    }

    @Test fun bounce_floor_is_a_circle_as_tall_as_the_island_so_the_camera_stays_covered() {
        assertEquals(s.heightDp to s.heightDp, IslandGeometry.floor(s))
    }

    @Test fun not_always_visible_hides_the_resting_pill_into_the_camera() {
        val off = s.copy(alwaysVisible = false)
        assertEquals(IslandGeometry.floor(off), IslandGeometry.size(Mode.IDLE, null, off, screenWidthDp = 412))
        assertEquals(true, IslandGeometry.hiddenAtRest(off, Mode.IDLE))
        assertEquals(false, IslandGeometry.hiddenAtRest(off, Mode.COMPACT))
        assertEquals(false, IslandGeometry.hiddenAtRest(s, Mode.IDLE))
    }


    @Test fun corner_bounce_below_zero_is_clamped_because_negative_corners_crash() {
        assertEquals(0f, IslandGeometry.corner(-3.2f))
        assertEquals(15f, IslandGeometry.corner(15f))
    }

    @Test fun compact_sides_leave_the_camera_free() {
        // 148 de ancho − 2×9 de margen − 30 de cámara = 100 → 50 por lado.
        assertEquals(50, IslandGeometry.compactSideDp(s))
    }


    @Test fun the_open_island_hides_the_side_bubble_so_it_stays_centred() {
        assertEquals(false, IslandGeometry.showsBubble(Mode.EXPANDED, hasSecondary = true))
        assertEquals(true, IslandGeometry.showsBubble(Mode.COMPACT, hasSecondary = true))
        assertEquals(false, IslandGeometry.showsBubble(Mode.COMPACT, hasSecondary = false))
    }

    @Test fun switching_activity_squashes_only_a_little_so_the_camera_never_peeks() {
        assert(IslandGeometry.SWAP_SQUASH >= 0.94f) { "squash ${IslandGeometry.SWAP_SQUASH}" }
        assert(IslandGeometry.SWAP_STRETCH <= 1.05f) { "stretch ${IslandGeometry.SWAP_STRETCH}" }
    }

    @Test fun the_side_bubble_is_small_and_close_so_it_does_not_cover_the_wifi_icon() {
        assertEquals(27, IslandGeometry.bubbleDp(38)) // antes 38: tapaba el wifi
        assertEquals(21, IslandGeometry.bubbleDp(30))
        assertEquals(20, IslandGeometry.bubbleDp(24)) // nunca tan pequeña que no se pueda tocar
        assertEquals(4, IslandGeometry.BUBBLE_GAP_DP)
    }

    @Test fun bubble_waits_until_the_closing_island_leaves_room_for_it() {
        // Isla casi a todo el ancho (cerrándose): la burbuja no cabe y apretaría la isla.
        assertEquals(false, IslandGeometry.bubbleFits(currentWidthDp = 380f, islandHeightDp = 37, availableWidthDp = 411))
        // Ya cerrada: cabe de sobra.
        assertEquals(true, IslandGeometry.bubbleFits(currentWidthDp = 132f, islandHeightDp = 37, availableWidthDp = 411))
    }
}
