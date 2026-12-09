package com.martos.island

import org.junit.Assert.assertEquals
import org.junit.Test

class IslandDiagnosticsTest {
    @Test fun not_connected_says_so_first() {
        assertEquals("Servicio de la isla: no conectado", IslandDiagnostics().lines().first())
    }

    @Test fun connected_and_shown_reports_each_step() {
        val d = IslandDiagnostics(connected = true, windowAdded = true, visible = true, systemBarsVisible = true, activity = "Música")
        assertEquals(
            listOf(
                "Servicio de la isla: conectado",
                "Ventana: añadida",
                "Isla: visible",
                "Barra de estado: visible",
                "Mostrando: Música",
            ),
            d.lines(),
        )
    }

    @Test fun window_error_is_shown() {
        val d = IslandDiagnostics(connected = true, windowAdded = false, windowError = "BadTokenException")
        assertEquals("Ventana: error (BadTokenException)", d.lines()[1])
    }

    @Test fun hidden_reason_is_explained() {
        val d = IslandDiagnostics(connected = true, windowAdded = true, visible = false, hiddenReason = "pantalla completa", systemBarsVisible = false)
        assertEquals("Isla: oculta (pantalla completa)", d.lines()[2])
        assertEquals("Barra de estado: oculta", d.lines()[3])
    }
}
