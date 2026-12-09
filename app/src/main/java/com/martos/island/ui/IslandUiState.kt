package com.martos.island.ui

import com.martos.island.model.IslandState
import com.martos.island.model.Kind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Mode { IDLE, COMPACT, EXPANDED }

/** Decide si la isla está en reposo, compacta o expandida. */
class IslandUiState(private val now: () -> Long) {
    private val _mode = MutableStateFlow(Mode.IDLE)
    val mode: StateFlow<Mode> = _mode.asStateFlow()
    private var primaryKey: String? = null
    private var lastInteraction = 0L

    /** [fromSwap]: el cambio lo pidió el usuario tocando la burbuja, así que no se expande sola. */
    fun onState(state: IslandState, fromSwap: Boolean = false) {
        val p = state.primary
        if (p == null) {
            primaryKey = null
            _mode.value = Mode.IDLE
            return
        }
        if (p.key != primaryKey) {
            primaryKey = p.key
            if (!fromSwap && p.kind in AUTO_EXPAND) {
                lastInteraction = now()
                _mode.value = Mode.EXPANDED
            } else {
                _mode.value = Mode.COMPACT
            }
        } else if (_mode.value == Mode.IDLE) {
            _mode.value = Mode.COMPACT
        }
    }

    fun onTap() {
        when (_mode.value) {
            Mode.COMPACT -> { lastInteraction = now(); _mode.value = Mode.EXPANDED }
            Mode.EXPANDED -> _mode.value = Mode.COMPACT
            Mode.IDLE -> Unit
        }
    }

    /** Tocar fuera de la isla la cierra si estaba abierta. */
    fun onOutsideTap() {
        if (_mode.value == Mode.EXPANDED) _mode.value = Mode.COMPACT
    }

    /** Al llevarte a otra app (música, reloj, mensajes…) la isla se recoge sola. */
    fun onOpenedApp() {
        if (_mode.value == Mode.EXPANDED) _mode.value = Mode.COMPACT
    }

    fun tick(collapseAfterMs: Long) {
        if (_mode.value == Mode.EXPANDED && now() - lastInteraction > collapseAfterMs) _mode.value = Mode.COMPACT
    }

    fun onInteraction() { lastInteraction = now() }

    companion object {
        /** Lo urgente aparece ya abierto, como un aviso. */
        val AUTO_EXPAND = setOf(Kind.CALL, Kind.ALARM, Kind.NOTIFICATION)
    }
}
