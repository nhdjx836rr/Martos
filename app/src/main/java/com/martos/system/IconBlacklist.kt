package com.martos.system

/**
 * Lista de iconos que la barra de Android esconde (ajuste "icon_blacklist").
 * Martos añade los que ya dibuja él y respeta los que el usuario ya tuviera ocultos.
 */
object IconBlacklist {
    /** Los que dibuja la barra de Martos (o que sobran con ella). */
    val MARTOS = listOf(
        "clock", "wifi", "mobile", "battery", "airplane", "alarm_clock", "bluetooth", "zen", "volume", "mute",
        "headset", "rotate", "hotspot", "location", "cast", "nfc", "vpn", "data_saver", "ethernet", "speakerphone", "managed_profile",
    )
    private val CORE = listOf("clock", "wifi", "mobile", "battery")

    fun hiding(previous: String?): String =
        (parse(previous) + MARTOS).distinct().joinToString(",")

    /** Ya está aplicada (los iconos principales escondidos). */
    fun isHiding(current: String?): Boolean = parse(current).containsAll(CORE)

    private fun parse(v: String?): List<String> = v.orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }
}
