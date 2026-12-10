package com.martos.island.model

/** Tipo de actividad y su prioridad (mayor gana). */
enum class Kind(val priority: Int) {
    CALL(100), ALARM(90), TIMER(80), NAVIGATION(70), MEDIA(60),
    CHARGING(50), DOWNLOAD(40), RECORDING(40), NOTIFICATION(30), SYSTEM(10),
}

enum class ActionIcon { PLAY, PAUSE, PREV, NEXT, ANSWER, HANG_UP, SNOOZE, DISMISS, START, STOP, RESET, OPEN }

/** [reply]: el botón pide texto (Responder); la isla abre un cuadro y le pasa lo escrito. */
data class IslandAction(val label: String, val icon: ActionIcon, val run: () -> Unit) {
    var reply: ((String) -> Unit)? = null
        private set

    constructor(label: String, icon: ActionIcon, run: () -> Unit, reply: ((String) -> Unit)?) : this(label, icon, run) { this.reply = reply }
}

enum class ChargeEvent { PLUGGED, UNPLUGGED, LOW }

enum class SystemType { FLASHLIGHT, SILENT, VIBRATE, HEADPHONES }

/** Algo que está pasando en el teléfono y que la isla puede mostrar. */
sealed interface IslandActivity {
    val key: String
    val kind: Kind
    val updatedAt: Long
    /** null = se queda hasta que alguien la quite. */
    val expiresAt: Long?
    val sourcePackage: String?
    val actions: List<IslandAction>

    data class Call(
        override val key: String, override val updatedAt: Long, override val sourcePackage: String?,
        val callerName: String, val ongoingSince: Long?,
        override val actions: List<IslandAction> = emptyList(), override val expiresAt: Long? = null,
    ) : IslandActivity { override val kind get() = Kind.CALL }

    data class Alarm(
        override val key: String, override val updatedAt: Long, override val sourcePackage: String?,
        val label: String,
        override val actions: List<IslandAction> = emptyList(), override val expiresAt: Long? = null,
    ) : IslandActivity { override val kind get() = Kind.ALARM }

    data class Timer(
        override val key: String, override val updatedAt: Long, override val sourcePackage: String?,
        val label: String, val baseElapsed: Long, val countDown: Boolean, val running: Boolean, val own: Boolean,
        /** Tiempo acumulado mientras estaba en pausa (solo cronómetro propio). */
        val pausedElapsedMs: Long = 0,
        override val actions: List<IslandAction> = emptyList(), override val expiresAt: Long? = null,
        /** false = la app no nos deja leer su tiempo: se enseña "En curso" en vez de un tiempo inventado. */
        val timeKnown: Boolean = true,
        /** Abre la app de origen (Reloj). */
        val onOpen: (() -> Unit)? = null,
    ) : IslandActivity { override val kind get() = Kind.TIMER }

    data class Navigation(
        override val key: String, override val updatedAt: Long, override val sourcePackage: String?,
        val instruction: String, val distance: String?,
        override val actions: List<IslandAction> = emptyList(), override val expiresAt: Long? = null,
    ) : IslandActivity { override val kind get() = Kind.NAVIGATION }

    data class Media(
        override val key: String, override val updatedAt: Long, override val sourcePackage: String?,
        val title: String, val artist: String?, val art: Any?, val isPlaying: Boolean, val positionMs: Long, val durationMs: Long,
        override val actions: List<IslandAction> = emptyList(), override val expiresAt: Long? = null,
        /** Abre la app que está sonando (Spotify, YouTube Music, YouTube…). */
        val onOpen: (() -> Unit)? = null,
    ) : IslandActivity { override val kind get() = Kind.MEDIA }

    data class Charging(
        override val key: String, override val updatedAt: Long, override val sourcePackage: String?,
        val percent: Int, val charging: Boolean, val minutesToFull: Int?, val event: ChargeEvent?,
        override val actions: List<IslandAction> = emptyList(), override val expiresAt: Long? = null,
    ) : IslandActivity { override val kind get() = Kind.CHARGING }

    data class Download(
        override val key: String, override val updatedAt: Long, override val sourcePackage: String?,
        val title: String, val progress: Float?,
        override val actions: List<IslandAction> = emptyList(), override val expiresAt: Long? = null,
    ) : IslandActivity { override val kind get() = Kind.DOWNLOAD }

    data class Recording(
        override val key: String, override val updatedAt: Long, override val sourcePackage: String?,
        val label: String, val since: Long,
        override val actions: List<IslandAction> = emptyList(), override val expiresAt: Long? = null,
        /** En pausa: el tiempo grabado, quieto. null = grabando. */
        val pausedAtMs: Long? = null,
        val onOpen: (() -> Unit)? = null,
    ) : IslandActivity { override val kind get() = Kind.RECORDING }

    data class Notification(
        override val key: String, override val updatedAt: Long, override val sourcePackage: String?,
        val appName: String, val title: String, val text: String, val onOpen: (() -> Unit)?,
        /** Icono de la app que manda el mensaje (Bitmap en Android). */
        val appIcon: Any? = null,
        override val actions: List<IslandAction> = emptyList(), override val expiresAt: Long? = null,
    ) : IslandActivity { override val kind get() = Kind.NOTIFICATION }

    data class SystemState(
        override val key: String, override val updatedAt: Long, override val sourcePackage: String?,
        val type: SystemType, val label: String,
        /** Linterna: brillo de 0 a 1 y cómo cambiarlo (null si el móvil no deja regularlo). */
        val level: Float? = null, val onLevel: ((Float) -> Unit)? = null,
        override val actions: List<IslandAction> = emptyList(), override val expiresAt: Long? = null,
    ) : IslandActivity { override val kind get() = Kind.SYSTEM }
}

/** primary en la isla, secondary en la burbuja y more = el resto de la ruleta (cada toque a la burbuja pasa a la siguiente). */
data class IslandState(val primary: IslandActivity?, val secondary: IslandActivity?, val more: List<IslandActivity> = emptyList()) {
    /** Todas en el orden de la ruleta. */
    val queue: List<IslandActivity> get() = listOfNotNull(primary, secondary) + more
}
