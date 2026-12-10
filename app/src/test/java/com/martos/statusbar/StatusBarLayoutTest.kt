package com.martos.statusbar

import org.junit.Assert.assertEquals
import org.junit.Test

class StatusBarLayoutTest {
    private val w = 400f
    private val pad = 16f

    // Isla compacta de 132 dp centrada: bordes en 134 y 266.
    @Test fun compact_island_leaves_everything() {
        val left = StatusBarLayout.available(w, pad, islandLeft = 134f, islandRight = 266f, leftSide = true)
        assertEquals(SideFit(full = true, compact = true), StatusBarLayout.fit(left, fullDp = 90f, compactDp = 40f))
    }

    @Test fun wider_island_drops_the_optional_icons_first() {
        val left = StatusBarLayout.available(w, pad, islandLeft = 90f, islandRight = 310f, leftSide = true)
        assertEquals(SideFit(full = false, compact = true), StatusBarLayout.fit(left, fullDp = 90f, compactDp = 40f))
    }

    @Test fun full_width_island_hides_both_sides() {
        listOf(true, false).forEach { side ->
            val a = StatusBarLayout.available(w, pad, islandLeft = 15f, islandRight = 385f, leftSide = side)
            assertEquals(SideFit(full = false, compact = false), StatusBarLayout.fit(a, fullDp = 90f, compactDp = 40f))
        }
    }

    @Test fun both_sides_are_symmetric() {
        assertEquals(
            StatusBarLayout.available(w, pad, 120f, 280f, leftSide = true),
            StatusBarLayout.available(w, pad, 120f, 280f, leftSide = false),
        )
    }

    @Test fun keeps_a_gap_from_the_island() {
        // Hueco exacto de 6 dp entre iconos e isla: cabe; uno menos, no.
        val a = StatusBarLayout.available(w, pad, islandLeft = 16f + 40f + StatusBarLayout.GAP_DP, islandRight = 300f, leftSide = true)
        assertEquals(true, StatusBarLayout.fit(a, 80f, 40f).compact)
        assertEquals(false, StatusBarLayout.fit(a - 1f, 80f, 40f).compact)
    }

    @Test fun pill_fills_the_room_up_to_the_island() {
        val a = StatusBarLayout.available(w, 8f, islandLeft = 134f, islandRight = 266f, leftSide = true)
        assertEquals(a, StatusBarLayout.pillWidth(a), 0.001f)
    }

    @Test fun pill_vanishes_when_the_island_takes_the_whole_width() {
        val a = StatusBarLayout.available(w, 8f, islandLeft = 15f, islandRight = 385f, leftSide = true)
        assertEquals(0f, StatusBarLayout.pillWidth(a), 0.001f)
    }

    @Test fun pill_too_thin_to_hold_anything_vanishes_instead_of_showing_a_sliver() {
        assertEquals(0f, StatusBarLayout.pillWidth(StatusBarLayout.MIN_PILL_DP - 1f), 0.001f)
    }

    // Iconos por prioridad (batería, wifi, cobertura, sonido): si no caben todos, se quedan los primeros.
    @Test fun keeps_the_most_important_icons_that_fit() {
        val widths = listOf(34f, 20f, 20f, 18f)
        assertEquals(4, StatusBarLayout.keepFitting(widths, spacing = 6f, availableDp = 200f))
        assertEquals(2, StatusBarLayout.keepFitting(widths, spacing = 6f, availableDp = 60f))
        assertEquals(0, StatusBarLayout.keepFitting(widths, spacing = 6f, availableDp = 20f))
    }

    @Test fun exact_fit_counts() {
        assertEquals(2, StatusBarLayout.keepFitting(listOf(30f, 20f), spacing = 5f, availableDp = 55f))
    }

    // La píldora se une a la isla: 0 = en su sitio, 1 = dentro de la isla.
    @Test fun pills_are_absorbed_only_while_the_island_is_open() {
        assertEquals(1f, StatusBarLayout.absorbTarget(expanded = true), 0f)
        assertEquals(0f, StatusBarLayout.absorbTarget(expanded = false), 0f)
    }
}
