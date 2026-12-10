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
            // La Grabadora manda su aviso como reproductor ("transport"), sin título.
            n.pkg == RECORDER && isRecording(n) -> recording(n, now)
            cat == "transport" -> null
            cat == "call" -> IslandActivity.Call(
                key = "call", updatedAt = now, sourcePackage = n.pkg,
                callerName = n.title?.takeIf { it.isNotBlank() } ?: "Llamada",
                ongoingSince = if (n.usesChronometer) n.whenMs else null,
                actions = callActions(n),
            )
            // Reloj: cronómetro o temporizador (el temporizador puede venir con categoría "alarm").
            clockTimer(n, now) != null -> clockTimer(n, now)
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
            cat == "navigation" || (n.pkg == MAPS && n.ongoing) -> IslandActivity.Navigation(
                key = "nav", updatedAt = now, sourcePackage = n.pkg,
                instruction = n.title ?: "Navegando", distance = n.text,
            )
            isRecording(n) -> recording(n, now)
            n.ongoing && (n.progressMax > 0 || n.progressIndeterminate) -> IslandActivity.Download(
                key = "dl:${n.key}", updatedAt = now, sourcePackage = n.pkg, title = n.title ?: n.appName,
                progress = if (n.progressMax > 0 && !n.progressIndeterminate) n.progress.toFloat() / n.progressMax else null,
            )
            !n.ongoing && n.title != null && n.importance >= 3 && !n.silentUpdate && !n.fromSweep -> IslandActivity.Notification(
                key = "notif", updatedAt = now, expiresAt = now + MESSAGE_MS, sourcePackage = n.pkg,
                appName = n.appName, title = n.title, text = n.text ?: "", onOpen = n.onOpen, appIcon = n.appIcon,
                actions = NotifActions.build(n.rawActions, n.onDismiss ?: {}),
            )
            else -> null
        }
    }

    private fun recording(n: NotifInfo, now: Long): IslandActivity.Recording {
        val since = n.customChronoStart ?: n.visibleElapsedMs?.let { now - it } ?: if (n.usesChronometer) n.whenMs else n.postedAt
        return IslandActivity.Recording(
            key = "recording", updatedAt = now, sourcePackage = n.pkg,
            label = n.title?.takeIf { it.isNotBlank() } ?: "Grabando",
            since = since, pausedAtMs = if (isPaused(n)) n.visibleElapsedMs ?: (now - since) else null, onOpen = n.onOpen,
        )
    }

    /** Cronómetro o temporizador del Reloj, con su tiempo real si se puede leer y su pausa. */
    private fun clockTimer(n: NotifInfo, now: Long): IslandActivity.Timer? {
        if (!isClock(n)) return null
        val chrono = n.usesChronometer || n.customChronoStart != null
        if (!chrono && (n.category == "alarm" || mentionsAlarm(n))) return null
        if (!chrono && !n.ongoing) return null
        val down = when {
            n.customChronoStart != null -> n.customChronoCountDown || looksLikeTimer(n)
            n.usesChronometer -> n.chronometerCountDown || looksLikeTimer(n)
            else -> looksLikeTimer(n)
        }
        val paused = isPaused(n)
        val label = n.title?.takeIf { it.isNotBlank() } ?: if (down) "Temporizador" else "Cronómetro"
        fun timer(base: Long, running: Boolean, pausedMs: Long = 0, known: Boolean = true) = IslandActivity.Timer(
            key = "clock_timer", updatedAt = now, sourcePackage = n.pkg, label = label,
            baseElapsed = base, countDown = down, running = running, own = false,
            pausedElapsedMs = pausedMs, timeKnown = known, onOpen = n.onOpen,
        )
        val shown = n.visibleElapsedMs
        return when {
            chrono && !paused -> timer(n.customChronoStart ?: n.whenMs, running = true)
            shown != null && paused -> timer(0, running = false, pausedMs = shown)
            shown != null -> timer(if (down) now + shown else now - shown, running = true)
            else -> timer(now, running = !paused, known = false)
        }
    }

    /** Pausado: el aviso ofrece seguir ("Reanudar", "Iniciar") en vez de "Pausar". */
    private fun isPaused(n: NotifInfo) = n.actions.any { (l, _) ->
        val t = l.lowercase(); listOf("reanud", "resume", "continu", "iniciar", "start", "empezar").any { it in t }
    }

    /** Temporizador (cuenta atrás) y no cronómetro: por su canal, sus palabras o el botón de "+1:00". */
    private fun looksLikeTimer(n: NotifInfo): Boolean {
        val words = (n.title.orEmpty() + " " + n.text.orEmpty()).lowercase()
        val channel = n.channelId.orEmpty().lowercase()
        val labels = n.actions.map { it.first.lowercase() }
        if ("stopwatch" in channel || "cronó" in words || "crono" in words || labels.any { "vuelta" in it || "lap" in it }) return false
        return "timer" in channel || "temporizador" in words || "timer" in words || labels.any { "+" in it || "añadir" in it || "add" in it }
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
