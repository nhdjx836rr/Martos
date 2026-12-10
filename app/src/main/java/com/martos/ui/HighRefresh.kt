package com.martos.ui

import android.view.Display
import android.view.Window
import android.view.WindowManager

/** Pide a Android la tasa de refresco más alta de la pantalla (90/120 Hz) sin cambiar la resolución. */
object HighRefresh {
    fun bestModeId(display: Display?): Int {
        display ?: return 0
        val cur = display.mode
        return display.supportedModes
            .filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }
            .maxByOrNull { it.refreshRate }?.modeId ?: 0
    }

    fun apply(window: Window) {
        val id = runCatching { bestModeId(window.context.display) }.getOrDefault(0)
        if (id != 0) window.attributes = window.attributes.apply { preferredDisplayModeId = id }
    }

    fun apply(params: WindowManager.LayoutParams, display: Display?) {
        val id = runCatching { bestModeId(display) }.getOrDefault(0)
        if (id != 0) params.preferredDisplayModeId = id
    }
}
