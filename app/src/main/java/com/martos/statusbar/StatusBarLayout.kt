package com.martos.statusbar

/** full = cabe el grupo entero; compact = cabe quitando lo opcional (iconos de avisos o el % de batería). */
data class SideFit(val full: Boolean, val compact: Boolean)

/**
 * La barra se aparta de la isla: cada lado enseña lo que cabe entre el borde de la pantalla
 * y la isla (con un hueco), y lo demás se desvanece. Todo en dp.
 */
object StatusBarLayout {
    const val GAP_DP = 6f
    const val FADE_MS = 220

    /** Sitio libre a un lado: desde el margen de la pantalla hasta el borde de la isla, menos el hueco. */
    fun available(screenWidthDp: Float, paddingDp: Float, islandLeft: Float, islandRight: Float, leftSide: Boolean): Float =
        (if (leftSide) islandLeft - paddingDp else screenWidthDp - paddingDp - islandRight) - GAP_DP

    /** Por debajo de esto una píldora no cabe nada: mejor que desaparezca a que quede una rayita. */
    const val MIN_PILL_DP = 28f

    /** Ancho de la píldora de un lado: llena el sitio hasta la isla y se esfuma si no queda sitio. */
    fun pillWidth(availableDp: Float): Float = if (availableDp < MIN_PILL_DP) 0f else availableDp

    /** Cuántos iconos caben (en orden de importancia): se quedan los primeros, nunca se aprietan. */
    fun keepFitting(widths: List<Float>, spacing: Float, availableDp: Float): Int {
        var used = 0f
        widths.forEachIndexed { i, w ->
            used += w + if (i > 0) spacing else 0f
            if (used > availableDp + 0.001f) return i
        }
        return widths.size
    }

    /** Con la isla abierta las píldoras se funden en ella; al cerrarse vuelven a salir de ella. */
    fun absorbTarget(expanded: Boolean): Float = if (expanded) 1f else 0f

    fun fit(availableDp: Float, fullDp: Float, compactDp: Float): SideFit =
        SideFit(full = fullDp <= availableDp, compact = compactDp <= availableDp)
}
