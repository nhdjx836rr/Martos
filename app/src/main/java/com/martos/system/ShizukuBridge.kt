package com.martos.system

import android.content.Context
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

/**
 * Puente con Shizuku: solo se usa una vez, para que Martos se dé a sí mismo el permiso
 * de esconder iconos de la barra de Android. Ese permiso se queda aunque reinicies el móvil.
 */
object ShizukuBridge {
    enum class Status(val label: String) {
        DONE("Listo: Martos ya puede esconder los iconos de Android"),
        NOT_RUNNING("Shizuku no está en marcha (o no está instalado)"),
        NEEDS_PERMISSION("Shizuku está en marcha: falta darle permiso a Martos"),
        READY("Shizuku listo: pulsa Conectar"),
    }

    const val REQUEST = 4242
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

    fun status(ctx: Context): Status = when {
        SystemIcons.canWrite(ctx) -> Status.DONE
        !runCatching { Shizuku.pingBinder() }.getOrDefault(false) -> Status.NOT_RUNNING
        runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false) -> Status.READY
        else -> Status.NEEDS_PERMISSION
    }

    fun requestPermission() = runCatching { Shizuku.requestPermission(REQUEST) }

    /** Ejecuta "pm grant" con Shizuku. Llamar fuera del hilo principal. Devuelve si ya tiene el permiso. */
    fun grantSecureSettings(ctx: Context): Boolean {
        runCatching {
            // newProcess no es pública en la API 13, pero es la forma habitual de lanzar un comando con Shizuku.
            val m = Shizuku::class.java.getDeclaredMethod("newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java)
            m.isAccessible = true
            val p = m.invoke(null, arrayOf("pm", "grant", ctx.packageName, "android.permission.WRITE_SECURE_SETTINGS"), null, null) as Process
            p.waitFor()
        }
        return SystemIcons.canWrite(ctx)
    }

    /** Comando para hacerlo desde un ordenador si no se quiere usar Shizuku. */
    fun adbCommand(ctx: Context) = "adb shell pm grant ${ctx.packageName} android.permission.WRITE_SECURE_SETTINGS"
}
