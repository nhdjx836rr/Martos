package com.martos.sources

import com.martos.island.model.ActionIcon
import com.martos.island.model.IslandActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationClassifierTest {
    private fun n(
        pkg: String = "com.example", category: String? = null, title: String? = "Título", text: String? = "Texto",
        ongoing: Boolean = false, chrono: Boolean = false, countDown: Boolean = false, whenMs: Long = 1_000,
        progress: Int = 0, max: Int = 0, indeterminate: Boolean = false, actions: List<String> = emptyList(),
        importance: Int = 3, silentUpdate: Boolean = false, fromSweep: Boolean = false,
    ) = NotifInfo(
        key = "k", pkg = pkg, appName = "App", category = category, title = title, text = text, ongoing = ongoing,
        usesChronometer = chrono, chronometerCountDown = countDown, whenMs = whenMs,
        progress = progress, progressMax = max, progressIndeterminate = indeterminate,
        actions = actions.map { it to {} }, onOpen = {}, postedAt = 500,
        importance = importance, silentUpdate = silentUpdate, fromSweep = fromSweep,
    )

    private fun classify(info: NotifInfo, blocked: Set<String> = emptySet()) = NotificationClassifier.classify(info, blocked, now = 10_000)

    @Test fun classifier_blocked_package_returns_null() {
        assertNull(classify(n(pkg = "com.whatsapp", category = "msg"), setOf("com.whatsapp")))
    }

    @Test fun classifier_transport_ignored() {
        assertNull(classify(n(category = "transport", ongoing = true)))
    }

    @Test fun classifier_incoming_call_has_answer_and_hangup() {
        val a = classify(n(category = "call", ongoing = true, title = "Contacto", actions = listOf("Contestar", "Rechazar"))) as IslandActivity.Call
        assertNull(a.ongoingSince)
        assertEquals("Contacto", a.callerName)
        assertEquals(listOf(ActionIcon.HANG_UP, ActionIcon.ANSWER), a.actions.map { it.icon })
    }

    @Test fun classifier_ongoing_call_has_since() {
        val a = classify(n(category = "call", ongoing = true, chrono = true, whenMs = 4_000, actions = listOf("Colgar"))) as IslandActivity.Call
        assertEquals(4_000L, a.ongoingSince)
        assertEquals(listOf(ActionIcon.HANG_UP), a.actions.map { it.icon })
    }

    @Test fun classifier_alarm_actions() {
        val a = classify(n(category = "alarm", title = "07:30", actions = listOf("Posponer", "Descartar"))) as IslandActivity.Alarm
        assertEquals("07:30", a.label)
        assertEquals(listOf(ActionIcon.SNOOZE, ActionIcon.DISMISS), a.actions.map { it.icon })
    }

    @Test fun classifier_deskclock_timer() {
        val a = classify(n(pkg = "com.google.android.deskclock", ongoing = true, chrono = true, countDown = true, whenMs = 70_000, title = "Temporizador")) as IslandActivity.Timer
        assertEquals(false, a.own)
        assertEquals(true, a.countDown)
        assertEquals(70_000L, a.baseElapsed)
    }

    @Test fun classifier_maps_navigation() {
        val a = classify(n(pkg = "com.google.android.apps.maps", ongoing = true, title = "Gira a la derecha", text = "200 m")) as IslandActivity.Navigation
        assertEquals("Gira a la derecha", a.instruction)
        assertEquals("200 m", a.distance)
    }

    @Test fun classifier_screen_recording() {
        assertTrue(classify(n(pkg = "com.android.systemui", ongoing = true, chrono = true, title = "Grabando pantalla")) is IslandActivity.Recording)
    }

    @Test fun classifier_download_progress_half() {
        val a = classify(n(ongoing = true, progress = 50, max = 100, title = "archivo.zip")) as IslandActivity.Download
        assertEquals(0.5f, a.progress)
    }

    @Test fun classifier_message_hides_after_3_5s_and_keeps_app_icon() {
        val icon = Any()
        val a = classify(n(category = "msg", title = "Hola").copy(appIcon = icon)) as IslandActivity.Notification
        assertEquals(13_500L, a.expiresAt)
        assertEquals(icon, a.appIcon)
        assertEquals("notif", a.key)
    }

    @Test fun classifier_ongoing_unknown_returns_null() {
        assertNull(classify(n(ongoing = true)))
    }

    @Test fun classifier_message_without_title_returns_null() {
        assertNull(classify(n(title = null)))
    }

    @Test fun classifier_low_importance_message_ignored() {
        assertNull(classify(n(category = "msg", importance = 2)))
    }

    @Test fun classifier_silent_update_of_message_ignored() {
        assertNull(classify(n(category = "msg", silentUpdate = true)))
    }

    @Test fun classifier_messages_already_there_at_connect_ignored() {
        assertNull(classify(n(category = "msg", fromSweep = true)))
    }

    @Test fun classifier_ongoing_from_sweep_still_shown() {
        assertTrue(classify(n(pkg = "com.google.android.apps.maps", ongoing = true, fromSweep = true)) is IslandActivity.Navigation)
    }

    @Test fun classifier_clock_stopwatch_from_its_own_view_counts_from_real_start() {
        val a = classify(n(pkg = NotificationClassifier.DESKCLOCK, ongoing = true).copy(customChronoStart = 2_000)) as IslandActivity.Timer
        assertEquals(2_000L, a.baseElapsed)
        assertEquals(false, a.countDown)
    }

    @Test fun classifier_clock_countdown_from_its_own_view() {
        val a = classify(n(pkg = NotificationClassifier.DESKCLOCK, ongoing = true).copy(customChronoStart = 70_000, customChronoCountDown = true)) as IslandActivity.Timer
        assertEquals(true, a.countDown)
    }

    @Test fun classifier_recorder_app_is_recording_from_first_seen() {
        val a = classify(n(pkg = NotificationClassifier.RECORDER, ongoing = true, title = "Grabando")) as IslandActivity.Recording
        assertEquals(500L, a.since)
    }

    @Test fun classifier_screen_recorder_without_chronometer_still_recording() {
        assertTrue(classify(n(pkg = "com.android.systemui", ongoing = true, title = "Grabando pantalla")) is IslandActivity.Recording)
    }

    @Test fun classifier_other_systemui_ongoing_is_not_recording() {
        assertEquals(null, classify(n(pkg = "com.android.systemui", ongoing = true, title = "USB conectado")))
    }


    @Test fun classifier_clock_with_only_visible_time_text_counts_up_from_it() {
        val a = classify(n(pkg = NotificationClassifier.DESKCLOCK, ongoing = true, title = null).copy(visibleElapsedMs = 65_000)) as IslandActivity.Timer
        assertEquals(10_000L - 65_000L, a.baseElapsed)
        assertEquals(false, a.countDown)
    }

    @Test fun classifier_clock_timer_text_counts_down() {
        val a = classify(n(pkg = NotificationClassifier.DESKCLOCK, ongoing = true, title = "Temporizador").copy(visibleElapsedMs = 30_000)) as IslandActivity.Timer
        assertEquals(40_000L, a.baseElapsed)
        assertEquals(true, a.countDown)
    }

    @Test fun classifier_recorder_with_chronometer_even_if_not_marked_ongoing() {
        val a = classify(n(pkg = NotificationClassifier.RECORDER, ongoing = false, chrono = true, whenMs = 2_000)) as IslandActivity.Recording
        assertEquals(2_000L, a.since)
    }


    @Test fun a_running_clock_notice_shows_even_when_its_time_cannot_be_read() {
        val a = classify(n(pkg = NotificationClassifier.DESKCLOCK, ongoing = true, title = "Cronómetro", text = null)) as IslandActivity.Timer
        assertEquals("Cronómetro", a.label)
        assertEquals(500L, a.baseElapsed) // cuenta desde que apareció el aviso
    }

    @Test fun a_clock_timer_with_alarm_category_and_a_countdown_is_a_timer_not_an_alarm() {
        val a = classify(n(pkg = NotificationClassifier.DESKCLOCK, category = "alarm", ongoing = true, chrono = true, countDown = true, title = "Temporizador"))
        assertTrue(a is IslandActivity.Timer)
    }

    @Test fun stopwatch_category_from_any_app_is_a_timer() {
        val a = classify(n(pkg = "com.otra.reloj", category = "stopwatch", ongoing = true, chrono = true, title = "Cronómetro"))
        assertTrue(a is IslandActivity.Timer)
    }

    @Test fun a_ringing_clock_alarm_is_still_an_alarm() {
        assertTrue(classify(n(pkg = NotificationClassifier.DESKCLOCK, category = "alarm", ongoing = true, title = "07:30")) is IslandActivity.Alarm)
    }

    @Test fun a_ringing_alarm_whose_title_is_a_time_is_not_read_as_a_timer() {
        val a = classify(n(pkg = NotificationClassifier.DESKCLOCK, category = "alarm", ongoing = true, title = "07:30").copy(visibleElapsedMs = 27_000_000))
        assertTrue(a is IslandActivity.Alarm)
    }

    @Test fun a_snoozed_alarm_notice_is_not_shown_as_a_stopwatch() {
        assertNull(classify(n(pkg = NotificationClassifier.DESKCLOCK, ongoing = true, title = "Alarma pospuesta", text = "Hasta las 7:40").copy(visibleElapsedMs = 460_000)))
    }
}
