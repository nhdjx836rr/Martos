package com.martos.island.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.martos.island.model.ActionIcon
import com.martos.island.model.ChargeEvent
import com.martos.island.model.IslandAction
import com.martos.island.model.IslandActivity
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import com.martos.island.model.SystemType
import com.martos.island.model.Kind

private val Dim = Color.White.copy(alpha = 0.62f)
private val Big = TextStyle(color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp, fontFeatureSettings = "tnum")
private val Title = TextStyle(color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
private val Small = TextStyle(color = Dim, fontSize = 13.sp)

/** Alto de la isla expandida para cada tipo (dp), como en la maqueta. */
fun expandedHeightDp(a: IslandActivity): Int = when (a.kind) {
    Kind.MEDIA -> 210; Kind.TIMER -> 124; Kind.CALL -> 112; Kind.ALARM -> 112; Kind.NAVIGATION -> 112
    Kind.CHARGING -> 132; Kind.DOWNLOAD -> 112; Kind.RECORDING -> 104
    Kind.NOTIFICATION -> if (a.actions.isNotEmpty()) 172 else 124
    Kind.SYSTEM -> if (a is IslandActivity.SystemState && a.onLevel != null) 150 else 96
}

/**
 * Contenido de la isla expandida. [topPad] deja libre la franja de la cámara.
 * [onAction] envuelve cada botón: ejecuta la acción, reinicia el auto-contraer y vibra.
 */
@Composable
fun ExpandedContent(
    a: IslandActivity, now: Long, topPad: Dp, showPercent: Boolean = true, mediaColor: Color = Color.White,
    onOpen: ((() -> Unit) -> Unit)? = null,
    /** Botón "Responder" de un aviso: la isla pasa a modo respuesta. */
    onReply: (IslandActivity.Notification, IslandAction) -> Unit = { _, _ -> },
    onAction: (() -> Unit) -> Unit,
) {
    /** Lo que abre otra app pasa por [onOpen] (si lo hay) para que la isla se recoja. */
    val open: (() -> Unit) -> Unit = onOpen ?: onAction
    Column(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = topPad, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (a) {
            is IslandActivity.Media -> MediaExpanded(a, now, mediaColor, onAction, open)
            is IslandActivity.Charging -> ChargingExpanded(a)
            is IslandActivity.Timer -> TimerExpanded(a, now, onAction, open)
            is IslandActivity.Call -> CallExpanded(a, now, onAction)
            is IslandActivity.Alarm -> RowWithActions(IslandIcons.Alarm, a.kind.tint(), "Alarma", a.label, a.actions, onAction)
            is IslandActivity.Navigation -> NavigationExpanded(a)
            is IslandActivity.Download -> DownloadExpanded(a, showPercent)
            is IslandActivity.Recording -> RecordingExpanded(a, now, onAction, open)
            is IslandActivity.Notification -> NotificationExpanded(a, onAction, open, onReply)
            is IslandActivity.SystemState -> if (a.type == SystemType.FLASHLIGHT && a.onLevel != null) TorchExpanded(a, showPercent, onAction) else RowWithActions(IslandIcons.forSystem(a.type), a.kind.tint(), "Sistema", a.label, a.actions, onAction)
        }
    }
}

@Composable
private fun MediaExpanded(a: IslandActivity.Media, now: Long, tint: Color, onAction: (() -> Unit) -> Unit, onOpen: (() -> Unit) -> Unit) {
    // Tocar la carátula o el título abre la app que está sonando.
    val openApp = a.onOpen?.let { open ->
        Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Abrir") { onOpen(open) }
    } ?: Modifier
    Row(openApp, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.shadow(14.dp, RoundedCornerShape(14.dp), spotColor = tint)) { AlbumArt(a.art, 60.dp, 14.dp) }
        Column(Modifier.weight(1f)) {
            Text(a.title, style = Title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(a.artist ?: "", style = Small, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Equalizer(a.isPlaying, tint, 18.dp, bars = 3)
    }
    val pos = IslandFormat.mediaPosition(a, now)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(IslandFormat.clock(pos, false).trimStart('0'), style = Small.copy(fontSize = 11.sp))
        ProgressBar(if (a.durationMs > 0) pos.toFloat() / a.durationMs else 0f, Color.White, Modifier.weight(1f))
        Text(IslandFormat.clock(a.durationMs, false).trimStart('0'), style = Small.copy(fontSize = 11.sp))
    }
    // Botones gorditos: pausa grande en blanco, anterior y siguiente en cristal.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        a.actions.forEach { act ->
            val main = act.icon == ActionIcon.PLAY || act.icon == ActionIcon.PAUSE
            RoundButton(
                IslandIcons.forAction(act.icon), act.label,
                if (main) Color.White else Color.White.copy(alpha = 0.14f), if (main) Color.Black else Color.White,
                size = if (main) 58.dp else 48.dp, iconScale = if (main) 0.5f else 0.5f,
            ) { onAction(act.run) }
        }
    }
}

@Composable
private fun ChargingExpanded(a: IslandActivity.Charging) {
    val color = batteryColor(a)
    val (title, sub) = chargeTexts(a)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (a.charging) Icon(IslandIcons.Bolt, null, tint = color, modifier = Modifier.size(16.dp))
                Text(title, style = Title)
            }
            Text(sub, style = Small)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${a.percent}", style = Big.copy(fontSize = 38.sp, lineHeight = 38.sp))
            Text("%", style = Big.copy(fontSize = 18.sp, color = color), modifier = Modifier.padding(bottom = 5.dp, start = 2.dp))
        }
    }
    BatteryBar(a)
}

@Composable
private fun TimerExpanded(a: IslandActivity.Timer, now: Long, onAction: (() -> Unit) -> Unit, onOpen: (() -> Unit) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(if (a.running || a.own) a.label else "${a.label} · en pausa", style = Small.copy(color = a.kind.tint(), fontWeight = FontWeight.SemiBold, fontSize = 12.sp))
            if (a.timeKnown) Text(IslandFormat.clock(IslandFormat.timerMillis(a, now), tenths = !a.countDown && a.running), style = Big.copy(fontSize = 34.sp))
            else Text(if (a.running) "En curso" else "En pausa", style = Big.copy(fontSize = 26.sp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            a.onOpen?.let { open -> PillButton("Abrir") { onOpen(open) } }
            a.actions.forEach { act ->
                val primary = act.icon == ActionIcon.START || act.icon == ActionIcon.STOP
                RoundButton(
                    IslandIcons.forAction(act.icon), act.label,
                    if (primary) Color(0xFFFF9F43) else Color.White.copy(alpha = 0.14f),
                    if (primary) Color(0xFF1B1000) else Color.White, size = 48.dp,
                ) { onAction(act.run) }
            }
        }
    }
}

@Composable
private fun CallExpanded(a: IslandActivity.Call, now: Long, onAction: (() -> Unit) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(Color(0xFF3D3A52)), contentAlignment = Alignment.Center) {
            Text(a.callerName.take(1).uppercase(), style = Title)
        }
        Column(Modifier.weight(1f)) {
            Text(a.ongoingSince?.let { "En llamada · ${IslandFormat.clock(now - it, false)}" } ?: "Llamada entrante", style = Small.copy(fontSize = 12.sp))
            Text(a.callerName, style = Title.copy(fontSize = 16.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        a.actions.forEach { act ->
            val hang = act.icon == ActionIcon.HANG_UP
            RoundButton(
                IslandIcons.forAction(act.icon), act.label,
                if (hang) Color(0xFFFF4D4F) else Color(0xFF34C759), Color.White, size = 48.dp, rotate = if (hang) 135f else 0f,
            ) { onAction(act.run) }
        }
    }
}

@Composable
private fun NavigationExpanded(a: IslandActivity.Navigation) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1F6FEB)), contentAlignment = Alignment.Center) {
            Icon(IslandIcons.Turn, null, tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(a.distance ?: "Siguiente paso", style = Big)
            Text(a.instruction, style = Small, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun DownloadExpanded(a: IslandActivity.Download, showPercent: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(IslandIcons.Download, null, tint = a.kind.tint(), modifier = Modifier.size(26.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(a.title, style = Title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            ProgressBar(a.progress ?: 0f, a.kind.tint(), Modifier.fillMaxWidth())
        }
        Text(if (showPercent) a.progress?.let { "${(it * 100).toInt()}%" } ?: "…" else "", style = Title)
    }
}

@Composable
private fun RecordingExpanded(a: IslandActivity.Recording, now: Long, onAction: (() -> Unit) -> Unit, onOpen: (() -> Unit) -> Unit) {
    val pulse by rememberInfiniteTransition(label = "rec").animateFloat(
        0.4f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "recA",
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        val paused = a.pausedAtMs != null
        Box(Modifier.size(14.dp).graphicsLayer { alpha = if (paused) 0.5f else pulse }.clip(CircleShape).background(a.kind.tint()))
        Text(if (paused) "En pausa" else a.label, style = Title, modifier = Modifier.weight(1f))
        Text(IslandFormat.clock(a.pausedAtMs ?: (now - a.since), false), style = Big.copy(fontSize = 18.sp))
        a.onOpen?.let { open -> PillButton("Abrir") { onOpen(open) } }
    }
}

@Composable
private fun NotificationExpanded(
    a: IslandActivity.Notification, onAction: (() -> Unit) -> Unit, onOpen: (() -> Unit) -> Unit,
    onReply: (IslandActivity.Notification, IslandAction) -> Unit,
) {
    // Tocar el mensaje abre la conversación; los botones hacen lo que diga la app.
    val openApp = a.onOpen?.let { open ->
        Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Abrir") { onOpen(open) }
    } ?: Modifier
    Row(openApp, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        AppIcon(a.appIcon, 44.dp)
        Column(Modifier.weight(1f)) {
            Text(a.appName, style = Small.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(a.title, style = Title.copy(fontSize = 15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (a.text.isNotBlank()) Text(a.text, style = Small.copy(color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp), maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
    if (a.actions.isNotEmpty()) Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        a.actions.forEach { act ->
            val r = act.reply
            if (r != null) PillButton(act.label, strong = true) { onReply(a, act) }
            else PillButton(act.label) { onAction(act.run) }
        }
    }
}

/** Alto de la isla mientras se responde a un mensaje (dp). */
const val REPLY_HEIGHT_DP = 184

/** Responder sin salir de donde estés: cuadro de texto en la isla con el teclado normal. */
@Composable
fun ReplyContent(target: IslandActivity.Notification, action: IslandAction, topPad: Dp, onSend: (String) -> Unit, onCancel: () -> Unit) {
    var text by remember(target.key) { mutableStateOf("") }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(target.key) {
        // La ventana tarda un momento en poder recibir el teclado.
        kotlinx.coroutines.delay(220)
        runCatching { focus.requestFocus() }
        keyboard?.show()
    }
    Column(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = topPad, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppIcon(target.appIcon, 32.dp)
            Column(Modifier.weight(1f)) {
                Text("${action.label} a ${target.title}", style = Title.copy(fontSize = 14.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (target.text.isNotBlank()) Text(target.text, style = Small.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(
            Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.12f)).padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (text.isEmpty()) Text("Escribe un mensaje…", style = Small)
            androidx.compose.foundation.text.BasicTextField(
                text, { text = it }, Modifier.fillMaxWidth().focusRequester(focus),
                textStyle = Title.copy(fontWeight = FontWeight.Normal),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Send),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { if (text.isNotBlank()) onSend(text.trim()) }),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            PillButton("Cancelar") { keyboard?.hide(); onCancel() }
            PillButton("Enviar", strong = true) { if (text.isNotBlank()) { keyboard?.hide(); onSend(text.trim()) } }
        }
    }
}

/** Linterna: linterna grande alumbrando, su brillo, botón para apagarla y una barra ancha de brillo. */
@Composable
private fun TorchExpanded(a: IslandActivity.SystemState, showPercent: Boolean, onAction: (() -> Unit) -> Unit) {
    var value by remember(a.key) { mutableFloatStateOf(a.level ?: 1f) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TorchGlyph(value, Modifier.size(width = 64.dp, height = 36.dp))
        Column(Modifier.weight(1f)) {
            Text("Linterna", style = Small.copy(fontSize = 12.sp))
            Text("Brillo ${Math.round(value * 100).coerceAtLeast(1)}%", style = Title.copy(color = TorchColor), maxLines = 1)
        }
        a.actions.forEach { act ->
            RoundButton(IslandIcons.forAction(act.icon), act.label, Color.White.copy(alpha = 0.14f), Color.White, size = 48.dp) { onAction(act.run) }
        }
    }
    TorchSlider(value, showPercent = false, onLevel = { v -> value = v; a.onLevel?.invoke(v) }, onDone = { onAction {} })
}

@Composable
private fun RowWithActions(icon: ImageVector, tint: Color, over: String, title: String, actions: List<IslandAction>, onAction: (() -> Unit) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(28.dp))
        Column(Modifier.weight(1f)) {
            Text(over, style = Small.copy(fontSize = 12.sp))
            Text(title, style = Title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        actions.forEach { act ->
            RoundButton(IslandIcons.forAction(act.icon), act.label, Color.White.copy(alpha = 0.14f), Color.White, size = 48.dp) { onAction(act.run) }
        }
    }
}

@Composable
fun ProgressBar(progress: Float, color: Color, modifier: Modifier) {
    Box(modifier.height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.18f))) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp).clip(RoundedCornerShape(2.dp)).background(color))
    }
}

@Composable
fun RoundButton(icon: ImageVector, label: String, bg: Color, fg: Color, size: Dp = 44.dp, rotate: Float = 0f, iconScale: Float = 0.42f, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Box(
        Modifier.size(size).scale(if (pressed) 0.9f else 1f).clip(CircleShape).background(bg)
            .clickable(interactionSource = src, indication = null, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = fg, modifier = Modifier.size(size * iconScale).rotate(rotate))
    }
}

@Composable
private fun PillButton(text: String, strong: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(if (strong) Color.White else Color.White.copy(alpha = 0.16f))
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = Title.copy(fontSize = 13.sp, color = if (strong) Color.Black else Color.White)) }
}

