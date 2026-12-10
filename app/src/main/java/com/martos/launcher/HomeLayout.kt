package com.martos.launcher

/** Widgets propios de Martos. Tamaño en celdas de la cuadrícula: mínimo, máximo y de primeras. */
enum class WidgetKind(val label: String, val minCols: Int, val minRows: Int, val maxRows: Int, val defCols: Int, val defRows: Int) {
    CLOCK("Reloj", 2, 1, 3, 4, 2),
    WEATHER("Tiempo", 2, 2, 3, 2, 2),
    SCREEN_TIME("Tiempo de pantalla", 2, 2, 3, 2, 2),
    BATTERY("Batería", 2, 1, 2, 2, 2),
    MUSIC("Música", 2, 2, 2, 4, 2),
    CALENDAR("Calendario", 2, 2, 3, 2, 2),
}

/** Lo que hay en el inicio, en orden: apps y widgets. */
sealed interface HomeItem {
    val id: String

    data class App(val key: String) : HomeItem {
        override val id get() = "a:$key"
    }

    data class Widget(val wid: String, val kind: WidgetKind, val cols: Int, val rows: Int) : HomeItem {
        override val id get() = "w:$wid"
    }

    /** Carpeta: pequeña (1×1, como un icono) o grande (2×2, con las apps a la vista). */
    data class Folder(val fid: String, val name: String, val apps: List<String>, val big: Boolean) : HomeItem {
        override val id get() = "f:$fid"
    }
}

/** El inicio guardado como texto: una línea por cosa. */
object HomeLayout {
    fun encode(items: List<HomeItem>): String = items.joinToString("\n") {
        when (it) {
            is HomeItem.App -> "a\t${it.key}"
            is HomeItem.Widget -> "w\t${it.wid}\t${it.kind.name}\t${it.cols}\t${it.rows}"
            is HomeItem.Folder -> "f\t${it.fid}\t${if (it.big) 1 else 0}\t${clean(it.name)}\t${it.apps.joinToString(",")}"
        }
    }

    fun decode(s: String?): List<HomeItem> = s.orEmpty().split("\n").mapNotNull { line ->
        val p = line.split("\t")
        when (p.firstOrNull()) {
            "a" -> p.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { HomeItem.App(it) }
            "w" -> {
                val kind = WidgetKind.entries.firstOrNull { it.name == p.getOrNull(2) }
                val c = p.getOrNull(3)?.toIntOrNull()
                val r = p.getOrNull(4)?.toIntOrNull()
                if (kind == null || c == null || r == null || p[1].isBlank()) null else HomeItem.Widget(p[1], kind, c, r)
            }
            "f" -> {
                val fid = p.getOrNull(1)?.takeIf { it.isNotBlank() }
                val apps = p.getOrNull(4).orEmpty().split(",").filter { it.isNotBlank() }
                if (fid == null || apps.isEmpty()) null else HomeItem.Folder(fid, p.getOrNull(3).orEmpty(), apps, p.getOrNull(2) == "1")
            }
            else -> null
        }
    }

    private fun clean(name: String) = name.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')
}

/** Carpetas: soltar una app encima de otra (o de una carpeta) y sacarlas. */
object HomeFolders {
    /** Suelta la app [key] sobre [targetId]: crea carpeta con las dos (en el sitio de la de abajo) o la mete en la carpeta. */
    fun drop(items: List<HomeItem>, key: String, targetId: String, newId: String): List<HomeItem> {
        val target = items.firstOrNull { it.id == targetId } ?: return items
        val rest = items.filter { !(it is HomeItem.App && it.key == key) }
        return when (target) {
            is HomeItem.App -> if (target.key == key) items else rest.map {
                if (it.id == targetId) HomeItem.Folder(newId, "", listOf(target.key, key), false) else it
            }
            is HomeItem.Folder -> rest.map { if (it is HomeItem.Folder && it.id == targetId && key !in it.apps) it.copy(apps = it.apps + key) else it }
            is HomeItem.Widget -> items
        }
    }

    /** Saca [key] de la carpeta [fid]; si solo queda una app, la carpeta vuelve a ser esa app. */
    fun takeOut(items: List<HomeItem>, fid: String, key: String): List<HomeItem> = items.map {
        if (it !is HomeItem.Folder || it.fid != fid) it
        else {
            val left = it.apps - key
            if (left.size == 1) HomeItem.App(left.single()) else it.copy(apps = left)
        }
    }

    /** Todas las apps que hay en el inicio, también las de dentro de carpetas. */
    fun allApps(items: List<HomeItem>): Set<String> = items.flatMap {
        when (it) {
            is HomeItem.App -> listOf(it.key)
            is HomeItem.Folder -> it.apps
            is HomeItem.Widget -> emptyList()
        }
    }.toSet()
}

/** Dónde cae cada cosa: página, columna y fila, y cuántas celdas ocupa. */
data class Placement(val item: HomeItem, val page: Int, val col: Int, val row: Int, val cols: Int, val rows: Int)

/** Cuadrícula del inicio, como la del iPhone: las apps rellenan los huecos alrededor de los widgets. */
object HomeGrid {
    fun place(items: List<HomeItem>, columns: Int, rowsPerPage: Int): List<Placement> {
        val rowsMax = rowsPerPage.coerceAtLeast(1)
        val out = ArrayList<Placement>(items.size)
        var page = 0
        var used = Array(rowsMax) { BooleanArray(columns) }
        for (item in items) {
            val (w, h) = when (item) {
                is HomeItem.App -> 1 to 1
                is HomeItem.Widget -> item.cols.coerceIn(1, columns) to item.rows.coerceIn(1, rowsMax)
                is HomeItem.Folder -> if (item.big) 2.coerceAtMost(columns) to 2.coerceAtMost(rowsMax) else 1 to 1
            }
            var spot = findSpot(used, w, h, columns, rowsMax)
            if (spot == null) {
                page++
                used = Array(rowsMax) { BooleanArray(columns) }
                spot = findSpot(used, w, h, columns, rowsMax) ?: (0 to 0)
            }
            val (c, r) = spot
            for (y in r until r + h) for (x in c until c + w) used[y][x] = true
            out += Placement(item, page, c, r, w, h)
        }
        return out
    }

    private fun findSpot(used: Array<BooleanArray>, w: Int, h: Int, columns: Int, rows: Int): Pair<Int, Int>? {
        for (r in 0..rows - h) for (c in 0..columns - w) {
            var free = true
            loop@ for (y in r until r + h) for (x in c until c + w) if (used[y][x]) { free = false; break@loop }
            if (free) return c to r
        }
        return null
    }

    fun hit(placements: List<Placement>, page: Int, col: Int, row: Int): Placement? =
        placements.firstOrNull { it.page == page && col in it.col until it.col + it.cols && row in it.row until it.row + it.rows }

    fun move(items: List<HomeItem>, id: String, toIndex: Int): List<HomeItem> {
        val from = items.indexOfFirst { it.id == id }
        if (from < 0) return items
        val m = items.toMutableList()
        val it = m.removeAt(from)
        m.add(toIndex.coerceIn(0, m.size), it)
        return m
    }

    /**
     * Dónde meter lo que se arrastra ([dragId]) al pasar por la celda ([col], [row]) de [page], como índice
     * de la lista sin él (para [put]). Encima de otra cosa ocupa su sitio; en un hueco va detrás de lo último
     * anterior. null = encima de sí mismo, no cambia nada.
     */
    fun dropIndex(items: List<HomeItem>, placements: List<Placement>, dragId: String, page: Int, col: Int, row: Int): Int? {
        val here = hit(placements, page, col, row)
        if (here?.item?.id == dragId) return null
        val reduced = items.filter { it.id != dragId }
        fun ri(id: String) = reduced.indexOfFirst { it.id == id }
        if (here != null) {
            val from = items.indexOfFirst { it.id == dragId }
            val hi = items.indexOfFirst { it.id == here.item.id }
            return if (from in 0 until hi) ri(here.item.id) + 1 else ri(here.item.id)
        }
        val before = placements.filter { it.page == page && it.item.id != dragId && (it.row < row || (it.row == row && it.col < col)) }
        val last = before.maxByOrNull { ri(it.item.id) }
        if (last != null) return ri(last.item.id) + 1
        val firstOnPage = placements.firstOrNull { it.page == page && it.item.id != dragId } ?: return reduced.size
        return ri(firstOnPage.item.id)
    }

    /** Pone [item] en la posición [index]: si ya estaba, lo mueve; si no, lo añade. */
    fun put(items: List<HomeItem>, item: HomeItem, index: Int): List<HomeItem> {
        val m = items.filter { it.id != item.id }.toMutableList()
        m.add(index.coerceIn(0, m.size), item)
        return m
    }

    fun resize(items: List<HomeItem>, id: String, cols: Int, rows: Int, columns: Int): List<HomeItem> = items.map {
        if (it is HomeItem.Widget && it.id == id) it.copy(
            cols = cols.coerceIn(it.kind.minCols, columns.coerceAtLeast(it.kind.minCols)),
            rows = rows.coerceIn(it.kind.minRows, it.kind.maxRows),
        ) else it
    }
}

/** El inicio de primeras: reloj, tiempo, calendario y unas cuantas apps conocidas (nunca vacío). */
object DefaultHome {
    private val KNOWN = listOf(
        "com.android.settings", "com.google.android.apps.photos", "com.sec.android.gallery3d", "com.miui.gallery",
        "com.google.android.apps.maps", "com.google.android.youtube", "com.android.vending", "com.whatsapp",
        "com.instagram.android", "com.zhiliaoapp.musically", "com.spotify.music", "com.google.android.calendar",
        "com.samsung.android.calendar", "com.google.android.deskclock", "com.sec.android.app.clockpackage", "com.google.android.gm",
    )

    fun build(apps: List<AppEntry>, dock: List<String>, pinned: List<String>, columns: Int, max: Int = 8): List<HomeItem> {
        val widgets = listOf(
            HomeItem.Widget("clock", WidgetKind.CLOCK, columns, 2),
            HomeItem.Widget("weather", WidgetKind.WEATHER, 2, 2),
            HomeItem.Widget("calendar", WidgetKind.CALENDAR, 2, 2),
        )
        val keys = if (pinned.isNotEmpty()) PinList.resolve(pinned, apps).map { it.key } else {
            val free = AppSearch.sorted(apps).filter { it.key !in dock }
            val known = KNOWN.mapNotNull { p -> free.firstOrNull { it.pkg == p } }
            (known + free).distinctBy { it.key }.take(max).map { it.key }
        }
        return widgets + keys.map { HomeItem.App(it) }
    }
}

/** Tamaños que se ofrecen para un widget (columnas x filas), según lo que admite y las columnas del inicio. */
fun WidgetKind.sizes(columns: Int): List<Pair<Int, Int>> =
    listOf(2 to 1, 2 to 2, 4 to 2, 4 to 3).filter { (c, r) -> c >= minCols && c <= columns && r in minRows..maxRows }

/**
 * De la pantalla a la cuadrícula y al revés. En el modo edición la cuadrícula se encoge [k] desde
 * abajo (deja sitio a los botones de arriba), y esto lo tiene en cuenta.
 */
data class GridMap(val screenW: Float, val gridTop: Float, val gridH: Float, val sidePad: Float, val k: Float) {
    fun toGrid(x: Float, y: Float): Pair<Float, Float> =
        (screenW / 2 + (x - screenW / 2) / k - sidePad) to (gridH + (y - gridTop - gridH) / k)

    fun toScreen(gx: Float, gy: Float): Pair<Float, Float> =
        (screenW / 2 + (gx + sidePad - screenW / 2) * k) to (gridTop + gridH + (gy - gridH) * k)
}
