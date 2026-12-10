package com.martos.launcher

/** Grupos del cajón, en el orden en que salen. */
enum class AppCategory(val label: String) {
    SOCIAL("Redes sociales"),
    AI("IA"),
    ENTERTAINMENT("Entretenimiento"),
    GAMES("Juegos"),
    PHOTO("Fotos y vídeo"),
    SHOPPING("Compras"),
    TRAVEL("Mapas y viajes"),
    PRODUCTIVITY("Productividad"),
    UTILITIES("Utilidades"),
    OTHER("Otras"),
}

/**
 * Pone cada app en su grupo: primero por apps conocidas (por su paquete), luego por la categoría que
 * declara la app en Android, y las del sistema a utilidades. Lo demás, a "Otras".
 */
object AppCategories {
    private val prefixes: List<Pair<String, AppCategory>> = listOf(
        // IA
        "com.openai." to AppCategory.AI, "com.anthropic." to AppCategory.AI, "com.google.android.apps.bard" to AppCategory.AI,
        "ai.perplexity." to AppCategory.AI, "com.microsoft.copilot" to AppCategory.AI, "com.deepseek." to AppCategory.AI,
        "ai.x.grok" to AppCategory.AI, "ai.character." to AppCategory.AI, "com.quora.poe" to AppCategory.AI, "ai.mistral." to AppCategory.AI,
        "com.google.android.apps.gemini" to AppCategory.AI,
        // Redes y mensajes
        "com.whatsapp" to AppCategory.SOCIAL, "com.instagram." to AppCategory.SOCIAL, "com.facebook." to AppCategory.SOCIAL,
        "com.twitter.android" to AppCategory.SOCIAL, "org.telegram." to AppCategory.SOCIAL, "com.snapchat." to AppCategory.SOCIAL,
        "com.zhiliaoapp.musically" to AppCategory.SOCIAL, "com.ss.android.ugc." to AppCategory.SOCIAL, "com.discord" to AppCategory.SOCIAL,
        "com.reddit." to AppCategory.SOCIAL, "com.linkedin." to AppCategory.SOCIAL, "com.pinterest" to AppCategory.SOCIAL,
        "com.bereal." to AppCategory.SOCIAL, "org.thoughtcrime.securesms" to AppCategory.SOCIAL, "com.google.android.apps.messaging" to AppCategory.SOCIAL,
        "com.samsung.android.messaging" to AppCategory.SOCIAL, "com.tencent.mm" to AppCategory.SOCIAL, "jp.naver.line" to AppCategory.SOCIAL,
        "com.tumblr" to AppCategory.SOCIAL, "com.bluesky" to AppCategory.SOCIAL, "xyz.blueskyweb." to AppCategory.SOCIAL,
        // Entretenimiento
        "com.google.android.youtube" to AppCategory.ENTERTAINMENT, "com.google.android.apps.youtube" to AppCategory.ENTERTAINMENT,
        "com.netflix." to AppCategory.ENTERTAINMENT, "com.spotify." to AppCategory.ENTERTAINMENT, "tv.twitch." to AppCategory.ENTERTAINMENT,
        "com.amazon.avod" to AppCategory.ENTERTAINMENT, "com.disney." to AppCategory.ENTERTAINMENT, "com.wbd." to AppCategory.ENTERTAINMENT,
        "com.hbo." to AppCategory.ENTERTAINMENT, "com.soundcloud." to AppCategory.ENTERTAINMENT, "deezer.android" to AppCategory.ENTERTAINMENT,
        "com.crunchyroll." to AppCategory.ENTERTAINMENT, "com.apple.android.music" to AppCategory.ENTERTAINMENT, "com.plexapp." to AppCategory.ENTERTAINMENT,
        "com.kick." to AppCategory.ENTERTAINMENT, "es.rtve." to AppCategory.ENTERTAINMENT, "com.atresmedia." to AppCategory.ENTERTAINMENT,
        // Juegos
        "com.supercell." to AppCategory.GAMES, "com.king." to AppCategory.GAMES, "com.mojang." to AppCategory.GAMES, "com.roblox." to AppCategory.GAMES,
        "com.epicgames." to AppCategory.GAMES, "com.activision." to AppCategory.GAMES, "com.miHoYo." to AppCategory.GAMES, "com.HoYoverse." to AppCategory.GAMES,
        "com.tencent.ig" to AppCategory.GAMES, "com.dts.freefire" to AppCategory.GAMES, "com.innersloth." to AppCategory.GAMES, "com.ea." to AppCategory.GAMES,
        "com.gameloft." to AppCategory.GAMES, "com.rovio." to AppCategory.GAMES, "com.miniclip." to AppCategory.GAMES, "com.nianticlabs." to AppCategory.GAMES,
        // Fotos y vídeo
        "com.google.android.apps.photos" to AppCategory.PHOTO, "com.google.android.GoogleCamera" to AppCategory.PHOTO, "com.sec.android.app.camera" to AppCategory.PHOTO,
        "com.sec.android.gallery3d" to AppCategory.PHOTO, "com.miui.gallery" to AppCategory.PHOTO, "com.android.camera" to AppCategory.PHOTO,
        "com.lemon.lvoverseas" to AppCategory.PHOTO, "com.adobe." to AppCategory.PHOTO, "com.picsart." to AppCategory.PHOTO, "com.niksoftware.snapseed" to AppCategory.PHOTO,
        // Compras
        "com.amazon.mShop" to AppCategory.SHOPPING, "com.zzkko" to AppCategory.SHOPPING, "com.alibaba.aliexpress" to AppCategory.SHOPPING,
        "com.einnovation.temu" to AppCategory.SHOPPING, "com.wallapop" to AppCategory.SHOPPING, "fr.vinted" to AppCategory.SHOPPING, "com.ebay." to AppCategory.SHOPPING,
        "com.android.vending" to AppCategory.SHOPPING,
        // Mapas y viajes
        "com.google.android.apps.maps" to AppCategory.TRAVEL, "com.waze" to AppCategory.TRAVEL, "com.ubercab" to AppCategory.TRAVEL,
        "com.booking" to AppCategory.TRAVEL, "com.airbnb." to AppCategory.TRAVEL, "com.cabify." to AppCategory.TRAVEL, "com.bolt." to AppCategory.TRAVEL,
        // Productividad
        "com.google.android.gm" to AppCategory.PRODUCTIVITY, "com.google.android.calendar" to AppCategory.PRODUCTIVITY, "com.google.android.apps.docs" to AppCategory.PRODUCTIVITY,
        "com.microsoft." to AppCategory.PRODUCTIVITY, "com.notion." to AppCategory.PRODUCTIVITY, "com.google.android.keep" to AppCategory.PRODUCTIVITY,
        "com.samsung.android.calendar" to AppCategory.PRODUCTIVITY, "com.slack" to AppCategory.PRODUCTIVITY, "us.zoom." to AppCategory.PRODUCTIVITY,
    )

    // Categorías de ApplicationInfo (CATEGORY_GAME = 0 ... CATEGORY_ACCESSIBILITY = 8).
    private fun fromAndroid(cat: Int): AppCategory? = when (cat) {
        0 -> AppCategory.GAMES
        1, 2 -> AppCategory.ENTERTAINMENT
        3 -> AppCategory.PHOTO
        4 -> AppCategory.SOCIAL
        5 -> AppCategory.PRODUCTIVITY // noticias y lectura
        6 -> AppCategory.TRAVEL
        7 -> AppCategory.PRODUCTIVITY
        8 -> AppCategory.UTILITIES
        else -> null
    }

    private val systemPrefixes = listOf("com.android.", "com.google.android.", "com.samsung.", "com.sec.", "com.miui.", "com.xiaomi.", "com.oneplus.", "com.oplus.", "com.coloros.", "com.motorola.")

    fun of(app: AppEntry): AppCategory {
        prefixes.firstOrNull { app.pkg.startsWith(it.first) }?.let { return it.second }
        fromAndroid(app.category)?.let { return it }
        if (systemPrefixes.any { app.pkg.startsWith(it) }) return AppCategory.UTILITIES
        return AppCategory.OTHER
    }

    /** Las apps por grupos (en el orden de [AppCategory]), cada grupo ordenado por nombre; sin grupos vacíos. */
    fun group(apps: List<AppEntry>): List<Pair<AppCategory, List<AppEntry>>> {
        val by = apps.groupBy { of(it) }
        return AppCategory.entries.mapNotNull { c -> by[c]?.let { c to AppSearch.sorted(it) } }
    }
}
