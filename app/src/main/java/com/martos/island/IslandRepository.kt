package com.martos.island

import com.martos.island.model.IslandActivity
import com.martos.island.model.IslandState
import com.martos.island.model.Kind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Guarda todas las actividades vivas y elige cuál se muestra en la isla
 * (principal) y cuál en la burbuja (secundaria, de otro tipo).
 */
class IslandRepository(private val now: () -> Long) {
    private val activities = LinkedHashMap<String, IslandActivity>()
    private var enabledKinds: Set<Kind> = Kind.entries.toSet()
    private var blockedPackages: Set<String> = emptySet()

    private val _state = MutableStateFlow(IslandState(null, null))
    val state: StateFlow<IslandState> = _state.asStateFlow()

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
            .sortedWith(compareByDescending<IslandActivity> { it.kind.priority }.thenByDescending { it.updatedAt })
        val primary = visible.firstOrNull()
        val secondary = primary?.let { p -> visible.firstOrNull { it.kind != p.kind } }
        _state.value = IslandState(primary, secondary)
    }

    companion object {
        val shared: IslandRepository by lazy { IslandRepository(System::currentTimeMillis) }
    }
}
