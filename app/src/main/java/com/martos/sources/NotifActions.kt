package com.martos.sources

import com.martos.island.model.ActionIcon
import com.martos.island.model.IslandAction

/** Un botón de la notificación tal cual lo da la app. [reply] != null: pide texto (RemoteInput). */
data class RawAction(val label: String, val run: () -> Unit, val reply: ((String) -> Unit)? = null)

/** Botones del aviso en la isla: los de la app (como mucho 3, con su texto) y siempre "Borrar" al final. */
object NotifActions {
    const val MAX_FROM_APP = 3

    fun build(actions: List<RawAction>, dismiss: () -> Unit): List<IslandAction> =
        actions.filter { it.label.isNotBlank() }.take(MAX_FROM_APP).map { a ->
            IslandAction(a.label.trim(), if (a.reply != null) ActionIcon.OPEN else ActionIcon.START, a.run, a.reply)
        } + IslandAction("Borrar", ActionIcon.DISMISS, dismiss)
}
