package com.martos.launcher

import android.content.Intent
import android.provider.AlarmClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.martos.settings.IslandSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private const val MAX_DOCK = 5

@Composable
fun HomeLauncher(
    repo: LauncherRepository,
    s: IslandSettings,
    homePressed: StateFlow<Int>,
    resumed: StateFlow<Int>,
    root: android.view.View,
    onUpdate: ((IslandSettings) -> IslandSettings) -> Unit,
    onNotifications: () -> Unit,
) {
    CompositionLocalProvider(LocalMotion provides s.homeMotion) {
        HomeContent(repo, s, homePressed, resumed, root, onUpdate, onNotifications)
    }
}

@OptIn(ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun HomeContent(
    repo: LauncherRepository,
    s: IslandSettings,
    homePressed: StateFlow<Int>,
    resumed: StateFlow<Int>,
    root: android.view.View,
    onUpdate: ((IslandSettings) -> IslandSettings) -> Unit,
    onNotifications: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    val apps by repo.apps.collectAsState()
    val installed = remember(apps) { apps.associateBy { it.key } }
    val renames = remember(s.homeRenames) { Renames.decode(s.homeRenames) }
    val labelOf: (AppEntry) -> String = { renames[it.key] ?: it.label }
    val columns = s.homeColumns

    // La primera vez: dock con lo de siempre e inicio con reloj, tiempo, calendario y apps (nunca vacío).
    LaunchedEffect(apps.isNotEmpty(), s.homeDock == null, s.homeLayout == null) {
        if (apps.isEmpty() || (s.homeDock != null && s.homeLayout != null)) return@LaunchedEffect
        val dock = s.homeDock ?: PinList.encode(repo.defaultDock())
        onUpdate { cur ->
            cur.copy(
                homeDock = cur.homeDock ?: dock,
                homeLayout = cur.homeLayout ?: HomeLayout.encode(DefaultHome.build(apps, PinList.decode(dock), PinList.decode(cur.homePinned), cur.homeColumns)),
            )
        }
    }

    // Lo del inicio: copia local que se reordena al arrastrar y se guarda al soltar.
    val saved = remember(s.homeLayout) { HomeLayout.decode(s.homeLayout) }
    var items by remember { mutableStateOf(saved) }
    var dragging by remember { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(saved) { if (dragging == null) items = saved }
    fun commit(list: List<HomeItem>) { items = list; onUpdate { it.copy(homeLayout = HomeLayout.encode(list)) } }
    val shown = remember(items, installed) { items.filter { it !is HomeItem.App || (installed.isNotEmpty() && it.key in installed) } }
    val onHome = remember(items) { items.filterIsInstance<HomeItem.App>().map { it.key }.toSet() }

    val dockKeys = PinList.decode(s.homeDock)
    val dock = PinList.resolve(dockKeys, apps)
    fun toggleDock(key: String) = onUpdate { it.copy(homeDock = PinList.encode(PinList.toggle(PinList.decode(it.homeDock), key, MAX_DOCK))) }
    fun toggleHome(key: String) {
        val id = HomeItem.App(key).id
        commit(if (items.any { it.id == id }) items.filter { it.id != id } else items + HomeItem.App(key))
    }

    // Modo edición: todo tiembla, se mueve, se estira y se quita.
    var editing by remember { mutableStateOf(false) }
    val edit = remember { Animatable(0f) }
    LaunchedEffect(editing) { edit.animateTo(if (editing) 1f else 0f, spring(0.8f, 380f)) }
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(editing) { if (editing) while (true) withFrameNanos { phase.floatValue = it / 1_000_000_000f } }
    val chrome by remember { derivedStateOf { edit.value > 0.01f } }
    fun startEdit() { if (!editing) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); editing = true } }

    var sheet by remember { mutableStateOf<HomeSheetKind?>(null) }
    var lastSheet by remember { mutableStateOf<HomeSheetKind?>(null) }
    LaunchedEffect(sheet) { if (sheet != null) lastSheet = sheet }

    // Cajón de apps.
    val drawer = remember { Animatable(0f) }
    val drawerShown by remember { derivedStateOf { drawer.value > 0.001f } }
    val m = LocalMotion.current
    fun openDrawer() { scope.launch { drawer.animateTo(1f, spring(0.86f, max(m.stiffness, 340f))) } }
    fun closeDrawer() { focus.clearFocus(); scope.launch { drawer.animateTo(0f, spring(0.9f, max(m.stiffness, 340f))) } }

    val pressedHome by homePressed.collectAsState()
    LaunchedEffect(pressedHome) {
        if (pressedHome > 0) { sheet = null; editing = false; closeDrawer() }
    }
    BackHandler(sheet == null && (editing || drawer.targetValue > 0f)) { if (editing) editing = false else closeDrawer() }

    // Datos de los widgets: al volver al inicio se ponen al día.
    val resumes by resumed.collectAsState()
    val hasWeather = shown.any { it is HomeItem.Widget && it.kind == WidgetKind.WEATHER }
    val hasUsage = shown.any { it is HomeItem.Widget && it.kind == WidgetKind.SCREEN_TIME }
    LaunchedEffect(resumes, hasWeather, hasUsage) {
        if (hasWeather) WeatherRepo.refresh(ctx)
        if (hasUsage) ScreenTimeRepo.refresh(ctx)
    }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { scope.launch { WeatherRepo.refresh(ctx, force = true) } }

    // Iconos pintados de antemano (el cajón abre sin esperas).
    val iconStyleKey = Triple(s.homeIconShape, s.homeIconSizeDp, s.homeIconStyle)
    LaunchedEffect(apps, iconStyleKey, s.homeAccentArgb) {
        val px = (s.homeIconSizeDp * ctx.resources.displayMetrics.density).roundToInt()
        repo.warm(apps.map { it.key }, s.homeIconShape, px, s.homeIconStyle, s.homeAccentArgb.toInt())
    }

    fun start(i: Intent) = runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    fun widgetTap(w: HomeItem.Widget) {
        when (w.kind) {
            WidgetKind.CLOCK -> start(Intent(AlarmClock.ACTION_SHOW_ALARMS))
            WidgetKind.WEATHER -> if (!WeatherRepo.hasPermission(ctx)) askLocation.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                else scope.launch { WeatherRepo.refresh(ctx, force = true) }
            WidgetKind.SCREEN_TIME -> if (!ScreenTimeRepo.hasAccess(ctx)) start(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                else listOf("com.google.android.apps.wellbeing", "com.samsung.android.forest").firstNotNullOfOrNull { ctx.packageManager.getLaunchIntentForPackage(it) }
                    ?.let { start(it) } ?: start(Intent(Settings.ACTION_SETTINGS))
            WidgetKind.BATTERY -> start(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
            WidgetKind.MUSIC -> NowPlaying.media.value?.onOpen?.invoke()
            WidgetKind.CALENDAR -> start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR))
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val d = density.density
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()
        val topInset = WindowInsets.statusBarsIgnoringVisibility.getTop(density).toFloat()
        val bottomInset = WindowInsets.navigationBars.getBottom(density).toFloat()
        val iconPx = s.homeIconSizeDp * d
        val sidePad = 14 * d
        val cellW = (screenW - 2 * sidePad) / columns
        val labelH = if (s.homeLabels) 24 * d else 6 * d
        val cellH = max(iconPx + labelH + 16 * d, cellW * 0.96f)
        val dockH = iconPx + 26 * d
        val dockBottom = bottomInset + 12 * d
        val dotsH = 22 * d
        val gridTop = topInset + 22 * d
        val gridBottom = screenH - dockBottom - dockH - dotsH - 4 * d
        val rowsPerPage = max(1, ((gridBottom - gridTop) / cellH).toInt())
        val placements = remember(shown, columns, rowsPerPage) { HomeGrid.place(shown, columns, rowsPerPage) }
        val pageCount = (placements.maxOfOrNull { it.page } ?: 0) + 1
        val pager = rememberPagerState { pageCount }
        LaunchedEffect(pressedHome) { if (pressedHome > 0) pager.animateScrollToPage(0) }

        // Arrastrar en el modo edición: se reordena al pasar un momento por encima de otra cosa.
        var hoverId by remember { mutableStateOf<String?>(null) }
        var hoverSince by remember { mutableStateOf(0L) }
        // Lo que se arrastra o se estira no puede saltar de página (perdería el dedo).
        fun samePage(next: List<HomeItem>, id: String, page: Int): Boolean {
            val nextShown = next.filter { it !is HomeItem.App || it.key in installed }
            return HomeGrid.place(nextShown, columns, rowsPerPage).firstOrNull { it.item.id == id }?.page == page
        }
        fun dragMove(id: String, page: Int, cx: Float, cy: Float) {
            val col = (cx / cellW).toInt().coerceIn(0, columns - 1)
            val row = (cy / cellH).toInt().coerceIn(0, rowsPerPage - 1)
            val here = HomeGrid.hit(placements, page, col, row)
            val target: Int? = when {
                here != null && here.item.id != id -> items.indexOfFirst { it.id == here.item.id }
                here == null -> placements.lastOrNull { it.page == page && it.item.id != id }
                    ?.takeIf { row > it.row || (row == it.row && col > it.col) }
                    ?.let { last -> items.indexOfFirst { it.id == last.item.id } }
                else -> null
            }
            val key = target?.let { "$it" }
            if (target == null || target < 0) { hoverId = null; return }
            if (hoverId != key) { hoverId = key; hoverSince = System.currentTimeMillis(); return }
            if (System.currentTimeMillis() - hoverSince > 110) {
                val from = items.indexOfFirst { it.id == id }
                val next = HomeGrid.move(items, id, if (here == null && target < from) target + 1 else target)
                if (samePage(next, id, page)) items = next
                hoverId = null
            }
        }

        // ---------- Inicio ----------
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    val p = drawer.value
                    val k = 1f - 0.06f * p
                    scaleX = k; scaleY = k
                    alpha = 1f - 0.9f * p
                }
                .pointerInput(editing) {
                    if (editing) return@pointerInput
                    val tracker = VelocityTracker()
                    var total = 0f
                    val follow = screenH * 0.45f
                    detectVerticalDragGestures(
                        onDragStart = { tracker.resetTracking(); total = 0f },
                        onVerticalDrag = { change, dy ->
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val before = total
                            total += dy
                            // El cajón sigue al dedo al subir; al bajar, el panel de Martos sigue al dedo.
                            if (total < 0f) scope.launch { drawer.snapTo((-total / follow).coerceIn(0f, 1f)) }
                            if (com.martos.statusbar.PanelBus.available.value && (total > 0f || before > 0f)) {
                                com.martos.statusbar.PanelBus.events.tryEmit(com.martos.statusbar.PanelEvent.Drag(total.coerceAtLeast(0f) - before.coerceAtLeast(0f)))
                            }
                        },
                        onDragEnd = {
                            val v = tracker.calculateVelocity().y / d
                            if (com.martos.statusbar.PanelBus.available.value && total > 0f) {
                                closeDrawer()
                                com.martos.statusbar.PanelBus.events.tryEmit(com.martos.statusbar.PanelEvent.Release(v))
                            } else when (HomeGesture.classify(total / d, v)) {
                                HomeGesture.DRAWER -> openDrawer()
                                HomeGesture.NOTIFICATIONS -> { closeDrawer(); onNotifications() }
                                HomeGesture.NONE -> closeDrawer()
                            }
                        },
                        onDragCancel = {
                            closeDrawer()
                            if (com.martos.statusbar.PanelBus.available.value && total > 0f) com.martos.statusbar.PanelBus.events.tryEmit(com.martos.statusbar.PanelEvent.Release(0f))
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectTapGestures(onLongPress = { startEdit() }, onTap = { if (editing) editing = false })
                },
        ) {
            HorizontalPager(
                pager,
                Modifier.fillMaxWidth().height(with(density) { (rowsPerPage * cellH).toDp() }).offset { IntOffset(0, gridTop.roundToInt()) },
                beyondViewportPageCount = 1,
                userScrollEnabled = dragging == null,
            ) { page ->
                Box(Modifier.fillMaxSize().padding(horizontal = with(density) { sidePad.toDp() })) {
                    placements.filter { it.page == page }.forEachIndexed { index, pl ->
                        key(pl.item.id) {
                            val item = pl.item
                            PlacedItem(
                                pl = pl, index = index, cellW = cellW, cellH = cellH, badgeX = with(density) { ((cellW - iconPx) / 2).toDp() } - 8.dp, editing = editing, edit = { edit.value }, phase = { phase.floatValue },
                                isDragging = dragging == item.id, removing = item.id in removing,
                                onDragStart = { dragging = item.id; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
                                onDragMove = { cx, cy -> dragMove(item.id, page, cx, cy) },
                                onDragEnd = { dragging = null; hoverId = null; commit(items) },
                                onResize = { c, r -> HomeGrid.resize(items, item.id, c, r, columns).let { next -> if (samePage(next, item.id, page)) items = next } },
                                onResizeEnd = { commit(items) },
                                onRemove = {
                                    removing = removing + item.id
                                    scope.launch { delay(230); commit(items.filter { it.id != item.id }); removing = removing - item.id }
                                },
                                onTap = { coords ->
                                    when {
                                        editing -> sheet = if (item is HomeItem.App) HomeSheetKind.App(item.key) else HomeSheetKind.Widget(item.id)
                                        item is HomeItem.App -> repo.launch(item.key, boundsOf(coords), root)
                                        item is HomeItem.Widget -> widgetTap(item)
                                    }
                                },
                                onLongPress = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (item is HomeItem.App && !editing) sheet = HomeSheetKind.App(item.key) else startEdit()
                                },
                            ) {
                                when (item) {
                                    is HomeItem.App -> installed[item.key]?.let { app ->
                                        AppTile(app, labelOf(app), s, repo, cellW)
                                    }
                                    is HomeItem.Widget -> WidgetView(
                                        item, s, repo, apps,
                                        Modifier.padding(horizontal = with(density) { ((cellW - iconPx) / 2).toDp() }, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Puntos de página.
            if (pageCount > 1) Row(
                Modifier.align(Alignment.BottomCenter).offset { IntOffset(0, -(dockBottom + dockH + 8 * d).roundToInt()) },
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(pageCount) { i ->
                    val sel by animateFloatAsState(if (pager.currentPage == i) 1f else 0f, motion(), label = "punto")
                    Box(Modifier.height(7.dp).width((7 + 12 * sel).dp).clip(CircleShape).background(Color.White.copy(alpha = 0.4f + 0.55f * sel)))
                }
            }

            // Dock.
            if (dock.isNotEmpty() || editing) Row(
                Modifier.align(Alignment.BottomCenter).offset { IntOffset(0, -dockBottom.roundToInt()) }
                    .animateContentSize(motion())
                    .glass(s.homeDockStyle, RoundedCornerShape(((s.homeIconSizeDp + 26) / 2).dp))
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (dock.isEmpty()) Text("Mantén pulsada una app para ponerla aquí", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 8.dp))
                dock.forEachIndexed { i, app ->
                    key(app.key) {
                        val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
                        val appear = remember { Animatable(0f) }
                        LaunchedEffect(Unit) { delay(i * 25L); appear.animateTo(1f, spring(0.6f, 420f)) }
                        Box(
                            Modifier.graphicsLayer {
                                scaleX = appear.value; scaleY = appear.value
                                rotationZ = edit.value * sin(phase.floatValue * 21f + i * 1.7f) * 2.2f
                            },
                        ) {
                            AppIconImage(
                                repo, app.key, s, s.homeIconSizeDp,
                                Modifier.onGloballyPositioned { coords[0] = it }.tapScale(onLongPress = { sheet = HomeSheetKind.App(app.key) }) {
                                    if (editing) sheet = HomeSheetKind.App(app.key) else repo.launch(app.key, boundsOf(coords[0]), root)
                                },
                            )
                            if (chrome) RemoveBadge(Modifier.align(Alignment.TopStart).offset((-6).dp, (-6).dp), { edit.value }) { toggleDock(app.key) }
                        }
                    }
                }
            }
        }

        // Barra del modo edición: widgets, personalizar y listo.
        if (chrome) Row(
            Modifier.fillMaxWidth().offset { IntOffset(0, (topInset + 4 * d).roundToInt()) }.padding(horizontal = 16.dp)
                .graphicsLayer { alpha = edit.value; translationY = (1f - edit.value) * -40f * d },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(40.dp).tapScale { sheet = HomeSheetKind.Widgets }.clip(CircleShape).background(Color.White.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                PlusGlyph(Modifier.size(16.dp))
            }
            Spacer(Modifier.width(10.dp))
            Box(Modifier.tapScale { sheet = HomeSheetKind.Customize }.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.22f)).padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("Personalizar", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.tapScale { editing = false }.clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 18.dp, vertical = 10.dp)) {
                Text("Listo", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }

        // ---------- Cajón ----------
        if (drawerShown) AppDrawer(
            apps = apps, s = s, repo = repo, root = root, progress = { drawer.value }, screenH = screenH,
            isOpen = drawer.targetValue == 1f, labelOf = labelOf,
            onDrag = { delta -> scope.launch { drawer.snapTo((drawer.value - delta / (screenH * 0.45f)).coerceIn(0f, 1f)) } },
            onRelease = { v -> if (drawer.value < 0.75f || v > HomeGesture.FLING_DP_S) closeDrawer() else openDrawer() },
            onLaunched = { scope.launch { delay(350); drawer.snapTo(0f); focus.clearFocus() } },
            onLongPress = { app -> haptic.performHapticFeedback(HapticFeedbackType.LongPress); sheet = HomeSheetKind.App(app.key) },
        )

        // ---------- Hojas ----------
        HomeSheet(visible = sheet != null, onDismiss = { sheet = null }) {
            when (val k = sheet ?: lastSheet) {
                HomeSheetKind.Customize -> CustomizeSheet(s, onUpdate) {
                    sheet = null
                    commit(DefaultHome.build(apps, dockKeys, emptyList(), columns))
                }
                HomeSheetKind.Widgets -> WidgetGallery(s, repo, apps) { kind, c, r ->
                    sheet = null
                    val firstOnPage = placements.firstOrNull { it.page == pager.currentPage }?.let { pl -> items.indexOfFirst { it.id == pl.item.id } } ?: items.size
                    val w = HomeItem.Widget(System.currentTimeMillis().toString(36), kind, c, r)
                    commit(items.toMutableList().apply { add(firstOnPage.coerceIn(0, size), w) })
                    if (kind == WidgetKind.WEATHER && !WeatherRepo.hasPermission(ctx)) askLocation.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                    if (kind == WidgetKind.SCREEN_TIME && !ScreenTimeRepo.hasAccess(ctx)) start(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                }
                is HomeSheetKind.App -> installed[k.key]?.let { app ->
                    AppSheet(
                        app, labelOf(app), s, repo,
                        onHome = app.key in onHome, inDock = app.key in dockKeys, dockFull = dockKeys.size >= MAX_DOCK,
                        onRename = { n -> onUpdate { it.copy(homeRenames = Renames.set(it.homeRenames, app.key, n)) } },
                        onToggleHome = { sheet = null; toggleHome(app.key) },
                        onToggleDock = { sheet = null; toggleDock(app.key) },
                    )
                }
                is HomeSheetKind.Widget -> (items.firstOrNull { it.id == k.id } as? HomeItem.Widget)?.let { w ->
                    WidgetSheet(
                        w, s,
                        onResize = { c, r -> commit(HomeGrid.resize(items, w.id, c, r, columns)) },
                        onUpdate = onUpdate,
                        onRemove = {
                            sheet = null
                            removing = removing + w.id
                            scope.launch { delay(230); commit(items.filter { it.id != w.id }); removing = removing - w.id }
                        },
                    )
                }
                null -> {}
            }
        }
    }
}

/** Icono con su nombre, centrado en su celda. */
@Composable
private fun AppTile(app: AppEntry, label: String, s: IslandSettings, repo: LauncherRepository, cellWPx: Float) {
    val wDp = with(LocalDensity.current) { cellWPx.toDp() }
    Column(Modifier.width(wDp).padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AppIconImage(repo, app.key, s, s.homeIconSizeDp)
        if (s.homeLabels) AppLabel(label, wDp.value.toInt() - 4)
    }
}

/**
 * Algo colocado en la cuadrícula. Su sitio y su tamaño van con un muelle; al arrastrarlo
 * sigue al dedo. Todo lo que se mueve se aplica al colocar o al dibujar (sin recomponer).
 */
@Composable
private fun PlacedItem(
    pl: Placement, index: Int, cellW: Float, cellH: Float, badgeX: androidx.compose.ui.unit.Dp, editing: Boolean, edit: () -> Float, phase: () -> Float,
    isDragging: Boolean, removing: Boolean,
    onDragStart: () -> Unit, onDragMove: (Float, Float) -> Unit, onDragEnd: () -> Unit,
    onResize: (Int, Int) -> Unit, onResizeEnd: () -> Unit, onRemove: () -> Unit,
    onTap: (LayoutCoordinates?) -> Unit, onLongPress: () -> Unit,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val target = IntOffset((pl.col * cellW).roundToInt(), (pl.row * cellH).roundToInt())
    val tSize = IntSize((pl.cols * cellW).roundToInt(), (pl.rows * cellH).roundToInt())
    val pos = remember { Animatable(target, IntOffset.VectorConverter) }
    val sz = remember { Animatable(tSize, IntSize.VectorConverter) }
    val posSpec = motion<IntOffset>()
    val sizeSpec = motion<IntSize>()
    LaunchedEffect(target, isDragging) { if (!isDragging) pos.animateTo(target, posSpec) }
    LaunchedEffect(tSize) { sz.animateTo(tSize, sizeSpec) }
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay((index * 18L).coerceAtMost(220)); appear.animateTo(1f, spring(0.62f, 360f)) }
    val gone by animateFloatAsState(if (removing) 0f else 1f, tween(220), label = "quitar")
    val lift by animateFloatAsState(if (isDragging) 1f else 0f, spring(0.6f, 500f), label = "levantar")
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val seed = remember(pl.item.id) { (pl.item.id.hashCode() % 1000) / 160f }
    val move by rememberUpdatedState(onDragMove)
    val start by rememberUpdatedState(onDragStart)
    val end by rememberUpdatedState(onDragEnd)
    val resize by rememberUpdatedState(onResize)
    val resizeEnd by rememberUpdatedState(onResizeEnd)
    val isWidget = pl.item is HomeItem.Widget
    val draggingNow by rememberUpdatedState(isDragging)
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { if (draggingNow) end() } }
    val cols by rememberUpdatedState(pl.cols)
    val rows by rememberUpdatedState(pl.rows)

    Box(
        Modifier
            .offset { pos.value }
            .layout { measurable, _ ->
                val p = measurable.measure(Constraints.fixed(sz.value.width.coerceAtLeast(1), sz.value.height.coerceAtLeast(1)))
                layout(p.width, p.height) { p.place(0, 0) }
            }
            .zIndex(if (isDragging) 2f else 0f)
            .graphicsLayer {
                val a = appear.value * gone
                val k = (0.6f + 0.4f * appear.value) * (0.3f + 0.7f * gone) * (1f + 0.08f * lift)
                scaleX = k; scaleY = k
                alpha = a.coerceIn(0f, 1f)
                // Temblor del modo edición, un poco distinto en cada cosa (menos en los widgets grandes).
                val amp = if (isWidget) 0.9f else 2f
                rotationZ = edit() * (1f - lift) * sin(phase() * 21f + seed) * amp
            }
            .onGloballyPositioned { coords[0] = it }
            .pointerInput(editing) {
                if (!editing) return@pointerInput
                var p = Offset.Zero
                detectDragGestures(
                    onDragStart = { p = Offset(pos.value.x.toFloat(), pos.value.y.toFloat()); start() },
                    onDrag = { ch, delta ->
                        ch.consume()
                        p += delta
                        scope.launch { pos.snapTo(IntOffset(p.x.roundToInt(), p.y.roundToInt())) }
                        move(p.x + sz.value.width / 2f, p.y + sz.value.height / 2f)
                    },
                    onDragEnd = { end() },
                    onDragCancel = { end() },
                )
            }
            .tapScale(pressed = if (isWidget) 0.95f else 0.86f, onLongPress = onLongPress) { onTap(coords[0]) },
    ) {
        content()
        val showBadges = editing || edit() > 0.01f
        if (showBadges && !isDragging) {
            RemoveBadge(Modifier.align(Alignment.TopStart).offset(badgeX, 0.dp), edit, onRemove)
            if (isWidget) ResizeHandle(Modifier.align(Alignment.BottomEnd).offset(-badgeX, 0.dp), edit) { dx, dy, done ->
                if (done) resizeEnd()
                else {
                    val c = ((cols * cellW + dx) / cellW).roundToInt()
                    val r = ((rows * cellH + dy) / cellH).roundToInt()
                    if (c != cols || r != rows) resize(c, r)
                }
            }
        }
    }
}

/** El botón "–" para quitar, que aparece con un muelle. */
@Composable
private fun RemoveBadge(modifier: Modifier, edit: () -> Float, onClick: () -> Unit) {
    Box(
        modifier.size(24.dp).graphicsLayer { val k = edit(); scaleX = k; scaleY = k; alpha = k }
            .tapScale(pressed = 0.8f, onTap = onClick).clip(CircleShape).background(Color(0xE63A3A44)),
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.size(10.dp, 2.5.dp).clip(CircleShape).background(Color.White)) }
}

/** Esquina para estirar un widget: arrastrarla cambia su tamaño en celdas. */
@Composable
private fun ResizeHandle(modifier: Modifier, edit: () -> Float, onDrag: (Float, Float, Boolean) -> Unit) {
    val cb by rememberUpdatedState(onDrag)
    Box(
        modifier.size(34.dp).graphicsLayer { val k = edit(); scaleX = k; scaleY = k; alpha = k }
            .pointerInput(Unit) {
                var dx = 0f
                var dy = 0f
                detectDragGestures(
                    onDragStart = { dx = 0f; dy = 0f },
                    onDrag = { ch, delta -> ch.consume(); dx += delta.x; dy += delta.y; cb(dx, dy, false) },
                    onDragEnd = { cb(dx, dy, true) },
                    onDragCancel = { cb(dx, dy, true) },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(22.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.size(10.dp)) {
                val w = size.width
                drawLine(Color.Black, Offset(w * 0.1f, w * 0.9f), Offset(w * 0.9f, w * 0.1f), w * 0.18f)
                drawLine(Color.Black, Offset(w * 0.45f, w * 0.1f), Offset(w * 0.9f, w * 0.1f), w * 0.18f)
                drawLine(Color.Black, Offset(w * 0.9f, w * 0.1f), Offset(w * 0.9f, w * 0.55f), w * 0.18f)
            }
        }
    }
}

@Composable
private fun PlusGlyph(modifier: Modifier) = androidx.compose.foundation.Canvas(modifier) {
    val w = size.width
    drawLine(Color.White, Offset(w / 2, 0f), Offset(w / 2, w), w * 0.16f)
    drawLine(Color.White, Offset(0f, w / 2), Offset(w, w / 2), w * 0.16f)
}
