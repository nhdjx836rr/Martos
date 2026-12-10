package com.martos.statusbar

import kotlinx.coroutines.flow.MutableStateFlow

/** Un aviso tal y como lo pinta el panel de Martos. */
data class NotifCard(
    val key: String,
    val pkg: String,
    val app: String,
    val title: String?,
    val text: String?,
    val time: Long,
    val icon: android.graphics.Bitmap?,
    val clearable: Boolean,
    val open: (() -> Unit)?,
    val dismiss: () -> Unit,
)

/** Los avisos que hay ahora mismo (los publica el lector de notificaciones). */
object NotifCenter {
    val cards = MutableStateFlow<List<NotifCard>>(emptyList())
    @Volatile var clearAll: (() -> Unit)? = null
}
