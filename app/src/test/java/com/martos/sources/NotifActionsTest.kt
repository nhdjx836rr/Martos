package com.martos.sources

import com.martos.island.model.ActionIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NotifActionsTest {
    private var log = mutableListOf<String>()
    private fun raw(label: String, reply: Boolean = false) =
        RawAction(label, run = { log += label }, reply = if (reply) { t: String -> log += "$label:$t" } else null)

    @Test fun without_app_actions_only_delete_is_offered() {
        val a = NotifActions.build(emptyList()) { log += "borrar" }
        assertEquals(listOf("Borrar"), a.map { it.label })
        a.single().run()
        assertEquals(listOf("borrar"), log)
    }

    @Test fun reply_actions_carry_the_text_sender() {
        val a = NotifActions.build(listOf(raw("Responder", reply = true), raw("Marcar como leído"))) {}
        assertNotNull(a[0].reply)
        assertNull(a[1].reply)
        a[0].reply!!("hola")
        assertEquals(listOf("Responder:hola"), log)
    }

    @Test fun at_most_three_from_the_app_then_delete() {
        val a = NotifActions.build(listOf(raw("a"), raw("b"), raw("c"), raw("d"))) {}
        assertEquals(listOf("a", "b", "c", "Borrar"), a.map { it.label })
        assertEquals(ActionIcon.DISMISS, a.last().icon)
    }

    @Test fun blank_labels_are_skipped() {
        val a = NotifActions.build(listOf(raw(" "), raw("Ver"))) {}
        assertEquals(listOf("Ver", "Borrar"), a.map { it.label })
    }
}
