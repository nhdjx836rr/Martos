package com.martos.launcher

import com.martos.settings.HomeIconShape
import com.martos.settings.HomeIconStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldersTest {
    private fun app(k: String) = HomeItem.App(k)

    @Test fun folderRoundTripsWithNameAndSize() {
        val f = HomeItem.Folder("f1", "Juegos", listOf("a/.A", "b/.B"), big = true)
        val back = HomeLayout.decode(HomeLayout.encode(listOf(app("x/.X"), f)))
        assertEquals(listOf(app("x/.X"), f), back)
    }

    @Test fun folderNameCannotBreakTheFormat() {
        val f = HomeItem.Folder("f1", "a\tb\nc", listOf("a/.A", "b/.B"), big = false)
        val back = HomeLayout.decode(HomeLayout.encode(listOf(f))).single() as HomeItem.Folder
        assertEquals("a b c", back.name)
    }

    @Test fun bigFolderTakesTwoByTwo() {
        val f = HomeItem.Folder("f1", "", listOf("a", "b"), big = true)
        val p = HomeGrid.place(listOf(f, app("c")), 4, 5)
        assertEquals(2, p[0].cols); assertEquals(2, p[0].rows)
        assertEquals(2, p[1].col); assertEquals(0, p[1].row)
    }

    @Test fun droppingAppOnAppMakesFolderInItsPlace() {
        val items = listOf(app("a"), app("b"), app("c"))
        val out = HomeFolders.drop(items, "c", "a:a", newId = "n1")
        assertEquals(2, out.size)
        val f = out[0] as HomeItem.Folder
        assertEquals(listOf("a", "c"), f.apps)
        assertEquals("n1", f.fid)
        assertEquals(app("b"), out[1])
    }

    @Test fun droppingAppOnFolderAddsItOnce() {
        val f = HomeItem.Folder("f", "", listOf("a", "b"), false)
        val out = HomeFolders.drop(listOf(f, app("c")), "c", f.id, newId = "x")
        assertEquals(listOf(HomeItem.Folder("f", "", listOf("a", "b", "c"), false)), out)
        assertEquals(out, HomeFolders.drop(out, "c", f.id, newId = "x").let { it })
    }

    @Test fun droppingOnItselfOrWidgetDoesNothing() {
        val items = listOf(app("a"), HomeItem.Widget("w", WidgetKind.CLOCK, 2, 1))
        assertEquals(items, HomeFolders.drop(items, "a", "a:a", "n"))
        assertEquals(items, HomeFolders.drop(items, "a", "w:w", "n"))
    }

    @Test fun takingOutLastButOneTurnsFolderBackIntoApp() {
        val f = HomeItem.Folder("f", "", listOf("a", "b"), false)
        val out = HomeFolders.takeOut(listOf(app("x"), f), "f", "a")
        assertEquals(listOf(app("x"), app("b")), out)
    }

    @Test fun takingOutKeepsFolderWithSeveralLeft() {
        val f = HomeItem.Folder("f", "N", listOf("a", "b", "c"), true)
        val out = HomeFolders.takeOut(listOf(f), "f", "b")
        assertEquals(listOf(HomeItem.Folder("f", "N", listOf("a", "c"), true)), out)
    }

    @Test fun insertPlacesNewItemOrMovesExisting() {
        val items = listOf(app("a"), app("b"))
        assertEquals(listOf(app("a"), app("c"), app("b")), HomeGrid.put(items, app("c"), 1))
        assertEquals(listOf(app("b"), app("a")), HomeGrid.put(items, app("a"), 1))
    }

    @Test fun appsInsideFoldersCountAsOnHome() {
        val items = listOf(app("a"), HomeItem.Folder("f", "", listOf("b", "c"), false))
        assertEquals(setOf("a", "b", "c"), HomeFolders.allApps(items))
    }
}

class IconLooksTest {
    @Test fun roundTrip() {
        val m = mapOf(
            "a/.A" to IconLook(HomeIconShape.CIRCLE, HomeIconStyle.MONO, 0xFF112233),
            "b/.B" to IconLook(null, null, null),
        )
        val back = IconLooks.decode(IconLooks.encode(m))
        assertEquals(IconLook(HomeIconShape.CIRCLE, HomeIconStyle.MONO, 0xFF112233), back["a/.A"])
        assertNull(back["b/.B"]) // sin cambios no se guarda
    }

    @Test fun setReplacesAndClears() {
        var s = IconLooks.set(null, "a", IconLook(HomeIconShape.SQUARE, null, null))
        assertEquals(HomeIconShape.SQUARE, IconLooks.decode(s)["a"]?.shape)
        s = IconLooks.set(s, "a", IconLook(null, null, null))
        assertTrue(IconLooks.decode(s).isEmpty())
    }

    @Test fun brokenLinesAreIgnored() {
        assertTrue(IconLooks.decode("x\tNOPE\tNOPE\tzz\n\n").let { it["x"] == null || it["x"] == IconLook(null, null, null) })
    }
}
