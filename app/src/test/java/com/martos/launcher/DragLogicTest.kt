package com.martos.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DragLogicTest {
    private fun app(k: String) = HomeItem.App(k)
    private val four = listOf(app("a"), app("b"), app("c"), app("d"))
    private fun place(items: List<HomeItem>) = HomeGrid.place(items, 4, 5)
    private fun apply(items: List<HomeItem>, dragged: HomeItem, page: Int, col: Int, row: Int): List<HomeItem> {
        val idx = HomeGrid.dropIndex(items, place(items), dragged.id, page, col, row) ?: return items
        return HomeGrid.put(items, dragged, idx)
    }

    @Test fun movingForwardTakesThePlaceOfTheOneUnder() =
        assertEquals(listOf(app("b"), app("c"), app("a"), app("d")), apply(four, app("a"), 0, 2, 0))

    @Test fun movingBackwardPushesTheOthersOn() =
        assertEquals(listOf(app("d"), app("a"), app("b"), app("c")), apply(four, app("d"), 0, 0, 0))

    @Test fun overItselfDoesNothing() = assertNull(HomeGrid.dropIndex(four, place(four), "a:a", 0, 0, 0))

    @Test fun emptyCellGoesAfterTheLastOne() =
        assertEquals(listOf(app("b"), app("c"), app("d"), app("a")), apply(four, app("a"), 0, 2, 3))

    @Test fun newAppFromTheDrawerIsInsertedWhereTheFingerIs() =
        assertEquals(listOf(app("a"), app("n"), app("b"), app("c"), app("d")), apply(four, app("n"), 0, 1, 0))

    @Test fun emptyPageTakesItAtTheEnd() =
        assertEquals(four + app("n"), apply(four, app("n"), 3, 0, 0))

    @Test fun gridMapRoundTripsWithEditShrink() {
        val m = GridMap(screenW = 1080f, gridTop = 120f, gridH = 1500f, sidePad = 40f, k = 0.92f)
        val (gx, gy) = m.toGrid(300f, 500f)
        val (x, y) = m.toScreen(gx, gy)
        assertEquals(300f, x, 0.01f); assertEquals(500f, y, 0.01f)
        // Sin encoger, la cuadrícula empieza justo en gridTop y tras el margen.
        val flat = GridMap(1080f, 120f, 1500f, 40f, 1f)
        assertEquals(0f, flat.toGrid(40f, 120f).first, 0.01f)
        assertEquals(0f, flat.toGrid(40f, 120f).second, 0.01f)
    }
}

class DrawerGestureTest {
    @Test fun shortSwipeUpOpens() = org.junit.Assert.assertTrue(DrawerGesture.opens(movedDp = 40f, velocityDpS = 0f))
    @Test fun tinyTouchDoesNotOpen() = org.junit.Assert.assertFalse(DrawerGesture.opens(movedDp = 10f, velocityDpS = 0f))
    @Test fun quickFlickOpensEvenIfShort() = org.junit.Assert.assertTrue(DrawerGesture.opens(movedDp = 12f, velocityDpS = -400f))
    @Test fun goingBackDownAtTheEndDoesNotOpen() = org.junit.Assert.assertFalse(DrawerGesture.opens(movedDp = 120f, velocityDpS = 500f))
    @Test fun shortPullDownCloses() = org.junit.Assert.assertTrue(DrawerGesture.closes(pulledDp = 40f, velocityDpS = 0f))
    @Test fun pullThenPushBackUpStaysOpen() = org.junit.Assert.assertFalse(DrawerGesture.closes(pulledDp = 120f, velocityDpS = -500f))
    @Test fun tinyPullStaysOpen() = org.junit.Assert.assertFalse(DrawerGesture.closes(pulledDp = 8f, velocityDpS = 0f))
}
