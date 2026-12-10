package com.martos.island

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.view.Gravity
import androidx.compose.ui.draw.drawBehind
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
import com.martos.settings.ui.labelEs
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
    /** Barra de arriba de Martos: debajo de la isla, nunca recibe toques. */
    private var barView: ComposeView? = null
    private var islandCenterDp by androidx.compose.runtime.mutableFloatStateOf(0f)
    private var islandWidthDp by androidx.compose.runtime.mutableFloatStateOf(0f)
    private var islandOpen by mutableStateOf(false)
    private var barState by mutableStateOf(com.martos.statusbar.StatusBarState())
    private var touchView: View? = null
    private var owner: OverlayLifecycleOwner? = null
    private var scope: CoroutineScope? = null
    private val repo get() = IslandRepository.shared
    private val sources = mutableListOf<IslandSourceHandle>()
    private var volume: com.martos.volume.VolumeController? = null

    private var settings by mutableStateOf(IslandSettings())
    private var state by mutableStateOf(IslandState(null, null))

    /**
     * Ventana de dibujo: ancha y de tamaño fijo, nunca recibe toques. Como no cambia de tamaño,
     * la isla no da tirones al abrirse o cerrarse.
     */
    private val params = overlayParams("Martos isla", WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)

    /** Ventana invisible del tamaño de la isla que recoge los toques y se los pasa a la de dibujo. */
    private val touchParams = overlayParams("Martos toques", WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH)
    private val ui = com.martos.island.ui.IslandUiState(System::currentTimeMillis)
    private val barParams = overlayParams("Martos barra", WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE).apply {
        gravity = Gravity.TOP or Gravity.START
        width = WindowManager.LayoutParams.MATCH_PARENT
    }

    private fun overlayParams(name: String, extraFlags: Int) = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or extraFlags,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        title = name
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        IslandDiagnostics.update { it.copy(connected = true) }
        instance = java.lang.ref.WeakReference(this)
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        wm = getSystemService(WindowManager::class.java)
        // La isla y la barra se animan a la tasa más alta de la pantalla (90/120 Hz).
        val disp = getSystemService(android.hardware.display.DisplayManager::class.java)?.getDisplay(android.view.Display.DEFAULT_DISPLAY)
        listOf(params, touchParams, barParams).forEach { com.martos.ui.HighRefresh.apply(it, disp) }
        owner = OverlayLifecycleOwner().also { it.create() }
        addBar()
        addOverlay()
        volume = com.martos.volume.VolumeController(this, wm!!, s, owner!!)
        sources += IslandSources.startAll(this)
        s.launch { repo.state.collect { state = it; applyVisibility() } }
        s.launch { com.martos.statusbar.StatusBarRepository.state.collect { barState = it } }
        // Para escribir la respuesta, la ventana de la isla tiene que poder recibir el teclado.
        s.launch { ui.replying.collect { r -> setFocusable(r != null) } }
        s.launch { repo.liveKinds.collect { k -> IslandDiagnostics.update { it.copy(live = k.map { kind -> kind.labelEs() }) } } }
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
            setContent {
                IslandHost(state = state, settings = settings, ui = ui, fillWindow = true, onIslandWidth = { w, open -> islandWidthDp = w; islandOpen = open }, onTouchFrame = { w, h ->
                    val d = resources.displayMetrics.density
                    touchParams.width = (w.value * d).toInt()
                    touchParams.height = (h.value * d).toInt()
                    touchView?.let { t -> runCatching { wm?.updateViewLayout(t, touchParams) } }
                })
            }
        }
        val t = View(this).apply {
            setOnTouchListener { tv, e ->
                // Un toque fuera de la isla: se cierra si estaba abierta. El toque sigue a la app de debajo.
                // Mientras se responde no: los toques en el teclado también llegan como "fuera".
                if (e.actionMasked == android.view.MotionEvent.ACTION_OUTSIDE) { if (ui.replying.value == null) ui.onOutsideTap(); return@setOnTouchListener false }
                val c = android.view.MotionEvent.obtain(e)
                c.offsetLocation(TouchForward.offsetX(v.width, tv.width), 0f)
                v.dispatchTouchEvent(c)
                c.recycle()
                true
            }
        }
        view = v
        touchView = t
        updatePosition(apply = false)
        runCatching { wm?.addView(v, params); wm?.addView(t, touchParams) }
            .onSuccess { IslandDiagnostics.update { it.copy(windowAdded = true, windowError = null) } }
            .onFailure { e ->
                view = null
                IslandDiagnostics.update { it.copy(windowAdded = false, windowError = e.javaClass.simpleName) }
            }
    }

    private fun addBar() {
        val o = owner ?: return
        val b = ComposeView(this).apply {
            setViewTreeLifecycleOwner(o)
            setViewTreeSavedStateRegistryOwner(o)
            setViewTreeViewModelStoreOwner(o)
            setContent {
                androidx.compose.foundation.layout.Box {
                    // Franja negra que tapa los iconos de la barra de Android: solo se ve la de Martos.
                    if (settings.barCover) androidx.compose.foundation.layout.Box(
                        androidx.compose.ui.Modifier.matchParentSize().then(androidx.compose.ui.Modifier.drawBehind { drawRect(androidx.compose.ui.graphics.Color.Black) }),
                    )
                    com.martos.statusbar.StatusBarHost(barState, settings, islandCenterDp, islandWidthDp, islandOpen)
                }
            }
        }
        runCatching { wm?.addView(b, barParams) }.onSuccess { barView = b }
    }

    private fun setFocusable(on: Boolean) {
        val old = params.flags
        params.flags = if (on) old and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv() else old or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
        if (old != params.flags) view?.let { v -> runCatching { wm?.updateViewLayout(v, params) } }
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
        params.width = bounds.width()
        params.height = ((DRAW_HEIGHT_DP + 2 * com.martos.island.ui.IslandHostFrame.PAD_DP) * density).toInt()
        touchParams.x = params.x
        islandCenterDp = (cx + settings.offsetXDp * density) / density
        // La barra mide lo mismo que la de Android (o lo que baja la cámara, si es más).
        barParams.height = maxOf(statusBar, cutout?.bottom ?: 0, (24 * density).toInt())
        touchParams.y = params.y
        volume?.update(settings, cy)
        if (apply) {
            view?.let { v -> runCatching { w.updateViewLayout(v, params) } }
            touchView?.let { t -> runCatching { w.updateViewLayout(t, touchParams) } }
            barView?.let { b -> runCatching { w.updateViewLayout(b, barParams) } }
        }
    }

    /**
     * Oculta (isla desactivada): vista GONE, así no tapa nada.
     * En reposo: visible pero sin recibir toques, para no bloquear la barra de estado.
     */
    private fun applyVisibility() {
        val v = view ?: return
        val reason = IslandVisibility.hiddenReason(settings, landscape = isLandscape())
        val hidden = reason != null
        v.visibility = if (hidden) View.GONE else View.VISIBLE
        barView?.visibility = if (hidden || !settings.barEnabled) View.GONE else View.VISIBLE
        IslandDiagnostics.update {
            it.copy(visible = !hidden, hiddenReason = reason, activity = state.primary?.kind?.name)
        }
        val t = touchView ?: return
        val untouchable = hidden || state.primary == null
        t.visibility = if (hidden) View.GONE else View.VISIBLE
        val old = touchParams.flags
        touchParams.flags = if (untouchable) old or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        else old and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        if (old != touchParams.flags) runCatching { wm?.updateViewLayout(t, touchParams) }
    }

    /** Más ancho que alto = horizontal. Se mira la pantalla real, no la configuración, que a veces llega tarde. */
    private fun isLandscape(): Boolean {
        val b = wm?.currentWindowMetrics?.bounds ?: return resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        return b.width() > b.height()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updatePosition()
        applyVisibility()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    /** Las teclas de volumen: si la barra propia está activada se la queda; si no, sigue al sistema. */
    override fun onKeyEvent(event: android.view.KeyEvent): Boolean =
        runCatching { volume?.onKey(event) ?: false }.getOrDefault(false)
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
        if (instance?.get() === this) instance = null
        IslandDiagnostics.update { IslandDiagnostics() }
        sources.forEach { runCatching { it.stop() } }
        sources.clear()
        volume?.tearDown(); volume = null
        scope?.cancel(); scope = null
        view?.let { v -> runCatching { wm?.removeView(v) } }
        barView?.let { b -> runCatching { wm?.removeView(b) } }
        barView = null
        touchView?.let { t -> runCatching { wm?.removeView(t) } }
        view = null
        touchView = null
        owner?.destroy(); owner = null
    }
}

/** El servicio en marcha (si lo está): el inicio lo usa para bajar el panel de notificaciones. */
@Volatile private var instance: java.lang.ref.WeakReference<IslandAccessibilityService>? = null

/** Baja el panel de notificaciones: con el servicio de Martos o, si no está activo, con la API del sistema. */
fun openNotificationPanel(context: Context) {
    val s = instance?.get()
    if (s != null && s.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)) return
    runCatching {
        val sb = context.getSystemService("statusbar")
        Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(sb)
    }
}

/** Alto de la ventana de dibujo: cabe la isla más alta (música, 210 dp) con margen. */
private const val DRAW_HEIGHT_DP = 220

/** Una fuente de eventos que el servicio arranca y para. */
fun interface IslandSourceHandle { fun stop() }

/** Fuentes que viven mientras viva el servicio. Música y notificaciones viven en el listener. */
object IslandSources {
    fun startAll(context: Context): List<IslandSourceHandle> = listOf(
        com.martos.sources.BatterySource(context).start(),
        com.martos.sources.SystemStateSource(context).start(),
        com.martos.statusbar.NetworkSource(context).start(),
    )
}
