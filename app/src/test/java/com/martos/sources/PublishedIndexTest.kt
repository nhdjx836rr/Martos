package com.martos.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PublishedIndexTest {
    private val index = PublishedIndex()

    @Test fun shared_activity_survives_until_last_notification_goes() {
        index.put("sbn1", "clock_timer"); index.put("sbn2", "clock_timer")
        assertNull(index.remove("sbn1"))
        assertEquals("clock_timer", index.remove("sbn2"))
    }

    @Test fun moving_a_notification_to_another_activity_frees_the_old_one() {
        index.put("sbn1", "notif")
        assertEquals("notif", index.put("sbn1", "dl:sbn1"))
    }

    @Test fun clear_returns_every_activity() {
        index.put("a", "call"); index.put("b", "nav"); index.put("c", "nav")
        assertEquals(setOf("call", "nav"), index.clear())
        assertNull(index.remove("a"))
    }
}
