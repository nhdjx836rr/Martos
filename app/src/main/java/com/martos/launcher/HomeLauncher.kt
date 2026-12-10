package com.martos.launcher

import android.content.Intent
import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.round
import kotlin.math.floor
import kotlin.math.hypot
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
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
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
    CompositionLocalProvider(
        LocalMotion provides s.homeMotion,
        androidx.compose.material3.LocalTextStyle provides androidx.compose.ui.text.TextStyle(fontFamily = Sora, fontWeight = FontWeight.SemiBold),
    ) {
        HomeContent(repo, s, homePressed, resumed, root, onUpdate, onNotifications)
    }
}

/** De dónde sale lo que se arrastra. */
private enum class DragSource { HOME, DRAWER, DOCK, FOLDER }

/**
 * Lo que se está arrastrando: su tamaño, dónde se cogió (respecto a su esquina) y dónde empezó el dedo.
 * [moved] se pone al separarse el dedo un poco: hasta entonces soltar es "mantener pulsado" (abre su hoja).
 */
private class Drag(
    val item: HomeItem, val source: DragSource, val size: IntSize, val grab: Offset, val start: Offset,
    val wasEditing: Boolean, val folderId: String? = null,
) { var moved by mutableStateOf(false) }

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
    var dragging by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(saved) { if (!dragging) items = saved }
    fun commit(list: List<HomeItem>) { items = list; onUpdate { it.copy(homeLayout = HomeLayout.encode(list)) } }
    fun visible(list: List<HomeItem>) = list.filter { it !is HomeItem.App || (installed.isNotEmpty() && it.key in installed) }
    val shown = remember(items, installed) { visible(items) }
    val onHome = remember(items) { HomeFolders.allApps(items) }

    val dockKeys = PinList.decode(s.homeDock)
    val dock = PinList.resolve(dockKeys, apps)
    fun toggleDock(key: String) = onUpdate { it.copy(homeDock = PinList.encode(PinList.toggle(PinList.decode(it.homeDock), key, MAX_DOCK))) }
    fun toggleHome(key: String) {
        val id = HomeItem.App(key).id
        val inFolder = items.firstOrNull { it is HomeItem.Folder && key in it.apps } as? HomeItem.Folder
        commit(
            when {
                items.any { it.id == id } -> items.filter { it.id != id }
                inFolder != null -> HomeFolders.takeOut(items, inFolder.fid, key)
                else -> items + HomeItem.App(key)
            },
        )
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
    var openFolder by remember { mutableStateOf<String?>(null) }

    // Cajón de apps: sube desde abajo con un rebote.
    val drawer = remember { Animatable(0f) }
    val drawerShown by remember { derivedStateOf { drawer.value > 0.001f } }
    val m = LocalMotion.current
    fun openDrawer() { scope.launch { drawer.animateTo(1f, spring(minOf(m.damping, 0.74f), max(m.stiffness, 360f))) } }
    fun closeDrawer() { focus.clearFocus(); scope.launch { drawer.animateTo(0f, spring(1f, max(m.stiffness, 480f))) } }

    val pressedHome by homePressed.collectAsState()
    LaunchedEffect(pressedHome) {
        if (pressedHome > 0) { sheet = null; editing = false; openFolder = null; closeDrawer() }
    }
    BackHandler(sheet == null && openFolder == null && (editing || drawer.targetValue > 0f)) { if (editing) editing = false else closeDrawer() }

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
    LaunchedEffect(apps, s.homeIconShape, s.homeIconSizeDp, s.homeIconStyle, s.homeAccentArgb, s.homeIconLooks) {
        val px = (s.homeIconSizeDp * ctx.resources.displayMetrics.density).roundToInt()
        repo.warm(apps.map { it.key }, s.homeIconShape, px, s.homeIconStyle, s.homeAccentArgb.toInt(), IconLooks.decode(s.homeIconLooks))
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
        val bottomInset = WindowInsets.navigationBarsIgnoringVisibility.getBottom(density).toFloat()
        val iconPx = s.homeIconSizeDp * d
        val sidePad = 14 * d
        val cellW = (screenW - 2 * sidePad) / columns
        val labelH = if (s.homeLabels) 24 * d else 6 * d
        val cellH = max(iconPx + labelH + 16 * d, cellW * 0.96f)
        val dockH = iconPx + 34 * d
        val dockBottom = bottomInset + 10 * d
        val dotsH = 22 * d
        val gridTop = topInset + 22 * d
        val gridBottom = screenH - dockBottom - dockH - dotsH - 4 * d
        val rowsPerPage = max(1, ((gridBottom - gridTop) / cellH).toInt())
        val gridH = rowsPerPage * cellH
        val dockTop = screenH - dockBottom - dockH - 8 * d
        val travel = screenH * 0.85f
        // En el modo edición la cuadrícula se encoge un poco desde abajo: los botones de arriba no tapan nada.
        fun gridMap() = GridMap(screenW, gridTop, gridH, sidePad, 1f - EDIT_SHRINK * edit.value)
        val placements = remember(shown, columns, rowsPerPage) { HomeGrid.place(shown, columns, rowsPerPage) }
        val pageCount = (placements.maxOfOrNull { it.page } ?: 0) + 1
        val pager = rememberPagerState { pageCount }
        LaunchedEffect(pressedHome) { if (pressedHome > 0) pager.animateScrollToPage(0) }
        val placementsNow by rememberUpdatedState(placements)
        val pageCountNow by rememberUpdatedState(pageCount)

        // ---------- Arrastrar ----------
        // Lo que se arrastra se dibuja aparte (flotando sobre todo) y el dedo se sigue desde aquí arriba:
        // así puede cambiar de página, salir del cajón o de una carpeta y caer en el dock sin perderse.
        var drag by remember { mutableStateOf<Drag?>(null) }
        val ghost = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
        val ghostScale = remember { Animatable(1f) }
        var dropping by remember { mutableStateOf(false) }
        var overDock by remember { mutableStateOf(false) }
        var folderTarget by remember { mutableStateOf<String?>(null) }
        val origin = remember { arrayOf(Offset.Zero) }
        LaunchedEffect(drag) { dragging = drag != null }

        fun startDrag(item: HomeItem, source: DragSource, coords: LayoutCoordinates?, at: Offset?, folderId: String? = null) {
            if (drag != null) return
            val c = coords?.takeIf { it.isAttached } ?: return
            val topLeft = c.positionInRoot() - origin[0]
            val size = c.size
            val grab = at ?: Offset(size.width / 2f, size.height / 2f)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            scope.launch { ghost.snapTo(topLeft + grab); ghostScale.snapTo(1f); ghostScale.animateTo(1.08f, spring(0.55f, 500f)) }
            drag = Drag(item, source, size, grab, topLeft + grab, editing, folderId)
            overDock = false; folderTarget = null
            if (!editing) editing = true
        }

        fun drop() {
            val dr = drag ?: return
            if (dropping) return
            dropping = true
            val item = dr.item
            if (!dr.moved) {
                // Mantener pulsado sin mover: la hoja de la app (como el menú del iPhone).
                if (!dr.wasEditing) {
                    if (item is HomeItem.App) { editing = false; sheet = HomeSheetKind.App(item.key) }
                }
                scope.launch { ghostScale.animateTo(1f, spring(0.6f, 600f)); drag = null; dropping = false }
                return
            }
            var list = items
            var dockChange: ((List<String>) -> List<String>)? = null
            val target = folderTarget
            when {
                overDock && item is HomeItem.App -> {
                    list = list.filter { it.id != item.id }
                    if (dr.source != DragSource.DOCK) dockChange = { dk -> if (item.key in dk || dk.size >= MAX_DOCK) dk else dk + item.key }
                }
                target != null && item is HomeItem.App -> list = HomeFolders.drop(list, item.key, target, System.currentTimeMillis().toString(36))
                list.none { it.id == item.id } && dr.source == DragSource.FOLDER -> list = list + item
            }
            if (dr.source == DragSource.DOCK && item is HomeItem.App && list.any { it.id == item.id }) dockChange = { dk -> dk - item.key }
            commit(list)
            dockChange?.let { f -> onUpdate { it.copy(homeDock = PinList.encode(f(PinList.decode(it.homeDock)))) } }
            val pl = HomeGrid.place(visible(list), columns, rowsPerPage).firstOrNull { it.item.id == item.id }
            val landHere = pl != null && pl.page == pager.currentPage && !overDock && target == null
            scope.launch {
                if (landHere && pl != null) {
                    // Cae justo en su hueco, con el mismo tamaño que la cuadrícula.
                    val gm = gridMap()
                    val (cx, cy) = gm.toScreen((pl.col + pl.cols / 2f) * cellW, (pl.row + pl.rows / 2f) * cellH)
                    val to = Offset(cx, cy) + dr.grab - Offset(dr.size.width / 2f, dr.size.height / 2f)
                    launch { ghostScale.animateTo(gm.k, spring(0.8f, 520f)) }
                    ghost.animateTo(to, spring(0.78f, 520f))
                } else ghostScale.animateTo(0.3f, tween(170))
                drag = null; dropping = false; overDock = false; folderTarget = null
            }
        }

        // Mientras se arrastra: pasar de página por los bordes, apartar lo demás, hacer carpetas y el dock.
        LaunchedEffect(drag) {
            val dr = drag ?: return@LaunchedEffect
            var hoverIdx: Int? = null
            var hoverAt = 0L
            var folderKey: String? = null
            var folderAt = 0L
            var edgeAt = 0L
            while (drag === dr) {
                delay(32)
                if (dropping) continue
                val p = ghost.value
                val now = SystemClock.uptimeMillis()
                if (!dr.moved) {
                    if ((p - dr.start).getDistance() < 14 * d) continue
                    dr.moved = true
                    when (dr.source) {
                        DragSource.DRAWER -> closeDrawer()
                        DragSource.FOLDER -> {
                            val key = (dr.item as HomeItem.App).key
                            dr.folderId?.let { fid -> items = HomeFolders.takeOut(items, fid, key) }
                            openFolder = null
                        }
                        else -> Unit
                    }
                }
                val c = p - dr.grab + Offset(dr.size.width / 2f, dr.size.height / 2f)
                val edge = 24 * d
                if (c.x < edge || c.x > screenW - edge) {
                    if (edgeAt == 0L) edgeAt = now
                    else if (now - edgeAt > 550) {
                        val to = pager.currentPage + if (c.x < edge) -1 else 1
                        if (to in 0 until pageCountNow) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); pager.animateScrollToPage(to) }
                        edgeAt = SystemClock.uptimeMillis()
                    }
                    continue
                }
                edgeAt = 0L
                if (pager.isScrollInProgress) continue
                overDock = dr.item is HomeItem.App && c.y > dockTop
                if (overDock) { folderKey = null; folderTarget = null; hoverIdx = null; continue }
                val (gx, gy) = gridMap().toGrid(c.x, c.y)
                val col = floor(gx / cellW).toInt()
                val row = floor(gy / cellH).toInt()
                if (col !in 0 until columns || row !in 0 until rowsPerPage) { hoverIdx = null; folderKey = null; folderTarget = null; continue }
                val page = pager.currentPage
                val pls = placementsNow
                val here = HomeGrid.hit(pls, page, col, row)
                // Encima del centro de otra app (o carpeta): se prepara una carpeta.
                if (dr.item is HomeItem.App && here != null && here.item.id != dr.item.id && here.item !is HomeItem.Widget) {
                    val big = (here.item as? HomeItem.Folder)?.big == true
                    val cx = (here.col + here.cols / 2f) * cellW
                    val cy = if (big) (here.row + here.rows / 2f) * cellH else here.row * cellH + 6 * d + iconPx / 2
                    if (hypot(gx - cx, gy - cy) < if (big) cellW * 0.8f else iconPx * 0.5f) {
                        if (folderKey != here.item.id) { folderKey = here.item.id; folderAt = now }
                        else if (now - folderAt > 380 && folderTarget != here.item.id) {
                            folderTarget = here.item.id
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        hoverIdx = null
                        continue
                    }
                }
                folderKey = null; folderTarget = null
                // Si no, lo demás se aparta y deja el hueco donde está el dedo.
                val idx = HomeGrid.dropIndex(items, pls, dr.item.id, page, col, row)
                if (idx == null) { hoverIdx = null; continue }
                if (idx != hoverIdx) { hoverIdx = idx; hoverAt = now; continue }
                if (now - hoverAt > 110) {
                    val next = HomeGrid.put(items, dr.item, idx)
                    if (next != items && HomeGrid.place(visible(next), columns, rowsPerPage).firstOrNull { it.item.id == dr.item.id }?.page == page) items = next
                    hoverIdx = null
                }
            }
        }

        val dragNow by rememberUpdatedState(drag)
        // Soltar siempre con los datos de ahora (columnas, apps instaladas...), no con los del primer dibujo.
        val dropNow by rememberUpdatedState({ drop() })
        Box(
            Modifier.fillMaxSize()
                .onGloballyPositioned { origin[0] = it.positionInRoot() }
                // Con algo en la mano, el dedo es solo suyo (ni páginas ni listas se mueven por debajo).
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            if (dragNow == null) continue
                            val ch = ev.changes.firstOrNull() ?: continue
                            ev.changes.forEach { it.consume() }
                            if (ch.pressed) { val pos = ch.position; if (!dropping) scope.launch { ghost.snapTo(pos) } } else dropNow()
                        }
                    }
                },
        ) {
            // Tu foto de fondo (si elegiste una en Personalizar); si no, se ve el fondo del móvil.
            val backdrop by BackdropRepo.state.collectAsState()
            backdrop?.photo?.let { photo ->
                androidx.compose.foundation.Image(
                    photo, null, Modifier.fillMaxSize()
                        .graphicsLayer { val p = drawer.value.coerceIn(0f, 1f); val k = 1f + 0.04f * p; scaleX = k; scaleY = k },
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                )
            }
            // ---------- Inicio ----------
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        val p = drawer.value.coerceIn(0f, 1f)
                        val k = 1f - 0.08f * p
                        scaleX = k; scaleY = k
                        alpha = 1f - 0.7f * p
                    }
                    .pointerInput(editing) {
                        if (editing) return@pointerInput
                        val tracker = VelocityTracker()
                        var total = 0f
                        detectVerticalDragGestures(
                            onDragStart = { tracker.resetTracking(); total = 0f },
                            onVerticalDrag = { change, dy ->
                                tracker.addPosition(change.uptimeMillis, change.position)
                                val before = total
                                total += dy
                                // El cajón sube con el dedo; al bajar, el panel de Martos baja con el dedo.
                                if (total < 0f) scope.launch { drawer.snapTo((-total / travel).coerceIn(0f, 1f)) }
                                if (com.martos.statusbar.PanelBus.available.value && (total > 0f || before > 0f)) {
                                    com.martos.statusbar.PanelBus.events.tryEmit(com.martos.statusbar.PanelEvent.Drag(total.coerceAtLeast(0f) - before.coerceAtLeast(0f)))
                                }
                            },
                            onDragEnd = {
                                val v = tracker.calculateVelocity().y / d
                                if (com.martos.statusbar.PanelBus.available.value && total > 0f) {
                                    closeDrawer()
                                    com.martos.statusbar.PanelBus.events.tryEmit(com.martos.statusbar.PanelEvent.Release(v))
                                } else if (total < 0f) {
                                    if (DrawerGesture.opens(-total / d, v)) openDrawer() else closeDrawer()
                                } else when (HomeGesture.classify(total / d, v)) {
                                    HomeGesture.NOTIFICATIONS -> onNotifications()
                                    else -> closeDrawer()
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
                    Modifier.fillMaxWidth().height(with(density) { gridH.toDp() }).offset { IntOffset(0, gridTop.roundToInt()) }
                        .graphicsLayer {
                            val k = 1f - EDIT_SHRINK * edit.value
                            scaleX = k; scaleY = k
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        },
                    beyondViewportPageCount = 1,
                    userScrollEnabled = drag == null,
                ) { page ->
                    Box(Modifier.fillMaxSize().padding(horizontal = with(density) { sidePad.toDp() })) {
                        placements.filter { it.page == page }.forEachIndexed { index, pl ->
                            key(pl.item.id) {
                                val item = pl.item
                                PlacedItem(
                                    pl = pl, index = index, cellW = cellW, cellH = cellH, badgeX = with(density) { ((cellW - iconPx) / 2).toDp() } - 8.dp,
                                    editing = editing, edit = { edit.value }, phase = { phase.floatValue },
                                    hidden = drag?.item?.id == item.id, highlight = folderTarget == item.id, removing = item.id in removing,
                                    onDragStart = { coords, at -> startDrag(item, DragSource.HOME, coords, at) },
                                    onResize = { c, r -> HomeGrid.resize(items, item.id, c, r, columns).let { next -> items = next } },
                                    onResizeEnd = { commit(items) },
                                    onRemove = {
                                        removing = removing + item.id
                                        scope.launch { delay(230); commit(items.filter { it.id != item.id }); removing = removing - item.id }
                                    },
                                    onTap = { coords ->
                                        when {
                                            item is HomeItem.Folder -> openFolder = item.fid
                                            editing -> sheet = if (item is HomeItem.App) HomeSheetKind.App(item.key) else HomeSheetKind.Widget(item.id)
                                            item is HomeItem.App -> repo.launch(item.key, boundsOf(coords), root)
                                            item is HomeItem.Widget -> widgetTap(item)
                                        }
                                    },
                                ) { hl ->
                                    when (item) {
                                        is HomeItem.App -> installed[item.key]?.let { app -> AppTile(app, labelOf(app), s, repo, cellW, hl) }
                                        is HomeItem.Widget -> WidgetView(
                                            item, s, repo, apps,
                                            Modifier.padding(horizontal = with(density) { ((cellW - iconPx) / 2).toDp() }, vertical = 6.dp),
                                        )
                                        is HomeItem.Folder -> FolderTile(item, s, repo, cellW, hl)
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

                // Dock: una píldora ancha de lado a lado, con las apps repartidas.
                val dockGlow by animateFloatAsState(if (overDock) 1f else 0f, spring(0.6f, 500f), label = "dock")
                Box(
                    Modifier.align(Alignment.BottomCenter).offset { IntOffset(0, -dockBottom.roundToInt()) }
                        .padding(horizontal = 10.dp).fillMaxWidth().height(with(density) { dockH.toDp() })
                        .graphicsLayer { val k = 1f + 0.03f * dockGlow; scaleX = k; scaleY = k }
                        .glass(s.homeDockStyle, with(density) { (dockH * 0.42f).toDp() })
                        .then(if (dockGlow > 0.01f) Modifier.background(Color.White.copy(alpha = 0.12f * dockGlow), RoundedCornerShape(with(density) { (dockH * 0.42f).toDp() })) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    if (dock.isEmpty()) Text("Arrastra aquí tus apps favoritas", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp, fontFamily = Sora, fontWeight = FontWeight.Medium)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        dock.forEachIndexed { i, app ->
                            key(app.key) {
                                val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
                                val appear = remember { Animatable(0f) }
                                LaunchedEffect(Unit) { delay(i * 25L); appear.animateTo(1f, spring(0.6f, 420f)) }
                                Box(
                                    Modifier.graphicsLayer {
                                        scaleX = appear.value; scaleY = appear.value
                                        alpha = if (drag?.item?.id == "a:${app.key}" && drag?.source == DragSource.DOCK && drag?.moved == true) 0.25f else 1f
                                        rotationZ = edit.value * sin(phase.floatValue * 21f + i * 1.7f) * 2.2f
                                    },
                                ) {
                                    AppIconImage(
                                        repo, app.key, s, s.homeIconSizeDp,
                                        Modifier.onGloballyPositioned { coords[0] = it }
                                            .tapScale(onLongPressAt = { at -> startDrag(HomeItem.App(app.key), DragSource.DOCK, coords[0], at) }) {
                                                if (editing) sheet = HomeSheetKind.App(app.key) else repo.launch(app.key, boundsOf(coords[0]), root)
                                            },
                                    )
                                    if (chrome) RemoveBadge(Modifier.align(Alignment.TopStart).offset((-6).dp, (-6).dp), { edit.value }) { toggleDock(app.key) }
                                }
                            }
                        }
                    }
                }
            }

            // Barra del modo edición: widgets, personalizar y listo.
            if (chrome) Row(
                Modifier.fillMaxWidth().offset { IntOffset(0, (topInset + 2 * d).roundToInt()) }.padding(horizontal = 16.dp)
                    .graphicsLayer { alpha = edit.value; translationY = (1f - edit.value) * -40f * d },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(40.dp).tapScale { sheet = HomeSheetKind.Widgets }.clip(CircleShape).background(Color.White.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                    PlusGlyph(Modifier.size(16.dp))
                }
                Spacer(Modifier.width(10.dp))
                Box(Modifier.tapScale { sheet = HomeSheetKind.Customize }.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.22f)).padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text("Personalizar", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = Sora)
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.tapScale { editing = false }.clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 18.dp, vertical = 10.dp)) {
                    Text("Listo", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = Sora)
                }
            }

            // ---------- Cajón ----------
            if (drawerShown) AppDrawer(
                apps = apps, s = s, repo = repo, root = root, progress = { drawer.value }, travel = travel,
                isOpen = drawer.targetValue == 1f, labelOf = labelOf,
                onDrag = { delta -> scope.launch { drawer.snapTo((drawer.value - delta / travel).coerceIn(0f, 1f)) } },
                onRelease = { v -> if (DrawerGesture.closes((1f - drawer.value).coerceAtLeast(0f) * travel / d, v)) closeDrawer() else openDrawer() },
                onLaunched = { scope.launch { delay(350); drawer.snapTo(0f); focus.clearFocus() } },
                onLongPress = { app, coords, at -> startDrag(HomeItem.App(app.key), DragSource.DRAWER, coords, at) },
                onGroups = { g -> onUpdate { it.copy(homeDrawerGroups = g) } },
            )

            // ---------- Carpeta abierta ----------
            FolderOverlay(
                f = openFolder?.let { id -> items.firstOrNull { it is HomeItem.Folder && it.fid == id } as? HomeItem.Folder },
                s = s, repo = repo, root = root, labelOf = { k -> installed[k]?.let(labelOf).orEmpty() },
                onRename = { n -> commit(items.map { if (it is HomeItem.Folder && it.fid == openFolder) it.copy(name = n) else it }) },
                onToggleBig = { commit(items.map { if (it is HomeItem.Folder && it.fid == openFolder) it.copy(big = !it.big) else it }) },
                onClose = { openFolder = null },
                onDragOut = { key, coords, at -> startDrag(HomeItem.App(key), DragSource.FOLDER, coords, at, folderId = openFolder) },
            )

            // ---------- Lo que se arrastra, flotando ----------
            drag?.let { dr ->
                Box(
                    Modifier.offset { (ghost.value - dr.grab).round() }
                        .size(with(density) { dr.size.width.toDp() }, with(density) { dr.size.height.toDp() })
                        .graphicsLayer { scaleX = ghostScale.value; scaleY = ghostScale.value; alpha = if (folderTarget != null) 0.85f else 1f },
                ) {
                    when (val it = dr.item) {
                        is HomeItem.App -> installed[it.key]?.let { app ->
                            Column(Modifier.fillMaxSize().padding(top = if (dr.source == DragSource.HOME) 6.dp else 0.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                AppIconImage(repo, app.key, s, s.homeIconSizeDp)
                                if (s.homeLabels && dr.size.width > iconPx + 12 * d) AppLabel(labelOf(app), (dr.size.width / d).toInt() - 4)
                            }
                        }
                        is HomeItem.Widget -> WidgetView(it, s, repo, apps, Modifier.padding(horizontal = with(density) { ((cellW - iconPx) / 2).toDp() }, vertical = 6.dp))
                        is HomeItem.Folder -> FolderTile(it, s, repo, cellW) { 0f }
                    }
                }
            }

            // ---------- Hojas ----------
            HomeSheet(visible = sheet != null, onDismiss = { sheet = null }) {
                when (val k = sheet ?: lastSheet) {
                    HomeSheetKind.Customize -> CustomizeSheet(s, repo, (dockKeys + apps.map { it.key }).distinct().take(8), onUpdate) {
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
                            onLook = { look -> onUpdate { it.copy(homeIconLooks = IconLooks.set(it.homeIconLooks, app.key, look)) } },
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
}

private const val EDIT_SHRINK = 0.08f

/** Icono con su nombre, centrado en su celda; crece un poco cuando otra app se va a juntar con él en carpeta. */
@Composable
private fun AppTile(app: AppEntry, label: String, s: IslandSettings, repo: LauncherRepository, cellWPx: Float, highlight: () -> Float = { 0f }) {
    val wDp = with(LocalDensity.current) { cellWPx.toDp() }
    Column(Modifier.width(wDp).padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.graphicsLayer { val k = 1f + 0.14f * highlight(); scaleX = k; scaleY = k }) {
            AppIconImage(repo, app.key, s, s.homeIconSizeDp)
        }
        if (s.homeLabels) AppLabel(label, wDp.value.toInt() - 4)
    }
}

/**
 * Algo colocado en la cuadrícula. Su sitio y su tamaño van con un muelle. Mantenerlo pulsado
 * (o, editando, arrastrarlo sin más) lo levanta para moverlo. Todo se aplica al dibujar (sin recomponer).
 */
@Composable
private fun PlacedItem(
    pl: Placement, index: Int, cellW: Float, cellH: Float, badgeX: androidx.compose.ui.unit.Dp, editing: Boolean, edit: () -> Float, phase: () -> Float,
    hidden: Boolean, highlight: Boolean, removing: Boolean,
    onDragStart: (LayoutCoordinates?, Offset?) -> Unit,
    onResize: (Int, Int) -> Unit, onResizeEnd: () -> Unit, onRemove: () -> Unit,
    onTap: (LayoutCoordinates?) -> Unit,
    content: @Composable (highlight: () -> Float) -> Unit,
) {
    val target = IntOffset((pl.col * cellW).roundToInt(), (pl.row * cellH).roundToInt())
    val tSize = IntSize((pl.cols * cellW).roundToInt(), (pl.rows * cellH).roundToInt())
    val pos = remember { Animatable(target, IntOffset.VectorConverter) }
    val sz = remember { Animatable(tSize, IntSize.VectorConverter) }
    val posSpec = motion<IntOffset>()
    val sizeSpec = motion<IntSize>()
    LaunchedEffect(target) { pos.animateTo(target, posSpec) }
    LaunchedEffect(tSize) { sz.animateTo(tSize, sizeSpec) }
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay((index * 18L).coerceAtMost(220)); appear.animateTo(1f, spring(0.62f, 360f)) }
    val gone by animateFloatAsState(if (removing) 0f else 1f, tween(220), label = "quitar")
    val hl = remember { Animatable(0f) }
    LaunchedEffect(highlight) { hl.animateTo(if (highlight) 1f else 0f, spring(0.55f, 500f)) }
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val seed = remember(pl.item.id) { (pl.item.id.hashCode() % 1000) / 160f }
    val start by rememberUpdatedState(onDragStart)
    val resize by rememberUpdatedState(onResize)
    val resizeEnd by rememberUpdatedState(onResizeEnd)
    val isWidget = pl.item is HomeItem.Widget
    val cols by rememberUpdatedState(pl.cols)
    val rows by rememberUpdatedState(pl.rows)

    Box(
        Modifier
            .offset { pos.value }
            .layout { measurable, _ ->
                val p = measurable.measure(Constraints.fixed(sz.value.width.coerceAtLeast(1), sz.value.height.coerceAtLeast(1)))
                layout(p.width, p.height) { p.place(0, 0) }
            }
            .graphicsLayer {
                val a = appear.value * gone
                val k = (0.6f + 0.4f * appear.value) * (0.3f + 0.7f * gone)
                scaleX = k; scaleY = k
                alpha = if (hidden) 0f else a.coerceIn(0f, 1f)
                // Temblor del modo edición, un poco distinto en cada cosa (menos en lo grande).
                val amp = if (isWidget || (pl.cols > 1)) 0.9f else 2f
                rotationZ = edit() * sin(phase() * 21f + seed) * amp
            }
            .onGloballyPositioned { coords[0] = it }
            // Editando, basta con arrastrar para moverlo.
            .pointerInput(editing) {
                if (!editing) return@pointerInput
                detectDragGestures(onDragStart = { at -> start(coords[0], at) }, onDrag = { _, _ -> })
            }
            .tapScale(pressed = if (pl.cols > 1) 0.95f else 0.86f, onLongPressAt = { at -> start(coords[0], at) }) { onTap(coords[0]) },
    ) {
        content { hl.value }
        val showBadges = editing || edit() > 0.01f
        if (showBadges && !hidden) {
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
