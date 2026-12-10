package com.martos.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * El fondo que ve el cristal líquido. [photo]: la foto elegida en Martos (se pinta de fondo del inicio);
 * null si se usa el fondo del móvil. [soft]: el fondo pequeño y desenfocado que se muestrea detrás de cada cristal.
 */
class Backdrop(val photo: ImageBitmap?, val soft: ImageBitmap, val screenW: Int, val screenH: Int)

object BackdropRepo {
    private val _state = MutableStateFlow<Backdrop?>(null)
    val state: StateFlow<Backdrop?> = _state

    private fun file(ctx: Context) = File(ctx.filesDir, "fondo.jpg")
    fun hasPhoto(ctx: Context) = file(ctx).exists()

    /** Carga el fondo: la foto de Martos si la hay; si no, el del móvil si Android deja leerlo. */
    suspend fun load(ctx: Context, w: Int, h: Int) = withContext(Dispatchers.IO) {
        val f = file(ctx)
        val own = f.exists()
        val src: Bitmap? = if (own) decode(f, w) else runCatching {
            // En muchos móviles Android no deja leer el fondo: entonces el cristal es esmerilado sin más.
            (android.app.WallpaperManager.getInstance(ctx).drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
        }.getOrNull()
        if (src == null) { _state.value = null; return@withContext }
        val screen = centerCrop(src, min(w, 1080), (min(w, 1080).toFloat() * h / w).roundToInt())
        val small = Bitmap.createScaledBitmap(screen, max(1, screen.width / 5), max(1, screen.height / 5), true)
        blur(small, 4)
        _state.value = Backdrop(if (own) screen.asImageBitmap() else null, small.asImageBitmap(), w, h)
    }

    /** Copia la foto elegida (selector de fotos, sin permisos) y la pone de fondo. */
    suspend fun setPhoto(ctx: Context, uri: Uri, w: Int, h: Int) {
        withContext(Dispatchers.IO) {
            runCatching { ctx.contentResolver.openInputStream(uri)?.use { i -> file(ctx).outputStream().use { o -> i.copyTo(o) } } }
        }
        load(ctx, w, h)
    }

    suspend fun clearPhoto(ctx: Context, w: Int, h: Int) {
        withContext(Dispatchers.IO) { file(ctx).delete() }
        load(ctx, w, h)
    }

    private fun decode(f: File, targetW: Int): Bitmap? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        var sample = 1
        while (o.outWidth / (sample * 2) >= targetW) sample *= 2
        BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()

    private fun centerCrop(src: Bitmap, w: Int, h: Int): Bitmap {
        val k = max(w.toFloat() / src.width, h.toFloat() / src.height)
        val sw = (w / k).roundToInt().coerceIn(1, src.width)
        val sh = (h / k).roundToInt().coerceIn(1, src.height)
        val cut = Bitmap.createBitmap(src, (src.width - sw) / 2, (src.height - sh) / 2, sw, sh)
        return Bitmap.createScaledBitmap(cut, w, h, true)
    }

    /** Desenfoque de caja en dos pasadas (rápido: la imagen ya es pequeña). */
    private fun blur(b: Bitmap, r: Int) {
        val w = b.width
        val h = b.height
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        fun pass(src: IntArray, dst: IntArray, horizontal: Boolean) {
            val len = if (horizontal) w else h
            val lines = if (horizontal) h else w
            for (line in 0 until lines) {
                var ra = 0; var gs = 0; var bs = 0
                fun at(i: Int) = src[if (horizontal) line * w + i.coerceIn(0, len - 1) else i.coerceIn(0, len - 1) * w + line]
                for (i in -r..r) { val c = at(i); ra += (c shr 16) and 255; gs += (c shr 8) and 255; bs += c and 255 }
                val n = 2 * r + 1
                for (i in 0 until len) {
                    dst[if (horizontal) line * w + i else i * w + line] = (0xFF shl 24) or ((ra / n) shl 16) or ((gs / n) shl 8) or (bs / n)
                    val add = at(i + r + 1); val sub = at(i - r)
                    ra += ((add shr 16) and 255) - ((sub shr 16) and 255)
                    gs += ((add shr 8) and 255) - ((sub shr 8) and 255)
                    bs += (add and 255) - (sub and 255)
                }
            }
        }
        repeat(2) { pass(px, tmp, true); pass(tmp, px, false) }
        b.setPixels(px, 0, w, 0, 0, w, h)
    }
}

/**
 * Lente de cristal líquido (AGSL, Android 13+): muestrea el fondo desenfocado que hay justo detrás,
 * lo dobla hacia dentro en los bordes (como una lente gruesa), separa un pelín los colores en el canto
 * y le pone un brillo de luz arriba a la izquierda.
 */
private const val GLASS_AGSL = """
uniform shader img;
uniform float2 size;
uniform float2 origin;
uniform float scale;
uniform float radius;
uniform float depth;
uniform float veil;
uniform float dark;
half4 main(float2 p) {
    float2 h = size * 0.5;
    float2 q = abs(p - h) - (h - float2(radius));
    float d = length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - radius;
    float e = clamp(1.0 + d / depth, 0.0, 1.0);
    float2 sg = float2(p.x < h.x ? -1.0 : 1.0, p.y < h.y ? -1.0 : 1.0);
    float2 n = float2(0.0, sg.y);
    if (q.x > 0.0 && q.y > 0.0) { n = normalize(q + float2(0.0001)) * sg; }
    else if (q.x > q.y) { n = float2(sg.x, 0.0); }
    float bend = e * e * depth * 0.85;
    float2 s = (origin + p - n * bend) * scale;
    float2 ca = n * e * 2.0 * scale;
    float3 c = float3(img.eval(s - ca).r, img.eval(s).g, img.eval(s + ca).b);
    float l = dot(c, float3(0.299, 0.587, 0.114));
    c = mix(float3(l), c, 1.3);
    c = mix(c, float3(1.0), veil);
    c = mix(c, float3(0.0), dark);
    float light = pow(e, 4.0) * (0.5 + 0.5 * dot(n, normalize(float2(-0.5, -0.85))));
    c += float3(light * 0.5);
    return half4(half3(clamp(c, 0.0, 1.0)), 1.0);
}
"""

/** El canto de luz del cristal: más brillante arriba a la izquierda, como si le diera el sol. */
private val Rim = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.22f)))

/**
 * Cristal líquido de verdad: refleja y dobla el fondo que tiene detrás y cambia al moverse.
 * Sin fondo legible (o en Android 12), cristal esmerilado con el mismo canto de luz.
 * [dark] lo oscurece (hojas y cajón, para que se lea bien lo de encima).
 */
fun Modifier.liquidGlass(corner: Dp, dark: Float = 0f): Modifier = composed {
    val backdrop by BackdropRepo.state.collectAsState()
    val pos = remember { mutableStateOf(Offset.Zero) }
    val shape = RoundedCornerShape(corner)
    val b = backdrop
    val shader = remember(b) {
        if (b == null || Build.VERSION.SDK_INT < 33) null
        else runCatching {
            android.graphics.RuntimeShader(GLASS_AGSL).apply {
                setInputShader("img", BitmapShader(b.soft.asAndroidBitmap(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
            }
        }.getOrNull()
    }
    val brush = remember(shader) { shader?.let { ShaderBrush(it) } }
    val base = this.onGloballyPositioned { pos.value = it.positionInRoot() }.clip(shape)
    when {
        b != null && shader != null && brush != null && Build.VERSION.SDK_INT >= 33 -> base.drawBehind {
            val o = pos.value
            shader.setFloatUniform("size", size.width, size.height)
            shader.setFloatUniform("origin", o.x, o.y)
            shader.setFloatUniform("scale", b.soft.width / b.screenW.toFloat())
            shader.setFloatUniform("radius", min(corner.toPx(), size.minDimension / 2))
            shader.setFloatUniform("depth", min(size.minDimension * 0.45f, 20.dp.toPx()))
            shader.setFloatUniform("veil", 0.1f)
            shader.setFloatUniform("dark", dark)
            drawRect(brush)
        }
        b != null -> base.drawBehind {
            // Android 12: el trozo de fondo desenfocado de detrás, sin lente.
            val k = b.soft.width / b.screenW.toFloat()
            val o = pos.value
            drawImage(
                b.soft,
                srcOffset = IntOffset((o.x * k).roundToInt().coerceAtLeast(0), (o.y * k).roundToInt().coerceAtLeast(0)),
                srcSize = IntSize((size.width * k).roundToInt().coerceAtLeast(1), (size.height * k).roundToInt().coerceAtLeast(1)),
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
            )
            drawRect(Color.White.copy(alpha = 0.1f))
            if (dark > 0f) drawRect(Color.Black.copy(alpha = dark))
        }
        else -> base.background(if (dark > 0f) Color.Black.copy(alpha = 0.35f + 0.4f * dark) else Color.White.copy(alpha = 0.16f))
    }.border(0.8.dp, Rim, shape)
}
