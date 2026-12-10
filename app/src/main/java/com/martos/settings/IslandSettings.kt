package com.martos.settings

import com.martos.island.model.Kind

enum class AnimStyle(val label: String) {
    SPRING("Resorte"), SMOOTH("Suave"), SNAPPY("Rápida"), ELASTIC("Elástica"), GENTLE("Lenta"), JELLY("Gelatina"),
}

enum class HomeIconShape(val label: String) { SQUIRCLE("Redondeado"), CIRCLE("Círculo"), SQUARE("Cuadrado"), ORIGINAL("Original") }

enum class HomeClockStyle(val label: String) { LIGHT("Fino"), BOLD("Grueso"), CENTER("Centrado"), HIDDEN("Sin reloj") }

enum class HomeDockStyle(val label: String) { LIQUID("Líquido"), GLASS("Cristal"), DARK("Oscuro"), NONE("Sin fondo") }

/** Cómo se pintan los iconos: tal cual, tintados con tu color (iconos temáticos) o en blanco y negro. */
enum class HomeIconStyle(val label: String) { ORIGINAL("Original"), THEMED("Tintados"), MONO("Blanco y negro") }

/** Las animaciones del inicio: muelle con rebote, suaves o rápidas. */
enum class HomeMotion(val label: String, val damping: Float, val stiffness: Float) {
    BOUNCY("Con rebote", 0.68f, 420f), SMOOTH("Suaves", 1f, 260f), FAST("Rápidas", 0.85f, 900f),
}

enum class VolumeStyle(val label: String) {
    ISLAND("Isla"), PILL("Píldora"), LINE("Línea"), CARD("Tarjeta"), RING("Anillo"), SEG("Segmentos"), BOTTOM("Abajo"), NEON("Neón"),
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
    /** Barra de volumen propia: sustituye a la del sistema. */
    val volumeEnabled: Boolean = true,
    val volumeStyle: VolumeStyle = VolumeStyle.PILL,
    val volumeColorArgb: Long = 0xFFFFFFFF,
    val volumeDarkBg: Boolean = true,
    val volumeThicknessDp: Int = 10,
    val volumeLengthDp: Int = 200,
    val volumeLeft: Boolean = false,
    /** Números de porcentaje en la isla y en la barra de volumen. */
    val showPercent: Boolean = true,
    /** Color del símbolo de la música (el ecualizador). */
    val mediaColorArgb: Long = 0xFFFFFFFF,
    val volumeShowIcon: Boolean = true,
    val volumeHideMs: Long = 2000,
    /** Pulsaciones para ir de silencio a tope. */
    val volumePresses: Int = 15,
    // Barra de arriba de Martos
    val barEnabled: Boolean = true,
    /** Píldoras a cada lado de la isla (apagado: barra entera de lado a lado). */
    val barPills: Boolean = true,
    val barColorArgb: Long = 0xFF000000,
    val barIconColorArgb: Long = 0xFFFFFFFF,
    val barTextSp: Int = 13,
    val barSeconds: Boolean = false,
    val barDate: Boolean = false,
    val barBatteryPercent: Boolean = true,
    val barNotifIcons: Boolean = true,
    val barMaxNotifIcons: Int = 4,
    val barWifi: Boolean = true,
    val barCell: Boolean = true,
    val barRinger: Boolean = true,
    val barSidePaddingDp: Int = 8,
    /** Pospone un instante los mensajes para que no salga la ventanita de Android (salen en la isla). */
    val hideHeadsUp: Boolean = true,
    // Pantalla de inicio (launcher)
    val homeIconSizeDp: Int = 60,
    val homeIconShape: HomeIconShape = HomeIconShape.SQUIRCLE,
    val homeLabels: Boolean = true,
    val homeColumns: Int = 4,
    val homeClockStyle: HomeClockStyle = HomeClockStyle.LIGHT,
    val homeDockStyle: HomeDockStyle = HomeDockStyle.LIQUID,
    /** De fábrica blanco: el inicio va en blanco y negro. */
    val homeAccentArgb: Long = 0xFFFFFFFF,
    /** Apps fijadas en el inicio, en orden ("paquete/actividad" separadas por |). */
    val homePinned: String = "",
    /** Apps del dock; null = aún sin tocar (se ponen las de siempre). */
    val homeDock: String? = null,
    /** Apps y widgets del inicio en orden (ver HomeLayout); null = aún sin tocar (se monta uno de primeras). */
    val homeLayout: String? = null,
    val homeIconStyle: HomeIconStyle = HomeIconStyle.ORIGINAL,
    val homeMotion: HomeMotion = HomeMotion.BOUNCY,
    /** Fondo de los widgets. */
    val homeCardStyle: HomeDockStyle = HomeDockStyle.LIQUID,
    /** Nombres cambiados: "clave\u001Fnombre" separados por \u001E. */
    val homeRenames: String = "",
    /** Aspecto propio de cada app (forma, estilo, color), ver IconLooks. */
    val homeIconLooks: String = "",
    /** El cajón agrupado por categorías (redes, IA, juegos...) o todo de la A a la Z. */
    val homeDrawerGroups: Boolean = true,
    /** Pinta una franja negra detrás de la barra de Martos que tapa los iconos de la barra de Android. */
    val barCover: Boolean = true,
    /** Deslizar hacia abajo desde la barra abre el panel de Martos (no el de Android). */
    val barPanel: Boolean = true,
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
        volumeThicknessDp = volumeThicknessDp.coerceIn(4, 16),
        volumeLengthDp = volumeLengthDp.coerceIn(140, 300),
        volumeHideMs = volumeHideMs.coerceIn(1000, 6000),
        volumePresses = volumePresses.coerceIn(5, 25),
        barTextSp = barTextSp.coerceIn(10, 18),
        barMaxNotifIcons = barMaxNotifIcons.coerceIn(0, 8),
        barSidePaddingDp = barSidePaddingDp.coerceIn(4, 32),
        homeIconSizeDp = homeIconSizeDp.coerceIn(44, 76),
        homeColumns = homeColumns.coerceIn(3, 6),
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
        val MEDIA_COLORS: List<Pair<String, Long>> = listOf(
            "Blanco" to 0xFFFFFFFF, "Morado" to 0xFFA99CFF, "Azul" to 0xFF6EA8FF, "Verde" to 0xFF4ADE80,
            "Naranja" to 0xFFFFB366, "Rosa" to 0xFFFF5C8A, "Cian" to 0xFF22D3EE,
        )
        val VOLUME_COLORS: List<Pair<String, Long>> = listOf(
            "Blanco" to 0xFFFFFFFF, "Lila" to 0xFF8B7CFF, "Azul" to 0xFF4DA3FF, "Verde" to 0xFF3DDC84,
            "Naranja" to 0xFFFF9F43, "Rosa" to 0xFFFF5C8A, "Cian" to 0xFF22D3EE,
        )
    }
}
