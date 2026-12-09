package com.martos.volume

import android.view.KeyEvent
import com.martos.settings.IslandSettings
import com.martos.settings.VolumeStyle

/** Dónde va la ventana de la barra de volumen y cuánto mide (cabe la barra y el menú de modos). */
data class VolumeWindow(val widthDp: Int, val heightDp: Int, val place: Place) {
    enum class Place { SIDE, BOTTOM, TOP }
}

object VolumeLogic {
    /** +1 subir, -1 bajar, null si la tecla no es nuestra (la gestiona el sistema). */
    fun direction(keyCode: Int, enabled: Boolean): Int? = if (!enabled) null else when (keyCode) {
        KeyEvent.KEYCODE_VOLUME_UP -> 1
        KeyEvent.KEYCODE_VOLUME_DOWN -> -1
        else -> null
    }

    fun percent(level: Int, max: Int): Int = if (max <= 0) 0 else (level * 100 + max / 2) / max

    fun window(s: IslandSettings): VolumeWindow = when (s.volumeStyle) {
        VolumeStyle.ISLAND -> VolumeWindow(s.volumeLengthDp + 50, 160, VolumeWindow.Place.TOP)
        VolumeStyle.BOTTOM -> VolumeWindow(s.volumeLengthDp + 90, 150, VolumeWindow.Place.BOTTOM)
        else -> VolumeWindow(190, s.volumeLengthDp + 140, VolumeWindow.Place.SIDE)
    }
}
