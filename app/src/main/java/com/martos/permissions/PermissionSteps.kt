package com.martos.permissions

/**
 * Qué permiso pedir ahora en el pop-up de bienvenida, de uno en uno y en orden.
 * Android no deja pedir estos permisos con su ventana propia: el pop-up explica y abre la pantalla exacta.
 */
object PermissionSteps {
    enum class Step { ACCESSIBILITY, NOTIFICATIONS, NOTIFICATION_TYPES, DND }

    fun next(p: PermissionState, dnd: Boolean, typesDone: Boolean, dndAsked: Boolean, later: Set<Step>): Step? = listOfNotNull(
        Step.ACCESSIBILITY.takeIf { !p.accessibility },
        Step.NOTIFICATIONS.takeIf { !p.notificationListener },
        // Con el acceso dado, Android puede tener apagado "En tiempo real": ahí van cronómetro, temporizador y grabadora.
        Step.NOTIFICATION_TYPES.takeIf { p.notificationListener && !typesDone },
        Step.DND.takeIf { !dnd && !dndAsked },
    ).firstOrNull { it !in later }
}
