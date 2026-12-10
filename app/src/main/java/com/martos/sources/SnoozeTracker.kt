package com.martos.sources

/**
 * Truco para que no salga la ventanita de Android: el mensaje se pospone un instante y vuelve al panel.
 * Aquí se recuerda qué pospuso Martos, para no borrarlo de la isla cuando Android lo quita
 * ni volver a anunciarlo cuando regresa.
 */
class SnoozeTracker {
    enum class Repost { NEW, SILENT_RETURN, CANCEL }

    private val snoozed = HashSet<String>()
    private val cancelOnReturn = HashSet<String>()

    @Synchronized fun shouldSnooze(key: String, isMessage: Boolean, enabled: Boolean): Boolean =
        enabled && isMessage && key !in snoozed

    @Synchronized fun onSnoozed(key: String) { snoozed += key }

    /** Android lo quitó porque lo pospusimos nosotros: no es que el usuario lo haya borrado. */
    @Synchronized fun isOurRemoval(key: String, reason: Int): Boolean = reason == REASON_SNOOZED && key in snoozed

    @Synchronized fun onRepost(key: String): Repost {
        if (!snoozed.remove(key)) return Repost.NEW
        return if (cancelOnReturn.remove(key)) Repost.CANCEL else Repost.SILENT_RETURN
    }

    /** Pulsaron "Borrar" mientras estaba pospuesto: se cancela en cuanto vuelva. */
    @Synchronized fun requestCancel(key: String) { if (key in snoozed) cancelOnReturn += key }

    @Synchronized fun isSnoozed(key: String): Boolean = key in snoozed

    companion object {
        /** NotificationListenerService.REASON_SNOOZED */
        const val REASON_SNOOZED = 18
        const val SNOOZE_MS = 1_500L
    }
}
