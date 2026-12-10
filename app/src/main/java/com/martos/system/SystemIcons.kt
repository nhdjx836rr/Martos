package com.martos.system

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings

/**
 * Esconde o devuelve los iconos de la barra de Android. Necesita el permiso WRITE_SECURE_SETTINGS,
 * que Martos se da una sola vez con Shizuku (o con un comando de ordenador); sin él no hace nada.
 * Guarda lo que había antes para dejarlo exactamente igual al desactivarlo.
 */
object SystemIcons {
    private const val KEY = "icon_blacklist"
    private const val PREFS = "system_icons"

    fun canWrite(ctx: Context): Boolean =
        ctx.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED

    fun sync(ctx: Context, hide: Boolean) {
        if (!canWrite(ctx)) return
        runCatching {
            val cr = ctx.contentResolver
            val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val current = Settings.Secure.getString(cr, KEY)
            if (hide) {
                if (IconBlacklist.isHiding(current)) return
                prefs.edit().putString("prev", current.orEmpty()).putBoolean("saved", true).commit()
                Settings.Secure.putString(cr, KEY, IconBlacklist.hiding(current))
            } else {
                if (!prefs.getBoolean("saved", false)) return
                Settings.Secure.putString(cr, KEY, prefs.getString("prev", "").orEmpty())
                prefs.edit().putBoolean("saved", false).commit()
            }
        }
    }
}
