package com.martos.island

data class IntRectLike(val left: Int, val top: Int, val right: Int, val bottom: Int)

/** Dónde está la cámara: la isla se centra en ella. */
object CutoutLocator {
    fun centerX(screenWidthPx: Int, cutoutRect: IntRectLike?): Int =
        cutoutRect?.let { (it.left + it.right) / 2 } ?: (screenWidthPx / 2)

    fun centerY(cutoutRect: IntRectLike?, statusBarPx: Int): Int =
        cutoutRect?.let { (it.top + it.bottom) / 2 } ?: (statusBarPx / 2)
}
