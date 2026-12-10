package com.martos.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.martos.settings.IslandSettings

/** Lo que hace falta para abrir una app creciendo desde su icono. */
fun boundsOf(c: LayoutCoordinates?): android.graphics.Rect? = c?.takeIf { it.isAttached }?.boundsInWindow()?.let {
    android.graphics.Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt())
}

/**
 * Cajón: buscador arriba y todas las apps. Sube con un muelle siguiendo el dedo y se cierra
 * deslizando hacia abajo. [progress] se lee solo al dibujar: nada se recompone mientras se mueve.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AppDrawer(
    apps: List<AppEntry>, s: IslandSettings, repo: LauncherRepository, root: android.view.View,
    progress: () -> Float, screenH: Float, isOpen: Boolean, labelOf: (AppEntry) -> String,
    onDrag: (Float) -> Unit, onRelease: (Float) -> Unit, onLaunched: () -> Unit, onLongPress: (AppEntry) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    LaunchedEffect(isOpen) { if (!isOpen) query = "" }
    val shown = remember(apps, query) { AppSearch.filter(apps, query) }
    val density = LocalDensity.current.density
    val drag by rememberUpdatedState(onDrag)
    val release by rememberUpdatedState(onRelease)

    // Con la lista arriba del todo, seguir tirando hacia abajo cierra el cajón.
    val pull = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput) { drag(available.y); return Offset(0f, available.y) }
                return Offset.Zero
            }
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && progress() < 1f) { drag(available.y); return Offset(0f, available.y) }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (progress() < 1f) { release(available.y / density); return available }
                return Velocity.Zero
            }
        }
    }

    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { val p = progress(); alpha = p.coerceIn(0f, 1f); translationY = (1f - p) * screenH * 0.25f }
            .background(Color.Black.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).padding(top = 40.dp)) {
            // Buscador: también sirve de asa para bajar el cajón.
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
                    .pointerInput(Unit) {
                        val tracker = VelocityTracker()
                        detectVerticalDragGestures(
                            onDragStart = { tracker.resetTracking() },
                            onVerticalDrag = { change, dy -> tracker.addPosition(change.uptimeMillis, change.position); drag(dy) },
                            onDragEnd = { release(tracker.calculateVelocity().y / density) },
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
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                items(shown, key = { it.key }) { app ->
                    Box(Modifier.fillMaxWidth().animateItem(), contentAlignment = Alignment.Center) {
                        val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
                        Column(
                            Modifier.tapScale(onLongPress = { onLongPress(app) }) {
                                repo.launch(app.key, boundsOf(coords[0]), root)
                                onLaunched()
                            },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AppIconImage(repo, app.key, s, s.homeIconSizeDp, Modifier.onGloballyPositioned { coords[0] = it })
                            AppLabel(labelOf(app), s.homeIconSizeDp + 22)
                        }
                    }
                }
            }
        }
    }
}
