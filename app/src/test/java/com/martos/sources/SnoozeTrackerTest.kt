package com.martos.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SnoozeTrackerTest {
    private val t = SnoozeTracker()

    @Test fun only_new_messages_are_snoozed_when_enabled() {
        assertTrue(t.shouldSnooze("k", isMessage = true, enabled = true))
        assertFalse(t.shouldSnooze("k2", isMessage = false, enabled = true))
        assertFalse(t.shouldSnooze("k3", isMessage = true, enabled = false))
    }

    @Test fun a_snoozed_key_is_not_snoozed_twice() {
        t.onSnoozed("k")
        assertFalse(t.shouldSnooze("k", isMessage = true, enabled = true))
    }

    @Test fun our_own_snooze_removal_is_recognised() {
        t.onSnoozed("k")
        assertTrue(t.isOurRemoval("k", SnoozeTracker.REASON_SNOOZED))
        assertFalse(t.isOurRemoval("k", reason = 2))
        assertFalse(t.isOurRemoval("other", SnoozeTracker.REASON_SNOOZED))
    }

    @Test fun the_return_after_snooze_is_silent() {
        t.onSnoozed("k")
        assertEquals(SnoozeTracker.Repost.SILENT_RETURN, t.onRepost("k"))
        // Después ya es un aviso normal otra vez.
        assertEquals(SnoozeTracker.Repost.NEW, t.onRepost("k"))
    }

    @Test fun delete_while_snoozed_cancels_on_return() {
        t.onSnoozed("k")
        t.requestCancel("k")
        assertEquals(SnoozeTracker.Repost.CANCEL, t.onRepost("k"))
    }

    @Test fun unknown_keys_are_new() = assertEquals(SnoozeTracker.Repost.NEW, t.onRepost("x"))
}
