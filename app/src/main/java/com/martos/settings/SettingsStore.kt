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
        val volOn = booleanPreferencesKey("vol_on")
        val volStyle = stringPreferencesKey("vol_style")
        val volColor = longPreferencesKey("vol_color")
        val volDark = booleanPreferencesKey("vol_dark")
        val volThick = intPreferencesKey("vol_thick")
        val volLen = intPreferencesKey("vol_len")
        val volLeft = booleanPreferencesKey("vol_left")
        val volPct = booleanPreferencesKey("vol_pct")
        val volIcon = booleanPreferencesKey("vol_icon")
        val volHide = longPreferencesKey("vol_hide")
        val volPresses = intPreferencesKey("vol_presses")
        val mediaColor = longPreferencesKey("media_color")
        val barEnabled = booleanPreferencesKey("bar_enabled")
        val barPills = booleanPreferencesKey("bar_pills")
        val homeIcon = intPreferencesKey("home_icon")
        val homeShape = stringPreferencesKey("home_shape")
        val homeLabels = booleanPreferencesKey("home_labels")
        val homeCols = intPreferencesKey("home_cols")
        val homeClock = stringPreferencesKey("home_clock")
        val homeDockStyle = stringPreferencesKey("home_dock_style2")
        val homeAccent = longPreferencesKey("home_accent_bw")
        val homePinned = stringPreferencesKey("home_pinned")
        val homeDock = stringPreferencesKey("home_dock")
        val homeLayout = stringPreferencesKey("home_layout")
        val homeIconStyle = stringPreferencesKey("home_icon_style")
        val homeMotion = stringPreferencesKey("home_motion")
        val homeCardStyle = stringPreferencesKey("home_card_style2")
        val homeRenames = stringPreferencesKey("home_renames")
        val homeIconLooks = stringPreferencesKey("home_icon_looks")
        val homeDrawerGroups = booleanPreferencesKey("home_drawer_groups")
        val barCover = booleanPreferencesKey("bar_cover")
        val barPanel = booleanPreferencesKey("bar_panel")
        val barSeconds = booleanPreferencesKey("bar_seconds")
        val barDate = booleanPreferencesKey("bar_date")
        val barBatteryPercent = booleanPreferencesKey("bar_battery_percent")
        val barNotifIcons = booleanPreferencesKey("bar_notif_icons")
        val barWifi = booleanPreferencesKey("bar_wifi")
        val barCell = booleanPreferencesKey("bar_cell")
        val barRinger = booleanPreferencesKey("bar_ringer")
        val hideHeadsUp = booleanPreferencesKey("hide_heads_up")
        val barColorArgb = longPreferencesKey("bar_color_argb")
        val barIconColorArgb = longPreferencesKey("bar_icon_color_argb")
        val barTextSp = intPreferencesKey("bar_text_sp")
        val barMaxNotifIcons = intPreferencesKey("bar_max_notif_icons")
        val barSidePaddingDp = intPreferencesKey("bar_side_padding_dp")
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
            volumeEnabled = this[K.volOn] ?: d.volumeEnabled,
            volumeStyle = this[K.volStyle]?.let { n -> VolumeStyle.entries.firstOrNull { it.name == n } } ?: d.volumeStyle,
            volumeColorArgb = this[K.volColor] ?: d.volumeColorArgb,
            volumeDarkBg = this[K.volDark] ?: d.volumeDarkBg,
            volumeThicknessDp = this[K.volThick] ?: d.volumeThicknessDp,
            volumeLengthDp = this[K.volLen] ?: d.volumeLengthDp,
            volumeLeft = this[K.volLeft] ?: d.volumeLeft,
            showPercent = this[K.volPct] ?: d.showPercent,
            volumeShowIcon = this[K.volIcon] ?: d.volumeShowIcon,
            volumeHideMs = this[K.volHide] ?: d.volumeHideMs,
            volumePresses = this[K.volPresses] ?: d.volumePresses,
            mediaColorArgb = this[K.mediaColor] ?: d.mediaColorArgb,
            barEnabled = this[K.barEnabled] ?: d.barEnabled,
            barPills = this[K.barPills] ?: d.barPills,
            homeIconSizeDp = this[K.homeIcon] ?: d.homeIconSizeDp,
            homeIconShape = this[K.homeShape]?.let { n -> HomeIconShape.entries.firstOrNull { it.name == n } } ?: d.homeIconShape,
            homeLabels = this[K.homeLabels] ?: d.homeLabels,
            homeColumns = this[K.homeCols] ?: d.homeColumns,
            homeClockStyle = this[K.homeClock]?.let { n -> HomeClockStyle.entries.firstOrNull { it.name == n } } ?: d.homeClockStyle,
            homeDockStyle = this[K.homeDockStyle]?.let { n -> HomeDockStyle.entries.firstOrNull { it.name == n } } ?: d.homeDockStyle,
            homeAccentArgb = this[K.homeAccent] ?: d.homeAccentArgb,
            homePinned = this[K.homePinned] ?: d.homePinned,
            homeDock = this[K.homeDock] ?: d.homeDock,
            homeLayout = this[K.homeLayout] ?: d.homeLayout,
            homeIconStyle = this[K.homeIconStyle]?.let { n -> HomeIconStyle.entries.firstOrNull { it.name == n } } ?: d.homeIconStyle,
            homeMotion = this[K.homeMotion]?.let { n -> HomeMotion.entries.firstOrNull { it.name == n } } ?: d.homeMotion,
            homeCardStyle = this[K.homeCardStyle]?.let { n -> HomeDockStyle.entries.firstOrNull { it.name == n } } ?: d.homeCardStyle,
            homeRenames = this[K.homeRenames] ?: d.homeRenames,
            homeIconLooks = this[K.homeIconLooks] ?: d.homeIconLooks,
            homeDrawerGroups = this[K.homeDrawerGroups] ?: d.homeDrawerGroups,
            barCover = this[K.barCover] ?: d.barCover,
            barPanel = this[K.barPanel] ?: d.barPanel,
            barSeconds = this[K.barSeconds] ?: d.barSeconds,
            barDate = this[K.barDate] ?: d.barDate,
            barBatteryPercent = this[K.barBatteryPercent] ?: d.barBatteryPercent,
            barNotifIcons = this[K.barNotifIcons] ?: d.barNotifIcons,
            barWifi = this[K.barWifi] ?: d.barWifi,
            barCell = this[K.barCell] ?: d.barCell,
            barRinger = this[K.barRinger] ?: d.barRinger,
            hideHeadsUp = this[K.hideHeadsUp] ?: d.hideHeadsUp,
            barColorArgb = this[K.barColorArgb] ?: d.barColorArgb,
            barIconColorArgb = this[K.barIconColorArgb] ?: d.barIconColorArgb,
            barTextSp = this[K.barTextSp] ?: d.barTextSp,
            barMaxNotifIcons = this[K.barMaxNotifIcons] ?: d.barMaxNotifIcons,
            barSidePaddingDp = this[K.barSidePaddingDp] ?: d.barSidePaddingDp,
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
        this[K.volOn] = s.volumeEnabled; this[K.volStyle] = s.volumeStyle.name; this[K.volColor] = s.volumeColorArgb
        this[K.volDark] = s.volumeDarkBg; this[K.volThick] = s.volumeThicknessDp; this[K.volLen] = s.volumeLengthDp
        this[K.volLeft] = s.volumeLeft; this[K.volPct] = s.showPercent; this[K.volIcon] = s.volumeShowIcon; this[K.volHide] = s.volumeHideMs
        this[K.volPresses] = s.volumePresses
        this[K.mediaColor] = s.mediaColorArgb
        this[K.barEnabled] = s.barEnabled
        this[K.barPills] = s.barPills
        this[K.homeIcon] = s.homeIconSizeDp; this[K.homeShape] = s.homeIconShape.name; this[K.homeLabels] = s.homeLabels
        this[K.homeCols] = s.homeColumns; this[K.homeClock] = s.homeClockStyle.name; this[K.homeDockStyle] = s.homeDockStyle.name
        this[K.homeAccent] = s.homeAccentArgb; this[K.homePinned] = s.homePinned
        s.homeDock?.let { this[K.homeDock] = it } ?: remove(K.homeDock)
        s.homeLayout?.let { this[K.homeLayout] = it } ?: remove(K.homeLayout)
        this[K.homeIconStyle] = s.homeIconStyle.name; this[K.homeMotion] = s.homeMotion.name
        this[K.homeCardStyle] = s.homeCardStyle.name; this[K.homeRenames] = s.homeRenames; this[K.homeIconLooks] = s.homeIconLooks; this[K.homeDrawerGroups] = s.homeDrawerGroups; this[K.barCover] = s.barCover
        this[K.barPanel] = s.barPanel
        this[K.barSeconds] = s.barSeconds
        this[K.barDate] = s.barDate
        this[K.barBatteryPercent] = s.barBatteryPercent
        this[K.barNotifIcons] = s.barNotifIcons
        this[K.barWifi] = s.barWifi
        this[K.barCell] = s.barCell
        this[K.barRinger] = s.barRinger
        this[K.hideHeadsUp] = s.hideHeadsUp
        this[K.barColorArgb] = s.barColorArgb
        this[K.barIconColorArgb] = s.barIconColorArgb
        this[K.barTextSp] = s.barTextSp
        this[K.barMaxNotifIcons] = s.barMaxNotifIcons
        this[K.barSidePaddingDp] = s.barSidePaddingDp
    }
}
