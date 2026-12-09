package com.martos.island

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Qué está haciendo la isla, paso a paso. Se muestra en la pantalla de inicio para depurar sin cable. */
data class IslandDiagnostics(
    val connected: Boolean = false,
    val windowAdded: Boolean = false,
    val windowError: String? = null,
    val visible: Boolean = false,
    val hiddenReason: String? = null,
    val activity: String? = null,
    /** Cómo es la última notificación de la app Reloj (para que el cronómetro del sistema salga en la isla). */
    val clockNotif: String? = null,
    /** Todo lo que la isla tiene ahora mismo, se vea o no. */
    val live: List<String> = emptyList(),
) {
    fun lines(): List<String> = buildList {
        add("Servicio de la isla: " + if (connected) "conectado" else "no conectado")
        if (!connected) return@buildList
        add("Ventana: " + when {
            windowAdded -> "añadida"
            windowError != null -> "error ($windowError)"
            else -> "sin añadir"
        })
        add("Isla: " + if (visible) "visible" else "oculta" + (hiddenReason?.let { " ($it)" } ?: ""))
        add("Mostrando: " + (activity ?: "nada (reposo)"))
        if (live.isNotEmpty()) add("Activo: " + live.joinToString(", "))
        clockNotif?.let { add("Reloj: $it") }
    }

    companion object {
        private val _current = MutableStateFlow(IslandDiagnostics())
        val current: StateFlow<IslandDiagnostics> = _current.asStateFlow()
        fun update(f: (IslandDiagnostics) -> IslandDiagnostics) = _current.update(f)
    }
}
