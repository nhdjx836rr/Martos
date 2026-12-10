package com.martos.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.provider.MediaStore
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.martos.settings.HomeIconShape
import com.martos.settings.HomeIconStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Las apps instaladas para el inicio, con la API oficial de launchers (LauncherApps):
 * lista, iconos con la forma elegida, avisos al instalar o desinstalar, y abrir cada app.
 */
class LauncherRepository(context: Context) {
    private val ctx = context.applicationContext
    private val la = ctx.getSystemService(LauncherApps::class.java)
    private val user: UserHandle = Process.myUserHandle()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    private val infos = ConcurrentHashMap<String, LauncherActivityInfo>()
    private val icons = ConcurrentHashMap<String, ImageBitmap>()

    private val changes = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = reload(packageName)
        override fun onPackageAdded(packageName: String, user: UserHandle) = reload(packageName)
        override fun onPackageChanged(packageName: String, user: UserHandle) = reload(packageName)
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload(null)
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload(null)
    }

    fun start() {
        runCatching { la.registerCallback(changes) }
        reload(null)
    }

    fun stop() {
        runCatching { la.unregisterCallback(changes) }
    }

    private fun reload(changedPkg: String?) {
        // Un icono que cambia (actualización de la app) se vuelve a pintar.
        if (changedPkg != null) icons.keys.removeAll { it.startsWith("$changedPkg/") }
        scope.launch {
            val list = withContext(Dispatchers.IO) {
                runCatching { la.getActivityList(null, user) }.getOrDefault(emptyList()).map { info ->
                    val key = info.componentName.flattenToShortString()
                    infos[key] = info
                    AppEntry(key, info.label?.toString().orEmpty().ifBlank { info.componentName.packageName }, info.componentName.packageName, info.applicationInfo?.category ?: -1)
                }
            }
            infos.keys.retainAll(list.map { it.key }.toSet())
            _apps.value = AppSearch.sorted(list)
        }
    }

    /** Icono ya recortado con la forma y el estilo elegidos. Pesado: llamar fuera del hilo principal. */
    private fun cacheKey(key: String, shape: HomeIconShape, sizePx: Int, style: HomeIconStyle, accent: Int, bg: Int?) = "$key#${shape.name}#$sizePx#${style.name}#$accent#${bg ?: "-"}"

    /** El icono si ya está pintado (sin esperar). */
    fun cached(key: String, shape: HomeIconShape, sizePx: Int, style: HomeIconStyle, accent: Int, bg: Int? = null): ImageBitmap? = icons[cacheKey(key, shape, sizePx, style, accent, bg)]

    /** [bg]: color propio de la app (fondo del icono, o su tinte si va tintado); null = el de siempre. */
    fun icon(key: String, shape: HomeIconShape, sizePx: Int, style: HomeIconStyle = HomeIconStyle.ORIGINAL, accent: Int = 0, bg: Int? = null): ImageBitmap? {
        val cacheKey = cacheKey(key, shape, sizePx, style, accent, bg)
        icons[cacheKey]?.let { return it }
        val info = infos[key] ?: return null
        val d = runCatching { info.getIcon(ctx.resources.displayMetrics.densityDpi) }.getOrNull() ?: return null
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val full = RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())
        val corner = sizePx * if (shape == HomeIconShape.SQUARE) 0.16f else 0.3f
        val path = Path().apply {
            if (shape == HomeIconShape.CIRCLE) addOval(full, Path.Direction.CW)
            else addRoundRect(full, corner, corner, Path.Direction.CW)
        }
        val tint = if (style == HomeIconStyle.THEMED && bg != null) bg else accent
        val extra = (sizePx * 0.25f).toInt()
        val big = Rect(-extra, -extra, sizePx + extra, sizePx + extra)
        val mono = if (style == HomeIconStyle.THEMED && android.os.Build.VERSION.SDK_INT >= 33) (d as? AdaptiveIconDrawable)?.monochrome else null
        when {
            mono != null -> {
                // Icono temático: el dibujo de la app en tu color sobre un fondo oscuro.
                if (shape != HomeIconShape.ORIGINAL) c.clipPath(path) else c.clipPath(Path().apply { addRoundRect(full, sizePx * 0.3f, sizePx * 0.3f, Path.Direction.CW) })
                c.drawColor(blend(tint, 0xFF15141B.toInt(), 0.82f))
                mono.bounds = big
                mono.setTint(blend(tint, 0xFFFFFFFF.toInt(), 0.25f))
                mono.draw(c)
            }
            d is AdaptiveIconDrawable && shape != HomeIconShape.ORIGINAL -> {
                // Las capas adaptativas miden 108 y se ven 72: se agrandan para llenar la forma.
                c.clipPath(path)
                if (bg != null && style != HomeIconStyle.THEMED) c.drawColor(bg)
                else d.background?.let { it.bounds = big; it.draw(c) }
                d.foreground?.let { it.bounds = big; it.draw(c) }
            }
            d !is AdaptiveIconDrawable && shape != HomeIconShape.ORIGINAL -> {
                // Icono antiguo: dentro de una forma blanca, para que todos midan lo mismo.
                c.clipPath(path)
                c.drawColor(if (style == HomeIconStyle.THEMED) blend(tint, 0xFF15141B.toInt(), 0.82f) else bg ?: 0xFFFFFFFF.toInt())
                val m = (sizePx * 0.17f).toInt()
                d.setBounds(m, m, sizePx - m, sizePx - m)
                d.draw(c)
            }
            else -> {
                d.setBounds(0, 0, sizePx, sizePx)
                d.draw(c)
            }
        }
        val out = if (style == HomeIconStyle.MONO) {
            val g = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val p = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0f) })
            }
            Canvas(g).drawBitmap(bmp, 0f, 0f, p)
            bmp.recycle()
            g
        } else bmp
        return out.asImageBitmap().also { icons[cacheKey] = it }
    }

    private fun blend(a: Int, b: Int, t: Float): Int {
        fun ch(x: Int, s: Int) = (x shr s) and 0xFF
        fun mix(s: Int) = (ch(a, s) * (1 - t) + ch(b, s) * t).toInt()
        return (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    /** Pinta de antemano los iconos para que al abrir el cajón ya estén listos. */
    suspend fun warm(keys: List<String>, shape: HomeIconShape, sizePx: Int, style: HomeIconStyle, accent: Int, looks: Map<String, IconLook> = emptyMap()) = withContext(Dispatchers.Default) {
        keys.forEach { k ->
            val l = looks[k]
            runCatching { icon(k, l?.shape ?: shape, sizePx, l?.style ?: style, accent, l?.color?.toInt()) }
        }
    }

    /**
     * Abre la app: crece desde el icono tocado ([from], en píxeles de la ventana del inicio,
     * que ocupa toda la pantalla; [root] es su vista raíz).
     */
    fun launch(key: String, from: Rect?, root: android.view.View?) {
        val cn = ComponentName.unflattenFromString(key) ?: return
        runCatching {
            val opts = if (from != null && root != null)
                android.app.ActivityOptions.makeScaleUpAnimation(root, from.left, from.top, from.width(), from.height()).toBundle()
            else null
            la.startMainActivity(cn, user, from, opts)
        }
    }

    fun openInfo(key: String) {
        val cn = ComponentName.unflattenFromString(key) ?: return
        runCatching { la.startAppDetailsActivity(cn, user, null, null) }
    }

    fun uninstall(pkg: String) {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Teléfono, mensajes, cámara y navegador del sistema, como claves de apps instaladas. */
    fun defaultDock(): List<String> {
        val pm = ctx.packageManager
        val all = _apps.value
        fun pkgOf(i: Intent): String? = runCatching { pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName }.getOrNull()
            ?.takeIf { it != "android" }
        fun keyFor(pkg: String?): String? = pkg?.let { p -> all.firstOrNull { it.pkg == p }?.key }
        return DefaultDock.pick(
            listOf(
                keyFor(pkgOf(Intent(Intent.ACTION_DIAL))),
                keyFor(pkgOf(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING))),
                keyFor(pkgOf(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))),
                keyFor(pkgOf(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")))),
            ),
        )
    }
}
