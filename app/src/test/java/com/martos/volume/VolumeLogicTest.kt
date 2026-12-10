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

    @Test fun window_for_side_styles_has_room_for_the_bar_the_menu_and_the_bounce() {
        val s = IslandSettings(volumeStyle = VolumeStyle.PILL, volumeLengthDp = 200)
        assertEquals(VolumeWindow(widthDp = 400, heightDp = 360, place = VolumeWindow.Place.SIDE), VolumeLogic.window(s))
    }

    @Test fun window_for_bottom_style_takes_the_whole_width() {
        val s = IslandSettings(volumeStyle = VolumeStyle.BOTTOM, volumeLengthDp = 200)
        assertEquals(VolumeWindow(widthDp = VolumeWindow.FULL, heightDp = 440, place = VolumeWindow.Place.BOTTOM), VolumeLogic.window(s))
    }

    @Test fun window_for_island_style_takes_the_whole_width_at_the_top() {
        val s = IslandSettings(volumeStyle = VolumeStyle.ISLAND, volumeLengthDp = 200)
        assertEquals(VolumeWindow(widthDp = VolumeWindow.FULL, heightDp = 480, place = VolumeWindow.Place.TOP), VolumeLogic.window(s))
    }

    @Test fun up_presses_reach_the_top_in_the_chosen_number_of_presses() {
        var i = 0
        repeat(10) { i = VolumeLogic.nextIndex(i, max = 25, dir = 1, presses = 10) }
        assertEquals(25, i)
        assertEquals(3, VolumeLogic.nextIndex(0, max = 25, dir = 1, presses = 10))
    }

    @Test fun down_presses_reach_zero_in_the_chosen_number_of_presses() {
        var i = 25
        repeat(10) { i = VolumeLogic.nextIndex(i, max = 25, dir = -1, presses = 10) }
        assertEquals(0, i)
    }

    @Test fun every_press_moves_at_least_one_step_and_stays_in_range() {
        assertEquals(8, VolumeLogic.nextIndex(7, max = 25, dir = 1, presses = 25))
        assertEquals(25, VolumeLogic.nextIndex(25, max = 25, dir = 1, presses = 10))
        assertEquals(0, VolumeLogic.nextIndex(0, max = 25, dir = -1, presses = 10))
        assertEquals(6, VolumeLogic.nextIndex(7, max = 25, dir = -1, presses = 40))
    }

    @Test fun default_is_fifteen_presses_from_silence_to_full() {
        assertEquals(15, IslandSettings().volumePresses)
    }

    @Test fun our_volume_keys_are_always_kept_from_android_even_at_the_top_or_bottom() {
        assertEquals(true, VolumeLogic.consumes(KeyEvent.KEYCODE_VOLUME_UP, enabled = true))
        assertEquals(false, VolumeLogic.consumes(KeyEvent.KEYCODE_VOLUME_DOWN, enabled = false))
        assertEquals(false, VolumeLogic.consumes(KeyEvent.KEYCODE_HOME, enabled = true))
    }

    @Test fun window_hugs_the_bar_and_menu_so_the_rest_of_the_screen_stays_touchable() {
        assertEquals(140 to 460, VolumeLogic.fit(contentW = 100, contentH = 420, margin = 20))
    }

    @Test fun window_keeps_its_size_while_nothing_is_measured() {
        assertEquals(null, VolumeLogic.fit(contentW = 0, contentH = 0, margin = 20))
    }

    @Test fun tapping_the_bar_puts_the_volume_where_you_tap() {
        assertEquals(75, VolumeLogic.percentAt(x = 20f, y = 50f, width = 40f, height = 200f, vertical = true))
        assertEquals(30, VolumeLogic.percentAt(x = 60f, y = 10f, width = 200f, height = 40f, vertical = false))
        assertEquals(100, VolumeLogic.percentAt(x = 0f, y = -5f, width = 40f, height = 200f, vertical = true))
        assertEquals(0, VolumeLogic.percentAt(x = 0f, y = 250f, width = 40f, height = 200f, vertical = true))
    }

    @Test fun a_tap_counts_on_the_real_track_not_on_the_number_or_the_icon() {
        // Pista de 200 px de alto que empieza 40 px más abajo que la pieza (encima va el número).
        assertEquals(50, VolumeLogic.percentInTrack(x = 10f, y = 140f, left = 0f, top = 40f, width = 20f, height = 200f, vertical = true))
        assertEquals(100, VolumeLogic.percentInTrack(x = 10f, y = 20f, left = 0f, top = 40f, width = 20f, height = 200f, vertical = true))
    }

    @Test fun the_island_skips_the_mode_change_martos_itself_just_made() {
        assertEquals(true, VolumeLogic.isOwnRingerEcho(nowMs = 10_500, ownChangeMs = 10_000))
        assertEquals(false, VolumeLogic.isOwnRingerEcho(nowMs = 13_000, ownChangeMs = 10_000))
        assertEquals(false, VolumeLogic.isOwnRingerEcho(nowMs = 10_500, ownChangeMs = 0))
    }

    @Test fun long_press_panel_lists_every_android_volume_in_order() {
        // El del asistente no sale: Android no deja a otras apps cambiarlo.
        assertEquals(listOf("Llamadas", "Tono", "Notificaciones", "Alarma"), VolumeLogic.STREAMS.map { it.label })
        assertEquals(listOf(0, 2, 5, 4), VolumeLogic.STREAMS.map { it.stream })
    }

    @Test fun percent_to_step_respects_the_minimum_of_each_volume() {
        assertEquals(1, VolumeLogic.index(0, min = 1, max = 7))
        assertEquals(15, VolumeLogic.index(100, min = 0, max = 15))
        assertEquals(8, VolumeLogic.index(50, min = 0, max = 15))
        assertEquals(0, VolumeLogic.index(-20, min = 0, max = 15))
        assertEquals(7, VolumeLogic.index(250, min = 1, max = 7))
    }

    @Test fun raising_notifications_or_ring_turns_sound_mode_on() {
        assertEquals(true, VolumeLogic.wakesSound(stream = 5, percent = 30, ringer = Ringer.SILENT))
        assertEquals(true, VolumeLogic.wakesSound(stream = 2, percent = 30, ringer = Ringer.VIBRATE))
        assertEquals(false, VolumeLogic.wakesSound(stream = 5, percent = 0, ringer = Ringer.SILENT))
        assertEquals(false, VolumeLogic.wakesSound(stream = 5, percent = 30, ringer = Ringer.SOUND))
        assertEquals(false, VolumeLogic.wakesSound(stream = 4, percent = 30, ringer = Ringer.SILENT))
    }

    @Test fun panel_grows_out_of_the_bar() {
        assertEquals(1f to 0.5f, VolumeLogic.panelOrigin(VolumeWindow.Place.SIDE, left = false))
        assertEquals(0f to 0.5f, VolumeLogic.panelOrigin(VolumeWindow.Place.SIDE, left = true))
        assertEquals(0.5f to 1f, VolumeLogic.panelOrigin(VolumeWindow.Place.BOTTOM, left = false))
        assertEquals(0.5f to 0f, VolumeLogic.panelOrigin(VolumeWindow.Place.TOP, left = false))
    }

    @Test fun ring_follows_the_circle() {
        // Anillo de 100x100: empieza abajo a la izquierda, sube por arriba y acaba abajo a la derecha.
        val c = 50f
        fun at(deg: Double, r: Float = 40f) = VolumeLogic.percentOnRing(
            c + r * kotlin.math.cos(Math.toRadians(deg)).toFloat(), c + r * kotlin.math.sin(Math.toRadians(deg)).toFloat(), 100f, 100f,
        )
        assertEquals(0, at(135.0))
        assertEquals(50, at(270.0))
        assertEquals(100, at(45.0))
        assertEquals(83, at(0.0))
        // El hueco de abajo: cada mitad va al extremo más cercano.
        assertEquals(100, at(80.0))
        assertEquals(0, at(100.0))
    }

    @Test fun silent_mode_undoes_the_do_not_disturb_android_turns_on() {
        // 1 = todo permitido, 2 = prioridad (No molestar).
        assertEquals(1, VolumeLogic.filterToRestore(before = 1, after = 2, granted = true))
        assertEquals(null, VolumeLogic.filterToRestore(before = 1, after = 1, granted = true))
        assertEquals(null, VolumeLogic.filterToRestore(before = 1, after = 2, granted = false))
        // Si ya tenías el No molestar puesto, se respeta.
        assertEquals(null, VolumeLogic.filterToRestore(before = 2, after = 2, granted = true))
    }

    @Test fun calls_and_voice_apps_move_the_call_volume_with_our_bar() {
        // Modos de AudioManager: 0 normal, 2 llamada, 3 comunicación (WhatsApp, grabadoras de voz…).
        assertEquals(3, VolumeLogic.mainStream(mode = 0))
        assertEquals(0, VolumeLogic.mainStream(mode = 2))
        assertEquals(0, VolumeLogic.mainStream(mode = 3))
        assertEquals(3, VolumeLogic.mainStream(mode = 1))
    }
}
