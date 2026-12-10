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
    @Volatile private var hideHeadsUp = true
    private val snooze = SnoozeTracker()
    private var media: MediaSource? = null

    override fun onListenerConnected() {
        scope.launch { SettingsStore(this@IslandNotificationListener).settings.collect { blocked = it.blockedPackages; hideHeadsUp = it.hideHeadsUp } }
        media = MediaSource(this).also { it.start() }
        runCatching { activeNotifications }.getOrNull()?.forEach { handle(it, fromSweep = true) }
        com.martos.statusbar.NotifCenter.clearAll = { runCatching { cancelAllNotifications() }; publishCenter() }
        publishCenter()
    }

    override fun onListenerDisconnected() {
        media?.stop(); media = null
        // Sin acceso ya no sabremos cuándo terminan: no dejamos nada colgado en la isla.
        index.clear().forEach { repo.remove(it) }
        com.martos.statusbar.StatusBarRepository.clearIcons()
        com.martos.statusbar.NotifCenter.cards.value = emptyList()
        com.martos.statusbar.NotifCenter.clearAll = null
        seen.clear()
        scope.coroutineContext[kotlinx.coroutines.Job]?.children?.forEach { it.cancel() }
    }

    override fun onDestroy() {
        media?.stop()
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        handle(sbn, fromSweep = false)
        publishCenter()
    }

    private val appNames = HashMap<String, String>()

    /** Lista para el panel de Martos: los avisos visibles, los más nuevos arriba (sin resúmenes ni música). */
    private fun publishCenter() {
        val list = runCatching { activeNotifications }.getOrNull().orEmpty()
            .filter { sbn ->
                val n = sbn.notification
                sbn.packageName != packageName && n != null &&
                    n.flags and Notification.FLAG_GROUP_SUMMARY == 0 &&
                    !n.extras.containsKey(Notification.EXTRA_MEDIA_SESSION) &&
                    importanceOf(sbn.key) >= android.app.NotificationManager.IMPORTANCE_LOW
            }
            .sortedByDescending { it.postTime }
            .take(40)
            .map { sbn ->
                val n = sbn.notification
                val e = n.extras
                val app = appNames.getOrPut(sbn.packageName) {
                    runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, PackageManager.ApplicationInfoFlags.of(0))).toString() }
                        .getOrDefault(sbn.packageName)
                }
                val key = sbn.key
                com.martos.statusbar.NotifCard(
                    key = key, pkg = sbn.packageName, app = app,
                    title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
                    text = (e.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: e.getCharSequence(Notification.EXTRA_TEXT))?.toString(),
                    time = sbn.postTime, icon = iconOf(sbn.packageName), clearable = sbn.isClearable,
                    open = n.contentIntent?.let { pi ->
                        {
                            send(pi)
                            if (n.flags and Notification.FLAG_AUTO_CANCEL != 0) runCatching { cancelNotification(key) }
                        }
                    },
                    dismiss = { dismiss(key); publishCenter() },
                )
            }
        com.martos.statusbar.NotifCenter.cards.value = list
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap?, reason: Int) {
        com.martos.statusbar.StatusBarRepository.removeIcon(sbn.key)
        publishCenter()
        // Lo pospuso Martos para que no salga la ventanita: no lo ha borrado nadie, la isla sigue igual.
        if (snooze.isOurRemoval(sbn.key, reason)) return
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
        // Barra de arriba: un icono por aviso visible (los "mínimos" tampoco salen en la de Android).
        if (importanceOf(sbn.key) >= android.app.NotificationManager.IMPORTANCE_LOW) {
            com.martos.statusbar.StatusBarRepository.putIcon(com.martos.statusbar.NotifIcon(sbn.key, sbn.packageName, smallIconOf(sbn.packageName, n), sbn.postTime))
        }
        // Los resúmenes de grupo duplican mensajes; pero un aviso fijo (cronómetro, grabadora) puede ser el único.
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0 && !NotifSignals.isOngoing(n.flags, sbn.isOngoing)) return
        // Vuelve de estar pospuesto por Martos: ya se anunció en la isla, o lo borraron mientras tanto.
        when (snooze.onRepost(sbn.key)) {
            SnoozeTracker.Repost.CANCEL -> { runCatching { cancelNotification(sbn.key) }; return }
            SnoozeTracker.Repost.SILENT_RETURN -> return
            SnoozeTracker.Repost.NEW -> Unit
        }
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
        // Sale en la isla: se pospone un instante para que Android no saque su ventanita encima.
        if (snooze.shouldSnooze(sbn.key, isMessage = activity.kind == Kind.NOTIFICATION, enabled = hideHeadsUp)) {
            runCatching { snoozeNotification(sbn.key, SnoozeTracker.SNOOZE_MS) }.onSuccess { snooze.onSnoozed(sbn.key) }
        }
    }

    /** Un botón del aviso; si pide texto (RemoteInput), la isla lo rellena con lo que escribas. */
    private fun rawAction(a: Notification.Action): RawAction? {
        val label = a.title?.toString()?.takeIf { it.isNotBlank() } ?: return null
        val pi = a.actionIntent ?: return null
        val inputs = a.remoteInputs.orEmpty().filter { it.allowFreeFormInput }
        val reply: ((String) -> Unit)? = if (inputs.isEmpty()) null else { text ->
            runCatching {
                val intent = android.content.Intent()
                val results = android.os.Bundle().apply { inputs.forEach { putCharSequence(it.resultKey, text) } }
                android.app.RemoteInput.addResultsToIntent(inputs.toTypedArray(), intent, results)
                pi.send(this, 0, intent)
            }
        }
        return RawAction(label, run = { send(pi) }, reply = reply)
    }

    /** "Borrar" en la isla: lo quita del panel (o en cuanto vuelva, si estaba pospuesto) y de la isla. */
    private fun dismiss(key: String) {
        if (snooze.isSnoozed(key)) snooze.requestCancel(key) else runCatching { cancelNotification(key) }
        index.remove(key)
        repo.remove("notif")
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

    /** Lo que se ve en el aviso: cronómetro (si lo hay) y textos, de su vista propia o de la plantilla rehecha. */
    private class Seen(val chrono: Pair<Long, Boolean>?, val texts: List<String>, val source: String, val error: String?)

    /**
     * El Reloj y la Grabadora no siempre pasan el tiempo en los datos del aviso: lo dibujan.
     * Montamos sus vistas (API pública RemoteViews.apply) y, si no traen vista propia,
     * rehacemos la plantilla estándar (Notification.Builder.recoverBuilder) para leer lo mismo que ves tú.
     */
    private fun seen(n: Notification): Seen {
        var error: String? = null
        val own = listOfNotNull(n.contentView, n.bigContentView, n.headsUpContentView)
        val rebuilt = if (own.isNotEmpty()) emptyList() else runCatching {
            val b = Notification.Builder.recoverBuilder(this, n)
            listOfNotNull(b.createContentView(), b.createBigContentView(), b.createHeadsUpContentView())
        }.onFailure { error = "plantilla: ${it.javaClass.simpleName} ${it.message.orEmpty().take(60)}" }.getOrDefault(emptyList())
        var chrono: Pair<Long, Boolean>? = null
        val texts = ArrayList<String>()
        for (rv in own + rebuilt) {
            runCatching {
                val root = rv.apply(this, android.widget.FrameLayout(this))
                if (chrono == null) findChronometer(root)?.let { c ->
                    chrono = (System.currentTimeMillis() - (android.os.SystemClock.elapsedRealtime() - c.base)) to c.isCountDown
                }
                collectTexts(root, texts)
            }.onFailure { error = "vista: ${it.javaClass.simpleName} ${it.message.orEmpty().take(60)}" }
        }
        val source = if (own.isNotEmpty()) "propia" else if (rebuilt.isNotEmpty()) "plantilla" else "ninguna"
        return Seen(chrono, texts.map { it.trim() }.filter { it.isNotEmpty() }.distinct(), source, error)
    }

    /** El tiempo escrito: en título, texto o subtexto, o en lo que dibuja el aviso. */
    private fun visibleTime(n: Notification, seen: Seen): Long? {
        val e = n.extras
        listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_SUB_TEXT).forEach { k ->
            NotifSignals.parseClock(e.getCharSequence(k)?.toString())?.let { return it }
        }
        return seen.texts.firstNotNullOfOrNull { NotifSignals.parseClock(it) }
    }

    /** Ficha del aviso para el informe: así se ve cómo manda el tiempo cada versión de Android. */
    @Suppress("DEPRECATION")
    private fun detail(appName: String, n: Notification, seen: Seen): String {
        val e = n.extras
        val extras = e.keySet().sorted().joinToString(", ") { k ->
            val v = e.get(k)
            val shown = when (v) {
                null -> "null"
                is CharSequence -> "\"" + v.toString().take(30) + "\""
                is Number, is Boolean -> v.toString()
                is android.os.Bundle -> "Bundle" + v.keySet().sorted()
                is Array<*> -> "${v.javaClass.componentType?.simpleName}[${v.size}]"
                else -> v.javaClass.simpleName
            }
            "${k.removePrefix("android.")}=$shown"
        }
        val c = seen.chrono?.let { (start, down) -> "crono ${(System.currentTimeMillis() - start) / 1000}s${if (down) " atrás" else ""}" } ?: "sin crono"
        return "$appName: canal ${n.channelId} · vista ${seen.source} · $c · textos ${seen.texts.take(6)}" +
            " · botones ${n.actions.orEmpty().map { it.title }} · when ${(System.currentTimeMillis() - n.`when`) / 1000}s" +
            (seen.error?.let { " · error $it" } ?: "") + " · extras {$extras}"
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
    private val smallIcons = HashMap<String, android.graphics.Bitmap?>()

    /** Icono pequeño (silueta) del aviso, como el de la barra de Android; la barra lo pinta de su color. */
    private fun smallIconOf(pkg: String, n: Notification): android.graphics.Bitmap? = smallIcons.getOrPut(pkg) {
        runCatching<android.graphics.Bitmap?> {
            val px = (18 * resources.displayMetrics.density).toInt()
            n.smallIcon?.loadDrawable(this)?.toBitmap(px, px)
        }.getOrNull()
    }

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
            rawActions = n.actions.orEmpty().mapNotNull { a -> rawAction(a) },
            onDismiss = { dismiss(key) },
            postedAt = firstSeen.getOrPut(key) { postTime },
            importance = importanceOf(key),
            silentUpdate = silentUpdate,
            fromSweep = fromSweep,
            appIcon = iconOf(packageName),
            channelId = n.channelId,
        ).let { info ->
            if (packageName !in CUSTOM_VIEW_APPS) return@let info
            val seen = seen(n)
            if (packageName != NotificationClassifier.SYSTEMUI) {
                val d = detail(info.appName, n, seen)
                com.martos.island.IslandDiagnostics.update { it.withDetail(d) }
            }
            info.copy(
                customChronoStart = seen.chrono?.first, customChronoCountDown = seen.chrono?.second ?: false,
                visibleElapsedMs = visibleTime(n, seen),
            )
        }
    }
}

private val CUSTOM_VIEW_APPS = setOf(NotificationClassifier.DESKCLOCK, NotificationClassifier.RECORDER, NotificationClassifier.SYSTEMUI)
