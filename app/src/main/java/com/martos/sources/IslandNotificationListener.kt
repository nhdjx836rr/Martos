package com.martos.sources

import android.app.Notification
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
    private val published = HashMap<String, String>()   // sbn.key -> activity.key
    @Volatile private var blocked: Set<String> = emptySet()
    private var media: MediaSource? = null

    override fun onListenerConnected() {
        scope.launch { SettingsStore(this@IslandNotificationListener).settings.collect { blocked = it.blockedPackages } }
        media = MediaSource(this).also { it.start() }
        runCatching { activeNotifications }.getOrNull()?.forEach { handle(it) }
    }

    override fun onListenerDisconnected() {
        media?.stop(); media = null
        scope.coroutineContext[kotlinx.coroutines.Job]?.children?.forEach { it.cancel() }
    }

    override fun onDestroy() {
        media?.stop()
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn)

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        val key = published.remove(sbn.key) ?: return
        val current = repo.get(key) ?: return
        // Los mensajes caducan solos; lo demás se quita al desaparecer su notificación.
        if (current.kind != Kind.NOTIFICATION) repo.remove(key)
    }

    private fun handle(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val info = sbn.toInfo(n)
        val activity = NotificationClassifier.classify(info, blocked, System.currentTimeMillis())
        if (activity == null) {
            published.remove(sbn.key)?.let { k -> if (repo.get(k)?.kind != Kind.NOTIFICATION) repo.remove(k) }
            return
        }
        published[sbn.key] = activity.key
        repo.upsert(activity)
    }

    private fun StatusBarNotification.toInfo(n: Notification): NotifInfo {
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
            ongoing = isOngoing,
            usesChronometer = e.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER),
            chronometerCountDown = e.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN),
            whenMs = n.`when`,
            progress = e.getInt(Notification.EXTRA_PROGRESS),
            progressMax = e.getInt(Notification.EXTRA_PROGRESS_MAX),
            progressIndeterminate = e.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE),
            actions = n.actions.orEmpty().mapNotNull { a ->
                val label = a.title?.toString() ?: return@mapNotNull null
                label to { runCatching { a.actionIntent?.send() }; Unit }
            },
            onOpen = n.contentIntent?.let { pi -> { runCatching { pi.send() }; Unit } },
            postedAt = postTime,
        )
    }
}
