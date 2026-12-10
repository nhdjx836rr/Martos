package com.martos.launcher

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.martos.settings.HomeClockStyle
import com.martos.settings.HomeDockStyle
import com.martos.settings.IslandSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Soft = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 10f)
private const val MAX_DOCK = 5
private const val MAX_PINNED = 30

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeLauncher(
    repo: LauncherRepository,
    s: IslandSettings,
    homePressed: StateFlow<Int>,
    root: android.view.View,
    onUpdate: ((IslandSettings) -> IslandSettings) -> Unit,
    onNotifications: () -> Unit,
) {
    val apps by repo.apps.collectAsState()
    val pinnedKeys = PinList.decode(s.homePinned)
    val dockKeys = PinList.decode(s.homeDock)
    val pinned = PinList.resolve(pinnedKeys, apps)
    val dock = PinList.resolve(dockKeys, apps)

    // La primera vez, el dock se llena con teléfono, mensajes, cámara y navegador.
    LaunchedEffect(apps.isNotEmpty(), s.homeDock == null) {
        if (s.homeDock == null && apps.isNotEmpty()) onUpdate { it.copy(homeDock = PinList.encode(repo.defaultDock())) }
    }

    val scope = rememberCoroutineScope()
    val drawer = remember { Animatable(0f) } // 0 = cerrado, 1 = abierto
    val openSpring = spring<Float>(dampingRatio = 0.86f, stiffness = 340f)
    val focus = LocalFocusManager.current
    fun open() { scope.launch { drawer.animateTo(1f, openSpring) } }
    fun close() { focus.clearFocus(); scope.launch { drawer.animateTo(0f, openSpring) } }

    val pressedHome by homePressed.collectAsState()
    LaunchedEffect(pressedHome) { if (pressedHome > 0) close() }
    BackHandler(enabled = drawer.targetValue > 0f || drawer.value > 0f) { close() }

    // Lo que se puede hacer con cada app al mantenerla pulsada.
    val menuFor: (AppEntry) -> List<Pair<String, () -> Unit>> = { app ->
        buildList {
            if (app.key in pinnedKeys) add("Quitar del inicio" to { onUpdate { it.copy(homePinned = PinList.encode(PinList.decode(it.homePinned) - app.key)) } })
            else if (pinnedKeys.size < MAX_PINNED) add("Añadir al inicio" to { onUpdate { it.copy(homePinned = PinList.encode(PinList.toggle(PinList.decode(it.homePinned), app.key, MAX_PINNED))) } })
            if (app.key in dockKeys) add("Quitar del dock" to { onUpdate { it.copy(homeDock = PinList.encode(PinList.decode(it.homeDock) - app.key)) } })
            else if (dockKeys.size < MAX_DOCK) add("Añadir al dock" to { onUpdate { it.copy(homeDock = PinList.encode(PinList.toggle(PinList.decode(it.homeDock), app.key, MAX_DOCK))) } })
            add("Información" to { repo.openInfo(app.key) })
            add("Desinstalar" to { repo.uninstall(app.pkg) })
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenH = constraints.maxHeight.toFloat()
        val density = LocalDensity.current.density
        val follow = screenH * 0.45f // recorrido del dedo para abrir el cajón entero

        // Inicio: se aleja un poco y se desenfoca mientras sube el cajón.
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    val d = drawer.value
                    val k = 1f - 0.07f * d
                    scaleX = k; scaleY = k
                    alpha = 1f - 0.8f * d
                }
                .then(if (drawer.value > 0.01f) Modifier.blur((20f * drawer.value).dp) else Modifier)
                .pointerInput(Unit) {
                    val tracker = VelocityTracker()
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { tracker.resetTracking(); total = 0f },
                        onVerticalDrag = { change, dy ->
                            tracker.addPosition(change.uptimeMillis, change.position)
                            total += dy
                            // El cajón sigue al dedo al subir.
                            if (total < 0f) scope.launch { drawer.snapTo((-total / follow).coerceIn(0f, 1f)) }
                        },
                        onDragEnd = {
                            val v = tracker.calculateVelocity().y / density
                            when (HomeGesture.classify(total / density, v)) {
                                HomeGesture.DRAWER -> open()
                                HomeGesture.NOTIFICATIONS -> { close(); onNotifications() }
                                HomeGesture.NONE -> close()
                            }
                        },
                        onDragCancel = { close() },
                    )
                },
        ) {
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                    .padding(top = 40.dp, start = 20.dp, end = 20.dp),
            ) {
                HomeClock(s)
                Spacer(Modifier.height(28.dp))
                if (pinned.isEmpty()) {
                    Text(
                        "Desliza hacia arriba para ver tus apps.\nMantén pulsada una para ponerla aquí.",
                        style = TextStyle(color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, shadow = Soft),
                    )
                } else {
                    pinned.chunked(s.homeColumns).forEach { row ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                            row.forEach { app ->
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    AppCell(app, s, repo, root, s.homeLabels, menuFor(app))
                                }
                            }
                            repeat(s.homeColumns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            if (dock.isNotEmpty()) Dock(dock, s, repo, root, menuFor, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 14.dp))
        }

        // Cajón de apps.
        if (drawer.value > 0.001f) {
            AppDrawer(
                apps = apps, s = s, repo = repo, root = root, progress = drawer.value, screenH = screenH, menuFor = menuFor,
                onDrag = { delta -> scope.launch { drawer.snapTo((drawer.value - delta / follow).coerceIn(0f, 1f)) } },
                onRelease = { velocityDpS -> if (drawer.value < 0.75f || velocityDpS > HomeGesture.FLING_DP_S) close() else open() },
                onLaunched = { scope.launch { delay(350); drawer.snapTo(0f); focus.clearFocus() } },
                isOpen = drawer.targetValue == 1f,
            )
        }
    }
}

/** Reloj grande con la fecha, en el estilo elegido. Se pone al día al cambiar de minuto. */
@Composable
private fun HomeClock(s: IslandSettings) {
    if (s.homeClockStyle == HomeClockStyle.HIDDEN) return
    val ctx = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(60_000 - now % 60_000 + 5) } }
    val is24 = remember { android.text.format.DateFormat.is24HourFormat(ctx) }
    val time = SimpleDateFormat(if (is24) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(now))
    val date = SimpleDateFormat("EEEE, d 'de' MMMM", Locale("es", "ES")).format(Date(now)).replaceFirstChar { it.uppercase() }
    val center = s.homeClockStyle == HomeClockStyle.CENTER
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start) {
        Text(
            time,
            style = TextStyle(
                color = Color.White, shadow = Soft, letterSpacing = (-2).sp,
                fontSize = if (s.homeClockStyle == HomeClockStyle.BOLD) 74.sp else 80.sp,
                fontWeight = if (s.homeClockStyle == HomeClockStyle.BOLD) FontWeight.Black else FontWeight.Light,
                textAlign = if (center) TextAlign.Center else TextAlign.Start,
            ),
        )
        Text(date, style = TextStyle(color = Color(s.homeAccentArgb), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, shadow = Soft))
    }
}

/** Dock: tus apps de siempre en una píldora abajo. */
@Composable
private fun Dock(apps: List<AppEntry>, s: IslandSettings, repo: LauncherRepository, root: android.view.View, menuFor: (AppEntry) -> List<Pair<String, () -> Unit>>, modifier: Modifier) {
    val shape = RoundedCornerShape(((s.homeIconSizeDp + 24) / 2).dp)
    val bg = when (s.homeDockStyle) {
        HomeDockStyle.GLASS -> Modifier.clip(shape).background(Color.White.copy(alpha = 0.16f)).border(1.dp, Color.White.copy(alpha = 0.22f), shape)
        HomeDockStyle.DARK -> Modifier.clip(shape).background(Color.Black.copy(alpha = 0.55f))
        HomeDockStyle.NONE -> Modifier
    }
    Row(modifier.then(bg).padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        apps.forEach { AppCell(it, s, repo, root, labels = false, menu = menuFor(it)) }
    }
}

/** Una app: icono con la forma elegida que se hunde al tocarlo, nombre y menú al mantener pulsado. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppCell(
    app: AppEntry, s: IslandSettings, repo: LauncherRepository, root: android.view.View,
    labels: Boolean, menu: List<Pair<String, () -> Unit>>, onLaunched: () -> Unit = {},
) {
    val density = LocalDensity.current
    val px = with(density) { s.homeIconSizeDp.dp.roundToPx() }
    val icon by produceState<ImageBitmap?>(null, app.key, s.homeIconShape, px) {
        value = withContext(Dispatchers.Default) { repo.icon(app.key, s.homeIconShape, px) }
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.86f else 1f, spring(dampingRatio = 0.45f, stiffness = 600f), label = "press")
    var bounds by remember { mutableStateOf<Rect?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    Box {
        Column(
            Modifier.width((s.homeIconSizeDp + 20).dp)
                .onGloballyPositioned { bounds = it.boundsInWindow() }
                .combinedClickable(
                    interactionSource = interaction, indication = null,
                    onClick = {
                        val b = bounds?.let { r -> android.graphics.Rect(r.left.toInt(), r.top.toInt(), r.right.toInt(), r.bottom.toInt()) }
                        repo.launch(app.key, b, root)
                        onLaunched()
                    },
                    onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); showMenu = true },
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(s.homeIconSizeDp.dp).graphicsLayer { scaleX = scale; scaleY = scale }) {
                icon?.let { Image(it, app.label, Modifier.fillMaxSize()) }
            }
            if (labels) Text(
                app.label, Modifier.padding(top = 6.dp),
                style = TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, shadow = Soft, textAlign = TextAlign.Center),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(
            expanded = showMenu, onDismissRequest = { showMenu = false },
            shape = RoundedCornerShape(20.dp), containerColor = Color(0xFF1C1B22),
        ) {
            menu.forEach { (label, run) ->
                DropdownMenuItem(text = { Text(label, color = Color.White) }, onClick = { showMenu = false; run() })
            }
        }
    }
}

/** Cajón: buscador arriba y todas las apps; sube con un muelle y se cierra deslizando hacia abajo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppDrawer(
    apps: List<AppEntry>, s: IslandSettings, repo: LauncherRepository, root: android.view.View,
    progress: Float, screenH: Float, menuFor: (AppEntry) -> List<Pair<String, () -> Unit>>,
    onDrag: (Float) -> Unit, onRelease: (Float) -> Unit, onLaunched: () -> Unit, isOpen: Boolean,
) {
    var query by remember { mutableStateOf("") }
    LaunchedEffect(isOpen) { if (!isOpen) query = "" }
    val shown = remember(apps, query) { AppSearch.filter(apps, query) }
    val density = LocalDensity.current.density
    val live by rememberUpdatedState(progress)

    // Con la lista arriba del todo, seguir tirando hacia abajo cierra el cajón.
    val pull = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput) { onDrag(available.y); return Offset(0f, available.y) }
                return Offset.Zero
            }
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && live < 1f) { onDrag(available.y); return Offset(0f, available.y) }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (live < 1f) { onRelease(available.y / density); return available }
                return Velocity.Zero
            }
        }
    }

    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = progress.coerceIn(0f, 1f); translationY = (1f - progress) * screenH * 0.3f }
            .background(Color.Black.copy(alpha = 0.35f)),
    ) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).padding(top = 44.dp)) {
            // Buscador: también sirve de asa para bajar el cajón.
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
                    .pointerInput(Unit) {
                        val tracker = VelocityTracker()
                        detectVerticalDragGestures(
                            onDragStart = { tracker.resetTracking() },
                            onVerticalDrag = { change, dy -> tracker.addPosition(change.uptimeMillis, change.position); onDrag(dy) },
                            onDragEnd = { onRelease(tracker.calculateVelocity().y / density) },
                        )
                    }
                    .height(48.dp).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.14f))
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                var focused by remember { mutableStateOf(false) }
                if (query.isEmpty() && !focused) Text("Buscar apps", color = Color.White.copy(alpha = 0.6f), fontSize = 15.sp)
                BasicTextField(
                    query, { query = it }, Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                    cursorBrush = SolidColor(Color(s.homeAccentArgb)),
                )
            }
            LazyVerticalGrid(
                GridCells.Fixed(s.homeColumns),
                Modifier.fillMaxSize().nestedScroll(pull),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                items(shown, key = { it.key }) { app ->
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        AppCell(app, s, repo, root, labels = true, menu = menuFor(app), onLaunched = onLaunched)
                    }
                }
            }
        }
    }
}
