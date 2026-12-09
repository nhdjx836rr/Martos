package com.martos.sources

/**
 * Qué notificación sostiene cada actividad de la isla. Varias notificaciones pueden compartir
 * actividad (dos cronómetros del Reloj, llamada entrante → en curso): solo se quita cuando se va la última.
 */
class PublishedIndex {
    private val byNotification = HashMap<String, String>()

    /** Devuelve la actividad que se ha quedado sin notificaciones, si la hay. */
    @Synchronized fun put(notificationKey: String, activityKey: String): String? {
        val old = byNotification.put(notificationKey, activityKey)
        return old?.takeIf { it != activityKey && it !in byNotification.values }
    }

    /** Devuelve la actividad que hay que quitar, o null si otra notificación la sigue sosteniendo. */
    @Synchronized fun remove(notificationKey: String): String? {
        val old = byNotification.remove(notificationKey) ?: return null
        return old.takeIf { it !in byNotification.values }
    }

    @Synchronized fun clear(): Set<String> = byNotification.values.toSet().also { byNotification.clear() }
}
