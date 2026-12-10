package com.martos.island.ui

import com.martos.island.model.IslandState

/**
 * Ruleta de la burbuja: cada toque pone en grande la actividad de la burbuja, y la burbuja pasa a la siguiente.
 * La elección va atada a lo que mandaba al elegir (anchor): si llega algo nuevo (una llamada, enchufar
 * el cargador), la elección se olvida y manda la prioridad.
 */
object SwapSelection {
    data class Choice(val anchor: String, val key: String)

    fun shown(state: IslandState, choice: Choice?): IslandState {
        val p = state.primary ?: return state
        if (choice == null || choice.anchor != p.key) return state
        val q = state.queue
        val i = q.indexOfFirst { it.key == choice.key }
        if (i <= 0) return state
        val r = q.drop(i) + q.take(i)
        return IslandState(r[0], r.getOrNull(1), r.drop(2))
    }

    /** Lo que queda elegido tras tocar la burbuja viendo [shown]. */
    fun next(state: IslandState, shown: IslandState): Choice? {
        val p = state.primary ?: return null
        val s = shown.secondary ?: return null
        return Choice(p.key, s.key)
    }
}
