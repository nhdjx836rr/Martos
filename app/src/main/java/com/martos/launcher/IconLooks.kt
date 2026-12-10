package com.martos.launcher

import com.martos.settings.HomeIconShape
import com.martos.settings.HomeIconStyle

/** Cómo se ve una app en concreto: lo que no se cambia (null) sigue lo general del inicio. */
data class IconLook(val shape: HomeIconShape?, val style: HomeIconStyle?, val color: Long?) {
    val isDefault get() = shape == null && style == null && color == null
}

/** El aspecto de cada app guardado como texto: una línea por app (clave, forma, estilo, color). */
object IconLooks {
    fun encode(m: Map<String, IconLook>): String = m.filterValues { !it.isDefault }.entries.joinToString("\n") { (k, v) ->
        "$k\t${v.shape?.name.orEmpty()}\t${v.style?.name.orEmpty()}\t${v.color?.let { java.lang.Long.toHexString(it) }.orEmpty()}"
    }

    fun decode(s: String?): Map<String, IconLook> = s.orEmpty().split("\n").mapNotNull { line ->
        val p = line.split("\t")
        val key = p.getOrNull(0)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val look = IconLook(
            HomeIconShape.entries.firstOrNull { it.name == p.getOrNull(1) },
            HomeIconStyle.entries.firstOrNull { it.name == p.getOrNull(2) },
            p.getOrNull(3)?.takeIf { it.isNotBlank() }?.toLongOrNull(16),
        )
        if (look.isDefault) null else key to look
    }.toMap()

    @Volatile private var last: Pair<String, Map<String, IconLook>> = "" to emptyMap()

    /** Igual que decode, pero recuerda el último texto (muchos iconos lo piden a la vez). */
    fun cachedDecode(s: String?): Map<String, IconLook> {
        val str = s.orEmpty()
        val l = last
        if (l.first == str) return l.second
        return decode(str).also { last = str to it }
    }

    fun set(s: String?, key: String, look: IconLook): String = encode(decode(s).toMutableMap().apply { if (look.isDefault) remove(key) else put(key, look) })
}
