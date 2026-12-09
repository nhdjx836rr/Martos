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
    Kind.CHARGING -> 112; Kind.DOWNLOAD -> 112; Kind.RECORDING -> 104; Kind.NOTIFICATION -> 112
    Kind.SYSTEM -> if (a is IslandActivity.SystemState && a.onLevel != null) 150 else 96
}

/**
 * Contenido de la isla expandida. [topPad] deja libre la franja de la cámara.
 * [onAction] envuelve cada botón: ejecuta la acción, reinicia el auto-contraer y vibra.
 */
@Composable
fun ExpandedContent(a: IslandActivity, now: Long, topPad: Dp, showPercent: Boolean = true, mediaColor: Color = Color.White, onAction: (() -> Unit) -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = topPad, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (a) {
            is IslandActivity.Media -> MediaExpanded(a, now, mediaColor, onAction)
            is IslandActivity.Charging -> ChargingExpanded(a, showPercent)
            is IslandActivity.Timer -> TimerExpanded(a, now, onAction)
            is IslandActivity.Call -> CallExpanded(a, now, onAction)
            is IslandActivity.Alarm -> RowWithActions(IslandIcons.Alarm, a.kind.tint(), "Alarma", a.label, a.actions, onAction)
            is IslandActivity.Navigation -> NavigationExpanded(a)
            is IslandActivity.Download -> DownloadExpanded(a, showPercent)
            is IslandActivity.Recording -> RecordingExpanded(a, now)
            is IslandActivity.Notification -> NotificationExpanded(a, onAction)
            is IslandActivity.SystemState -> if (a.type == SystemType.FLASHLIGHT && a.onLevel != null) TorchExpanded(a, showPercent, onAction) else RowWithActions(IslandIcons.forSystem(a.type), a.kind.tint(), "Sistema", a.label, a.actions, onAction)
        }
    }
}

@Composable
private fun MediaExpanded(a: IslandActivity.Media, now: Long, tint: Color, onAction: (() -> Unit) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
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
private fun ChargingExpanded(a: IslandActivity.Charging, showPercent: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        val color = if (a.event == ChargeEvent.LOW) Color(0xFFFF5A5F) else a.kind.tint()
        Box(contentAlignment = Alignment.Center) {
            Ring(a.percent / 100f, color, 52.dp)
            Icon(IslandIcons.Bolt, null, tint = color, modifier = Modifier.size(20.dp))
        }
        Column {
            Text(if (showPercent) "${a.percent}%" else if (a.charging) "Cargando" else "Batería", style = Big)
            val sub = when {
                a.event == ChargeEvent.LOW -> "Batería baja"
                a.event == ChargeEvent.UNPLUGGED || !a.charging -> "Desconectado"
                a.minutesToFull != null -> "Cargando · lleno en ${a.minutesToFull} min"
                else -> "Cargando"
            }
            Text(sub, style = Small)
        }
    }
}

@Composable
private fun TimerExpanded(a: IslandActivity.Timer, now: Long, onAction: (() -> Unit) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(a.label, style = Small.copy(color = a.kind.tint(), fontWeight = FontWeight.SemiBold, fontSize = 12.sp))
            Text(IslandFormat.clock(IslandFormat.timerMillis(a, now), tenths = !a.countDown), style = Big.copy(fontSize = 34.sp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
private fun RecordingExpanded(a: IslandActivity.Recording, now: Long) {
    val pulse by rememberInfiniteTransition(label = "rec").animateFloat(
        0.4f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "recA",
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(14.dp).graphicsLayer { alpha = pulse }.clip(CircleShape).background(a.kind.tint()))
        Text(a.label, style = Title, modifier = Modifier.weight(1f))
        Text(IslandFormat.clock(now - a.since, false), style = Big.copy(fontSize = 18.sp))
    }
}

@Composable
private fun NotificationExpanded(a: IslandActivity.Notification, onAction: (() -> Unit) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        AppIcon(a.appIcon, 44.dp)
        Column(Modifier.weight(1f)) {
            Text("${a.appName} · ${a.title}", style = Small.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(a.text.ifBlank { a.title }, style = Title.copy(fontSize = 15.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        a.onOpen?.let { open -> PillButton("Abrir") { onAction(open) } }
    }
}

/** Linterna: brillo con una barra que se arrastra, y botón para apagarla. */
@Composable
private fun TorchExpanded(a: IslandActivity.SystemState, showPercent: Boolean, onAction: (() -> Unit) -> Unit) {
    var value by remember(a.key) { mutableFloatStateOf(a.level ?: 1f) }
    RowWithActions(IslandIcons.forSystem(a.type), a.kind.tint(), "Linterna", if (showPercent) "Brillo ${(value * 100).toInt()}%" else "Brillo", a.actions, onAction)
    androidx.compose.material3.Slider(
        value = value,
        onValueChange = { v -> value = v; a.onLevel?.invoke(v) },
        onValueChangeFinished = { onAction {} },
        colors = androidx.compose.material3.SliderDefaults.colors(
            thumbColor = Color.White, activeTrackColor = a.kind.tint(), inactiveTrackColor = Color.White.copy(alpha = 0.18f),
        ),
    )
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
private fun PillButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.16f))
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = Title.copy(fontSize = 13.sp)) }
}

