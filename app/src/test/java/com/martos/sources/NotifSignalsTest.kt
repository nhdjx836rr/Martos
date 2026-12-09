package com.martos.sources

import android.app.Notification
import org.junit.Assert.assertEquals
import org.junit.Test

class NotifSignalsTest {
    @Test fun foreground_service_counts_as_ongoing_even_without_the_ongoing_flag() {
        // Android 14+: el cronómetro del Reloj y la Grabadora son servicios en primer plano y ya no llevan FLAG_ONGOING_EVENT.
        assertEquals(true, NotifSignals.isOngoing(flags = Notification.FLAG_FOREGROUND_SERVICE, sbnOngoing = false))
        assertEquals(true, NotifSignals.isOngoing(flags = Notification.FLAG_NO_CLEAR, sbnOngoing = false))
        assertEquals(false, NotifSignals.isOngoing(flags = 0, sbnOngoing = false))
    }

    @Test fun clock_text_is_parsed_to_millis() {
        assertEquals(65_000L, NotifSignals.parseClock("01:05"))
        assertEquals(3_723_000L, NotifSignals.parseClock("1:02:03"))
        assertEquals(12_000L, NotifSignals.parseClock("Cronómetro 00:12,3"))
        assertEquals(null, NotifSignals.parseClock("Hola"))
    }
}
