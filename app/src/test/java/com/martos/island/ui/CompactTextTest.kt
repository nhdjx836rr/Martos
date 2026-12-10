package com.martos.island.ui

import com.martos.island.model.ChargeEvent
import com.martos.island.model.IslandActivity
import com.martos.island.model.SystemType
import org.junit.Assert.assertEquals
import org.junit.Test

class CompactTextTest {
    @Test fun torch_always_shows_its_brightness() {
        // Como la batería: sin el brillo, la isla de la linterna no dice nada.
        val torch = IslandActivity.SystemState(key = "t", updatedAt = 0, sourcePackage = "x", type = SystemType.FLASHLIGHT, label = "Linterna", level = 0.5f)
        assertEquals("50%", compactText(torch, 0))
        assertEquals("50%", compactText(torch, 0, showPercent = false))
        assertEquals("1%", compactText(torch.copy(level = 0f), 0))
    }

    private fun sys(type: SystemType, label: String) = IslandActivity.SystemState(key = "s", updatedAt = 0, sourcePackage = null, type = type, label = label)

    @Test fun ringer_and_headphones_use_short_words_that_fit_beside_the_camera() {
        assertEquals("Vibrar", compactText(sys(SystemType.VIBRATE, "Vibración"), 0))
        assertEquals("Silencio", compactText(sys(SystemType.SILENT, "Silencio"), 0))
        assertEquals("Cascos", compactText(sys(SystemType.HEADPHONES, "Pixel Buds Pro 2"), 0))
    }

    private fun bat(p: Int, charging: Boolean = true, min: Int? = null, ev: ChargeEvent? = null) =
        IslandActivity.Charging("charging", 0, null, percent = p, charging = charging, minutesToFull = min, event = ev)

    @Test fun the_battery_always_shows_its_percent_even_with_percentages_hidden() {
        assertEquals("21%", compactText(bat(21), 0, showPercent = false))
    }

    @Test fun the_open_battery_island_says_the_state_once_and_the_time_left_without_repeating() {
        assertEquals("Cargando" to "Lleno en 1 h 10 min", chargeTexts(bat(21, min = 70)))
        assertEquals("Lleno en 1 h 25 min", chargeTexts(bat(21, min = 85)).second)
        assertEquals("Lleno en 45 min", chargeTexts(bat(60, min = 45)).second)
        assertEquals("Carga completa" to "Ya puedes desconectarlo", chargeTexts(bat(100)))
        assertEquals("Desconectado" to "Queda un 64%", chargeTexts(bat(64, charging = false, ev = ChargeEvent.UNPLUGGED)))
        assertEquals("Batería baja" to "Queda un 15%", chargeTexts(bat(15, charging = false, ev = ChargeEvent.LOW)))
        assertEquals("Cargando" to "Conectado", chargeTexts(bat(40)))
    }
}
