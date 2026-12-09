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
    /** Últimos avisos fijos (cronómetro, grabadora…): cómo son y qué ha decidido la isla. Uno por app. */
    val ongoing: List<String> = emptyList(),
    /** Todo lo que la isla tiene ahora mismo, se vea o no. */
    val live: List<String> = emptyList(),
    /** Últimas notificaciones de cualquier app y qué decidió la isla con cada una. */
    val recent: List<String> = emptyList(),
    /** Ficha completa del último aviso del Reloj y de la Grabadora (canal, vistas, textos, datos). */
    val details: List<String> = emptyList(),
    val volumeKeys: Int = 0,
    val volumeKept: Int = 0,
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
        if (volumeKeys > 0) add("Teclas de volumen: $volumeKeys recibidas, $volumeKept para Martos")
        if (ongoing.isNotEmpty()) {
            add("Avisos fijos:")
            ongoing.forEach { add("· $it") }
        }
    }

    /** Informe completo para copiar y pegar en el chat. */
    fun report(): String = buildString {
        lines().forEach { appendLine(it) }
        if (recent.isNotEmpty()) {
            appendLine("Últimas notificaciones:")
            recent.forEach { appendLine("· $it") }
        }
        if (details.isNotEmpty()) {
            appendLine("Detalle:")
            details.forEach { appendLine("· $it") }
        }
        append("Android ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT}) · ${android.os.Build.MODEL}")
    }

    fun withVolumeKey(kept: Boolean) = copy(volumeKeys = volumeKeys + 1, volumeKept = volumeKept + if (kept) 1 else 0)

    fun withRecent(entry: String): IslandDiagnostics = copy(recent = (listOf(entry) + recent).take(10))

    /** Guarda la última ficha de cada app (Reloj, Grabadora). */
    fun withDetail(entry: String): IslandDiagnostics {
        val app = entry.substringBefore(':')
        return copy(details = (listOf(entry) + details.filter { it.substringBefore(':') != app }).take(3))
    }

    /** Añade un aviso fijo al principio; si la app ya estaba, sustituye su entrada. Guarda 4. */
    fun withOngoing(entry: String): IslandDiagnostics {
        val app = entry.substringBefore(':')
        return copy(ongoing = (listOf(entry) + ongoing.filter { it.substringBefore(':') != app }).take(4))
    }

    companion object {
        private val _current = MutableStateFlow(IslandDiagnostics())
        val current: StateFlow<IslandDiagnostics> = _current.asStateFlow()
        fun update(f: (IslandDiagnostics) -> IslandDiagnostics) = _current.update(f)
    }
}
