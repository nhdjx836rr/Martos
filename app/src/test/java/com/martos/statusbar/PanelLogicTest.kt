package com.martos.statusbar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelLogicTest {
    private val sys = ShadeDetector.TYPE_SYSTEM

    @Test fun bigSystemWindowMeansShadeOpen() {
        assertTrue(ShadeDetector.shadeOpen(listOf(Win(sys, 1800)), screenH = 2400))
    }

    @Test fun collapsedStatusBarIsNotShade() {
        assertFalse(ShadeDetector.shadeOpen(listOf(Win(sys, 80)), screenH = 2400))
    }

    @Test fun appsAndOverlaysDoNotCount() {
        assertFalse(ShadeDetector.shadeOpen(listOf(Win(1, 2400), Win(4, 2400)), screenH = 2400))
    }

    @Test fun panelFollowsFinger() {
        assertEquals(0.5f, PanelGesture.progress(dragPx = 600f, screenH = 2000f), 0.001f)
        assertEquals(1f, PanelGesture.progress(dragPx = 5000f, screenH = 2000f), 0.001f)
        assertEquals(0f, PanelGesture.progress(dragPx = -50f, screenH = 2000f), 0.001f)
    }

    @Test fun releaseDecidesOpenOrClose() {
        assertTrue(PanelGesture.opens(progress = 0.5f, velocityDpS = 0f))
        assertFalse(PanelGesture.opens(progress = 0.2f, velocityDpS = 0f))
        assertTrue(PanelGesture.opens(progress = 0.1f, velocityDpS = 900f)) // lanzado hacia abajo
        assertFalse(PanelGesture.opens(progress = 0.9f, velocityDpS = -900f)) // lanzado hacia arriba
    }

    @Test fun brightnessCurve() {
        assertEquals(0, PanelControls.brightnessValue(0f, 255))
        assertEquals(255, PanelControls.brightnessValue(1f, 255))
        assertEquals(1f, PanelControls.brightnessFraction(255, 255), 0.001f)
        // Ida y vuelta: lo que pinta la barra coincide con lo que se pone.
        assertEquals(0.5f, PanelControls.brightnessFraction(PanelControls.brightnessValue(0.5f, 255), 255), 0.02f)
    }
}
