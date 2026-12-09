package com.martos.permissions

import android.content.ComponentName
import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import com.martos.island.IslandAccessibilityService

data class PermissionState(val accessibility: Boolean, val notificationListener: Boolean) {
    /** La isla se dibuja desde el servicio de accesibilidad: sin él no hay isla. Lo demás es opcional. */
    val canRunIsland: Boolean get() = accessibility

    val missing: List<String>
        get() = buildList {
            if (!accessibility) add("Accesibilidad")
            if (!notificationListener) add("Acceso a notificaciones")
        }

    companion object {
        fun read(context: Context): PermissionState {
            val me = ComponentName(context, IslandAccessibilityService::class.java)
            val am = context.getSystemService(AccessibilityManager::class.java)
            val a11y = runCatching {
                am.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                    .any { ComponentName(it.resolveInfo.serviceInfo.packageName, it.resolveInfo.serviceInfo.name) == me }
            }.getOrDefault(false)
            val listener = runCatching {
                NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
            }.getOrDefault(false)
            return PermissionState(a11y, listener)
        }
    }
}
