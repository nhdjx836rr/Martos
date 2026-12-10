package com.martos.sources

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import com.martos.island.IslandRepository

/**
 * Sigue las sesiones de música activas (Spotify, YouTube Music, podcasts…) y publica la que suena.
 * Necesita el acceso a notificaciones: se arranca desde [IslandNotificationListener].
 */
class MediaSource(private val context: Context) {
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val component = ComponentName(context, IslandNotificationListener::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var current: MediaController? = null
    private val repo get() = IslandRepository.shared

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list -> pick(list.orEmpty()) }

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onSessionDestroyed() { pick(sessions()) }
    }

    fun start() {
        runCatching {
            manager.addOnActiveSessionsChangedListener(sessionsListener, component, handler)
            pick(sessions())
        }
    }

    fun stop() {
        runCatching { manager.removeOnActiveSessionsChangedListener(sessionsListener) }
        current?.unregisterCallback(callback)
        current = null
        repo.remove("media")
        com.martos.launcher.NowPlaying.media.value = null
    }

    private fun sessions(): List<MediaController> = runCatching { manager.getActiveSessions(component) }.getOrDefault(emptyList())

    /** Se queda con la que está sonando; si ninguna suena, con la primera. */
    private fun pick(list: List<MediaController>) {
        val next = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
        if (next?.sessionToken != current?.sessionToken) {
            current?.unregisterCallback(callback)
            current = next
            next?.registerCallback(callback, handler)
        }
        publish()
    }

    /** Abre la pantalla de lo que suena; si la app no la da, abre la app sin más. */
    private fun open(c: MediaController) {
        val pi = c.sessionActivity
        if (pi != null && runCatching { send(pi) }.isSuccess) return
        runCatching {
            context.packageManager.getLaunchIntentForPackage(c.packageName)
                ?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                ?.let(context::startActivity)
        }
    }

    private fun send(pi: android.app.PendingIntent) {
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            val opts = android.app.ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                .toBundle()
            pi.send(context, 0, null, null, null, null, opts)
        } else pi.send()
    }

    private fun publish() {
        val c = current ?: run { repo.remove("media"); com.martos.launcher.NowPlaying.media.value = null; return }
        val meta = c.metadata
        val state = c.playbackState
        val t = c.transportControls
        val art: Bitmap? = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val activity = MediaMapper.toActivity(
            pkg = c.packageName,
            title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE),
            artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST),
            art = art,
            playbackState = state?.state ?: PlaybackState.STATE_NONE,
            positionMs = state?.position ?: 0,
            durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0,
            controls = MediaControls(play = { t.play() }, pause = { t.pause() }, prev = { t.skipToPrevious() }, next = { t.skipToNext() }),
            now = state?.lastPositionUpdateTime?.takeIf { it > 0 }?.let { android.os.SystemClock.elapsedRealtime().let { er -> System.currentTimeMillis() - (er - it) } }
                ?: System.currentTimeMillis(),
            onOpen = { open(c) },
        )
        com.martos.launcher.NowPlaying.media.value = activity as? com.martos.island.model.IslandActivity.Media
        if (activity == null) repo.remove("media") else repo.upsert(activity)
    }
}
