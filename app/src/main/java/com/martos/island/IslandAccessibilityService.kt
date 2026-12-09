package com.martos.island

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.martos.island.model.IslandState
import com.martos.island.ui.IslandHost
import com.martos.settings.IslandSettings
import com.martos.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Dibuja la isla con una ventana TYPE_ACCESSIBILITY_OVERLAY: es la única que una app puede poner
 * por encima de la barra de estado y recibir ahí los toques. No lee ni toca el contenido de otras apps.
 */
class IslandAccessibilityService : AccessibilityService() {
    private var wm: WindowManager? = null
    private var view: ComposeView? = null
    private var owner: OverlayLifecycleOwner? = null
    private var scope: CoroutineScope? = null
    private val repo get() = IslandRepository.shared
    private val sources = mutableListOf<IslandSourceHandle>()

    private var settings by mutableStateOf(IslandSettings())
    private var state by mutableStateOf(IslandState(null, null))
    private var systemBarsVisible by mutableStateOf(true)

    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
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

    override fun onServiceConnected() {
        super.onServiceConnected()
        IslandDiagnostics.update { it.copy(connected = true) }
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        wm = getSystemService(WindowManager::class.java)
        owner = OverlayLifecycleOwner().also { it.create() }
        addOverlay()
        sources += IslandSources.startAll(this)
        s.launch { repo.state.collect { state = it; applyVisibility() } }
        s.launch {
            SettingsStore(this@IslandAccessibilityService).settings.collect {
                settings = it
                repo.setFilter(it.enabledKinds, it.blockedPackages)
                updatePosition()
                applyVisibility()
            }
        }
        s.launch { while (true) { delay(1000); repo.prune() } }
    }

    private fun addOverlay() {
        val o = owner ?: return
        val v = ComposeView(this).apply {
            setViewTreeLifecycleOwner(o)
            setViewTreeSavedStateRegistryOwner(o)
            setViewTreeViewModelStoreOwner(o)
            setContent { IslandHost(state = state, settings = settings) }
            setOnApplyWindowInsetsListener { _, insets ->
                val visible = insets.isVisible(WindowInsets.Type.statusBars())
                if (visible != systemBarsVisible) { systemBarsVisible = visible; applyVisibility() }
                insets
            }
        }
        view = v
        updatePosition(apply = false)
        runCatching { wm?.addView(v, params) }
            .onSuccess { IslandDiagnostics.update { it.copy(windowAdded = true, windowError = null) } }
            .onFailure { e ->
                view = null
                IslandDiagnostics.update { it.copy(windowAdded = false, windowError = e.javaClass.simpleName) }
            }
    }

    private fun updatePosition(apply: Boolean = true) {
        val w = wm ?: return
        val metrics = w.currentWindowMetrics
        val bounds = metrics.bounds
        val cutout = metrics.windowInsets.displayCutout?.boundingRectTop?.takeIf { !it.isEmpty }
            ?.let { IntRectLike(it.left, it.top, it.right, it.bottom) }
        val statusBar = metrics.windowInsets.getInsets(WindowInsets.Type.statusBars()).top
        val density = resources.displayMetrics.density
        val cx = CutoutLocator.centerX(bounds.width(), cutout)
        val cy = CutoutLocator.centerY(cutout, statusBar)
        // IslandHost deja un margen de IslandHostFrame.PAD_DP alrededor para el brillo y el rebote.
        val pad = com.martos.island.ui.IslandHostFrame.PAD_DP * density
        params.x = cx - bounds.width() / 2 + (settings.offsetXDp * density).toInt()
        params.y = (cy - settings.heightDp * density / 2 - pad + settings.offsetYDp * density).toInt()
        if (apply) view?.let { v -> runCatching { w.updateViewLayout(v, params) } }
    }

    /**
     * Oculta (pantalla completa o isla desactivada): vista GONE, así no tapa nada.
     * En reposo: visible pero sin recibir toques, para no bloquear la barra de estado.
     */
    private fun applyVisibility() {
        val v = view ?: return
        val hidden = !settings.enabled || (settings.hideInFullscreen && !systemBarsVisible)
        v.visibility = if (hidden) View.GONE else View.VISIBLE
        IslandDiagnostics.update {
            it.copy(
                visible = !hidden,
                hiddenReason = when {
                    !settings.enabled -> "desactivada en la app"
                    hidden -> "pantalla completa"
                    else -> null
                },
                systemBarsVisible = systemBarsVisible,
                activity = state.primary?.kind?.name,
            )
        }
        val untouchable = hidden || state.primary == null
        val old = params.flags
        params.flags = if (untouchable) old or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        else old and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        if (old != params.flags) runCatching { wm?.updateViewLayout(v, params) }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updatePosition()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        tearDown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        tearDown()
        super.onDestroy()
    }

    private fun tearDown() {
        IslandDiagnostics.update { IslandDiagnostics() }
        sources.forEach { runCatching { it.stop() } }
        sources.clear()
        scope?.cancel(); scope = null
        view?.let { v -> runCatching { wm?.removeView(v) } }
        view = null
        owner?.destroy(); owner = null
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
