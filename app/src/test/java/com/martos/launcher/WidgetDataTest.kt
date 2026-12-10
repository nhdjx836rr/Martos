package com.martos.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetDataTest {
    private fun r(p: String, t: Long) = UsageEv(p, UsageEv.RESUMED, t)
    private fun pz(p: String, t: Long) = UsageEv(p, UsageEv.PAUSED, t)

    @Test fun sumsResumedToPaused() {
        val m = ScreenTime.perApp(listOf(r("a", 100), pz("a", 400), r("b", 500), pz("b", 600)), start = 0, now = 1000, ignore = emptySet())
        assertEquals(mapOf("a" to 300L, "b" to 100L), m)
    }

    @Test fun stillOpenCountsUntilNow() {
        assertEquals(mapOf("a" to 300L), ScreenTime.perApp(listOf(r("a", 700)), start = 0, now = 1000, ignore = emptySet()))
    }

    @Test fun pausedFirstMeansItWasOpenSinceStart() {
        assertEquals(mapOf("a" to 50L), ScreenTime.perApp(listOf(pz("a", 150)), start = 100, now = 1000, ignore = emptySet()))
    }

    @Test fun ignoresLauncherAndDoubleResume() {
        val ev = listOf(r("home", 0), pz("home", 500), r("a", 100), r("a", 200), pz("a", 300))
        assertEquals(mapOf("a" to 200L), ScreenTime.perApp(ev, start = 0, now = 1000, ignore = setOf("home")))
    }

    @Test fun formatsDuration() {
        assertEquals("0 min", ScreenTime.format(20_000))
        assertEquals("42 min", ScreenTime.format(42 * 60_000L))
        assertEquals("2 h 5 min", ScreenTime.format((2 * 60 + 5) * 60_000L))
        assertEquals("3 h", ScreenTime.format(3 * 3_600_000L))
    }

    @Test fun weatherCodes() {
        assertEquals(Sky.CLEAR, Sky.of(0))
        assertEquals(Sky.PARTLY, Sky.of(2))
        assertEquals(Sky.CLOUDY, Sky.of(3))
        assertEquals(Sky.FOG, Sky.of(45))
        assertEquals(Sky.RAIN, Sky.of(61))
        assertEquals(Sky.RAIN, Sky.of(81))
        assertEquals(Sky.SNOW, Sky.of(73))
        assertEquals(Sky.STORM, Sky.of(95))
        assertEquals(Sky.DRIZZLE, Sky.of(53))
        assertEquals(Sky.CLOUDY, Sky.of(1234))
    }
}
