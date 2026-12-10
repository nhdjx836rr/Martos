package com.martos.launcher

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.martos.settings.IslandSettings

/** Nombre que se enseña si la carpeta no tiene. */
fun folderName(f: HomeItem.Folder) = f.name.ifBlank { "Carpeta" }

/**
 * Carpeta en el inicio. Pequeña: un icono de cristal con nueve miniaturas. Grande (2×2): una tarjeta
 * con las cuatro primeras apps en grande y el resto en miniatura.
 */
@Composable
fun FolderTile(f: HomeItem.Folder, s: IslandSettings, repo: LauncherRepository, cellWPx: Float, highlight: () -> Float) {
    val d = LocalDensity.current
    val wDp = with(d) { cellWPx.toDp() }
    val icon = s.homeIconSizeDp
    val corner = RoundedCornerShape((icon * 0.3f).dp)
    if (!f.big) {
        Column(Modifier.width(wDp).padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(icon.dp).graphicsLayer { val k = 1f + 0.12f * highlight(); scaleX = k; scaleY = k }
                    .clip(corner).background(Color.White.copy(alpha = 0.22f)).padding((icon * 0.12f).dp),
            ) {
                val mini = (icon * 0.76f / 3f - 2f).toInt()
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    f.apps.take(9).chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { row.forEach { k -> AppIconImage(repo, k, s, mini) } }
                    }
                }
            }
            if (s.homeLabels) AppLabel(folderName(f), wDp.value.toInt() - 4)
        }
    } else {
        Box(
            Modifier.fillMaxSize().padding(horizontal = ((cellWPx / d.density - icon) / 2).dp, vertical = 6.dp)
                .graphicsLayer { val k = 1f + 0.05f * highlight(); scaleX = k; scaleY = k },
        ) {
            Column(
                Modifier.fillMaxSize().glass(s.homeCardStyle, RoundedCornerShape(26.dp)).padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                val big = (icon * 0.78f).toInt()
                val first = f.apps.take(if (f.apps.size > 4) 3 else 4)
                val more = f.apps.drop(3)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    (0 until 2).forEach { r ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            (0 until 2).forEach { c ->
                                val i = r * 2 + c
                                Box(Modifier.size(big.dp), contentAlignment = Alignment.Center) {
                                    when {
                                        i < first.size -> AppIconImage(repo, first[i], s, big)
                                        i == 3 && f.apps.size > 4 -> MiniCluster(more, s, repo, big)
                                    }
                                }
                            }
                        }
                    }
                }
                Text(folderName(f), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = Sora, maxLines = 1)
            }
        }
    }
}

@Composable
private fun MiniCluster(keys: List<String>, s: IslandSettings, repo: LauncherRepository, sizeDp: Int) {
    val mini = (sizeDp / 2f - 3f).toInt()
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        keys.take(4).chunked(2).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { row.forEach { AppIconImage(repo, it, s, mini) } } }
    }
}

/**
 * Carpeta abierta: crece desde el centro con un muelle. Se le cambia el nombre y el tamaño;
 * tocar una app la abre y mantenerla pulsada la saca para colocarla donde quieras.
 */
@Composable
fun FolderOverlay(
    f: HomeItem.Folder?, s: IslandSettings, repo: LauncherRepository, root: android.view.View, labelOf: (String) -> String,
    onRename: (String) -> Unit, onToggleBig: () -> Unit, onClose: () -> Unit,
    onDragOut: (key: String, coords: LayoutCoordinates?, at: Offset) -> Unit,
) {
    val open = remember { Animatable(0f) }
    var last by remember { mutableStateOf(f) }
    if (f != null) last = f
    LaunchedEffect(f != null) { open.animateTo(if (f != null) 1f else 0f, if (f != null) spring(0.72f, 420f) else spring(1f, 700f)) }
    val shown = last ?: return
    if (f == null && open.value < 0.01f) return
    BackHandler(f != null) { onClose() }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = open.value.coerceIn(0f, 1f) }.background(Color.Black.copy(alpha = 0.5f))
            .pointerInput(Unit) { detectTapGestures { onClose() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(horizontal = 26.dp).fillMaxWidth()
                .graphicsLayer { val k = 0.82f + 0.18f * open.value; scaleX = k; scaleY = k }
                .pointerInput(Unit) { detectTapGestures { } } // tocar dentro no cierra
                .clip(RoundedCornerShape(38.dp)).background(Color(0xE6202027)).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            var name by remember(shown.fid) { mutableStateOf(shown.name) }
            BasicTextField(
                name, { name = it.take(24); onRename(name) }, singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = Sora, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(Color.White),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.Center) {
                        if (name.isEmpty()) Text("Carpeta", color = Color.White.copy(alpha = 0.4f), fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = Sora)
                        inner()
                    }
                },
            )
            Spacer(Modifier.height(18.dp))
            val cols = 4
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                shown.apps.chunked(cols).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { k ->
                            key(k) {
                                val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
                                Column(
                                    Modifier.weight(1f).onGloballyPositioned { coords[0] = it }
                                        .tapScale(onLongPressAt = { at -> onDragOut(k, coords[0], at) }) {
                                            repo.launch(k, boundsOf(coords[0]), root); onClose()
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    AppIconImage(repo, k, s, 54)
                                    AppLabel(labelOf(k), 70)
                                }
                            }
                        }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SizeOption(false, !shown.big, onToggleBig)
                SizeOption(true, shown.big, onToggleBig)
            }
        }
    }
}

/** Botón con el dibujo del tamaño de la carpeta (pequeña o grande). */
@Composable
private fun SizeOption(big: Boolean, selected: Boolean, onPick: () -> Unit) {
    PreviewTile(selected, Modifier.size(width = 70.dp, height = 54.dp), onClick = { if (!selected) onPick() }) {
        SizeGlyph(if (big) 2 else 1, if (big) 2 else 1, 2, 2, Modifier.size(30.dp))
    }
}
