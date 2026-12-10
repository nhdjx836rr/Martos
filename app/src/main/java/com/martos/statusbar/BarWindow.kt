package com.martos.statusbar

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.martos.settings.IslandSettings
import kotlinx.coroutines.launch

/**
 * La ventana de la barra de Martos. Deslizar hacia abajo sobre ella abre el panel de Martos
 * (la ventana se estira a toda la pantalla mientras está abierto) en vez del de Android.
 * Si el panel de Android aparece de todos modos, la barra se aparta al instante para no duplicarse.
 */
@Composable
fun BarWindow(
    state: StatusBarState,
    s: IslandSettings,
    islandCenterDp: Float,
    islandWidthDp: Float,
    islandOpen: Boolean,
    shadeOpen: Boolean,
    barHeightPx: Int,
    controls: SystemControls,
    onExpand: (Boolean) -> Unit,
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current.density
    val screenH = ctx.resources.displayMetrics.heightPixels.toFloat()
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var expanded by remember { mutableStateOf(false) }
    val expand by rememberUpdatedState(onExpand)

    fun setExpanded(on: Boolean) {
        if (expanded == on) return
        expanded = on
        PanelBus.open.value = on
        expand(on)
    }
    fun drag(dy: Float) {
        setExpanded(true)
        scope.launch { progress.snapTo((progress.value + dy / (screenH * 0.6f)).coerceIn(0f, 1.04f)) }
    }
    fun close() = scope.launch {
        progress.animateTo(0f, spring(1f, 520f))
        setExpanded(false)
    }
    fun open() = scope.launch {
        setExpanded(true)
        progress.animateTo(1f, spring(0.7f, 360f)) // baja con un pequeño rebote
    }
    fun settle(v: Float) { if (PanelGesture.opens(progress.value, v)) open() else close() }

    LaunchedEffect(Unit) {
        PanelBus.events.collect { e ->
            when (e) {
                is PanelEvent.Drag -> drag(e.dyPx)
                is PanelEvent.Release -> settle(e.velocityDpS)
                PanelEvent.Open -> open()
                PanelEvent.Close -> if (expanded) close()
            }
        }
    }

    // El panel de Android bajado: la barra se va rapidísimo y vuelve con calma.
    val visible by animateFloatAsState(if (shadeOpen) 0f else 1f, tween(if (shadeOpen) 90 else 220), label = "sombra")

    Box(Modifier.fillMaxSize()) {
        if (expanded) ControlPanel(
            progress = { progress.value }, s = s, bar = state, controls = controls, topInsetPx = barHeightPx,
            onDrag = ::drag, onRelease = ::settle, onClose = { close() },
        )
        Box(
            Modifier.fillMaxWidth().height((barHeightPx / density).dp)
                .graphicsLayer { alpha = visible * (1f - progress.value * 3f).coerceIn(0f, 1f) }
                .pointerInput(s.barPanel) {
                    if (!s.barPanel) return@pointerInput
                    val t = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = { t.resetTracking() },
                        onVerticalDrag = { ch, dy -> ch.consume(); t.addPosition(ch.uptimeMillis, ch.position); drag(dy) },
                        onDragEnd = { settle(t.calculateVelocity().y / density) },
                        onDragCancel = { settle(0f) },
                    )
                },
        ) {
            // Franja negra que tapa los iconos de la barra de Android: solo se ve la de Martos.
            if (s.barCover) Box(Modifier.fillMaxSize().background(Color.Black))
            StatusBarHost(state, s, islandCenterDp, islandWidthDp, islandOpen)
        }
    }
}
