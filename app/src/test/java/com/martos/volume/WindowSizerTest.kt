package com.martos.volume

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WindowSizerTest {
    @Test fun hidden_bar_resizes_right_away() {
        val s = WindowSizer()
        assertEquals(100 to 300, s.onContent(100 to 300, visible = false))
    }

    @Test fun never_resizes_while_the_bar_is_on_screen() {
        val s = WindowSizer()
        assertNull(s.onContent(100 to 300, visible = true))
    }

    @Test fun pending_size_is_applied_once_hidden() {
        val s = WindowSizer()
        s.onContent(100 to 300, visible = true)
        assertEquals(100 to 300, s.onHidden())
        assertNull(s.onHidden())
    }

    @Test fun same_size_is_not_applied_twice() {
        val s = WindowSizer()
        s.onContent(100 to 300, visible = false)
        assertNull(s.onContent(100 to 300, visible = false))
        assertNull(s.onContent(100 to 300, visible = true)); assertNull(s.onHidden())
    }

    @Test fun no_measure_changes_nothing() {
        val s = WindowSizer()
        assertNull(s.onContent(null, visible = false))
    }

    @Test fun same_window_kind_keeps_fitted_size() {
        val s = WindowSizer()
        val w = VolumeWindow(330, 360, VolumeWindow.Place.SIDE)
        assertEquals(true, s.onWindow(w, left = false))
        s.onContent(100 to 300, visible = false)
        assertEquals(false, s.onWindow(w, left = false))
        assertEquals(true, s.onWindow(w, left = true))
    }

    @Test fun switching_style_forgets_the_old_style_size() {
        val s = WindowSizer()
        s.onWindow(VolumeWindow(400, 360, VolumeWindow.Place.SIDE), left = false)
        s.onContent(100 to 300, visible = false)
        s.onWindow(VolumeWindow(VolumeWindow.FULL, 480, VolumeWindow.Place.TOP), left = false)
        // La medida de la tarjeta no vale para la isla: se espera a medir la isla.
        assertNull(s.onHidden())
        assertEquals(900 to 600, s.onContent(900 to 600, visible = false))
    }
}
