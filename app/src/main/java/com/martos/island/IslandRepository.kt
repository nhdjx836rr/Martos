package com.martos.island

import com.martos.island.model.IslandActivity
import com.martos.island.model.IslandState
import com.martos.island.model.Kind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Guarda todas las actividades vivas y elige cuál se muestra en la isla
 * (principal) y cuáles van en la ruleta de la burbuja (hasta 3 más, de otros tipos).
 */
class IslandRepository(private val now: () -> Long) {
    private val activities = LinkedHashMap<String, IslandActivity>()
    private var enabledKinds: Set<Kind> = Kind.entries.toSet()
    private var blockedPackages: Set<String> = emptySet()

    private val _state = MutableStateFlow(IslandState(null, null))
    val state: StateFlow<IslandState> = _state.asStateFlow()

    private val _liveKinds = MutableStateFlow<List<Kind>>(emptyList())
    /** Todo lo que está vivo ahora, en orden, aunque no se vea (para el diagnóstico). */
    val liveKinds: StateFlow<List<Kind>> = _liveKinds.asStateFlow()

    @Synchronized fun upsert(activity: IslandActivity) {
        activities[activity.key] = activity
        recompute()
    }

    @Synchronized fun remove(key: String) {
        if (activities.remove(key) != null) recompute()
    }

    @Synchronized fun prune() {
        val t = now()
        val expired = activities.values.filter { it.expiresAt?.let { e -> e <= t } == true }.map { it.key }
        if (expired.isNotEmpty()) {
            expired.forEach { activities.remove(it) }
            recompute()
        }
    }

    @Synchronized fun setFilter(enabled: Set<Kind>, blockedPackages: Set<String>) {
        this.enabledKinds = enabled
        this.blockedPackages = blockedPackages
        recompute()
    }

    @Synchronized fun get(key: String): IslandActivity? = activities[key]

    private fun recompute() {
        val t = now()
        val visible = activities.values
            .filter { it.kind in enabledKinds }
            .filter { it.sourcePackage == null || it.sourcePackage !in blockedPackages }
            .filter { it.expiresAt?.let { e -> e > t } ?: true }
            .sortedWith(compareByDescending<IslandActivity> { rank(it) }.thenByDescending { it.updatedAt })
        val primary = visible.firstOrNull()
        // Una de cada tipo, hasta MAX_SHOWN: música, carga, cronómetro, grabadora…
        val others = primary?.let { p -> visible.filter { it.kind != p.kind }.distinctBy { it.kind }.take(MAX_SHOWN - 1) }.orEmpty()
        _state.value = IslandState(primary, others.firstOrNull(), others.drop(1))
        _liveKinds.value = visible.map { it.kind }.distinct()
    }

    /**
     * Los avisos cortos (mensajes, enchufar el cargador, linterna, silencio…) pasan delante unos segundos,
     * aunque esté sonando música; solo una llamada o una alarma los tapan.
     */
    private fun rank(a: IslandActivity): Int = if (a.expiresAt != null) FRESH_EVENT_PRIORITY.coerceAtLeast(a.kind.priority) else a.kind.priority

    companion object {
        private const val FRESH_EVENT_PRIORITY = 85
        const val MAX_SHOWN = 4
        val shared: IslandRepository by lazy { IslandRepository(System::currentTimeMillis) }
    }
}
