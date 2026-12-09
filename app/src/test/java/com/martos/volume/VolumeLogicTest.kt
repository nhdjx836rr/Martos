package com.martos.volume

import android.view.KeyEvent
import com.martos.settings.IslandSettings
import com.martos.settings.VolumeStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class VolumeLogicTest {
    @Test fun volume_keys_are_taken_only_when_our_bar_is_on() {
        assertEquals(1, VolumeLogic.direction(KeyEvent.KEYCODE_VOLUME_UP, enabled = true))
        assertEquals(-1, VolumeLogic.direction(KeyEvent.KEYCODE_VOLUME_DOWN, enabled = true))
        assertEquals(null, VolumeLogic.direction(KeyEvent.KEYCODE_VOLUME_UP, enabled = false))
        assertEquals(null, VolumeLogic.direction(KeyEvent.KEYCODE_POWER, enabled = true))
    }

    @Test fun percent_of_the_stream() {
        assertEquals(28, VolumeLogic.percent(7, 25))
        assertEquals(100, VolumeLogic.percent(25, 25))
        assertEquals(0, VolumeLogic.percent(3, 0))
    }

    @Test fun bar_is_on_by_default_as_a_side_pill() {
        val s = IslandSettings()
        assertEquals(true, s.volumeEnabled)
        assertEquals(VolumeStyle.PILL, s.volumeStyle)
    }

    @Test fun window_for_side_styles_has_room_for_the_bar_and_the_menu() {
        val s = IslandSettings(volumeStyle = VolumeStyle.PILL, volumeLengthDp = 200)
        assertEquals(VolumeWindow(widthDp = 190, heightDp = 340, place = VolumeWindow.Place.SIDE), VolumeLogic.window(s))
    }

    @Test fun window_for_bottom_style_sits_at_the_bottom_with_menu_above() {
        val s = IslandSettings(volumeStyle = VolumeStyle.BOTTOM, volumeLengthDp = 200)
        assertEquals(VolumeWindow(widthDp = 290, heightDp = 150, place = VolumeWindow.Place.BOTTOM), VolumeLogic.window(s))
    }

    @Test fun window_for_island_style_sits_on_the_camera_with_menu_below() {
        val s = IslandSettings(volumeStyle = VolumeStyle.ISLAND, volumeLengthDp = 200)
        assertEquals(VolumeWindow(widthDp = 250, heightDp = 160, place = VolumeWindow.Place.TOP), VolumeLogic.window(s))
    }
}
