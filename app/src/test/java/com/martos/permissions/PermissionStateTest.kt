package com.martos.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionStateTest {
    @Test fun missing_lists_only_missing_in_order() {
        assertEquals(listOf("Accesibilidad", "Acceso a notificaciones"), PermissionState(accessibility = false, notificationListener = false).missing)
        assertEquals(listOf("Acceso a notificaciones"), PermissionState(accessibility = true, notificationListener = false).missing)
        assertEquals(emptyList<String>(), PermissionState(true, true).missing)
    }

    @Test fun cannot_run_without_accessibility() {
        assertFalse(PermissionState(accessibility = false, notificationListener = true).canRunIsland)
        assertTrue(PermissionState(accessibility = true, notificationListener = false).canRunIsland)
    }
}
