package com.martos.island

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.martos.MainActivity
import com.martos.R
import com.martos.island.model.IslandState
import com.martos.island.ui.IslandHost
import com.martos.settings.IslandSettings
import com.martos.settings.SettingsStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Servicio en primer plano que dibuja la isla sobre todas las apps. */
class IslandService : LifecycleService() {
    private lateinit var wm: WindowManager
    private var view: ComposeView? = null
    private val owner = OverlayLifecycleOwner()
    private val repo get() = IslandRepository.shared
    private val sources = mutableListOf<IslandSourceHandle>()

    private var settings by mutableStateOf(IslandSettings())
    private var state by mutableStateOf(IslandState(null, null))
    private var systemBarsVisible by mutableStateOf(true)

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        startAsForeground()
        wm = getSystemService(WindowManager::class.java)
        owner.create()
        addOverlay()
        sources += IslandSources.startAll(this)
        lifecycleScope.launch { repo.state.collect { state = it; updateTouchable() } }
        lifecycleScope.launch {
            SettingsStore(this@IslandService).settings.collectLatest {
                settings = it
                repo.setFilter(it.enabledKinds, it.blockedPackages)
                updatePosition()
            }
        }
        lifecycleScope.launch { while (true) { delay(1000); repo.prune() } }
    }

    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Isla", NotificationManager.IMPORTANCE_MIN).apply {
            description = "Mantiene la isla activa. Puedes ocultar esta notificación."
            setShowBadge(false)
        })
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_island)
            .setContentTitle("Isla activa")
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        title = "Martos isla"
    }

    private fun addOverlay() {
        val v = ComposeView(this).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setContent {
                IslandHost(
                    state = state,
                    settings = settings,
                    hidden = settings.hideInFullscreen && !systemBarsVisible,
                )
            }
            setOnApplyWindowInsetsListener { _, insets ->
                val visible = insets.isVisible(WindowInsets.Type.statusBars())
                if (visible != systemBarsVisible) { systemBarsVisible = visible; updateTouchable() }
                insets
            }
        }
        view = v
        updatePosition(apply = false)
        wm.addView(v, params)
    }

    private fun updatePosition(apply: Boolean = true) {
        val metrics = wm.currentWindowMetrics
        val bounds = metrics.bounds
        val cutout = metrics.windowInsets.displayCutout?.boundingRectTop?.takeIf { !it.isEmpty }
            ?.let { IntRectLike(it.left, it.top, it.right, it.bottom) }
        val statusBar = metrics.windowInsets.getInsets(WindowInsets.Type.statusBars()).top
        val density = resources.displayMetrics.density
        val cx = CutoutLocator.centerX(bounds.width(), cutout)
        val cy = CutoutLocator.centerY(cutout, statusBar)
        params.x = cx - bounds.width() / 2 + (settings.offsetXDp * density).toInt()
        params.y = cy - (settings.heightDp * density / 2).toInt() + (settings.offsetYDp * density).toInt()
        if (apply) view?.let { runCatching { wm.updateViewLayout(it, params) } }
    }

    /** En reposo, oculta o sin permiso, la isla no se queda con ningún toque. */
    private fun updateTouchable() {
        val untouchable = state.primary == null || (settings.hideInFullscreen && !systemBarsVisible)
        val old = params.flags
        params.flags = if (untouchable) old or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        else old and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        if (old != params.flags) view?.let { runCatching { wm.updateViewLayout(it, params) } }
    }

    override fun onDestroy() {
        sources.forEach { it.stop() }
        sources.clear()
        view?.let { runCatching { wm.removeView(it) } }
        view = null
        owner.destroy()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "isla"
        private const val NOTIF_ID = 1
        var running = false
            private set

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            context.startForegroundService(Intent(context, IslandService::class.java))
            running = true
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, IslandService::class.java))
            running = false
        }
    }
}

/** Una fuente de eventos que el servicio arranca y para. */
fun interface IslandSourceHandle { fun stop() }

/** Fuentes que viven mientras viva el servicio. Música y notificaciones viven en el listener. */
object IslandSources {
    fun startAll(context: Context): List<IslandSourceHandle> = listOf(
        com.martos.sources.BatterySource(context).start(),
        com.martos.sources.SystemStateSource(context).start(),
    )
}
