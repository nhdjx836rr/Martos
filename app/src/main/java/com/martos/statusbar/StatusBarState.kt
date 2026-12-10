package com.martos.statusbar

import com.martos.volume.Ringer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Icono pequeño de un aviso para la barra (icon = Bitmap en Android). */
data class NotifIcon(val key: String, val pkg: String, val icon: Any?, val postedAt: Long)

/** Lo que enseña la barra. null = no se ha podido leer: ese icono no sale. */
data class StatusBarState(
    val battery: Int? = null,
    val charging: Boolean = false,
    val wifiLevel: Int? = null,
    val cellLevel: Int? = null,
    val ringer: Ringer = Ringer.SOUND,
    val notifIcons: List<NotifIcon> = emptyList(),
)

/** Las fuentes (batería, red, sonido, avisos) escriben aquí y la barra lo lee. */
object StatusBarRepository {
    private val _state = MutableStateFlow(StatusBarState())
    val state: StateFlow<StatusBarState> = _state.asStateFlow()

    fun update(f: (StatusBarState) -> StatusBarState) = _state.update(f)

    fun putIcon(icon: NotifIcon) = update { s -> s.copy(notifIcons = s.notifIcons.filter { it.key != icon.key } + icon) }
    fun removeIcon(key: String) = update { s -> s.copy(notifIcons = s.notifIcons.filter { it.key != key }) }
    fun clearIcons() = update { it.copy(notifIcons = emptyList()) }
}
