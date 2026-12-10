package com.martos.launcher

import java.text.Normalizer

/** Una app instalada. key = "paquete/actividad" (lo que se guarda al fijarla). */
/** Una app del cajón. [category]: la categoría que declara la app en Android (-1 si ninguna). */
data class AppEntry(val key: String, val label: String, val pkg: String, val category: Int = -1)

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

/** Nombres que el usuario ha cambiado a sus apps. Vacío = vuelve al nombre de la app. */
object Renames {
    private const val PAIR = '\u001F'
    private const val ITEM = '\u001E'

    fun decode(s: String): Map<String, String> = s.split(ITEM).mapNotNull { e ->
        val i = e.indexOf(PAIR)
        if (i <= 0) null else e.substring(0, i) to e.substring(i + 1)
    }.toMap()

    fun encode(m: Map<String, String>): String = m.entries.joinToString(ITEM.toString()) { "${it.key}$PAIR${it.value}" }

    fun set(s: String, key: String, name: String): String {
        val m = decode(s).toMutableMap()
        val clean = name.replace(PAIR, ' ').replace(ITEM, ' ').trim()
        if (clean.isEmpty()) m.remove(key) else m[key] = clean
        return encode(m)
    }
}

/**
 * El cajón con poco recorrido, como en iOS: un deslizamiento corto (o un toque rápido) basta para
 * abrirlo o cerrarlo, y si al final el dedo vuelve hacia atrás, se queda como estaba.
 */
object DrawerGesture {
    const val MIN_DP = 32f
    const val FLICK_DP_S = 250f

    /** [movedDp] hacia arriba (positivo); [velocityDpS] con el signo de la pantalla (negativo = hacia arriba). */
    fun opens(movedDp: Float, velocityDpS: Float): Boolean = when {
        velocityDpS > FLICK_DP_S -> false
        velocityDpS < -FLICK_DP_S -> true
        else -> movedDp >= MIN_DP
    }

    /** [pulledDp] hacia abajo (positivo). */
    fun closes(pulledDp: Float, velocityDpS: Float): Boolean = when {
        velocityDpS < -FLICK_DP_S -> false
        velocityDpS > FLICK_DP_S -> true
        else -> pulledDp >= MIN_DP
    }
}
