package com.martos.launcher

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

/** Fondo de cristal, oscuro o nada, como el dock y los widgets. */
fun Modifier.glass(style: HomeDockStyle, shape: Shape): Modifier = when (style) {
    HomeDockStyle.GLASS -> clip(shape).background(Color.White.copy(alpha = 0.15f)).border(1.dp, Color.White.copy(alpha = 0.2f), shape)
    HomeDockStyle.DARK -> clip(shape).background(Color.Black.copy(alpha = 0.55f))
    HomeDockStyle.NONE -> this
}

/**
 * Toque con efecto: se hunde al apretar y vuelve con un muelle. Sin recomponer nada
 * (la escala se aplica al dibujar), para que vaya fino a 120 Hz.
 */
fun Modifier.tapScale(
    enabled: Boolean = true,
    pressed: Float = 0.86f,
    onLongPress: (() -> Unit)? = null,
    onTap: () -> Unit,
): Modifier = composed {
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val tap by rememberUpdatedState(onTap)
    val long by rememberUpdatedState(onLongPress)
    graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        .pointerInput(enabled, onLongPress != null) {
            if (!enabled) return@pointerInput
            detectTapGestures(
                onPress = {
                    scope.launch { scale.animateTo(pressed, spring(1f, 1100f)) }
                    tryAwaitRelease()
                    scope.launch { scale.animateTo(1f, spring(0.42f, 520f)) }
                },
                onTap = { tap() },
                onLongPress = if (onLongPress != null) { _ -> long?.invoke() } else null,
            )
        }
}

/** Icono de una app, ya con forma y estilo; aparece con un fundido cuando está listo. */
@Composable
fun AppIconImage(repo: LauncherRepository, key: String, s: IslandSettings, sizeDp: Int, modifier: Modifier = Modifier) {
    val px = with(LocalDensity.current) { sizeDp.dp.roundToPx() }
    val accent = Color(s.homeAccentArgb).toArgb()
    // Si ya está pintado sale al instante (sin parpadeo al hacer scroll); si no, se pinta aparte y aparece con un fundido.
    val ready = remember(key, s.homeIconShape, px, s.homeIconStyle, accent) { repo.cached(key, s.homeIconShape, px, s.homeIconStyle, accent) }
    val icon by produceState(ready, key, s.homeIconShape, px, s.homeIconStyle, accent) {
        if (value == null) value = withContext(Dispatchers.Default) { repo.icon(key, s.homeIconShape, px, s.homeIconStyle, accent) }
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
        style = TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, shadow = TextShadow, textAlign = TextAlign.Center),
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
                    .graphicsLayer { translationY = drag.value }
                    .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(SheetBg)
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
