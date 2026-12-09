package com.martos.island

import org.junit.Assert.assertEquals
import org.junit.Test

class TouchForwardTest {
    @Test fun touch_window_centered_inside_wide_drawing_window() {
        // Ventana de dibujo 1080 px, ventana de toques 400 px, ambas centradas en el mismo punto.
        assertEquals(340f, TouchForward.offsetX(drawWidth = 1080, touchWidth = 400))
    }
}
