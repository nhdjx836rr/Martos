package com.martos.island

import org.junit.Assert.assertEquals
import org.junit.Test

class IslandDiagnosticsTest {
    @Test fun not_connected_says_so_first() {
        assertEquals("Servicio de la isla: no conectado", IslandDiagnostics().lines().first())
    }

    @Test fun connected_and_shown_reports_each_step() {
        val d = IslandDiagnostics(connected = true, windowAdded = true, visible = true, activity = "Música")
        assertEquals(
            listOf(
                "Servicio de la isla: conectado",
                "Ventana: añadida",
                "Isla: visible",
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
        val d = IslandDiagnostics(connected = true, windowAdded = true, visible = false, hiddenReason = "desactivada en la app")
        assertEquals("Isla: oculta (desactivada en la app)", d.lines()[2])
    }

    @Test fun recent_ongoing_notifications_are_listed_for_debugging() {
        val d = IslandDiagnostics(connected = true, windowAdded = true, visible = true, ongoing = listOf("Reloj: fija sí · crono no → nada"))
        assertEquals(listOf("Avisos fijos:", "· Reloj: fija sí · crono no → nada"), d.lines().takeLast(2))
    }

    @Test fun ongoing_list_keeps_the_last_four_newest_first() {
        var d = IslandDiagnostics()
        (1..6).forEach { d = d.withOngoing("aviso $it") }
        assertEquals(listOf("aviso 6", "aviso 5", "aviso 4", "aviso 3"), d.ongoing)
    }

    @Test fun same_app_replaces_its_previous_entry() {
        val d = IslandDiagnostics().withOngoing("Reloj: a").withOngoing("Grabadora: b").withOngoing("Reloj: c")
        assertEquals(listOf("Reloj: c", "Grabadora: b"), d.ongoing)
    }
}
