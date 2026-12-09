package com.martos.sources

import com.martos.island.model.ActionIcon
import com.martos.island.model.IslandAction
import com.martos.island.model.IslandActivity

/** Convierte una notificación en lo que la isla debe mostrar (o en nada). Reglas en orden. */
object NotificationClassifier {
    const val DESKCLOCK = "com.google.android.deskclock"
    const val MAPS = "com.google.android.apps.maps"
    const val SYSTEMUI = "com.android.systemui"
    const val RECORDER = "com.google.android.apps.recorder"
    const val MESSAGE_MS = 3_500L

    fun classify(n: NotifInfo, blocked: Set<String>, now: Long): IslandActivity? {
        if (n.pkg in blocked) return null
        val cat = n.category
        return when {
            cat == "transport" -> null
            cat == "call" -> IslandActivity.Call(
                key = "call", updatedAt = now, sourcePackage = n.pkg,
                callerName = n.title?.takeIf { it.isNotBlank() } ?: "Llamada",
                ongoingSince = if (n.usesChronometer) n.whenMs else null,
                actions = callActions(n),
            )
            // El temporizador del Reloj puede venir con categoría "alarm": si lleva tiempo, es temporizador.
            isClock(n) && cat != "alarm" && !mentionsAlarm(n) && !n.usesChronometer && n.customChronoStart == null && n.visibleElapsedMs != null -> {
                val words = (n.title.orEmpty() + " " + n.text.orEmpty()).lowercase()
                val down = "temporizador" in words || "timer" in words
                IslandActivity.Timer(
                    key = "clock_timer", updatedAt = now, sourcePackage = n.pkg,
                    label = if (down) "Temporizador" else "Cronómetro",
                    baseElapsed = if (down) now + n.visibleElapsedMs else now - n.visibleElapsedMs,
                    countDown = down, running = true, own = false,
                )
            }
            isClock(n) && (n.usesChronometer || n.customChronoStart != null) -> {
                val down = if (n.customChronoStart != null) n.customChronoCountDown else n.chronometerCountDown
                IslandActivity.Timer(
                    key = "clock_timer", updatedAt = now, sourcePackage = n.pkg,
                    label = n.title ?: if (down) "Temporizador" else "Cronómetro",
                    baseElapsed = n.customChronoStart ?: n.whenMs, countDown = down, running = true, own = false,
                )
            }
            cat == "alarm" -> IslandActivity.Alarm(
                key = "alarm", updatedAt = now, sourcePackage = n.pkg, label = n.title ?: "Alarma",
                actions = mapActions(n) { l ->
                    when {
                        "pospo" in l || "snooze" in l -> ActionIcon.SNOOZE
                        "descart" in l || "dismiss" in l || "stop" in l || "detener" in l -> ActionIcon.DISMISS
                        else -> null
                    }
                },
            )
            // Aviso fijo del Reloj del que no sabemos leer el tiempo: mejor que nada, cuenta desde que apareció.
            n.pkg == DESKCLOCK && n.ongoing && !mentionsAlarm(n) -> IslandActivity.Timer(
                key = "clock_timer", updatedAt = now, sourcePackage = n.pkg,
                label = n.title?.takeIf { it.isNotBlank() } ?: "Reloj",
                baseElapsed = n.postedAt, countDown = false, running = true, own = false,
            )
            cat == "navigation" || (n.pkg == MAPS && n.ongoing) -> IslandActivity.Navigation(
                key = "nav", updatedAt = now, sourcePackage = n.pkg,
                instruction = n.title ?: "Navegando", distance = n.text,
            )
            isRecording(n) -> IslandActivity.Recording(
                key = "recording", updatedAt = now, sourcePackage = n.pkg, label = n.title ?: "Grabando",
                since = n.customChronoStart ?: if (n.usesChronometer) n.whenMs else n.postedAt,
            )
            n.ongoing && (n.progressMax > 0 || n.progressIndeterminate) -> IslandActivity.Download(
                key = "dl:${n.key}", updatedAt = now, sourcePackage = n.pkg, title = n.title ?: n.appName,
                progress = if (n.progressMax > 0 && !n.progressIndeterminate) n.progress.toFloat() / n.progressMax else null,
            )
            !n.ongoing && n.title != null && n.importance >= 3 && !n.silentUpdate && !n.fromSweep -> IslandActivity.Notification(
                key = "notif", updatedAt = now, expiresAt = now + MESSAGE_MS, sourcePackage = n.pkg,
                appName = n.appName, title = n.title, text = n.text ?: "", onOpen = n.onOpen, appIcon = n.appIcon,
            )
            else -> null
        }
    }

    /** Reloj de Google, o cualquier app que marque su aviso como cronómetro. */
    private fun isClock(n: NotifInfo) = n.pkg == DESKCLOCK || n.category == "stopwatch"

    /** "Alarma pospuesta", "Próxima alarma"...: avisos del Reloj que no son cronómetro ni temporizador. */
    private fun mentionsAlarm(n: NotifInfo) = "alarm" in (n.title.orEmpty() + " " + n.text.orEmpty()).lowercase()

    /** Grabadora de Google o grabación de pantalla (con o sin cronómetro en el aviso). */
    private fun isRecording(n: NotifInfo): Boolean {
        // La Grabadora a veces publica su aviso sin marcarlo como fijo: basta con que lleve cronómetro.
        if (n.pkg == RECORDER) return n.ongoing || n.usesChronometer || n.customChronoStart != null
        if (!n.ongoing) return false
        if (n.pkg != SYSTEMUI) return false
        val t = n.title.orEmpty().lowercase()
        return n.usesChronometer || n.customChronoStart != null || "grab" in t || "record" in t
    }

    private fun callActions(n: NotifInfo): List<IslandAction> =
        mapActions(n) { l ->
            when {
                "colg" in l || "rechaz" in l || "decline" in l || "hang" in l || "finaliz" in l -> ActionIcon.HANG_UP
                "contest" in l || "answer" in l || "respond" in l -> ActionIcon.ANSWER
                else -> null
            }
        }.sortedBy { if (it.icon == ActionIcon.HANG_UP) 0 else 1 }

    private fun mapActions(n: NotifInfo, iconFor: (String) -> ActionIcon?): List<IslandAction> =
        n.actions.mapNotNull { (label, run) -> iconFor(label.lowercase())?.let { IslandAction(label, it, run) } }
}
