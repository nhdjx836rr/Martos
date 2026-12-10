package com.martos.statusbar

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.pow
import kotlin.math.roundToInt

/** Una ventana que hay en pantalla: su tipo (AccessibilityWindowInfo) y su alto en píxeles. */
data class Win(val type: Int, val heightPx: Int)

/** ¿Está bajado el panel de Android? Lo dice una ventana del sistema grande (la barra recogida es fina). */
object ShadeDetector {
    const val TYPE_SYSTEM = 3

    fun shadeOpen(windows: List<Win>, screenH: Int): Boolean =
        windows.any { it.type == TYPE_SYSTEM && it.heightPx > screenH * 0.3f }
}

/** El panel de Martos sigue al dedo: medio alto de pantalla de recorrido lo abre entero. */
object PanelGesture {
    fun progress(dragPx: Float, screenH: Float): Float = (dragPx / (screenH * 0.6f)).coerceIn(0f, 1f)

    fun opens(progress: Float, velocityDpS: Float): Boolean = when {
        velocityDpS > 600f -> true
        velocityDpS < -600f -> false
        else -> progress > 0.3f
    }
}

/** Órdenes al panel desde la barra o desde el inicio (mismo proceso). */
sealed interface PanelEvent {
    /** El dedo baja [dyPx] píxeles más (negativo = sube). */
    data class Drag(val dyPx: Float) : PanelEvent
    data class Release(val velocityDpS: Float) : PanelEvent
    data object Open : PanelEvent
    data object Close : PanelEvent
}

object PanelBus {
    val events = MutableSharedFlow<PanelEvent>(extraBufferCapacity = 128)
    /** Hay un panel de Martos que escucha (el servicio está activo y el panel encendido). */
    val available = MutableStateFlow(false)
    /** El panel está abierto (aunque sea un poco). */
    val open = MutableStateFlow(false)
}

/** Cuentas del panel que no dependen de Android. */
object PanelControls {
    private const val GAMMA = 2.2f

    /** El ojo ve el brillo en curva: la barra a la mitad no es la mitad de luz. */
    fun brightnessValue(fraction: Float, max: Int): Int = (fraction.coerceIn(0f, 1f).pow(GAMMA) * max).roundToInt().coerceIn(0, max)

    fun brightnessFraction(value: Int, max: Int): Float =
        if (max <= 0) 0f else (value.coerceIn(0, max).toFloat() / max).pow(1f / GAMMA)
}
