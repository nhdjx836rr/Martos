package com.martos.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionStateTest {
    @Test fun missing_lists_only_missing_in_order() {
        val s = PermissionState(overlay = false, notificationListener = true, postNotifications = false)
        assertEquals(listOf("Mostrar sobre otras apps", "Notificaciones"), s.missing)
        assertEquals(emptyList<String>(), PermissionState(true, true, true).missing)
    }

    @Test fun cannot_run_without_overlay() {
        assertFalse(PermissionState(overlay = false, notificationListener = true, postNotifications = true).canRunIsland)
        assertTrue(PermissionState(overlay = true, notificationListener = false, postNotifications = false).canRunIsland)
    }
}
