package com.martos.settings

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.martos.island.model.Kind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.islandStore by preferencesDataStore(
    "island",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class SettingsStore(context: Context) {
    private val store = context.applicationContext.islandStore

    val settings: Flow<IslandSettings> = store.data.map { it.toSettings().clamped() }

    suspend fun update(transform: (IslandSettings) -> IslandSettings) {
        store.edit { prefs ->
            val next = transform(prefs.toSettings().clamped()).clamped()
            prefs.write(next)
        }
    }

    private object K {
        val width = intPreferencesKey("width")
        val height = intPreferencesKey("height")
        val offX = intPreferencesKey("offset_x")
        val offY = intPreferencesKey("offset_y")
        val corner = intPreferencesKey("corner")
        val color = longPreferencesKey("color")
        val alpha = floatPreferencesKey("alpha")
        val glow = booleanPreferencesKey("glow")
        val glowColor = longPreferencesKey("glow_color")
        val materialYou = booleanPreferencesKey("material_you")
        val kinds = stringSetPreferencesKey("enabled_kinds")
        val blocked = stringSetPreferencesKey("blocked_packages")
        val speed = floatPreferencesKey("anim_speed")
        val style = stringPreferencesKey("anim_style")
        val collapse = longPreferencesKey("collapse_after")
        val haptics = booleanPreferencesKey("haptics")
        val hideFs = booleanPreferencesKey("hide_fullscreen")
        val enabled = booleanPreferencesKey("enabled")
        val alwaysVisible = booleanPreferencesKey("always_visible")
    }

    private fun Preferences.toSettings(): IslandSettings {
        val d = IslandSettings()
        return IslandSettings(
            widthDp = this[K.width] ?: d.widthDp,
            heightDp = this[K.height] ?: d.heightDp,
            offsetXDp = this[K.offX] ?: d.offsetXDp,
            offsetYDp = this[K.offY] ?: d.offsetYDp,
            cornerPercent = this[K.corner] ?: d.cornerPercent,
            colorArgb = this[K.color] ?: d.colorArgb,
            alpha = this[K.alpha] ?: d.alpha,
            glow = this[K.glow] ?: d.glow,
            glowColorArgb = this[K.glowColor] ?: d.glowColorArgb,
            useMaterialYou = this[K.materialYou] ?: d.useMaterialYou,
            enabledKinds = this[K.kinds]?.mapNotNull { n -> Kind.entries.firstOrNull { it.name == n } }?.toSet() ?: d.enabledKinds,
            blockedPackages = this[K.blocked] ?: d.blockedPackages,
            animSpeed = this[K.speed] ?: d.animSpeed,
            animStyle = this[K.style]?.let { n -> AnimStyle.entries.firstOrNull { it.name == n } } ?: d.animStyle,
            collapseAfterMs = this[K.collapse] ?: d.collapseAfterMs,
            haptics = this[K.haptics] ?: d.haptics,
            hideInFullscreen = this[K.hideFs] ?: d.hideInFullscreen,
            enabled = this[K.enabled] ?: d.enabled,
            alwaysVisible = this[K.alwaysVisible] ?: d.alwaysVisible,
        )
    }

    private fun androidx.datastore.preferences.core.MutablePreferences.write(s: IslandSettings) {
        this[K.width] = s.widthDp; this[K.height] = s.heightDp
        this[K.offX] = s.offsetXDp; this[K.offY] = s.offsetYDp
        this[K.corner] = s.cornerPercent; this[K.color] = s.colorArgb; this[K.alpha] = s.alpha
        this[K.glow] = s.glow; this[K.glowColor] = s.glowColorArgb; this[K.materialYou] = s.useMaterialYou
        this[K.kinds] = s.enabledKinds.map { it.name }.toSet(); this[K.blocked] = s.blockedPackages
        this[K.speed] = s.animSpeed; this[K.style] = s.animStyle.name; this[K.collapse] = s.collapseAfterMs
        this[K.haptics] = s.haptics; this[K.hideFs] = s.hideInFullscreen; this[K.enabled] = s.enabled; this[K.alwaysVisible] = s.alwaysVisible
    }
}
