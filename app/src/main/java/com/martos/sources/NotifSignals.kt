package com.martos.sources

import android.app.Notification

/** Señales sueltas de una notificación que no dependen de Android para poder probarlas. */
object NotifSignals {
    /**
     * "Fija": desde Android 14 los servicios en primer plano (cronómetro del Reloj, Grabadora,
     * grabación de pantalla) ya no llevan FLAG_ONGOING_EVENT, pero sí FOREGROUND_SERVICE o NO_CLEAR.
     */
    fun isOngoing(flags: Int, sbnOngoing: Boolean): Boolean =
        sbnOngoing || flags and (Notification.FLAG_FOREGROUND_SERVICE or Notification.FLAG_NO_CLEAR) != 0

    private val CLOCK = Regex("""(\d{1,2}):(\d{2})(?::(\d{2}))?""")

    /** Primer "mm:ss" o "h:mm:ss" del texto, en milisegundos. */
    fun parseClock(text: String?): Long? {
        val m = CLOCK.find(text ?: return null) ?: return null
        val (a, b, c) = m.destructured
        val secs = if (c.isNotEmpty()) a.toLong() * 3600 + b.toLong() * 60 + c.toLong() else a.toLong() * 60 + b.toLong()
        return secs * 1000
    }
}
