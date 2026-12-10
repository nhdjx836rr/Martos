package com.martos.sources

/** Lo que nos interesa de una notificación, sin depender de Android (así se puede probar). */
data class NotifInfo(
    val key: String,
    val pkg: String,
    val appName: String,
    val category: String?,
    val title: String?,
    val text: String?,
    val ongoing: Boolean,
    val usesChronometer: Boolean,
    val chronometerCountDown: Boolean,
    val whenMs: Long,
    val progress: Int,
    val progressMax: Int,
    val progressIndeterminate: Boolean,
    val actions: List<Pair<String, () -> Unit>>,
    val onOpen: (() -> Unit)?,
    val postedAt: Long,
    /** Importancia del canal (NotificationManager.IMPORTANCE_*); 3 = DEFAULT. */
    val importance: Int = 3,
    /** Actualización de una notificación que ya conocíamos y que pide no volver a avisar. */
    val silentUpdate: Boolean = false,
    /** Ya estaba ahí cuando el listener se conectó: no es nueva. */
    val fromSweep: Boolean = false,
    /** Icono de la app (Bitmap en Android). */
    val appIcon: Any? = null,
    /** Inicio real (hora del reloj, ms) del cronómetro que la app dibuja en su propia vista, si lo tiene. */
    val customChronoStart: Long? = null,
    val customChronoCountDown: Boolean = false,
    /** Tiempo que el aviso enseña como texto ("01:05"), si no hay otra forma de saberlo. */
    val visibleElapsedMs: Long? = null,
    /** Canal del aviso (el Reloj usa uno para cronómetro y otro para temporizadores). */
    val channelId: String? = null,
    /** Botones del aviso para la isla (con respuesta si piden texto). */
    val rawActions: List<RawAction> = emptyList(),
    /** Borra el aviso del panel. */
    val onDismiss: (() -> Unit)? = null,
)
