package com.martos.sources

import android.app.Notification
import androidx.core.graphics.drawable.toBitmap
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.martos.island.IslandRepository
import com.martos.island.model.Kind
import com.martos.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Escucha las notificaciones del sistema y las convierte en actividades de la isla. Nada sale del teléfono. */
class IslandNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val repo get() = IslandRepository.shared
    private val index = PublishedIndex()
    private val seen = HashSet<String>()
    /** Cuándo vimos cada aviso por primera vez (la grabadora cuenta desde ahí). */
    private val firstSeen = HashMap<String, Long>()
    @Volatile private var blocked: Set<String> = emptySet()
    private var media: MediaSource? = null

    override fun onListenerConnected() {
        scope.launch { SettingsStore(this@IslandNotificationListener).settings.collect { blocked = it.blockedPackages } }
        media = MediaSource(this).also { it.start() }
        runCatching { activeNotifications }.getOrNull()?.forEach { handle(it, fromSweep = true) }
    }

    override fun onListenerDisconnected() {
        media?.stop(); media = null
        // Sin acceso ya no sabremos cuándo terminan: no dejamos nada colgado en la isla.
        index.clear().forEach { repo.remove(it) }
        seen.clear()
        scope.coroutineContext[kotlinx.coroutines.Job]?.children?.forEach { it.cancel() }
    }

    override fun onDestroy() {
        media?.stop()
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn, fromSweep = false)

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        seen.remove(sbn.key)
        firstSeen.remove(sbn.key)
        index.remove(sbn.key)?.let { removeUnlessMessage(it) }
    }

    /** Los mensajes caducan solos; lo demás se quita al desaparecer su (última) notificación. */
    private fun removeUnlessMessage(activityKey: String) {
        if (repo.get(activityKey)?.kind != Kind.NOTIFICATION) repo.remove(activityKey)
    }

    private fun handle(sbn: StatusBarNotification, fromSweep: Boolean) {
        if (sbn.packageName == packageName) return
        val n = sbn.notification ?: return
        // Los resúmenes de grupo duplican mensajes; pero un aviso fijo (cronómetro, grabadora) puede ser el único.
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0 && !NotifSignals.isOngoing(n.flags, sbn.isOngoing)) return
        val known = !seen.add(sbn.key)
        val info = sbn.toInfo(n, fromSweep = fromSweep, silentUpdate = known && (n.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0))
        val activity = NotificationClassifier.classify(info, blocked, System.currentTimeMillis())
        if (info.ongoing || sbn.packageName in CUSTOM_VIEW_APPS) {
            val yn = { b: Boolean -> if (b) "sí" else "no" }
            val entry = "${info.appName}: fija ${yn(info.ongoing)} · crono ${yn(info.usesChronometer)}" +
                " · vista propia ${yn(n.contentView != null || n.bigContentView != null)}" +
                " · tiempo leído ${yn(info.customChronoStart != null || info.visibleElapsedMs != null)} · ${n.category ?: "sin categoría"}" +
                " → ${activity?.kind?.name ?: "nada"}"
            com.martos.island.IslandDiagnostics.update { it.withOngoing(entry) }
        }
        run {
            val t = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.ROOT).format(java.util.Date())
            val entry = "$t ${info.appName} (${sbn.packageName}) · fija ${if (info.ongoing) "sí" else "no"}" +
                " · crono ${if (info.usesChronometer) "sí" else "no"} · ${n.category ?: "-"} · \"${info.title.orEmpty().take(24)}\"" +
                " → ${activity?.kind?.name ?: "nada"}"
            com.martos.island.IslandDiagnostics.update { it.withRecent(entry) }
        }
        if (activity == null) {
            index.remove(sbn.key)?.let { removeUnlessMessage(it) }
            return
        }
        index.put(sbn.key, activity.key)?.let { removeUnlessMessage(it) }
        repo.upsert(activity)
    }

    private fun importanceOf(key: String): Int = runCatching {
        val r = Ranking()
        if (currentRanking.getRanking(key, r)) r.importance else 3
    }.getOrDefault(3)

    /** Android 14+: hay que permitir expresamente que el PendingIntent abra la app desde segundo plano. */
    private fun send(pi: android.app.PendingIntent) {
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                val opts = android.app.ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                    .toBundle()
                pi.send(this, 0, null, null, null, null, opts)
            } else pi.send()
        }
    }

    /**
     * El Reloj dibuja el cronómetro en su propia vista, sin pasar el tiempo en el aviso.
     * Montamos esa vista aquí (API pública RemoteViews.apply) y leemos su Chronometer.
     * Devuelve (inicio o fin en hora de reloj, cuenta atrás).
     */
    private fun customChrono(n: Notification): Pair<Long, Boolean>? = runCatching {
        val rv = n.contentView ?: n.bigContentView ?: return@runCatching null
        val root = rv.apply(this, android.widget.FrameLayout(this))
        val c = findChronometer(root) ?: return@runCatching null
        val wall = System.currentTimeMillis() - (android.os.SystemClock.elapsedRealtime() - c.base)
        wall to c.isCountDown
    }.getOrNull()

    /** El tiempo que el aviso enseña escrito: en su título/texto o en su propia vista. */
    private fun visibleTime(n: Notification): Long? {
        val e = n.extras
        listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_SUB_TEXT).forEach { k ->
            NotifSignals.parseClock(e.getCharSequence(k)?.toString())?.let { return it }
        }
        return runCatching {
            val rv = n.contentView ?: n.bigContentView ?: return@runCatching null
            val texts = ArrayList<String>()
            collectTexts(rv.apply(this, android.widget.FrameLayout(this)), texts)
            texts.firstNotNullOfOrNull { NotifSignals.parseClock(it) }
        }.getOrNull()
    }

    private fun collectTexts(v: android.view.View, out: MutableList<String>) {
        when (v) {
            is android.widget.TextView -> out += v.text.toString()
            is android.view.ViewGroup -> (0 until v.childCount).forEach { collectTexts(v.getChildAt(it), out) }
        }
    }

    private fun findChronometer(v: android.view.View): android.widget.Chronometer? = when (v) {
        is android.widget.Chronometer -> v
        is android.view.ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { findChronometer(v.getChildAt(it)) }
        else -> null
    }

    private val icons = HashMap<String, android.graphics.Bitmap?>()

    /** Icono de la app, guardado para no cargarlo en cada mensaje. */
    private fun iconOf(pkg: String): android.graphics.Bitmap? = icons.getOrPut(pkg) {
        runCatching<android.graphics.Bitmap> {
            val px = (44 * resources.displayMetrics.density).toInt()
            packageManager.getApplicationIcon(pkg).toBitmap(px, px)
        }.getOrNull()
    }

    private fun StatusBarNotification.toInfo(n: Notification, fromSweep: Boolean, silentUpdate: Boolean): NotifInfo {
        val e = n.extras
        val appName = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))).toString()
        }.getOrDefault(packageName)
        return NotifInfo(
            key = key,
            pkg = packageName,
            appName = appName,
            category = n.category,
            title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            text = (e.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: e.getCharSequence(Notification.EXTRA_TEXT))?.toString(),
            ongoing = NotifSignals.isOngoing(n.flags, isOngoing),
            usesChronometer = e.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER),
            chronometerCountDown = e.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN),
            whenMs = n.`when`,
            progress = e.getInt(Notification.EXTRA_PROGRESS),
            progressMax = e.getInt(Notification.EXTRA_PROGRESS_MAX),
            progressIndeterminate = e.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE),
            actions = n.actions.orEmpty().mapNotNull { a ->
                val label = a.title?.toString() ?: return@mapNotNull null
                label to { a.actionIntent?.let { send(it) }; Unit }
            },
            onOpen = n.contentIntent?.let { pi -> { send(pi) } },
            postedAt = firstSeen.getOrPut(key) { postTime },
            importance = importanceOf(key),
            silentUpdate = silentUpdate,
            fromSweep = fromSweep,
            appIcon = iconOf(packageName),
        ).let { info ->
            val chrono = if (packageName in CUSTOM_VIEW_APPS) customChrono(n) else null
            val withChrono = if (chrono == null) info else info.copy(customChronoStart = chrono.first, customChronoCountDown = chrono.second)
            if (packageName != NotificationClassifier.DESKCLOCK || chrono != null || withChrono.usesChronometer) withChrono
            else withChrono.copy(visibleElapsedMs = visibleTime(n))
        }
    }
}

private val CUSTOM_VIEW_APPS = setOf(NotificationClassifier.DESKCLOCK, NotificationClassifier.RECORDER, NotificationClassifier.SYSTEMUI)
