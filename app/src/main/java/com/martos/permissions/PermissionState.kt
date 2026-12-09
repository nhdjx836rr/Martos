package com.martos.permissions

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.martos.sources.IslandNotificationListener

data class PermissionState(val overlay: Boolean, val notificationListener: Boolean, val postNotifications: Boolean) {
    /** Sin "mostrar sobre otras apps" no se puede dibujar la isla; lo demás es opcional. */
    val canRunIsland: Boolean get() = overlay

    val missing: List<String>
        get() = buildList {
            if (!overlay) add("Mostrar sobre otras apps")
            if (!notificationListener) add("Acceso a notificaciones")
            if (!postNotifications) add("Notificaciones")
        }

    companion object {
        fun read(context: Context): PermissionState {
            val listener = ComponentName(context, IslandNotificationListener::class.java)
            val listenerOn = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName) &&
                (Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
                    ?.contains(listener.flattenToString()) ?: true)
            val post = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            return PermissionState(Settings.canDrawOverlays(context), listenerOn, post)
        }
    }
}
