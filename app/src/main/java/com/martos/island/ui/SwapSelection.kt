package com.martos.island.ui

import com.martos.island.model.IslandState

/**
 * El usuario elige qué actividad ver en grande tocando la burbuja. Guardamos la key elegida,
 * no un "intercambiado sí/no": si llega algo más urgente (una llamada), manda la prioridad.
 */
object SwapSelection {
    fun shown(state: IslandState, chosenKey: String?): IslandState {
        val p = state.primary ?: return state
        val s = state.secondary ?: return state
        return if (chosenKey != null && s.key == chosenKey) IslandState(s, p) else state
    }
}
