package com.martos.launcher

import java.text.Normalizer

/** Una app instalada. key = "paquete/actividad" (lo que se guarda al fijarla). */
data class AppEntry(val key: String, val label: String, val pkg: String)

/** Orden y búsqueda del cajón: sin tildes ni mayúsculas, y primero lo que empieza por lo escrito. */
object AppSearch {
    fun norm(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase().trim()

    fun sorted(apps: List<AppEntry>): List<AppEntry> = apps.sortedWith(compareBy({ norm(it.label) }, { it.key }))

    fun filter(apps: List<AppEntry>, query: String): List<AppEntry> {
        val q = norm(query)
        if (q.isEmpty()) return sorted(apps)
        return sorted(apps.filter { norm(it.label).contains(q) })
            .sortedBy { if (norm(it.label).startsWith(q)) 0 else 1 }
    }
}

/** Listas de apps fijadas (inicio y dock), guardadas en orden como texto. */
object PinList {
    private const val SEP = "|"

    fun encode(keys: List<String>): String = keys.joinToString(SEP)
    fun decode(s: String?): List<String> = s.orEmpty().split(SEP).filter { it.isNotBlank() }

    /** Si está, la quita; si no, la añade al final (si queda sitio). */
    fun toggle(keys: List<String>, key: String, max: Int): List<String> = when {
        key in keys -> keys - key
        keys.size >= max -> keys
        else -> keys + key
    }

    /** Las fijadas que siguen instaladas, en su orden. */
    fun resolve(keys: List<String>, installed: List<AppEntry>): List<AppEntry> {
        val byKey = installed.associateBy { it.key }
        return keys.mapNotNull { byKey[it] }
    }
}

/** Dock de primeras: teléfono, mensajes, cámara y navegador, si existen y sin repetir. */
object DefaultDock {
    fun pick(candidates: List<String?>, max: Int = 4): List<String> = candidates.filterNotNull().distinct().take(max)
}

/** Gestos en el inicio: arriba abre el cajón; abajo, las notificaciones. */
enum class HomeGesture {
    DRAWER, NOTIFICATIONS, NONE;

    companion object {
        const val DISTANCE_DP = 48f
        const val FLING_DP_S = 1000f

        /** [dragDp] negativo = hacia arriba. */
        fun classify(dragDp: Float, velocityDpS: Float): HomeGesture = when {
            dragDp <= -DISTANCE_DP || velocityDpS <= -FLING_DP_S -> DRAWER
            dragDp >= DISTANCE_DP || velocityDpS >= FLING_DP_S -> NOTIFICATIONS
            else -> NONE
        }
    }
}
