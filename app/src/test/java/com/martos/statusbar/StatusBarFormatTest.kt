package com.martos.statusbar

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class StatusBarFormatTest {
    private val tz = TimeZone.getTimeZone("UTC")
    // Miércoles 9 de diciembre de 2026, 21:05:07 UTC
    private val t = Calendar.getInstance(tz).apply { clear(); set(2026, Calendar.DECEMBER, 9, 21, 5, 7) }.timeInMillis

    @Test fun time_24h() = assertEquals("21:05", StatusBarFormat.time(t, is24h = true, seconds = false, tz = tz))
    @Test fun time_12h_has_no_leading_zero() = assertEquals("9:05", StatusBarFormat.time(t, is24h = false, seconds = false, tz = tz))
    @Test fun time_with_seconds() = assertEquals("21:05:07", StatusBarFormat.time(t, is24h = true, seconds = true, tz = tz))
    @Test fun short_date_in_spanish() = assertEquals("mié 9", StatusBarFormat.date(t, tz))

    @Test fun one_icon_per_app_newest_first_up_to_max() {
        val icons = listOf(
            NotifIcon("a1", "whatsapp", null, 1), NotifIcon("b", "gmail", null, 5),
            NotifIcon("a2", "whatsapp", null, 9), NotifIcon("c", "insta", null, 3), NotifIcon("d", "x", null, 2),
        )
        assertEquals(listOf("a2", "b", "c"), StatusBarFormat.visibleIcons(icons, max = 3).map { it.key })
    }

    @Test fun zero_max_shows_none() = assertEquals(emptyList<NotifIcon>(), StatusBarFormat.visibleIcons(listOf(NotifIcon("a", "p", null, 1)), 0))
}
