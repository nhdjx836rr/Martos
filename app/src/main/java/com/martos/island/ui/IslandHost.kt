package com.martos.island.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.martos.island.model.IslandState
import com.martos.settings.IslandSettings

/** Marcador provisional: la interfaz completa llega en la Task 5. */
@Composable
fun IslandHost(state: IslandState, settings: IslandSettings, hidden: Boolean = false) {
    if (hidden) return
    Box(
        Modifier
            .size(settings.widthDp.dp, settings.heightDp.dp)
            .background(Color(settings.colorArgb), RoundedCornerShape(settings.cornerPercent))
    )
}
