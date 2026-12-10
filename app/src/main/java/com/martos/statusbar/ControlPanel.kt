package com.martos.statusbar

import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.martos.island.model.ActionIcon
import com.martos.launcher.ControlGlyph
import com.martos.launcher.NowPlaying
import com.martos.launcher.tapScale
import com.martos.settings.IslandSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val TileOff = Color.White.copy(alpha = 0.14f)
private val Card = Color.White.copy(alpha = 0.1f)

/**
 * El panel de Martos (lo que baja desde arriba): interruptores, brillo, volumen, música y tus avisos.
 * [progress] va de 0 (cerrado) a 1 (abierto) y solo se lee al dibujar, para que siga al dedo sin tirones.
 */
@Composable
fun ControlPanel(
    progress: () -> Float,
    s: IslandSettings,
    bar: StatusBarState,
    controls: SystemControls,
    topInsetPx: Int,
    onDrag: (Float) -> Unit,
    onRelease: (Float) -> Unit,
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current.density
    val drag by rememberUpdatedState(onDrag)
    val release by rememberUpdatedState(onRelease)
    val close by rememberUpdatedState(onClose)

    var toggles by remember { mutableStateOf(controls.read()) }
    var bright by remember { mutableFloatStateOf(controls.brightness()) }
    var vol by remember { mutableFloatStateOf(controls.volume()) }
    LaunchedEffect(Unit) {
        while (true) {
            toggles = controls.read()
            if (!dragging.value) { vol = controls.volume(); bright = controls.brightness() }
            delay(700)
        }
    }
    val cards by NotifCenter.cards.collectAsState()
    val media by NowPlaying.media.collectAsState()
    val now = rememberNow()

    fun act(closeAfter: Boolean, f: () -> Unit) { f(); if (closeAfter) close() else toggles = controls.read() }

    // Subir con la lista arriba del todo (o abajo del todo) cierra el panel siguiendo al dedo.
    val pull = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && source == NestedScrollSource.UserInput) { drag(available.y); return Offset(0f, available.y) }
                return Offset.Zero
            }
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && progress() < 1f) { drag(available.y); return Offset(0f, available.y) }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (progress() < 1f) { release(available.y / density); return available }
                return Velocity.Zero
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        // Fondo: se oscurece al bajar; tocarlo o arrastrarlo hacia arriba cierra.
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = progress().coerceIn(0f, 1f) }
                .background(Color(0xE6050507))
                .pointerInput(Unit) { detectTapGestures { close() } }
                .pointerInput(Unit) {
                    val t = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = { t.resetTracking() },
                        onVerticalDrag = { ch, dy -> t.addPosition(ch.uptimeMillis, ch.position); drag(dy) },
                        onDragEnd = { release(t.calculateVelocity().y / density) },
                    )
                },
        )
        Column(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    val p = progress()
                    alpha = (p * 1.4f).coerceIn(0f, 1f)
                    translationY = -(1f - p) * 140 * density
                    val k = 0.94f + 0.06f * p
                    scaleX = k; scaleY = k
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                }
                .nestedScroll(pull)
                .verticalScroll(rememberScrollState())
                .padding(top = (topInsetPx / density).dp + 14.dp, start = 18.dp, end = 18.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Cabecera: hora grande, fecha y batería.
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    val is24 = remember { android.text.format.DateFormat.is24HourFormat(ctx) }
                    Text(StatusBarFormat.time(now, is24, false), color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
                    Text(
                        SimpleDateFormat("EEEE, d 'de' MMMM", Locale("es", "ES")).format(Date(now)).replaceFirstChar { it.uppercase() },
                        color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    )
                }
                bar.battery?.let { b ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
                        BatteryGlyph(b, bar.charging, true, Color.White, 20f)
                    }
                }
            }

            // Interruptores: 4 por fila, mismos tamaños.
            val ringerLabel = when (toggles.ringer) { AudioManager.RINGER_MODE_VIBRATE -> "Vibrar"; AudioManager.RINGER_MODE_SILENT -> "Silencio"; else -> "Sonido" }
            val tiles: List<TileSpec> = listOf(
                TileSpec("Wi-Fi", toggles.wifi, { with(Glyphs) { wifi(3f, it) } }, { act(true) { controls.openWifi() } }),
                TileSpec("Datos", toggles.data, { with(Glyphs) { arrows(it) } }, { act(true) { controls.openData() } }),
                TileSpec("Bluetooth", toggles.bluetooth, { with(Glyphs) { bluetooth(it) } }, { act(true) { controls.openBluetooth() } }),
                TileSpec("Avión", toggles.airplane, { with(Glyphs) { plane(it) } }, { act(true) { controls.openAirplane() } }),
                TileSpec("Linterna", toggles.torch, { c -> with(Glyphs) { torch(c, toggles.torch) } }, { act(false) { controls.toggleTorch() } }),
                TileSpec("No molestar", toggles.dnd, { with(Glyphs) { moon(it) } }, { act(false) { if (!controls.toggleDnd()) close() } }),
                TileSpec(ringerLabel, toggles.ringer != AudioManager.RINGER_MODE_NORMAL, { c ->
                    with(Glyphs) { when (toggles.ringer) { AudioManager.RINGER_MODE_VIBRATE -> vibrate(c); AudioManager.RINGER_MODE_SILENT -> bell(c, true); else -> bell(c, false) } }
                }, { act(false) { controls.cycleRinger() } }),
                TileSpec("Ubicación", toggles.location, { with(Glyphs) { location(it) } }, { act(true) { controls.openLocation() } }),
            )
            tiles.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { t -> Tile(t, Modifier.weight(1f)) }
                }
            }

            // Brillo y volumen: barras gruesas que se arrastran.
            BigSlider(bright, { with(Glyphs) { sun(it) } }, onStart = { dragging.value = true }, onEnd = { dragging.value = false }) { f ->
                if (controls.canWriteSettings()) { bright = f; controls.setBrightness(f) } else { controls.askWriteSettings(); close() }
            }
            BigSlider(vol, { with(Glyphs) { speaker(it) } }, onStart = { dragging.value = true }, onEnd = { dragging.value = false }) { f -> vol = f; controls.setVolume(f) }

            // Música.
            media?.let { m ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Card).tapScale(pressed = 0.97f) { m.onOpen?.invoke(); close() }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val art = remember(m.art) { (m.art as? android.graphics.Bitmap)?.asImageBitmap() }
                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.12f))) {
                        art?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(m.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        m.artist?.let { Text(it, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                    m.actions.forEach { a ->
                        Box(Modifier.padding(start = 10.dp).size(if (a.icon == ActionIcon.PLAY || a.icon == ActionIcon.PAUSE) 30.dp else 24.dp).tapScale(pressed = 0.8f) { a.run() }) {
                            ControlGlyph(a.icon, Modifier.fillMaxSize())
                        }
                    }
                }
            }

            // Avisos.
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Notificaciones", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (cards.any { it.clearable }) Box(
                    Modifier.tapScale(pressed = 0.9f) { NotifCenter.clearAll?.invoke() }.clip(RoundedCornerShape(50)).background(Card).padding(horizontal = 14.dp, vertical = 7.dp),
                ) { Text("Borrar todo", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
            }
            if (cards.isEmpty()) Text("No tienes notificaciones", color = Color.White.copy(alpha = 0.5f), fontSize = 14.sp, modifier = Modifier.padding(vertical = 8.dp))
            Column(Modifier.animateContentSize(spring(0.9f, 400f)), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                cards.forEach { c -> key(c.key) { NotifRow(c, now) { c.open?.invoke(); close() } } }
            }

            // Ajustes de Android, por si hace falta algo que no está aquí.
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                Row(
                    Modifier.tapScale(pressed = 0.94f) { controls.openSettings(); close() }.clip(RoundedCornerShape(50)).background(Card).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Canvas(Modifier.size(16.dp)) { with(Glyphs) { gear(Color.White) } }
                    Text("Ajustes", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

/** Mientras se arrastra un deslizador no se lee el valor de Android (no pelearse con el dedo). */
private val dragging = mutableStateOf(false)

private class TileSpec(val label: String, val on: Boolean, val glyph: DrawScope.(Color) -> Unit, val onClick: () -> Unit)

@Composable
private fun Tile(t: TileSpec, modifier: Modifier) {
    val bg by animateColorAsState(if (t.on) Color.White else TileOff, tween(200), label = "tile")
    val fg by animateColorAsState(if (t.on) Color.Black else Color.White, tween(200), label = "tileFg")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).tapScale(pressed = 0.88f, onTap = t.onClick).clip(RoundedCornerShape(24.dp)).background(bg),
            contentAlignment = Alignment.Center,
        ) { Canvas(Modifier.fillMaxSize(0.42f)) { t.glyph(this, fg) } }
        Text(t.label, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Barra gruesa estilo iOS: el relleno sigue al dedo y el icono va dentro. */
@Composable
private fun BigSlider(value: Float, glyph: DrawScope.(Color) -> Unit, onStart: () -> Unit, onEnd: () -> Unit, onChange: (Float) -> Unit) {
    val cb by rememberUpdatedState(onChange)
    val shown by animateFloatAsState(value, spring(0.9f, 900f), label = "slider")
    BoxWithConstraints(Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(27.dp)).background(TileOff)) {
        val w = constraints.maxWidth.toFloat()
        Box(
            Modifier.fillMaxSize().pointerInput(w) {
                var f = 0f
                detectHorizontalDragGestures(
                    onDragStart = { o -> onStart(); f = (o.x / w).coerceIn(0f, 1f); cb(f) },
                    onHorizontalDrag = { ch, dx -> ch.consume(); f = (f + dx / w).coerceIn(0f, 1f); cb(f) },
                    onDragEnd = onEnd, onDragCancel = onEnd,
                )
            }.pointerInput(w) { detectTapGestures { o -> cb((o.x / w).coerceIn(0f, 1f)) } },
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(shown.coerceIn(0.001f, 1f)).background(Color.White))
            Canvas(Modifier.align(Alignment.CenterStart).padding(start = 18.dp).size(22.dp)) { glyph(if (shown > 0.12f) Color.Black else Color.White) }
        }
    }
}

/** Un aviso: se toca para abrir y se desliza a un lado para quitarlo. */
@Composable
private fun NotifRow(c: NotifCard, now: Long, onOpen: () -> Unit) {
    val scope = rememberCoroutineScope()
    val x = remember { Animatable(0f) }
    var gone by remember { mutableStateOf(false) }
    AnimatedVisibility(!gone, exit = shrinkVertically(tween(220)) + fadeOut(tween(180)), enter = fadeIn()) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val w = constraints.maxWidth.toFloat()
            Row(
                Modifier.fillMaxWidth()
                    .graphicsLayer { translationX = x.value; alpha = 1f - (abs(x.value) / w).coerceIn(0f, 1f) * 0.8f }
                    .pointerInput(c.key) {
                        if (!c.clearable) return@pointerInput
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { ch, dx -> ch.consume(); scope.launch { x.snapTo(x.value + dx) } },
                            onDragEnd = {
                                scope.launch {
                                    if (abs(x.value) > w * 0.35f) {
                                        x.animateTo(if (x.value > 0) w else -w, tween(160)); gone = true; c.dismiss()
                                    } else x.animateTo(0f, spring(0.6f, 500f))
                                }
                            },
                        )
                    }
                    .tapScale(pressed = 0.97f, onTap = onOpen)
                    .clip(RoundedCornerShape(24.dp)).background(Card).padding(14.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))) {
                    c.icon?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) }
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.app, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(ago(now, c.time), color = Color.White.copy(alpha = 0.45f), fontSize = 12.sp)
                    }
                    c.title?.let { Text(it, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    c.text?.let { Text(it, color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    }
}

private fun ago(now: Long, t: Long): String {
    val m = ((now - t) / 60_000).coerceAtLeast(0)
    return when {
        m < 1 -> "ahora"
        m < 60 -> "$m min"
        m < 24 * 60 -> "${m / 60} h"
        else -> "${m / (24 * 60)} d"
    }
}

@Composable
private fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }
    return now
}
