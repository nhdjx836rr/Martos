package com.martos.launcher

import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.martos.island.model.ActionIcon
import com.martos.settings.HomeClockStyle
import com.martos.settings.IslandSettings
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val ES = Locale("es", "ES")

/** La hora, puesta al día justo al cambiar cada minuto. */
@Composable
fun rememberMinute(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(60_000 - now % 60_000 + 20) } }
    return now
}

/** Un widget, del tamaño que tenga. Los toques los gestiona quien lo coloca (salvo los botones de música). */
@Composable
fun WidgetView(w: HomeItem.Widget, s: IslandSettings, repo: LauncherRepository, apps: List<AppEntry>, modifier: Modifier = Modifier) {
    val accent = Color(s.homeAccentArgb)
    val card = if (w.kind == WidgetKind.CLOCK) modifier else modifier.glass(s.homeCardStyle, RoundedCornerShape(26.dp))
    Box(card.fillMaxSize()) {
        when (w.kind) {
            WidgetKind.CLOCK -> ClockWidget(s, accent)
            WidgetKind.WEATHER -> WeatherWidget(w, accent)
            WidgetKind.SCREEN_TIME -> ScreenTimeWidget(w, s, repo, apps, accent)
            WidgetKind.BATTERY -> BatteryWidget(w, accent)
            WidgetKind.MUSIC -> MusicWidget(w, accent)
            WidgetKind.CALENDAR -> CalendarWidget(w, accent)
        }
    }
}

// ---------- Reloj ----------

/** Texto cuyos dígitos ruedan hacia arriba al cambiar. */
@Composable
fun RollingText(text: String, style: TextStyle) {
    Row {
        text.forEachIndexed { i, ch ->
            androidx.compose.runtime.key(i) {
                AnimatedContent(
                    ch,
                    transitionSpec = {
                        (slideInVertically(tween(420)) { it } + fadeIn(tween(300))) togetherWith
                            (slideOutVertically(tween(420)) { -it } + fadeOut(tween(260))) using SizeTransform(clip = false)
                    },
                    label = "dígito",
                ) { c -> Text(c.toString(), style = style) }
            }
        }
    }
}

@Composable
private fun ClockWidget(s: IslandSettings, accent: Color) {
    val ctx = LocalContext.current
    val now = rememberMinute()
    val is24 = remember { android.text.format.DateFormat.is24HourFormat(ctx) }
    val time = SimpleDateFormat(if (is24) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(now))
    val date = SimpleDateFormat("EEEE, d 'de' MMMM", ES).format(Date(now)).replaceFirstChar { it.uppercase() }
    val center = s.homeClockStyle == HomeClockStyle.CENTER
    val bold = s.homeClockStyle == HomeClockStyle.BOLD
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
        // El reloj crece o se encoge con su caja: estíralo en el modo edición.
        val withDate = maxHeight > 74.dp
        val fsDp = min(maxWidth.value / 2.75f, maxHeight.value * if (withDate) 0.6f else 0.84f)
        val timeStyle = TextStyle(
            fontFamily = Sora,
            color = Color.White, shadow = TextShadow, fontSize = (fsDp / fontScale).sp,
            fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Light, letterSpacing = (-fsDp * 0.03f / fontScale).sp,
        )
        val dateStyle = TextStyle(fontFamily = Sora, color = accent, fontSize = (min(17f, fsDp * 0.22f + 6f) / fontScale).sp, fontWeight = FontWeight.SemiBold, shadow = TextShadow)
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = Arrangement.Center,
        ) {
            RollingText(time, timeStyle)
            if (withDate) Text(date, style = dateStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ---------- Tiempo ----------

@Composable
private fun WeatherWidget(w: HomeItem.Widget, accent: Color) {
    val weather by WeatherRepo.now.collectAsState()
    val needs by WeatherRepo.needsPermission.collectAsState()
    val wx = weather
    Box(Modifier.fillMaxSize().padding(14.dp)) {
        if (wx == null) {
            Column(Modifier.align(Alignment.CenterStart)) {
                SkyIcon(Sky.PARTLY, true, Modifier.size(40.dp))
                Spacer(Modifier.height(8.dp))
                Text(if (needs) "Toca para ver el tiempo" else "Buscando el tiempo…", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                if (needs) Text("Usa tu ubicación aproximada", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
            }
            return@Box
        }
        val wide = w.cols >= 4
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(wx.city ?: "Tu zona", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    RollingText("${wx.temp}°", TextStyle(color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Light, fontFamily = Sora))
                }
                SkyIcon(wx.sky, wx.isDay, Modifier.size(if (wide) 46.dp else 34.dp))
            }
            Spacer(Modifier.weight(1f))
            if (wide && w.rows >= 2) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    wx.days.take(5).forEach { d ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(d.day, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                            SkyIcon(d.sky, true, Modifier.size(22.dp).padding(vertical = 2.dp), animated = false)
                            Text("${d.hi}°", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
                Text(wx.sky.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                Text("Máx ${wx.hi}°  Mín ${wx.lo}°", color = accent.copy(alpha = 0.95f), fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

/** Icono del cielo dibujado a mano, con un movimiento suave (rayos que giran, lluvia que cae…). */
@Composable
fun SkyIcon(sky: Sky, day: Boolean, modifier: Modifier, animated: Boolean = true) {
    val t = if (animated) {
        val inf = rememberInfiniteTransition(label = "cielo")
        inf.animateFloat(0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart), label = "t")
    } else null
    Canvas(modifier) {
        val p = t?.value ?: 0f
        val u = size.minDimension
        fun sun(c: Offset, r: Float) {
            rotate(p * 60f, c) {
                for (i in 0 until 8) {
                    val a = i * PI.toFloat() / 4
                    drawLine(Color(0xFFFFD25A), c + Offset(cos(a), sin(a)) * (r * 1.35f), c + Offset(cos(a), sin(a)) * (r * 1.75f), u * 0.06f, StrokeCap.Round)
                }
            }
            drawCircle(Color(0xFFFFD25A), r, c)
        }
        fun moon(c: Offset, r: Float) {
            val path = Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(c, r))
            }
            drawPath(path, Color(0xFFE8E6FF))
            drawCircle(Color(0xFF2A2840), r * 0.85f, c + Offset(r * 0.5f, -r * 0.35f))
        }
        fun cloud(c: Offset, k: Float, color: Color = Color.White) {
            val dx = if (t != null) sin(p * 2 * PI.toFloat()) * u * 0.03f else 0f
            translate(dx, 0f) {
                drawCircle(color, k * 0.26f, c + Offset(-k * 0.2f, k * 0.02f))
                drawCircle(color, k * 0.34f, c + Offset(k * 0.08f, -k * 0.08f))
                drawRoundRect(color, c + Offset(-k * 0.46f, k * 0.02f), Size(k * 0.92f, k * 0.3f), CornerRadius(k * 0.15f))
            }
        }
        val center = Offset(size.width / 2, size.height / 2)
        when (sky) {
            Sky.CLEAR -> if (day) sun(center, u * 0.22f) else moon(center, u * 0.3f)
            Sky.PARTLY -> {
                if (day) sun(center + Offset(u * 0.14f, -u * 0.14f), u * 0.17f) else moon(center + Offset(u * 0.14f, -u * 0.14f), u * 0.2f)
                cloud(center + Offset(-u * 0.04f, u * 0.12f), u * 0.8f)
            }
            Sky.CLOUDY -> {
                cloud(center + Offset(u * 0.12f, -u * 0.1f), u * 0.6f, Color.White.copy(alpha = 0.55f))
                cloud(center + Offset(-u * 0.02f, u * 0.08f), u * 0.85f)
            }
            Sky.FOG -> for (i in 0 until 3) {
                val y = center.y - u * 0.2f + i * u * 0.2f
                val dx = (if (t != null) sin((p + i * 0.3f) * 2 * PI.toFloat()) else 0f) * u * 0.06f
                drawLine(Color.White.copy(alpha = 0.85f - i * 0.2f), Offset(u * 0.15f + dx, y), Offset(u * 0.85f + dx, y), u * 0.08f, StrokeCap.Round)
            }
            Sky.DRIZZLE, Sky.RAIN, Sky.STORM, Sky.SNOW -> {
                cloud(center + Offset(0f, -u * 0.12f), u * 0.85f)
                val n = if (sky == Sky.DRIZZLE) 2 else 3
                for (i in 0 until n) {
                    val x = center.x - u * 0.22f + i * u * 0.22f
                    val fall = ((p * 3 + i * 0.33f) % 1f)
                    val y = center.y + u * 0.12f + fall * u * 0.28f
                    val a = 1f - fall
                    if (sky == Sky.SNOW) drawCircle(Color.White.copy(alpha = a), u * 0.045f, Offset(x, y))
                    else drawLine(Color(0xFF7CC4FF).copy(alpha = a), Offset(x, y), Offset(x - u * 0.04f, y + u * 0.1f), u * 0.05f, StrokeCap.Round)
                }
                if (sky == Sky.STORM && ((p * 4) % 1f) < 0.5f) {
                    val bolt = Path().apply {
                        moveTo(center.x + u * 0.05f, center.y); lineTo(center.x - u * 0.08f, center.y + u * 0.2f)
                        lineTo(center.x + u * 0.02f, center.y + u * 0.2f); lineTo(center.x - u * 0.06f, center.y + u * 0.4f)
                        lineTo(center.x + u * 0.14f, center.y + u * 0.14f); lineTo(center.x + u * 0.03f, center.y + u * 0.14f); close()
                    }
                    drawPath(bolt, Color(0xFFFFD25A))
                }
            }
        }
    }
}

// ---------- Tiempo de pantalla ----------

@Composable
private fun ScreenTimeWidget(w: HomeItem.Widget, s: IslandSettings, repo: LauncherRepository, apps: List<AppEntry>, accent: Color) {
    val usage by ScreenTimeRepo.now.collectAsState()
    val allowed by ScreenTimeRepo.allowed.collectAsState()
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Text("Tiempo de pantalla", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        val u = usage
        if (!allowed || u == null) {
            Spacer(Modifier.weight(1f))
            Hourglass(Modifier.size(34.dp), accent)
            Spacer(Modifier.height(6.dp))
            Text(if (!allowed) "Toca para permitir" else "Calculando…", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            return@Column
        }
        RollingText(ScreenTime.format(u.totalMs), TextStyle(fontFamily = Sora, color = Color.White, fontSize = if (w.cols >= 4) 30.sp else 24.sp, fontWeight = FontWeight.SemiBold))
        Spacer(Modifier.height(8.dp))
        // Barra repartida entre las 3 apps más usadas: cada trozo crece con un muelle.
        val shades = listOf(accent, accent.copy(alpha = 0.65f), accent.copy(alpha = 0.4f))
        Row(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f))) {
            u.top.forEachIndexed { i, a ->
                val f by animateFloatAsState((a.ms.toFloat() / u.totalMs.coerceAtLeast(1)).coerceIn(0.001f, 1f), motion(), label = "uso")
                Box(Modifier.weight(f).fillMaxHeight().background(shades[i]))
            }
            val rest = 1f - u.top.sumOf { it.ms }.toFloat() / u.totalMs.coerceAtLeast(1)
            if (rest > 0.001f) Spacer(Modifier.weight(rest))
        }
        Spacer(Modifier.weight(1f))
        val keyOf = remember(apps) { apps.associateBy({ it.pkg }, { it.key }) }
        val labelOf = remember(apps) { apps.associateBy({ it.pkg }, { it.label }) }
        if (w.cols >= 4 || w.rows >= 3) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                u.top.forEach { a ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        keyOf[a.pkg]?.let { AppIconImage(repo, it, s, 20) } ?: Spacer(Modifier.size(20.dp))
                        Text(labelOf[a.pkg] ?: a.pkg, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp).weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(ScreenTime.format(a.ms), color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                    }
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                u.top.forEach { a -> keyOf[a.pkg]?.let { AppIconImage(repo, it, s, 24) } }
            }
        }
    }
}

@Composable
private fun Hourglass(modifier: Modifier, color: Color) {
    val inf = rememberInfiniteTransition(label = "reloj de arena")
    val r by inf.animateFloat(0f, 180f, infiniteRepeatable(tween(2400), RepeatMode.Restart), label = "giro")
    Canvas(modifier) {
        rotate(if (r > 150f) (r - 150f) * 6f else 0f) {
            val w = size.width; val h = size.height
            val p = Path().apply {
                moveTo(w * 0.2f, h * 0.1f); lineTo(w * 0.8f, h * 0.1f); lineTo(w * 0.5f, h * 0.5f)
                lineTo(w * 0.8f, h * 0.9f); lineTo(w * 0.2f, h * 0.9f); lineTo(w * 0.5f, h * 0.5f); close()
            }
            drawPath(p, color, style = Stroke(w * 0.08f))
            drawRect(color, Offset(w * 0.35f, h * 0.72f), Size(w * 0.3f, h * 0.14f))
        }
    }
}

// ---------- Batería ----------

@Composable
private fun BatteryWidget(w: HomeItem.Widget, accent: Color) {
    val ctx = LocalContext.current
    val flow = remember { batteryFlow(ctx) }
    val b by flow.collectAsState(initial = null)
    val level = b?.level ?: 0
    val charging = b?.charging == true
    val color = when { charging -> Color(0xFF4ADE80); level <= 15 -> Color(0xFFFF5C5C); else -> Color.White }
    val f by animateFloatAsState(level / 100f, motion(), label = "batería")
    val inf = rememberInfiniteTransition(label = "carga")
    val pulse by inf.animateFloat(0.55f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulso")
    if (w.rows <= 1) {
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(14.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.15f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(f.coerceIn(0.02f, 1f)).clip(CircleShape).background(color))
            }
            Text("$level%", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp))
        }
        return
    }
    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val st = size.minDimension * 0.09f
            val d = size.minDimension - st
            val tl = Offset((size.width - d) / 2, (size.height - d) / 2)
            drawArc(Color.White.copy(alpha = 0.14f), 0f, 360f, false, tl, Size(d, d), style = Stroke(st))
            drawArc(color.copy(alpha = if (charging) pulse else 1f), -90f, 360f * f, false, tl, Size(d, d), style = Stroke(st, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (charging) Canvas(Modifier.size(14.dp)) {
                val p = Path().apply {
                    moveTo(size.width * 0.6f, 0f); lineTo(size.width * 0.15f, size.height * 0.58f); lineTo(size.width * 0.48f, size.height * 0.58f)
                    lineTo(size.width * 0.38f, size.height); lineTo(size.width * 0.85f, size.height * 0.4f); lineTo(size.width * 0.52f, size.height * 0.4f); close()
                }
                drawPath(p, Color(0xFF4ADE80))
            }
            RollingText("$level%", TextStyle(color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = Sora))
        }
    }
}

// ---------- Música ----------

@Composable
private fun MusicWidget(w: HomeItem.Widget, accent: Color) {
    val m by NowPlaying.media.collectAsState()
    val media = m
    Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        val art = remember(media?.art) { (media?.art as? android.graphics.Bitmap)?.asImageBitmap() }
        Box(Modifier.fillMaxHeight().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(accent.copy(alpha = 0.3f)), contentAlignment = Alignment.Center) {
            Crossfade(art, label = "carátula") { a ->
                if (a != null) Image(a, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Note(Modifier.size(30.dp))
            }
        }
        if (w.cols < 3) return@Row
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(media?.title ?: "Nada sonando", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(media?.artist ?: "Pon música en tu app favorita", color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(10.dp))
            if (media != null) Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                media.actions.forEach { a ->
                    Box(Modifier.size(if (a.icon == ActionIcon.PLAY || a.icon == ActionIcon.PAUSE) 34.dp else 26.dp).tapScale(pressed = 0.8f) { a.run() }) {
                        Crossfade(a.icon, label = "control") { ic -> ControlGlyph(ic, Modifier.fillMaxSize()) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Note(modifier: Modifier) = Canvas(modifier) {
    val w = size.width; val h = size.height
    drawLine(Color.White, Offset(w * 0.62f, h * 0.15f), Offset(w * 0.62f, h * 0.72f), w * 0.08f, StrokeCap.Round)
    drawLine(Color.White, Offset(w * 0.62f, h * 0.15f), Offset(w * 0.85f, h * 0.25f), w * 0.08f, StrokeCap.Round)
    drawCircle(Color.White, w * 0.15f, Offset(w * 0.48f, h * 0.74f))
}

@Composable
fun ControlGlyph(icon: ActionIcon, modifier: Modifier) = Canvas(modifier) {
    val w = size.width; val h = size.height
    fun tri(x0: Float, dir: Float) {
        val p = Path().apply { moveTo(x0, h * 0.2f); lineTo(x0 + dir * w * 0.42f, h * 0.5f); lineTo(x0, h * 0.8f); close() }
        drawPath(p, Color.White)
    }
    when (icon) {
        ActionIcon.PLAY -> tri(w * 0.3f, 1f)
        ActionIcon.PAUSE -> {
            drawRoundRect(Color.White, Offset(w * 0.25f, h * 0.2f), Size(w * 0.17f, h * 0.6f), CornerRadius(w * 0.05f))
            drawRoundRect(Color.White, Offset(w * 0.58f, h * 0.2f), Size(w * 0.17f, h * 0.6f), CornerRadius(w * 0.05f))
        }
        ActionIcon.NEXT -> { tri(w * 0.12f, 1f); drawRect(Color.White, Offset(w * 0.72f, h * 0.2f), Size(w * 0.1f, h * 0.6f)) }
        ActionIcon.PREV -> { tri(w * 0.88f, -1f); drawRect(Color.White, Offset(w * 0.18f, h * 0.2f), Size(w * 0.1f, h * 0.6f)) }
        else -> drawCircle(Color.White, w * 0.2f)
    }
}

// ---------- Calendario ----------

@Composable
private fun CalendarWidget(w: HomeItem.Widget, accent: Color) {
    val ctx = LocalContext.current
    val now = rememberMinute()
    val cal = Calendar.getInstance().apply { timeInMillis = now }
    val today = cal.get(Calendar.DAY_OF_MONTH)
    val weekday = SimpleDateFormat("EEEE", ES).format(Date(now)).uppercase(ES)
    val month = SimpleDateFormat("MMMM", ES).format(Date(now)).replaceFirstChar { it.uppercase() }
    if (w.cols <= 2 && w.rows <= 2) {
        // Pequeño: el día de hoy en grande, como en el iPhone.
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(weekday, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, fontFamily = Sora, maxLines = 1)
            Text(
                "$today", color = Color.White, fontSize = 58.sp, fontWeight = FontWeight.Light, fontFamily = Sora,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)), letterSpacing = (-2).sp,
            )
            Spacer(Modifier.weight(1f))
            Text(month, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = Sora)
        }
        return
    }
    // Grande: el mes entero. Las cifras se centran por su caja real y el círculo de hoy queda justo detrás.
    val first = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
    val offset = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7 // la semana empieza el lunes
    val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val rows = (offset + days + 6) / 7
    val sora = remember { androidx.core.content.res.ResourcesCompat.getFont(ctx, com.martos.R.font.sora) }
    val paint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { typeface = sora; textAlign = android.graphics.Paint.Align.CENTER } }
    val accentArgb = accent.toArgb()
    val onAccent = if (accent.luminance() > 0.5f) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(month, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = Sora)
            Spacer(Modifier.width(8.dp))
            Text(weekday.lowercase(ES), color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFamily = Sora, modifier = Modifier.padding(bottom = 1.dp))
        }
        Spacer(Modifier.height(6.dp))
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val cw = size.width / 7f
            val ch = size.height / (rows + 1)
            val r = min(cw, ch) * 0.46f
            val fs = min(cw, ch) * 0.46f
            val bounds = android.graphics.Rect()
            val nc = drawContext.canvas.nativeCanvas
            fun text(t: String, cx: Float, cy: Float, color: Int, weight: Int) {
                paint.textSize = fs
                paint.color = color
                paint.fontVariationSettings = "'wght' $weight"
                paint.getTextBounds("0", 0, 1, bounds) // misma altura para todas las cifras
                nc.drawText(t, cx, cy - bounds.exactCenterY(), paint)
            }
            listOf("L", "M", "X", "J", "V", "S", "D").forEachIndexed { i, l ->
                text(l, cw * (i + 0.5f), ch * 0.5f, android.graphics.Color.argb(130, 255, 255, 255), 600)
            }
            for (d in 1..days) {
                val idx = d - 1 + offset
                val cx = cw * (idx % 7 + 0.5f)
                val cy = ch * (idx / 7 + 1.5f)
                if (d == today) {
                    drawCircle(Color(accentArgb), r, Offset(cx, cy))
                    text("$d", cx, cy, onAccent, 700)
                } else text("$d", cx, cy, android.graphics.Color.WHITE, 500)
            }
        }
    }
}
