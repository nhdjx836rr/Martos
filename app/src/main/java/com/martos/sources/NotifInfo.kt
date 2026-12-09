package com.martos.sources

/** Lo que nos interesa de una notificación, sin depender de Android (así se puede probar). */
data class NotifInfo(
    val key: String,
    val pkg: String,
    val appName: String,
    val category: String?,
    val title: String?,
    val text: String?,
    val ongoing: Boolean,
    val usesChronometer: Boolean,
    val chronometerCountDown: Boolean,
    val whenMs: Long,
    val progress: Int,
    val progressMax: Int,
    val progressIndeterminate: Boolean,
    val actions: List<Pair<String, () -> Unit>>,
    val onOpen: (() -> Unit)?,
    val postedAt: Long,
)
