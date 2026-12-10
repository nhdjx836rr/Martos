package com.martos.volume

import android.view.KeyEvent
import com.martos.settings.IslandSettings
import com.martos.settings.VolumeStyle

/** Dónde va la ventana de la barra de volumen y cuánto mide (cabe la barra y el menú de modos). */
data class VolumeWindow(val widthDp: Int, val heightDp: Int, val place: Place) {
    enum class Place { SIDE, BOTTOM, TOP }
    companion object { const val FULL = -1 }
}

/** Dibujo de cada volumen del panel. */
enum class StreamIcon { CALL, RING, NOTIFICATION, ALARM }

/** Un volumen de Android que se puede tocar desde el panel (mantener pulsada la barra). */
data class StreamDef(val stream: Int, val label: String, val icon: StreamIcon)

/** Cómo está ahora ese volumen, de 0 a 100. */
data class StreamLevel(val def: StreamDef, val percent: Int)

object VolumeLogic {
    /**
     * Los volúmenes del panel, en orden. Números de AudioManager copiados para no depender de Android en los tests:
     * llamada 0, tono 2, alarma 4, notificaciones 5. El del asistente (Gemini) no está: Android no deja
     * que otras apps lo cambien, así que el panel lleva un botón a los ajustes de sonido del sistema.
     */
    val STREAMS = listOf(
        StreamDef(0, "Llamadas", StreamIcon.CALL),
        StreamDef(2, "Tono", StreamIcon.RING),
        StreamDef(5, "Notificaciones", StreamIcon.NOTIFICATION),
        StreamDef(4, "Alarma", StreamIcon.ALARM),
    )

    /** Subir el tono o las notificaciones con el móvil en vibración o silencio lo pone en Sonido. */
    fun wakesSound(stream: Int, percent: Int, ringer: Ringer): Boolean =
        (stream == 2 || stream == 5) && percent > 0 && ringer != Ringer.SOUND

    /**
     * Volumen para un punto del anillo (arco de 270°, de abajo a la izquierda por arriba hasta abajo a la derecha).
     * Sigue el círculo: da igual lo cerca del centro que toques. En el hueco de abajo va al extremo más cercano.
     */
    fun percentOnRing(x: Float, y: Float, width: Float, height: Float): Int {
        val deg = Math.toDegrees(kotlin.math.atan2((y - height / 2).toDouble(), (x - width / 2).toDouble()))
        val rel = ((deg - 135.0) % 360.0 + 360.0) % 360.0
        if (rel > 270.0) return if (rel < 315.0) 100 else 0
        return Math.round(rel / 270.0 * 100.0).toInt()
    }

    /**
     * Android, al poner el móvil en Silencio, enciende el No molestar. Martos lo quita si antes no estaba:
     * devuelve el filtro a dejar como estaba, o null si no hay nada que deshacer (o no hay permiso).
     */
    fun filterToRestore(before: Int, after: Int, granted: Boolean): Int? = if (granted && after != before) before else null

    /** Desde dónde se estira el panel: el borde que toca la barra (x, y de 0 a 1). */
    fun panelOrigin(place: VolumeWindow.Place, left: Boolean): Pair<Float, Float> = when (place) {
        VolumeWindow.Place.SIDE -> (if (left) 0f else 1f) to 0.5f
        VolumeWindow.Place.BOTTOM -> 0.5f to 1f
        VolumeWindow.Place.TOP -> 0.5f to 0f
    }

    /** Paso de volumen (entre el mínimo y el máximo de ese volumen) para un porcentaje. */
    fun index(percent: Int, min: Int, max: Int): Int =
        if (max <= min) min else min + (percent.coerceIn(0, 100) * (max - min) + 50) / 100

    /** +1 subir, -1 bajar, null si la tecla no es nuestra (la gestiona el sistema). */
    fun direction(keyCode: Int, enabled: Boolean): Int? = if (!enabled) null else when (keyCode) {
        KeyEvent.KEYCODE_VOLUME_UP -> 1
        KeyEvent.KEYCODE_VOLUME_DOWN -> -1
        else -> null
    }

    /**
     * true: la tecla es de Martos y Android no la ve (ni su barra). Siempre, también en llamadas o grabando
     * (entonces la barra mueve el volumen de llamada) y con el volumen ya a tope o a cero:
     * si la soltáramos, Android sacaría su barra por detrás.
     */
    fun consumes(keyCode: Int, enabled: Boolean): Boolean = direction(keyCode, enabled) != null

    /**
     * Qué volumen mueven las teclas: en llamada o en modo comunicación (WhatsApp, grabadoras de voz…)
     * el de llamada (0); si no, el de música (3). Números de AudioManager copiados para los tests.
     */
    fun mainStream(mode: Int): Int = if (mode == 2 || mode == 3) 0 else 3

    /** Tamaño de la ventana para lo que se ve (barra y menú) más un margen; null si aún no hay medida. */
    fun fit(contentW: Int, contentH: Int, margin: Int): Pair<Int, Int>? =
        if (contentW <= 0 || contentH <= 0) null else (contentW + 2 * margin) to (contentH + 2 * margin)

    /** Volumen que corresponde a un toque en la barra: arriba (o a la derecha) es 100. */
    fun percentAt(x: Float, y: Float, width: Float, height: Float, vertical: Boolean): Int {
        val f = if (vertical) 1f - y / height.coerceAtLeast(1f) else x / width.coerceAtLeast(1f)
        return Math.round(f.coerceIn(0f, 1f) * 100f)
    }

    /** Igual que [percentAt] pero contando solo la pista: el número o el icono de encima no cuentan. */
    fun percentInTrack(x: Float, y: Float, left: Float, top: Float, width: Float, height: Float, vertical: Boolean): Int =
        percentAt(x - left, y - top, width, height, vertical)

    /** El cambio de modo lo acaba de hacer la propia barra (que ya lo enseña): la isla no lo repite. */
    fun isOwnRingerEcho(nowMs: Long, ownChangeMs: Long): Boolean = ownChangeMs > 0 && nowMs - ownChangeMs in 0..1500

    fun percent(level: Int, max: Int): Int = if (max <= 0) 0 else (level * 100 + max / 2) / max

    /** Ventanas con margen de sobra: ni la barra, ni el menú, ni el rebote se recortan. */
    fun window(s: IslandSettings): VolumeWindow = when (s.volumeStyle) {
        VolumeStyle.ISLAND -> VolumeWindow(VolumeWindow.FULL, 480, VolumeWindow.Place.TOP)
        VolumeStyle.BOTTOM -> VolumeWindow(VolumeWindow.FULL, 440, VolumeWindow.Place.BOTTOM)
        else -> VolumeWindow(400, s.volumeLengthDp + 160, VolumeWindow.Place.SIDE)
    }

    /**
     * Siguiente nivel del volumen (0..max) tras una pulsación, para que de silencio a tope
     * haga falta [presses] pulsaciones. Cada pulsación mueve al menos un paso.
     */
    fun nextIndex(current: Int, max: Int, dir: Int, presses: Int): Int {
        if (max <= 0 || presses <= 0) return current
        val k = Math.round(current.toFloat() * presses / max) + dir
        var next = Math.round(k.toFloat() * max / presses)
        if (dir > 0 && next <= current) next = current + 1
        if (dir < 0 && next >= current) next = current - 1
        return next.coerceIn(0, max)
    }
}

/** Cuándo cambió la barra de volumen el modo por última vez (para que la isla no salte con el mismo aviso). */
object RingerEcho {
    @Volatile var lastOwnChangeMs: Long = 0
}
