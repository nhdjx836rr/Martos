package com.martos.statusbar

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object StatusBarFormat {
    private val DAYS = listOf("dom", "lun", "mar", "mié", "jue", "vie", "sáb")

    /** Hora como la de Android: 24 h "21:05" o 12 h "9:05" (sin AM/PM, como la barra del sistema). */
    fun time(epochMs: Long, is24h: Boolean, seconds: Boolean, tz: TimeZone = TimeZone.getDefault()): String {
        val c = Calendar.getInstance(tz).apply { timeInMillis = epochMs }
        val h24 = c.get(Calendar.HOUR_OF_DAY)
        val h = if (is24h) "%02d".format(Locale.ROOT, h24) else ((h24 + 11) % 12 + 1).toString()
        val m = "%02d".format(Locale.ROOT, c.get(Calendar.MINUTE))
        return if (seconds) "$h:$m:${"%02d".format(Locale.ROOT, c.get(Calendar.SECOND))}" else "$h:$m"
    }

    fun date(epochMs: Long, tz: TimeZone = TimeZone.getDefault()): String {
        val c = Calendar.getInstance(tz).apply { timeInMillis = epochMs }
        return "${DAYS[c.get(Calendar.DAY_OF_WEEK) - 1]} ${c.get(Calendar.DAY_OF_MONTH)}"
    }

    /** Un icono por app, los más recientes primero, como mucho [max]. */
    fun visibleIcons(icons: List<NotifIcon>, max: Int): List<NotifIcon> =
        icons.sortedByDescending { it.postedAt }.distinctBy { it.pkg }.take(max.coerceAtLeast(0))
}
