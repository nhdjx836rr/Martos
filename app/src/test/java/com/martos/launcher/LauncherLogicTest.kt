package com.martos.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherLogicTest {
    private fun app(label: String, key: String = label.lowercase()) = AppEntry(key, label, key.substringBefore('/'))

    @Test fun apps_are_sorted_alphabetically_ignoring_accents_and_case() {
        val sorted = AppSearch.sorted(listOf(app("Zoom"), app("ámbar"), app("Banco"), app("Ajustes")))
        assertEquals(listOf("Ajustes", "ámbar", "Banco", "Zoom"), sorted.map { it.label })
    }

    @Test fun search_ignores_accents_and_puts_prefix_matches_first() {
        val apps = listOf(app("Mi Cámara Pro"), app("Cámara"), app("Calendario"))
        assertEquals(listOf("Cámara", "Mi Cámara Pro"), AppSearch.filter(apps, "camara").map { it.label })
    }

    @Test fun blank_search_returns_everything_sorted() {
        val apps = listOf(app("b"), app("a"))
        assertEquals(listOf("a", "b"), AppSearch.filter(apps, "  ").map { it.label })
    }

    @Test fun pin_list_round_trips_in_order() {
        val l = listOf("com.a/.Main", "com.b/.X")
        assertEquals(l, PinList.decode(PinList.encode(l)))
        assertEquals(emptyList<String>(), PinList.decode(""))
        assertEquals(emptyList<String>(), PinList.decode(null))
    }

    @Test fun toggling_adds_at_the_end_and_removes_and_respects_the_max() {
        assertEquals(listOf("a", "b"), PinList.toggle(listOf("a"), "b", max = 5))
        assertEquals(listOf("a"), PinList.toggle(listOf("a", "b"), "b", max = 5))
        assertEquals(listOf("a", "b"), PinList.toggle(listOf("a", "b"), "c", max = 2))
    }

    @Test fun pinned_apps_that_were_uninstalled_are_dropped() {
        val installed = listOf(app("A", "a/1"), app("B", "b/1"))
        assertEquals(listOf("B"), PinList.resolve(listOf("gone/1", "b/1"), installed).map { it.label })
    }

    @Test fun default_dock_skips_missing_and_repeated_apps() {
        assertEquals(listOf("tel/1", "cam/1"), DefaultDock.pick(listOf("tel/1", null, "cam/1", "tel/1")))
    }

    @Test fun swipe_up_opens_the_drawer_and_down_the_notifications() {
        assertEquals(HomeGesture.DRAWER, HomeGesture.classify(dragDp = -80f, velocityDpS = 0f))
        assertEquals(HomeGesture.NOTIFICATIONS, HomeGesture.classify(dragDp = 80f, velocityDpS = 0f))
        assertEquals(HomeGesture.NONE, HomeGesture.classify(dragDp = 10f, velocityDpS = 100f))
        // Un golpe rápido cuenta aunque el dedo se mueva poco.
        assertEquals(HomeGesture.DRAWER, HomeGesture.classify(dragDp = -20f, velocityDpS = -1500f))
    }
}

class RenamesTest {
    @org.junit.Test fun setAndClear() {
        var s = Renames.set("", "a/.A", " Mi app ")
        s = Renames.set(s, "b/.B", "Otra")
        org.junit.Assert.assertEquals(mapOf("a/.A" to "Mi app", "b/.B" to "Otra"), Renames.decode(s))
        s = Renames.set(s, "a/.A", "  ")
        org.junit.Assert.assertEquals(mapOf("b/.B" to "Otra"), Renames.decode(s))
    }
}
