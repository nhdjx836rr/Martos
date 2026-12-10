package com.martos.launcher

/** Un evento de uso de apps (lo que da UsageStatsManager), reducido a lo que hace falta. */
data class UsageEv(val pkg: String, val type: Int, val time: Long) {
    companion object {
        const val RESUMED = 1
        const val PAUSED = 2
    }
}

/** Tiempo de pantalla de hoy, sumado a partir de los eventos de abrir y cerrar apps. */
object ScreenTime {
    fun perApp(events: List<UsageEv>, start: Long, now: Long, ignore: Set<String>): Map<String, Long> {
        val open = HashMap<String, Long>()
        val seen = HashSet<String>()
        val total = HashMap<String, Long>()
        for (e in events.sortedBy { it.time }) {
            if (e.pkg in ignore) continue
            when (e.type) {
                UsageEv.RESUMED -> { if (e.pkg !in open) open[e.pkg] = maxOf(e.time, start) }
                UsageEv.PAUSED -> {
                    val from = open.remove(e.pkg) ?: if (e.pkg !in seen) start else null
                    if (from != null && e.time > from) total[e.pkg] = (total[e.pkg] ?: 0) + (e.time - from)
                }
            }
            seen += e.pkg
        }
        open.forEach { (p, from) -> if (now > from) total[p] = (total[p] ?: 0) + (now - from) }
        return total
    }

    fun format(ms: Long): String {
        val min = ms / 60_000
        val h = min / 60
        val m = min % 60
        return when {
            h == 0L -> "$m min"
            m == 0L -> "$h h"
            else -> "$h h $m min"
        }
    }
}

/** Cómo está el cielo, a partir del código WMO que da Open-Meteo. */
enum class Sky(val label: String) {
    CLEAR("Despejado"), PARTLY("Algunas nubes"), CLOUDY("Nublado"), FOG("Niebla"),
    DRIZZLE("Llovizna"), RAIN("Lluvia"), SNOW("Nieve"), STORM("Tormenta");

    companion object {
        fun of(code: Int): Sky = when (code) {
            0 -> CLEAR
            1, 2 -> PARTLY
            3 -> CLOUDY
            45, 48 -> FOG
            in 51..57 -> DRIZZLE
            in 61..67, in 80..82 -> RAIN
            in 71..77, 85, 86 -> SNOW
            in 95..99 -> STORM
            else -> CLOUDY
        }
    }
}
