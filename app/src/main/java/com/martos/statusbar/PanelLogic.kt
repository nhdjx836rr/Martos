package com.martos.statusbar

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.pow
import kotlin.math.roundToInt

/** Una ventana que hay en pantalla: su tipo (AccessibilityWindowInfo), dónde empieza, su alto y de qué app es. */
data class Win(val type: Int, val topPx: Int, val heightPx: Int, val pkg: String?)

/**
 * ¿Está bajado el panel de Android? Solo si hay una ventana de la interfaz del sistema que empieza
 * arriba del todo y ocupa buena parte de la pantalla (la barra recogida es fina). Ventanas grandes
 * de otras apps o diálogos del sistema no cuentan: si no, la barra de Martos se escondía sin motivo.
 */
object ShadeDetector {
    const val TYPE_SYSTEM = 3
    const val SYSTEM_UI = "com.android.systemui"

    fun shadeOpen(windows: List<Win>, screenH: Int): Boolean =
        windows.any { it.type == TYPE_SYSTEM && it.pkg == SYSTEM_UI && it.topPx <= 0 && it.heightPx > screenH * 0.4f }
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
