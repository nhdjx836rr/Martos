package com.martos.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.martos.island.model.ActionIcon
import com.martos.island.model.IslandAction
import com.martos.island.model.IslandActivity
import com.martos.island.model.IslandState
import com.martos.island.ui.IslandHost
import com.martos.settings.IslandSettings

/** Vista previa: la isla real con datos de ejemplo. Tócala para expandirla; con "Dos a la vez" prueba el intercambio. */
@Composable
fun LivePreview(settings: IslandSettings) {
    var playing by remember { mutableStateOf(true) }
    var two by remember { mutableStateOf(true) }
    val now = remember { System.currentTimeMillis() }
    val media = IslandActivity.Media(
        key = "media", updatedAt = now, sourcePackage = null, title = "Canción de ejemplo", artist = "Artista",
        art = null, isPlaying = playing, positionMs = 47_000, durationMs = 213_000,
        actions = listOf(
            IslandAction("Anterior", ActionIcon.PREV) {},
            if (playing) IslandAction("Pausar", ActionIcon.PAUSE) { playing = false } else IslandAction("Reproducir", ActionIcon.PLAY) { playing = true },
            IslandAction("Siguiente", ActionIcon.NEXT) {},
        ),
    )
    val charge = IslandActivity.Charging("charging", now, null, percent = 78, charging = true, minutesToFull = 42, event = null)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.fillMaxWidth().heightIn(min = 230.dp).clip(RoundedCornerShape(28.dp)).background(Color.White).padding(top = 10.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            IslandHost(state = IslandState(media, if (two) charge else null), settings = settings)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = two, onClick = { two = !two }, label = { Text("Dos a la vez") })
            Text("Toca la isla para expandirla", style = MaterialTheme.typography.bodySmall, modifier = Modifier.align(Alignment.CenterVertically))
        }
    }
}
