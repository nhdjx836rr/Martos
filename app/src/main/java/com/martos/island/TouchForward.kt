package com.martos.island

/**
 * La isla se dibuja en una ventana ancha que nunca cambia de tamaño (así no da tirones),
 * y los toques los recoge una ventana pequeña e invisible, centrada en el mismo punto.
 */
object TouchForward {
    /** Cuánto hay que desplazar un toque de la ventana pequeña para que caiga en el mismo sitio de la grande. */
    fun offsetX(drawWidth: Int, touchWidth: Int): Float = (drawWidth - touchWidth) / 2f
}
