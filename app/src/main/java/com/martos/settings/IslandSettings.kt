package com.martos.settings

import com.martos.island.model.Kind

enum class AnimStyle(val label: String) {
    SPRING("Resorte"), SMOOTH("Suave"), SNAPPY("Rápida"), ELASTIC("Elástica"), GENTLE("Lenta"), JELLY("Gelatina"),
}

/** Todo lo que se puede personalizar de la isla. Los valores de fábrica salen de la maqueta validada. */
data class IslandSettings(
    val widthDp: Int = 84,
    val heightDp: Int = 30,
    val offsetXDp: Int = 0,
    val offsetYDp: Int = 0,
    val cornerPercent: Int = 50,
    val colorArgb: Long = 0xFF000000,
    val alpha: Float = 1f,
    val glow: Boolean = false,
    val glowColorArgb: Long = 0xFF8B7CFF,
    val useMaterialYou: Boolean = false,
    val enabledKinds: Set<Kind> = Kind.entries.toSet(),
    val blockedPackages: Set<String> = emptySet(),
    val animSpeed: Float = 1f,
    val animStyle: AnimStyle = AnimStyle.SPRING,
    val collapseAfterMs: Long = 4000,
    val haptics: Boolean = true,
    val hideInFullscreen: Boolean = true,
    /** Interruptor "Isla activada" de la app. */
    val enabled: Boolean = true,
    /** Encendido: la píldora se ve siempre. Apagado: en reposo se esconde dentro de la cámara. */
    val alwaysVisible: Boolean = true,
) {
    fun clamped(): IslandSettings = copy(
        widthDp = widthDp.coerceIn(60, 140),
        heightDp = heightDp.coerceIn(24, 40),
        offsetXDp = offsetXDp.coerceIn(-200, 200),
        offsetYDp = offsetYDp.coerceIn(-50, 300),
        cornerPercent = cornerPercent.coerceIn(0, 50),
        alpha = if (alpha.isNaN()) 1f else alpha.coerceIn(0.2f, 1f),
        animSpeed = if (animSpeed.isNaN()) 1f else animSpeed.coerceIn(0.5f, 2f),
        collapseAfterMs = collapseAfterMs.coerceIn(1000, 15000),
    )

    /** Ancho de la isla compacta: nunca sale de la zona segura entre la hora y los iconos. */
    fun compactWidthDp(): Int = maxOf(widthDp + 64, 132).coerceAtMost(SAFE_ZONE_DP)

    companion object {
        const val SAFE_ZONE_DP = 168
        val PALETTE: List<Pair<String, Long>> = listOf(
            "Negro" to 0xFF000000, "Grafito" to 0xFF1C1B22, "Índigo" to 0xFF221A4A,
            "Océano" to 0xFF0C2B3E, "Bosque" to 0xFF0F2A1D, "Vino" to 0xFF3A1222,
            "Ciruela" to 0xFF2E1438, "Pizarra" to 0xFF1E2630, "Café" to 0xFF2B1D14,
            "Medianoche" to 0xFF0B1030, "Musgo" to 0xFF1F2A12, "Granate" to 0xFF2A0E0E,
        )
    }
}
