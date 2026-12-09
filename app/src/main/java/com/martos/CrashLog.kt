package com.martos

import android.app.Application
import android.content.Context
import java.io.File

/**
 * Si la app o la isla se cierran por un fallo, guarda qué pasó y lo enseña en la pantalla de inicio,
 * para poder arreglarlo sin cable ni ordenador.
 */
object CrashLog {
    private const val FILE = "ultimo_fallo.txt"
    private const val FRAMES = 12

    fun format(t: Throwable, version: String, thread: String): String = buildList {
        add("Martos $version · hilo $thread")
        var e: Throwable? = t
        var depth = 0
        while (e != null && depth < 3) {
            add((if (depth == 0) "" else "Causa: ") + "${e.javaClass.name}: ${e.message}")
            e.stackTrace.take(FRAMES).forEach { add("  at $it") }
            e = e.cause?.takeIf { it !== e }
            depth++
        }
    }.joinToString("\n")

    fun install(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { th, e ->
            runCatching { File(app.filesDir, FILE).writeText(format(e, BuildConfig.VERSION_NAME, th.name)) }
            previous?.uncaughtException(th, e)
        }
    }

    fun read(context: Context): String? = runCatching { File(context.filesDir, FILE).takeIf { it.exists() }?.readText() }.getOrNull()
    fun clear(context: Context) { runCatching { File(context.filesDir, FILE).delete() } }
}
