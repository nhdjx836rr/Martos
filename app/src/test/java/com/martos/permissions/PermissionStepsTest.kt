package com.martos.permissions

import com.martos.permissions.PermissionSteps.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PermissionStepsTest {
    private fun next(a11y: Boolean = false, notif: Boolean = false, dnd: Boolean = false, typesDone: Boolean = false, dndAsked: Boolean = false, later: Set<Step> = emptySet()) =
        PermissionSteps.next(PermissionState(a11y, notif), dnd, typesDone, dndAsked, later)

    @Test fun asks_first_for_accessibility_then_notifications() {
        assertEquals(Step.ACCESSIBILITY, next())
        assertEquals(Step.NOTIFICATIONS, next(a11y = true))
    }

    @Test fun after_notification_access_it_asks_to_allow_real_time_and_silent_types_once() {
        assertEquals(Step.NOTIFICATION_TYPES, next(a11y = true, notif = true))
        assertEquals(Step.DND, next(a11y = true, notif = true, typesDone = true))
    }

    @Test fun do_not_disturb_is_optional_and_asked_only_once() {
        assertNull(next(a11y = true, notif = true, typesDone = true, dndAsked = true))
        assertNull(next(a11y = true, notif = true, typesDone = true, dnd = true))
    }

    @Test fun now_not_skips_that_step_until_the_app_is_opened_again() {
        assertEquals(Step.NOTIFICATIONS, next(later = setOf(Step.ACCESSIBILITY)))
    }
}
