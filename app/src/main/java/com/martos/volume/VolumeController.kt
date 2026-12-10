package com.martos.volume

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.media.AudioManager
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.martos.settings.IslandSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Barra de volumen propia: el servicio de accesibilidad le pasa las teclas de volumen,
 * ella cambia el volumen multimedia sin que salga la barra del sistema y dibuja la suya.
 */
class VolumeController(
    private val context: Context,
    private val wm: WindowManager,
    private val scope: CoroutineScope,
    private val owner: Any,
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val state = VolumeHudState()
    private var settings by mutableStateOf(IslandSettings())
    private var view: View? = null
    private var hideJob: Job? = null
    private var repeatJob: Job? = null
    private var resizeJob: Job? = null

    private val sizer = WindowSizer()

    /** La ventana mide lo que la barra (y el menú): el resto de la pantalla sigue respondiendo a los toques. */
    private fun onContentSize(w: Int, h: Int) {
        val margin = (16 * context.resources.displayMetrics.density).toInt()
        sizer.onContent(VolumeLogic.fit(w, h, margin), state.visible)?.let(::resize)
    }

    /** Solo con la barra escondida (ver [WindowSizer]): así nunca da botes al entrar. */
    private fun resize(size: Pair<Int, Int>) {
        params.width = size.first
        params.height = size.second
        view?.let { v -> runCatching { wm.updateViewLayout(v, params) } }
    }

    private val params = WindowManager.LayoutParams(
        0, 0,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
        PixelFormat.TRANSLUCENT,
    ).apply {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        title = "Martos volumen"
    }

    fun update(s: IslandSettings, topCenterYPx: Int) {
        settings = s
        val d = context.resources.displayMetrics.density
        val w = VolumeLogic.window(s)
        // Solo vuelve al tamaño base si cambia el tipo de barra; si no, se queda ajustada y no da botes.
        val newKind = sizer.onWindow(w, s.volumeLeft)
        if (newKind) {
            params.width = if (w.widthDp == VolumeWindow.FULL) WindowManager.LayoutParams.MATCH_PARENT else (w.widthDp * d).toInt()
            params.height = (w.heightDp * d).toInt()
        }
        params.x = 0
        when (w.place) {
            VolumeWindow.Place.SIDE -> { params.gravity = Gravity.CENTER_VERTICAL or (if (s.volumeLeft) Gravity.START else Gravity.END); params.y = 0 }
            VolumeWindow.Place.BOTTOM -> { params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; params.y = 0 }
            VolumeWindow.Place.TOP -> { params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; params.y = (topCenterYPx - 20 * d).toInt() }
        }
        view?.let { v -> runCatching { wm.updateViewLayout(v, params) } }
        if (newKind && !state.visible) sizer.onHidden()?.let(::resize)
        // La ventana se prepara ya (transparente y sin tocar): el primer clic solo tiene que animar.
        if (s.volumeEnabled) ensureView() else hide()
    }

    /** true si la tecla es nuestra (y no la verá el sistema). Mantener pulsado sigue subiendo o bajando. */
    fun onKey(event: KeyEvent): Boolean {
        val mine = VolumeLogic.consumes(event.keyCode, settings.volumeEnabled)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && VolumeLogic.direction(event.keyCode, true) != null) {
            com.martos.island.IslandDiagnostics.update { it.withVolumeKey(mine) }
        }
        if (!mine) return false
        val dir = VolumeLogic.direction(event.keyCode, true)!!
        when (event.action) {
            KeyEvent.ACTION_DOWN -> if (event.repeatCount == 0) {
                step(dir)
                repeatJob?.cancel()
                repeatJob = scope.launch {
                    delay(380)
                    while (step(dir)) delay(70)
                }
            }
            KeyEvent.ACTION_UP -> { repeatJob?.cancel(); repeatJob = null }
        }
        // Siempre nuestra, aunque el volumen ya esté a tope o a cero: así Android no saca su barra.
        return true
    }

    /** Un paso de volumen. false si ya no se puede mover (tope o error). */
    private fun step(dir: Int): Boolean {
        val stream = mainStream()
        val max = audio.getStreamMaxVolume(stream)
        val cur = audio.getStreamVolume(stream)
        val next = VolumeLogic.nextIndex(cur, max, dir, settings.volumePresses)
        val ok = runCatching { if (next != cur) audio.setStreamVolume(stream, next, 0) }.isSuccess
        show()
        return ok && next != cur
    }

    /** Volumen que manda la barra: el de llamada si hablas o grabas voz, si no el de música. */
    private fun mainStream(): Int = VolumeLogic.mainStream(audio.mode)

    private fun refresh() {
        val main = mainStream()
        state.percent = VolumeLogic.percent(audio.getStreamVolume(main), audio.getStreamMaxVolume(main))
        state.ringer = when (audio.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> Ringer.SILENT
            AudioManager.RINGER_MODE_VIBRATE -> Ringer.VIBRATE
            else -> Ringer.SOUND
        }
        state.streams = VolumeLogic.STREAMS.mapNotNull { d ->
            runCatching {
                val max = audio.getStreamMaxVolume(d.stream)
                val min = audio.getStreamMinVolume(d.stream)
                if (max <= min) null else StreamLevel(d, VolumeLogic.percent(audio.getStreamVolume(d.stream) - min, max - min))
            }.getOrNull()
        }
    }

    /** Otro volumen desde el panel. Subir tono o notificaciones en vibración o silencio pone el móvil en Sonido. */
    private fun setStream(d: StreamDef, p: Int) {
        if (VolumeLogic.wakesSound(d.stream, p, state.ringer)) {
            RingerEcho.lastOwnChangeMs = System.currentTimeMillis()
            runCatching {
                if (audio.isStreamMute(AudioManager.STREAM_RING)) audio.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_UNMUTE, 0)
                audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
            }
        }
        runCatching {
            val idx = VolumeLogic.index(p, audio.getStreamMinVolume(d.stream), audio.getStreamMaxVolume(d.stream))
            audio.setStreamVolume(d.stream, idx, 0)
        }
        refresh()
    }

    /** Ajustes de sonido del sistema: ahí está lo que Android no deja tocar a otras apps (como el volumen del asistente). */
    private fun openSoundSettings() {
        hide()
        runCatching {
            context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun show() {
        ensureView()
        refresh()
        val fresh = view?.visibility != View.VISIBLE
        view?.visibility = View.VISIBLE
        setTouchable(true)
        // Si la ventana estaba oculta, se espera a que se pinte escondida y luego entra animada.
        if (fresh) view?.post { state.visible = true } else state.visible = true
        scheduleHide()
    }

    private fun scheduleHide() {
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(if (state.menuOpen) 4000 else settings.volumeHideMs)
            hide()
        }
    }

    private fun hide() {
        hideJob?.cancel()
        repeatJob?.cancel()
        state.visible = false
        state.menuOpen = false
        setTouchable(false)
        // Se deja visible pero vacía y sin tocar: así la siguiente entrada anima desde el primer frame.
        // Cuando ya ha salido del todo, se ajusta el tamaño que quedara pendiente.
        resizeJob?.cancel()
        resizeJob = scope.launch {
            delay(VolumeMotion.RESIZE_AFTER_HIDE_MS)
            if (!state.visible) sizer.onHidden()?.let(::resize)
        }
    }

    private fun setTouchable(on: Boolean) {
        val v = view ?: return
        val old = params.flags
        params.flags = if (on) old and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv() else old or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        if (old != params.flags) runCatching { wm.updateViewLayout(v, params) }
    }

    private fun setPercent(p: Int) {
        val stream = mainStream()
        runCatching { audio.setStreamVolume(stream, VolumeLogic.index(p, audio.getStreamMinVolume(stream), audio.getStreamMaxVolume(stream)), 0) }
        refresh()
    }

    /**
     * Silencio de verdad, sin No molestar: se silencia el tono como hace el botón del móvil, y si Android
     * aun así enciende el No molestar (y antes no estaba), se apaga y se vuelve a dejar en Silencio.
     */
    private fun setSilent(nm: NotificationManager): Boolean {
        val before = nm.currentInterruptionFilter
        val ok = runCatching {
            audio.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_MUTE, 0)
            if (audio.ringerMode != AudioManager.RINGER_MODE_SILENT) audio.ringerMode = AudioManager.RINGER_MODE_SILENT
        }.isSuccess
        VolumeLogic.filterToRestore(before, nm.currentInterruptionFilter, nm.isNotificationPolicyAccessGranted)?.let { f ->
            runCatching {
                nm.setInterruptionFilter(f)
                // Al quitar el No molestar Android puede devolver el sonido: se vuelve a silenciar el tono.
                if (audio.ringerMode != AudioManager.RINGER_MODE_SILENT) audio.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_MUTE, 0)
            }
        }
        return ok
    }

    private fun setRinger(r: Ringer) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val mode = when (r) {
            Ringer.SOUND -> AudioManager.RINGER_MODE_NORMAL
            Ringer.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
            Ringer.SILENT -> AudioManager.RINGER_MODE_SILENT
        }
        RingerEcho.lastOwnChangeMs = System.currentTimeMillis()
        val ok = if (r == Ringer.SILENT) setSilent(nm) else runCatching {
            if (audio.isStreamMute(AudioManager.STREAM_RING)) audio.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_UNMUTE, 0)
            audio.ringerMode = mode
        }.isSuccess
        if (!ok && !nm.isNotificationPolicyAccessGranted) {
            // Android pide el permiso "No molestar" para poner el móvil en silencio.
            hide()
            runCatching {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            return
        }
        refresh()
        // El panel sigue abierto: así puedes tocar también los otros volúmenes.
        scheduleHide()
    }

    private fun ensureView() {
        if (view != null) return
        val v = ComposeView(context).apply {
            (owner as? LifecycleOwner)?.let { setViewTreeLifecycleOwner(it) }
            (owner as? SavedStateRegistryOwner)?.let { setViewTreeSavedStateRegistryOwner(it) }
            (owner as? ViewModelStoreOwner)?.let { setViewTreeViewModelStoreOwner(it) }
            setContent {
                VolumeHud(state, settings, onPercent = ::setPercent, onRinger = ::setRinger, onTouch = ::scheduleHide, onDismiss = ::hide, onContentSize = ::onContentSize, onStream = ::setStream, onSettings = ::openSoundSettings)
            }

        }
        // Toque fuera de la ventana (en la app de debajo): se esconde todo y el toque sigue a esa app.
        val root = object : android.widget.FrameLayout(context) {
            override fun dispatchTouchEvent(e: android.view.MotionEvent): Boolean {
                if (e.actionMasked == android.view.MotionEvent.ACTION_OUTSIDE) { hide(); return true }
                return super.dispatchTouchEvent(e)
            }
        }.apply {
            // Compose busca el ciclo de vida desde la vista raíz de la ventana: tiene que estar también aquí.
            (owner as? LifecycleOwner)?.let { setViewTreeLifecycleOwner(it) }
            (owner as? SavedStateRegistryOwner)?.let { setViewTreeSavedStateRegistryOwner(it) }
            (owner as? ViewModelStoreOwner)?.let { setViewTreeViewModelStoreOwner(it) }
            addView(v)
        }
        runCatching { wm.addView(root, params) }.onSuccess { view = root }
    }

    fun tearDown() {
        hideJob?.cancel()
        view?.let { v -> runCatching { wm.removeView(v) } }
        view = null
    }
}
