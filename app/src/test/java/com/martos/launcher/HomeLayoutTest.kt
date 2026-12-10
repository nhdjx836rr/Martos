package com.martos.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutTest {
    private fun app(k: String) = HomeItem.App(k)
    private fun w(id: String, kind: WidgetKind = WidgetKind.WEATHER, c: Int = 2, r: Int = 2) = HomeItem.Widget(id, kind, c, r)

    @Test fun encodeDecodeRoundTrip() {
        val items = listOf(w("1", WidgetKind.CLOCK, 4, 2), app("com.a/.Main"), w("2", WidgetKind.BATTERY, 2, 2))
        assertEquals(items, HomeLayout.decode(HomeLayout.encode(items)))
    }

    @Test fun decodeSkipsUnknownAndBroken() {
        val s = "a\tcom.a/.M\nw\tx\tNOPE\t2\t2\nw\ty\tCLOCK\tdos\t2\n\na\tcom.b/.M"
        assertEquals(listOf(app("com.a/.M"), app("com.b/.M")), HomeLayout.decode(s))
    }

    @Test fun appsFlowRowByRow() {
        val p = HomeGrid.place(listOf(app("a"), app("b"), app("c"), app("d"), app("e")), columns = 4, rowsPerPage = 6)
        assertEquals(listOf(0 to 0, 1 to 0, 2 to 0, 3 to 0, 0 to 1), p.map { it.col to it.row })
        assertTrue(p.all { it.page == 0 })
    }

    @Test fun widgetTakesItsCellsAndAppsFillAround() {
        val p = HomeGrid.place(listOf(w("1"), app("a"), app("b"), app("c"), app("d"), app("e")), columns = 4, rowsPerPage = 6)
        // El widget ocupa 2x2 arriba a la izquierda; las apps rellenan a su derecha.
        assertEquals(listOf(0 to 0, 2 to 0, 3 to 0, 2 to 1, 3 to 1, 0 to 2), p.map { it.col to it.row })
    }

    @Test fun widgetWiderThanGridIsClamped() {
        val p = HomeGrid.place(listOf(w("1", WidgetKind.CLOCK, 6, 2)), columns = 4, rowsPerPage = 6)
        assertEquals(4, p.single().cols)
    }

    @Test fun overflowGoesToNextPage() {
        val items = (1..10).map { app("$it") }
        val p = HomeGrid.place(items, columns = 4, rowsPerPage = 2)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 0, 0, 1, 1), p.map { it.page })
        assertEquals(0 to 0, p[8].col to p[8].row)
    }

    @Test fun laterPagesDoNotBackfillEarlierOnes() {
        // Un widget 4x2 no cabe en la página 0 (solo queda una fila): va a la 1. Lo de detrás no vuelve a la 0.
        val items = (1..4).map { app("$it") } + w("1", WidgetKind.CLOCK, 4, 1) + w("2", WidgetKind.CLOCK, 4, 2) + app("x")
        val p = HomeGrid.place(items, columns = 4, rowsPerPage = 2)
        assertEquals(listOf(0, 0, 0, 0, 0, 1, 2), p.map { it.page })
    }

    @Test fun hitFindsItemCoveringTheCell() {
        val p = HomeGrid.place(listOf(w("1"), app("a")), columns = 4, rowsPerPage = 6)
        assertEquals("w:1", HomeGrid.hit(p, page = 0, col = 1, row = 1)?.item?.id)
        assertEquals("a:a", HomeGrid.hit(p, page = 0, col = 2, row = 0)?.item?.id)
        assertNull(HomeGrid.hit(p, page = 0, col = 3, row = 3))
    }

    @Test fun moveReorders() {
        val items = listOf(app("a"), app("b"), app("c"))
        assertEquals(listOf(app("b"), app("c"), app("a")), HomeGrid.move(items, "a:a", 2))
        assertEquals(listOf(app("c"), app("a"), app("b")), HomeGrid.move(items, "a:c", 0))
        assertEquals(items, HomeGrid.move(items, "a:zzz", 0))
    }

    @Test fun resizeClampsToKindLimits() {
        val items = listOf(w("1", WidgetKind.CLOCK, 4, 2))
        val r = HomeGrid.resize(items, "w:1", cols = 1, rows = 9, columns = 4).single() as HomeItem.Widget
        assertEquals(WidgetKind.CLOCK.minCols, r.cols)
        assertEquals(WidgetKind.CLOCK.maxRows, r.rows)
    }

    @Test fun defaultHomeIsNotEmpty() {
        val apps = listOf(AppEntry("com.android.settings/.S", "Ajustes", "com.android.settings"), AppEntry("z/.Z", "Zeta", "z"), AppEntry("d/.D", "Dock", "d"))
        val items = DefaultHome.build(apps, dock = listOf("d/.D"), pinned = emptyList(), columns = 4)
        assertTrue(items.first() is HomeItem.Widget)
        val appKeys = items.filterIsInstance<HomeItem.App>().map { it.key }
        assertEquals(listOf("com.android.settings/.S", "z/.Z"), appKeys) // el dock no se repite; las conocidas primero
    }

    @Test fun defaultHomeKeepsOldPins() {
        val apps = listOf(AppEntry("a/.A", "A", "a"), AppEntry("b/.B", "B", "b"))
        val items = DefaultHome.build(apps, dock = emptyList(), pinned = listOf("b/.B"), columns = 4)
        assertEquals(listOf("b/.B"), items.filterIsInstance<HomeItem.App>().map { it.key })
    }
}

class WidgetSizesTest {
    @Test fun sizesRespectKindAndColumns() {
        assertEquals(listOf(2 to 1, 2 to 2, 4 to 2, 4 to 3), WidgetKind.CLOCK.sizes(4))
        assertEquals(listOf(2 to 2, 4 to 2), WidgetKind.MUSIC.sizes(4))
        assertEquals(listOf(2 to 1, 2 to 2), WidgetKind.BATTERY.sizes(3))
    }
}
