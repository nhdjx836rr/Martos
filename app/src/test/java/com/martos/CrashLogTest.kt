package com.martos

import org.junit.Assert.assertTrue
import org.junit.Test

class CrashLogTest {
    @Test fun report_names_the_error_and_where_it_happened() {
        val r = CrashLog.format(IllegalStateException("boom"), version = "0.1.13 (abc)", thread = "main")
        assertTrue(r, r.contains("0.1.13 (abc)"))
        assertTrue(r, r.contains("IllegalStateException: boom"))
        assertTrue(r, r.contains("at com.martos.CrashLogTest"))
    }

    @Test fun report_includes_the_cause() {
        val r = CrashLog.format(RuntimeException("outer", IllegalArgumentException("inner")), version = "v", thread = "main")
        assertTrue(r, r.contains("IllegalArgumentException: inner"))
    }

    @Test fun report_is_short_enough_for_a_screenshot() {
        fun deep(n: Int): Nothing = if (n == 0) throw RuntimeException("deep") else deep(n - 1)
        val r = runCatching { deep(200) }.exceptionOrNull()!!.let { CrashLog.format(it, "v", "main") }
        assertTrue(r.lines().size <= 40)
    }
}
