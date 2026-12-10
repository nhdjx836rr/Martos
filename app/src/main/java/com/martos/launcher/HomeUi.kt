package com.martos.launcher

import kotlin.math.roundToInt
import androidx.compose.foundation.layout.offset
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.martos.settings.HomeDockStyle
import com.martos.settings.HomeMotion
import com.martos.settings.IslandSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** El tipo de animación elegido (rebote, suave o rápida), para todo el inicio. */
val LocalMotion = staticCompositionLocalOf { HomeMotion.BOUNCY }

@Composable
fun <T> motion(): SpringSpec<T> {
    val m = LocalMotion.current
    return remember(m) { spring(m.damping, m.stiffness) }
}

val TextShadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 10f)
val SheetBg = Color(0xFF1B1A21)

/** Fondo del dock y de los widgets: cristal líquido, cristal, oscuro o nada. */
fun Modifier.glass(style: HomeDockStyle, corner: androidx.compose.ui.unit.Dp): Modifier {
    val shape = RoundedCornerShape(corner)
    return when (style) {
        HomeDockStyle.LIQUID -> liquidGlass(corner)
        HomeDockStyle.GLASS -> clip(shape).background(Color.White.copy(alpha = 0.15f)).border(1.dp, Color.White.copy(alpha = 0.2f), shape)
        HomeDockStyle.DARK -> clip(shape).background(Color.Black.copy(alpha = 0.55f))
        HomeDockStyle.NONE -> this
    }
}

/**
 * Toque con efecto: se hunde al apretar y vuelve con un muelle. Sin recomponer nada
 * (la escala se aplica al dibujar), para que vaya fino a 120 Hz.
 */
fun Modifier.tapScale(
    enabled: Boolean = true,
    pressed: Float = 0.86f,
    onLongPress: (() -> Unit)? = null,
    /** Como onLongPress, pero dice dónde está el dedo (dentro de lo pulsado). */
    onLongPressAt: ((Offset) -> Unit)? = null,
    onTap: () -> Unit,
): Modifier = composed {
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val tap by rememberUpdatedState(onTap)
    val long by rememberUpdatedState(onLongPress)
    val longAt by rememberUpdatedState(onLongPressAt)
    val hasLong = onLongPress != null || onLongPressAt != null
    graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        .pointerInput(enabled, hasLong) {
            if (!enabled) return@pointerInput
            detectTapGestures(
                onPress = {
                    scope.launch { scale.animateTo(pressed, spring(1f, 1100f)) }
                    tryAwaitRelease()
                    scope.launch { scale.animateTo(1f, spring(0.42f, 520f)) }
                },
                onTap = { tap() },
                onLongPress = if (hasLong) { at ->
                    scope.launch { scale.animateTo(1f, spring(0.42f, 520f)) }
                    longAt?.invoke(at) ?: long?.invoke()
                } else null,
            )
        }
}

/** Icono de una app, ya con forma y estilo (los suyos propios si se le cambiaron); aparece con un fundido cuando está listo. */
@Composable
fun AppIconImage(repo: LauncherRepository, key: String, s: IslandSettings, sizeDp: Int, modifier: Modifier = Modifier) {
    val px = with(LocalDensity.current) { sizeDp.dp.roundToPx() }
    val accent = Color(s.homeAccentArgb).toArgb()
    val look = IconLooks.cachedDecode(s.homeIconLooks)[key]
    val shape = look?.shape ?: s.homeIconShape
    val style = look?.style ?: s.homeIconStyle
    val bg = look?.color?.toInt()
    // Si ya está pintado sale al instante (sin parpadeo al hacer scroll); si no, se pinta aparte y aparece con un fundido.
    // Al cambiar forma o estilo se vuelve a pintar siempre (antes se quedaba el icono viejo).
    val ready = remember(key, shape, px, style, accent, bg) { repo.cached(key, shape, px, style, accent, bg) }
    val icon by produceState(ready, key, shape, px, style, accent, bg) {
        value = ready ?: withContext(Dispatchers.Default) { repo.icon(key, shape, px, style, accent, bg) }
    }
    val alpha = remember(key) { Animatable(if (ready != null) 1f else 0f) }
    LaunchedEffect(icon) { if (icon != null) alpha.animateTo(1f, tween(160)) }
    Box(modifier.size(sizeDp.dp)) {
        icon?.let { Image(it, null, Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha.value }) }
    }
}

@Composable
fun AppLabel(text: String, widthDp: Int) {
    Text(
        text, Modifier.width(widthDp.dp).padding(top = 6.dp),
        style = TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFamily = Sora, shadow = TextShadow, textAlign = TextAlign.Center),
        maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}

/** Opción en forma de píldora; el color cambia con un fundido. */
@Composable
fun Chip(text: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) accent else Color.White.copy(alpha = 0.1f), tween(220), label = "chip")
    val fg by animateColorAsState(if (selected) Color.Black else Color.White, tween(220), label = "chipText")
    Box(
        Modifier.tapScale(pressed = 0.92f, onTap = onClick).clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 16.dp, vertical = 9.dp),
    ) { Text(text, color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}

/** Botón ancho de las hojas. */
@Composable
fun SheetButton(text: String, color: Color = Color.White, bg: Color = Color.White.copy(alpha = 0.1f), onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().tapScale(pressed = 0.96f, onTap = onClick).clip(RoundedCornerShape(18.dp)).background(bg).padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = color, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun SheetTitle(text: String) {
    Text(text, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
}

@Composable
fun SheetLabel(text: String) {
    Text(text, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
}

/**
 * Hoja que sube desde abajo con un muelle; se cierra tocando fuera, con atrás o arrastrándola hacia abajo.
 */
@Composable
fun HomeSheet(visible: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(visible) { onDismiss() }
    val dismiss by rememberUpdatedState(onDismiss)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val maxH = maxHeight * 0.86f
        AnimatedVisibility(visible, enter = fadeIn(tween(220)), exit = fadeOut(tween(200))) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).pointerInput(Unit) { detectTapGestures { dismiss() } })
        }
        AnimatedVisibility(
            visible, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(0.86f, 420f, IntOffset.VisibilityThreshold)) { it } + fadeIn(tween(120)),
            exit = slideOutVertically(spring(1f, Spring.StiffnessMedium, IntOffset.VisibilityThreshold)) { it } + fadeOut(tween(220)),
        ) {
            val drag = remember { Animatable(0f) }
            val scope = rememberCoroutineScope()
            val density = LocalDensity.current.density
            Column(
                Modifier.fillMaxWidth().heightIn(max = maxH)
                    .offset { IntOffset(0, drag.value.roundToInt()) }
                    .liquidGlass(30.dp, dark = 0.62f)
                    .pointerInput(Unit) { detectTapGestures { } }, // los toques dentro no cierran la hoja
            ) {
                Box(
                    Modifier.fillMaxWidth().height(28.dp).pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, dy -> scope.launch { drag.snapTo((drag.value + dy).coerceAtLeast(0f)) } },
                            onDragEnd = {
                                if (drag.value > 110 * density) dismiss()
                                scope.launch { drag.animateTo(0f, spring(0.8f, 500f)) }
                            },
                        )
                    },
                    contentAlignment = Alignment.Center,
                ) { Box(Modifier.size(40.dp, 5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f))) }
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).navigationBarsPadding().padding(bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content,
                )
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}


/** Opción con dibujo (en vez de nombre): se marca con un borde blanco que aparece con un muelle. */
@Composable
fun PreviewTile(selected: Boolean, modifier: Modifier = Modifier, label: String? = null, onClick: () -> Unit, content: @Composable () -> Unit) {
    val ring by androidx.compose.animation.core.animateDpAsState(if (selected) 2.5.dp else 0.dp, motion(), label = "borde")
    val bg by animateColorAsState(if (selected) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.07f), tween(200), label = "fondo")
    androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier.tapScale(pressed = 0.92f, onTap = onClick).clip(RoundedCornerShape(20.dp)).background(bg)
                .border(ring, Color.White, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center,
        ) { content() }
        if (label != null) Text(
            label, Modifier.padding(top = 6.dp), color = Color.White.copy(alpha = if (selected) 1f else 0.55f),
            fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFamily = Sora,
        )
    }
}

/** Dibujo de un tamaño en celdas: una cuadrícula de [gridC]×[gridR] con [c]×[r] encendidas. */
@Composable
fun SizeGlyph(c: Int, r: Int, gridC: Int, gridR: Int, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val gap = size.minDimension * 0.1f
        val cw = (size.width - gap * (gridC - 1)) / gridC
        val ch = (size.height - gap * (gridR - 1)) / gridR
        val cell = minOf(cw, ch)
        val ox = (size.width - (cell * gridC + gap * (gridC - 1))) / 2
        val oy = (size.height - (cell * gridR + gap * (gridR - 1))) / 2
        for (y in 0 until gridR) for (x in 0 until gridC) {
            drawRoundRect(
                Color.White.copy(alpha = 0.18f), androidx.compose.ui.geometry.Offset(ox + x * (cell + gap), oy + y * (cell + gap)),
                androidx.compose.ui.geometry.Size(cell, cell), androidx.compose.ui.geometry.CornerRadius(cell * 0.28f),
            )
        }
        drawRoundRect(
            Color.White, androidx.compose.ui.geometry.Offset(ox, oy),
            androidx.compose.ui.geometry.Size(cell * c + gap * (c - 1), cell * r + gap * (r - 1)), androidx.compose.ui.geometry.CornerRadius(cell * 0.28f),
        )
    }
}
