package com.martos.island.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.martos.island.model.ActionIcon
import com.martos.island.model.Kind
import com.martos.island.model.SystemType

/** Iconos modernos de línea redondeada (24×24), los mismos de la maqueta. */
object IslandIcons {
    private fun stroke(name: String, vararg paths: String, width: Float = 2.2f) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        paths.forEach {
            addPath(
                PathParser().parsePathString(it).toNodes(),
                stroke = SolidColor(Color.White), strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

    private fun fill(name: String, vararg paths: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        paths.forEach { addPath(PathParser().parsePathString(it).toNodes(), fill = SolidColor(Color.White)) }
    }.build()

    private const val PHONE = "M6.6 10.8a15.1 15.1 0 0 0 6.6 6.6l2.2-2.2a1 1 0 0 1 1-.25 11.4 11.4 0 0 0 3.6.57 1 1 0 0 1 1 1V20a1 1 0 0 1-1 1A17 17 0 0 1 3 4a1 1 0 0 1 1-1h3.5a1 1 0 0 1 1 1c0 1.25.2 2.45.57 3.6a1 1 0 0 1-.25 1z"

    val Music = stroke("music", "M9 18V5l12-2v13", "M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0z", "M21 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z")
    val Bolt = fill("bolt", "M13 2 4 14h7l-1 8 9-12h-7z")
    val Timer = stroke("timer", "M12 21a8 8 0 1 0 0-16 8 8 0 0 0 0 16z", "M12 9v4l2.5 2", "M9 2h6")
    val Phone = fill("phone", PHONE)
    val Message = stroke("message", "M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z")
    val Turn = stroke("turn", "M6 21v-7a4 4 0 0 1 4-4h9", "M15 6l4 4-4 4", width = 2.6f)
    val Alarm = stroke("alarm", "M12 21a8 8 0 1 0 0-16 8 8 0 0 0 0 16z", "M12 9v4l2 2", "M5 3 2 6", "M22 6l-3-3")
    val Download = stroke("download", "M12 3v12", "M7 10l5 5 5-5", "M5 21h14")
    val Record = fill("record", "M12 7a5 5 0 1 1 0 10 5 5 0 0 1 0-10z")
    val Flashlight = stroke("flash", "M8 2h8l-1 6H9z", "M9 8h6v12a2 2 0 0 1-2 2h-2a2 2 0 0 1-2-2z", "M12 13v2")
    val Silent = stroke("silent", "M13.7 21a2 2 0 0 1-3.4 0", "M18 8a6 6 0 0 0-9.3-5", "M6 8c0 7-3 9-3 9h14", "M2 2l20 20")
    /** Versiones gorditas para la barra de arriba. */
    val SilentBold = stroke("silent_b", "M13.7 21a2 2 0 0 1-3.4 0", "M18 8a6 6 0 0 0-9.3-5", "M6 8c0 7-3 9-3 9h14", "M2 2l20 20", width = 3.2f)
    val VibrateBold = stroke("vibrate_b", "M8 4h8v16H8z", "M4 8v8", "M20 8v8", width = 3.2f)
    val Vibrate = stroke("vibrate", "M8 4h8v16H8z", "M4 8v8", "M20 8v8")
    val Headphones = stroke("headphones", "M3 18v-6a9 9 0 0 1 18 0v6", "M21 19a2 2 0 0 1-2 2h-1v-6h3z", "M3 19a2 2 0 0 0 2 2h1v-6H3z")

    // Iconos de música redondeados y gruesos.
    val Play = fill("play", "M7 5.4v13.2a1.6 1.6 0 0 0 2.4 1.4l10.6-6.6a1.6 1.6 0 0 0 0-2.8L9.4 4A1.6 1.6 0 0 0 7 5.4z")
    val Pause = fill(
        "pause",
        "M6.8 4h2.9A1.8 1.8 0 0 1 11.5 5.8v12.4a1.8 1.8 0 0 1-1.8 1.8H6.8A1.8 1.8 0 0 1 5 18.2V5.8A1.8 1.8 0 0 1 6.8 4z",
        "M14.3 4h2.9A1.8 1.8 0 0 1 19 5.8v12.4a1.8 1.8 0 0 1-1.8 1.8h-2.9a1.8 1.8 0 0 1-1.8-1.8V5.8A1.8 1.8 0 0 1 14.3 4z",
    )
    val Next = fill(
        "next",
        "M2.5 7.3v9.4a1.3 1.3 0 0 0 2 1.1l6.9-4.7a1.3 1.3 0 0 0 0-2.2L4.5 6.2a1.3 1.3 0 0 0-2 1.1z",
        "M11.8 7.3v9.4a1.3 1.3 0 0 0 2 1.1l6.9-4.7a1.3 1.3 0 0 0 0-2.2l-6.9-4.7a1.3 1.3 0 0 0-2 1.1z",
    )
    val Prev = fill(
        "prev",
        "M21.5 7.3v9.4a1.3 1.3 0 0 1-2 1.1l-6.9-4.7a1.3 1.3 0 0 1 0-2.2l6.9-4.7a1.3 1.3 0 0 1 2 1.1z",
        "M12.2 7.3v9.4a1.3 1.3 0 0 1-2 1.1l-6.9-4.7a1.3 1.3 0 0 1 0-2.2l6.9-4.7a1.3 1.3 0 0 1 2 1.1z",
    )
    val Reset = stroke("reset", "M3 12a9 9 0 1 0 3-6.7L3 8", "M3 3v5h5")
    val Close = stroke("close", "M6 6l12 12", "M18 6 6 18", width = 2.6f)
    val Snooze = stroke("snooze", "M4 4h6l-6 8h6", "M14 12h6l-6 8h6")
    val Open = stroke("open", "M7 17 17 7", "M8 7h9v9")

    fun forKind(kind: Kind): ImageVector = when (kind) {
        Kind.CALL -> Phone; Kind.ALARM -> Alarm; Kind.TIMER -> Timer; Kind.NAVIGATION -> Turn
        Kind.MEDIA -> Music; Kind.CHARGING -> Bolt; Kind.DOWNLOAD -> Download; Kind.RECORDING -> Record
        Kind.NOTIFICATION -> Message; Kind.SYSTEM -> Flashlight
    }

    fun forSystem(type: SystemType): ImageVector = when (type) {
        SystemType.FLASHLIGHT -> Flashlight; SystemType.SILENT -> Silent
        SystemType.VIBRATE -> Vibrate; SystemType.HEADPHONES -> Headphones
    }

    fun forAction(icon: ActionIcon): ImageVector = when (icon) {
        ActionIcon.PLAY -> Play; ActionIcon.PAUSE -> Pause; ActionIcon.PREV -> Prev; ActionIcon.NEXT -> Next
        ActionIcon.ANSWER -> Phone; ActionIcon.HANG_UP -> Phone; ActionIcon.SNOOZE -> Snooze; ActionIcon.DISMISS -> Close
        ActionIcon.START -> Play; ActionIcon.STOP -> Pause; ActionIcon.RESET -> Reset; ActionIcon.OPEN -> Open
    }
}

/** Color de acento de cada tipo, como en la maqueta. */
fun Kind.tint(): Color = when (this) {
    Kind.CALL -> Color(0xFF34C759); Kind.ALARM -> Color(0xFFFFB366); Kind.TIMER -> Color(0xFFFFB366)
    Kind.NAVIGATION -> Color(0xFF6EA8FF); Kind.MEDIA -> Color(0xFFA99CFF); Kind.CHARGING -> Color(0xFF4ADE80)
    Kind.DOWNLOAD -> Color(0xFF6EA8FF); Kind.RECORDING -> Color(0xFFFF5A5F); Kind.NOTIFICATION -> Color(0xFF6EE7A8)
    Kind.SYSTEM -> Color(0xFFE6E6EA)
}
