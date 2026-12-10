package com.martos.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconBlacklistTest {
    @Test fun hides_the_android_icons_martos_draws() {
        val v = IconBlacklist.hiding(previous = null).split(",")
        listOf("clock", "wifi", "mobile", "battery").forEach { assertTrue(it, it in v) }
    }

    @Test fun keeps_what_the_user_had_already_hidden() {
        val v = IconBlacklist.hiding(previous = "rotate,nfc").split(",")
        assertTrue("rotate" in v)
        assertTrue("nfc" in v)
        assertEquals(v.size, v.distinct().size)
    }

    @Test fun blank_or_spaced_entries_are_cleaned() {
        val v = IconBlacklist.hiding(previous = " , rotate ,,").split(",")
        assertTrue("rotate" in v)
        assertTrue(v.none { it.isBlank() })
    }

    @Test fun already_hidden_by_martos_is_recognised() {
        assertTrue(IconBlacklist.isHiding(IconBlacklist.hiding(null)))
        assertEquals(false, IconBlacklist.isHiding("rotate"))
        assertEquals(false, IconBlacklist.isHiding(null))
    }
}
