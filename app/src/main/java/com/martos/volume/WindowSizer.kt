package com.martos.volume

/**
 * Decide cuándo se ajusta la ventana de la barra de volumen a lo que se ve.
 * Cambiar el tamaño de una ventana mientras la barra está en pantalla la hace dar un bote arriba y abajo,
 * así que mientras se ve nunca se toca: el ajuste se guarda y se aplica al esconderse.
 */
class WindowSizer {
    private var applied: Pair<Int, Int>? = null
    private var pending: Pair<Int, Int>? = null
    private var measured: Pair<Int, Int>? = null
    private var window: Pair<VolumeWindow, Boolean>? = null

    /** Nueva medida de la barra. Devuelve el tamaño a poner ya, o null si no hay que tocar nada ahora. */
    fun onContent(size: Pair<Int, Int>?, visible: Boolean): Pair<Int, Int>? {
        if (size == null) return null
        measured = size
        if (size == applied) { pending = null; return null }
        if (visible) { pending = size; return null }
        pending = null
        applied = size
        return size
    }

    /** La barra ya se escondió: si quedó un ajuste guardado, toca ahora. */
    fun onHidden(): Pair<Int, Int>? = pending?.also { applied = it; pending = null }

    /**
     * Ajustes nuevos. true si la ventana es de otro tipo (estilo, largo o lado) y hay que volver al tamaño base.
     * La medida del estilo anterior no vale (la tarjeta no mide lo que la isla): se olvida y se mide de nuevo,
     * si no la ventana se quedaba con el tamaño viejo y recortaba la barra o su panel.
     */
    fun onWindow(w: VolumeWindow, left: Boolean): Boolean {
        val key = w to left
        if (key == window) return false
        window = key
        applied = null
        pending = null
        measured = null
        return true
    }
}
