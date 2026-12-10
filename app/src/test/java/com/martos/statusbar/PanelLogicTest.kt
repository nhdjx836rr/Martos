package com.martos.statusbar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelLogicTest {
    private val sys = ShadeDetector.TYPE_SYSTEM

    private val ui = "com.android.systemui"

    @Test fun systemUiPanelFromTheTopMeansShadeOpen() {
        assertTrue(ShadeDetector.shadeOpen(listOf(Win(sys, 0, 1800, ui)), screenH = 2400))
    }

    @Test fun collapsedStatusBarIsNotShade() {
        assertFalse(ShadeDetector.shadeOpen(listOf(Win(sys, 0, 80, ui)), screenH = 2400))
    }

    @Test fun appsAndOverlaysDoNotCount() {
        assertFalse(ShadeDetector.shadeOpen(listOf(Win(1, 0, 2400, "com.android.chrome"), Win(4, 0, 2400, ui)), screenH = 2400))
    }

    // La barra se iba en algunas apps: cualquier ventana grande "del sistema" contaba como panel bajado.
    @Test fun bigSystemWindowOfAnotherAppIsNotShade() {
        assertFalse(ShadeDetector.shadeOpen(listOf(Win(sys, 0, 2400, "com.samsung.android.app.cocktailbarservice")), screenH = 2400))
        assertFalse(ShadeDetector.shadeOpen(listOf(Win(sys, 0, 2400, null)), screenH = 2400))
    }

    @Test fun systemUiWindowNotFromTheTopIsNotShade() {
        // El volumen o un diálogo del sistema: grandes, pero no empiezan arriba.
        assertFalse(ShadeDetector.shadeOpen(listOf(Win(sys, 600, 1200, ui)), screenH = 2400))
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
