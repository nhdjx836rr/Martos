package com.martos.island.ui

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.martos.island.model.IslandActivity
import com.martos.island.model.IslandState
import com.martos.island.model.Kind
import com.martos.settings.IslandSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class SwapPhase { NONE, OUT, IN }

object IslandHostFrame {
    /** Margen alrededor de la isla para que el brillo y el rebote no se corten. */
    const val PAD_DP = 20
}

private val OutEasing = CubicBezierEasing(0.4f, 0f, 1f, 1f)
private val InEasing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1f)

/**
 * La isla completa: píldora centrada en la cámara + burbuja secundaria a la derecha.
 * Un hueco invisible a la izquierda, del mismo ancho que la burbuja, mantiene la isla centrada.
 */
@Composable
fun IslandHost(
    state: IslandState,
    settings: IslandSettings,
    hidden: Boolean = false,
    /** En la ventana real: ocupa todo el ancho y avisa del tamaño que necesita para los toques. */
    fillWindow: Boolean = false,
    /** Ancho disponible (dp). En la vista previa es el de la tarjeta, no el de la pantalla. */
    widthDp: Int? = null,
    onTouchFrame: (androidx.compose.ui.unit.Dp, androidx.compose.ui.unit.Dp) -> Unit = { _, _ -> },
    /** Ancho que se ve ahora de la isla (dp, 0 si está escondida): la barra de arriba se aparta de ella. */
    onIslandWidth: (width: Float, expanded: Boolean) -> Unit = { _, _ -> },
    ui: IslandUiState = remember { IslandUiState(System::currentTimeMillis) },
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var chosen by remember { mutableStateOf<SwapSelection.Choice?>(null) }
    var phase by remember { mutableStateOf(SwapPhase.NONE) }
    var lastSwapAt by remember { mutableLongStateOf(0L) }
    val shown = SwapSelection.shown(state, chosen)

    LaunchedEffect(shown.primary?.key, shown.primary) {
        ui.onState(shown, fromSwap = System.currentTimeMillis() - lastSwapAt < 800)
    }
    val mode by ui.mode.collectAsState()
    val reply by ui.replying.collectAsState()
    val collapseAfter by rememberUpdatedState(settings.collapseAfterMs)
    LaunchedEffect(Unit) { while (true) { delay(250); ui.tick(collapseAfter) } }

    // Reloj para cronómetros, llamadas, grabación y progreso de música.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val needsTicker = shown.primary?.kind in setOf(Kind.TIMER, Kind.CALL, Kind.RECORDING, Kind.MEDIA)
    // Al cambiar de actividad el reloj se pone al día en el mismo frame, sin esperar al siguiente tic.
    if (shown.primary?.updatedAt?.let { it > now } == true) now = System.currentTimeMillis()
    // Décimas solo con el cronómetro abierto; lo demás basta con medio segundo (ahorra batería).
    val tickMs = if (shown.primary?.kind == Kind.TIMER && mode == Mode.EXPANDED) 100L else 500L
    LaunchedEffect(needsTicker, tickMs) { while (needsTicker) { now = System.currentTimeMillis(); delay(tickMs) } }

    // Geometría (dp)
    val screenW = widthDp ?: LocalConfiguration.current.screenWidthDp
    // Mientras se responde, la isla sigue con ese mensaje aunque ya haya caducado.
    val primary = reply?.target ?: shown.primary
    val h = settings.heightDp
    val (targetW, targetH) = if (reply != null && mode == Mode.EXPANDED) (screenW - 30) to REPLY_HEIGHT_DP
    else IslandGeometry.size(mode, primary, settings, screenW)
    val targetR = if (mode == Mode.EXPANDED) maxOf(14, 38 * settings.cornerPercent / 50) else h * settings.cornerPercent / 100

    val spec = animationSpecFor<androidx.compose.ui.unit.Dp>(settings.animStyle, settings.animSpeed)
    // Nunca más pequeña que la isla en reposo: así la cámara siempre queda tapada.
    val (floorW, floorH) = IslandGeometry.floor(settings)
    val w = animateIslandDp(targetW.dp, settings, floor = floorW.dp)
    val hh = animateIslandDp(targetH.dp, settings, floor = floorH.dp)
    val r by animateDpAsState(targetR.dp, if (mode == Mode.EXPANDED) spec else closeSpecFor(settings.animStyle, settings.animSpeed), label = "r")
    val atRest = IslandGeometry.hiddenAtRest(settings, mode)
    // Sin "Siempre visible", primero se mete en la cámara y luego se desvanece.
    val hideAlpha by animateFloatAsState(
        if (hidden || atRest) 0f else 1f,
        if (atRest) tween(220, delayMillis = 180) else tween(160),
        label = "hide",
    )

    // Animación de intercambio (maqueta validada)
    val content = remember { Animatable(1f) }      // 1 = visible
    val sx = remember { Animatable(1f) }
    val sy = remember { Animatable(1f) }
    val bubble = remember { Animatable(1f) }       // 1 = fuera, en su sitio
    var enterFromRight by remember { mutableStateOf(false) }

    // Gelatina: se aplasta y estira cada vez que se abre o se cierra.
    var lastMode by remember { mutableStateOf(mode) }
    LaunchedEffect(mode) {
        val changed = lastMode != mode
        lastMode = mode
        if (!changed || !squishesOnResize(settings.animStyle, opening = mode == Mode.EXPANDED) || phase != SwapPhase.NONE) return@LaunchedEffect
        launch { sx.animateTo(1f, keyframes { durationMillis = 560; 1f at 0; 0.9f at 140; 1.06f at 300; 0.98f at 440; 1f at 560 }) }
        sy.animateTo(1f, keyframes { durationMillis = 560; 1f at 0; 1.12f at 140; 0.94f at 300; 1.02f at 440; 1f at 560 })
    }

    fun swap() {
        if (phase != SwapPhase.NONE) return
        if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            phase = SwapPhase.OUT
            launch { bubble.animateTo(0f, tween(200, easing = OutEasing)) }
            content.animateTo(0f, tween(200, easing = OutEasing))
            lastSwapAt = System.currentTimeMillis()
            chosen = SwapSelection.next(state, shown)
            phase = SwapPhase.IN
            enterFromRight = true
            launch {
                sx.animateTo(1f, keyframes { durationMillis = 620; 1f at 0; IslandGeometry.SWAP_STRETCH at 186; 0.985f at 372; 1.01f at 508; 1f at 620 })
            }
            launch {
                sy.animateTo(1f, keyframes { durationMillis = 620; 1f at 0; IslandGeometry.SWAP_SQUASH at 186; 1.02f at 372; 0.995f at 508; 1f at 620 })
            }
            launch {
                bubble.snapTo(0f)
                bubble.animateTo(1f, keyframes { durationMillis = 600; 0f at 0; 1.15f at 330; 0.96f at 480; 1f at 600 })
            }
            content.animateTo(1f, tween(500, easing = InEasing))
            enterFromRight = false
            phase = SwapPhase.NONE
        }
    }

    val ctx = LocalContext.current
    val base = if (settings.useMaterialYou && Build.VERSION.SDK_INT >= 31) dynamicDarkColorScheme(ctx).surfaceContainerLowest
    else Color(settings.colorArgb)
    val islandColor = base.copy(alpha = settings.alpha)
    val glowColor = Color(settings.glowColorArgb)
    val shape = RoundedCornerShape(IslandGeometry.corner(r.value).dp)
    // Al cerrar, la burbuja espera a que la isla deje sitio: si no, la aprieta y la isla da un tirón a los lados.
    val secondary = shown.secondary?.takeIf {
        IslandGeometry.showsBubble(mode, hasSecondary = true) && IslandGeometry.bubbleFits(w.value, h, screenW)
    }
    // Cuando vuelve a caber, sale con un pequeño "pop" en vez de aparecer de golpe.
    val bubbleVisible = secondary != null
    LaunchedEffect(bubbleVisible) {
        if (bubbleVisible && phase == SwapPhase.NONE) {
            bubble.snapTo(0f)
            bubble.animateTo(1f, keyframes { durationMillis = 420; 0f at 0; 1.1f at 240; 0.98f at 340; 1f at 420 })
        }
    }
    val bubbleSize = IslandGeometry.bubbleDp(h).dp
    val gap = IslandGeometry.BUBBLE_GAP_DP.dp

    // La ventana solo cambia de tamaño al empezar y al terminar cada animación, no en cada frame.
    val start = remember(targetW, targetH) { w to hh }
    val settled = w == targetW.dp && hh == targetH.dp
    val frameW = if (settled) targetW.dp else maxOf(start.first, targetW.dp)
    val frameH = if (settled) targetH.dp else maxOf(start.second, targetH.dp)
    val side = if (secondary != null) (bubbleSize + gap) * 2 else 0.dp
    val pad = IslandHostFrame.PAD_DP.dp
    val touchW = frameW + side + pad * 2
    val touchH = frameH + pad * 2
    LaunchedEffect(touchW, touchH) { onTouchFrame(touchW, touchH) }
    // Cuenta también la burbuja (y su hueco simétrico): la barra tampoco debe quedar debajo de ella.
    val visibleW = if (hidden || hideAlpha < 0.05f) 0f else w.value + side.value
    androidx.compose.runtime.SideEffect { onIslandWidth(visibleW, mode == Mode.EXPANDED) }
    Box(
        (if (fillWindow) Modifier.fillMaxSize().padding(top = pad) else Modifier.size(touchW, touchH).padding(pad)),
        contentAlignment = Alignment.TopCenter,
    ) {
    Row(
        Modifier.graphicsLayer { alpha = hideAlpha },
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.Top,
    ) {
        if (secondary != null) Spacer(Modifier.width(bubbleSize))

        Box(
            Modifier
                .graphicsLayer { scaleX = sx.value; scaleY = sy.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f) }
                .size(w, hh)
                .then(if (settings.glow) Modifier.shadow(18.dp, shape, ambientColor = glowColor, spotColor = glowColor).border(1.5.dp, glowColor, shape) else Modifier)
                .clip(shape)
                .background(islandColor)
                // Al enchufar el cargador, la línea verde rodea la isla y se mete dentro.
                .chargeTrace(
                    ChargeTrace.keyFor(primary), batteryGreen,
                    with(androidx.compose.ui.platform.LocalDensity.current) { IslandGeometry.corner(r.value).dp.toPx() },
                )
                .clickable(remember { MutableInteractionSource() }, indication = null) {
                    if (settings.haptics && primary != null) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    ui.onTap()
                },
        ) {
            if (primary != null && mode != Mode.IDLE) {
                val v = content.value
                val dir = if (enterFromRight) 22f else -18f
                Box(
                    Modifier.fillMaxSize()
                        .graphicsLayer {
                            alpha = v
                            translationX = (1f - v) * dir * density
                            val s = 0.86f + 0.14f * v
                            scaleX = s; scaleY = s
                        }
                        .then(if (v < 1f) Modifier.blur((4f * (1f - v)).dp) else Modifier),
                ) {
                    // Cada contenido se dibuja ya a su tamaño final, pegado arriba y centrado:
                    // la isla crece o encoge a su alrededor y el contenido no se mueve ni se recoloca.
                    AnimatedContent(
                        targetState = Triple(mode, primary, reply),
                        modifier = Modifier.align(Alignment.TopCenter).wrapContentSize(Alignment.TopCenter, unbounded = true),
                        contentAlignment = Alignment.TopCenter,
                        contentKey = { (m, a, r) -> Triple(m, a.key, r != null) },
                        transitionSpec = {
                            // En el cambio de la burbuja el contenido ya se ha desvanecido entero: un segundo fundido
                            // aquí volvía a enseñar medio segundo la portada de la música a mitad de camino.
                            (if (phase != SwapPhase.NONE) EnterTransition.None togetherWith ExitTransition.None
                            else (fadeIn(tween(260, delayMillis = 90)) + scaleIn(tween(320, delayMillis = 60), initialScale = 0.97f)) togetherWith fadeOut(tween(110)))
                                .using(null)
                        },
                        label = "content",
                    ) { (m, a, r) ->
                        val (cw, ch) = if (r != null && m == Mode.EXPANDED) (screenW - 30) to REPLY_HEIGHT_DP else IslandGeometry.size(m, a, settings, screenW)
                        Box(Modifier.requiredSize(cw.dp, ch.dp)) {
                        if (m == Mode.EXPANDED && r != null) {
                            ReplyContent(r.target, r.action, topPad = (h + 4).dp,
                                onSend = { text ->
                                    r.action.reply?.invoke(text)
                                    ui.endReply()
                                    if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onCancel = { ui.endReply() },
                            )
                        } else if (m == Mode.EXPANDED) {
                            ExpandedContent(a, now, topPad = (h + 4).dp, showPercent = settings.showPercent, mediaColor = androidx.compose.ui.graphics.Color(settings.mediaColorArgb),
                                onReply = { target, act -> ui.startReply(target, act) },
                                onOpen = { run ->
                                    run()
                                    ui.onOpenedApp()
                                    if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                            ) { run ->
                                run()
                                ui.onInteraction()
                                if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        } else {
                            CompactContent(a, h, now, IslandGeometry.compactSideDp(settings), settings.showPercent, androidx.compose.ui.graphics.Color(settings.mediaColorArgb))
                        }
                        }
                    }
                }
            }
        }

        if (secondary != null) {
            val b = bubble.value
            Box(
                Modifier
                    .padding(top = (h.dp - bubbleSize) / 2) // centrada a la altura de la isla
                    .graphicsLayer {
                        val s = if (phase == SwapPhase.OUT) 0.25f + 0.75f * b else b.coerceAtLeast(0.01f)
                        scaleX = s; scaleY = s
                        alpha = b.coerceIn(0f, 1f)
                        translationX = (1f - b.coerceIn(0f, 1f)) * -42f * density
                    }
                    .size(bubbleSize)
                    .then(if (settings.glow) Modifier.border(1.5.dp, glowColor, CircleShape) else Modifier)
                    .clip(CircleShape)
                    .background(islandColor)
                    .clickable(onClickLabel = "Cambiar de actividad") { swap() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(leadingIcon(secondary), null, tint = secondary.kind.tint(), modifier = Modifier.size(bubbleSize * 0.5f))
            }
        }
    }
}
}

@Composable
private fun animateIslandDp(target: androidx.compose.ui.unit.Dp, settings: IslandSettings, floor: androidx.compose.ui.unit.Dp): androidx.compose.ui.unit.Dp {
    val anim = remember { Animatable(target, androidx.compose.ui.unit.Dp.VectorConverter) }
    LaunchedEffect(target, settings.animStyle, settings.animSpeed) {
        // Rebota al abrirse; al cerrarse va suave desde donde esté (sin chocar contra el suelo).
        val opening = target > anim.value
        anim.animateTo(target, if (opening) animationSpecFor(settings.animStyle, settings.animSpeed) else closeSpecFor(settings.animStyle, settings.animSpeed))
    }
    return maxOf(anim.value, floor)
}
