package com.example.glasslauncher.data.prefs

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.ceil

const val HOME_COLS = 4
const val HOME_ROWS = 5

private val Context.homeStore by preferencesDataStore("home_layout")
private val KEY_ITEMS = stringPreferencesKey("items")
private val KEY_SEEDED = booleanPreferencesKey("seeded")

@Immutable
data class Cell(val page: Int, val col: Int, val row: Int)

@Immutable
sealed interface HomeItem {
    val id: String
    val page: Int
    val col: Int
    val row: Int
    val spanX: Int
    val spanY: Int
    fun movedTo(page: Int, col: Int, row: Int): HomeItem
}

@Immutable
data class HomeApp(
    val appKey: String,
    override val page: Int,
    override val col: Int,
    override val row: Int,
) : HomeItem {
    override val id: String get() = "a:$appKey"
    override val spanX: Int get() = 1
    override val spanY: Int get() = 1
    override fun movedTo(page: Int, col: Int, row: Int): HomeItem = copy(page = page, col = col, row = row)
}

@Immutable
data class HomeWidget(
    val widgetId: Int,
    override val page: Int,
    override val col: Int,
    override val row: Int,
    override val spanX: Int,
    override val spanY: Int,
) : HomeItem {
    override val id: String get() = "w:$widgetId"
    override fun movedTo(page: Int, col: Int, row: Int): HomeItem = copy(page = page, col = col, row = row)
}

/** Cells a widget needs, using the standard (size + 30) / 70 rule. */
fun widgetSpan(context: Context, widgetId: Int): Pair<Int, Int> {
    val info = AppWidgetManager.getInstance(context).getAppWidgetInfo(widgetId) ?: return 2 to 1
    val d = context.resources.displayMetrics.density
    fun cells(px: Int, max: Int) = ceil((px / d + 30f) / 70f).toInt().coerceIn(1, max)
    return cells(info.minWidth, HOME_COLS) to cells(info.minHeight, HOME_ROWS)
}

class HomeLayout(context: Context, private val scope: CoroutineScope) {
    private val store = context.applicationContext.homeStore

    var items by mutableStateOf<List<HomeItem>>(emptyList()); private set
    var loaded by mutableStateOf(false); private set
    var seeded by mutableStateOf(false); private set

    /** Bumped by MainActivity when Home is pressed while already home. */
    var pageResetTick by mutableIntStateOf(0); private set
    fun resetToFirstPage() { pageResetTick++ }

    val pageCount: Int get() = maxOf(1, (items.maxOfOrNull { it.page } ?: 0) + 1)

    init {
        scope.launch {
            val prefs = store.data.first()
            val decoded = decode(prefs[KEY_ITEMS])
            items = decoded
            seeded = prefs[KEY_SEEDED] == true || decoded.isNotEmpty()
            loaded = true
        }
    }

    fun canPlace(item: HomeItem, page: Int, col: Int, row: Int, within: List<HomeItem> = items): Boolean {
        if (col < 0 || row < 0 || col + item.spanX > HOME_COLS || row + item.spanY > HOME_ROWS) return false
        return within.none { o ->
            o.id != item.id && o.page == page &&
                col < o.col + o.spanX && o.col < col + item.spanX &&
                row < o.row + o.spanY && o.row < row + item.spanY
        }
    }

    /** Free cell closest to a fractional wanted position, or null if the page can't fit [item]. */
    fun nearest(
        item: HomeItem, page: Int, wantCol: Float, wantRow: Float, within: List<HomeItem> = items,
    ): Cell? {
        var best: Cell? = null
        var bestD = Float.MAX_VALUE
        for (r in 0..HOME_ROWS - item.spanY) for (c in 0..HOME_COLS - item.spanX) {
            if (!canPlace(item, page, c, r, within)) continue
            val dx = c - wantCol
            val dy = r - wantRow
            val d = dx * dx + dy * dy
            if (d < bestD) { bestD = d; best = Cell(page, c, r) }
        }
        return best
    }

    private fun firstFree(item: HomeItem, startPage: Int, within: List<HomeItem>): Cell {
        var p = startPage
        while (true) {
            nearest(item, p, 0f, 0f, within)?.let { return it }
            p++
        }
    }

    fun move(id: String, to: Cell) =
        commit(items.map { if (it.id == id) it.movedTo(to.page, to.col, to.row) else it })

    fun canResize(item: HomeWidget, newSpanX: Int, newSpanY: Int): Boolean {
        val sx = newSpanX.coerceIn(1, HOME_COLS)
        val sy = newSpanY.coerceIn(1, HOME_ROWS)
        if (sx != newSpanX || sy != newSpanY) return false
        return canPlace(item.copy(spanX = sx, spanY = sy), item.page, item.col, item.row)
    }

    fun resizeWidget(id: String, newSpanX: Int, newSpanY: Int): Boolean {
        val current = items.firstOrNull { it.id == id } as? HomeWidget ?: return false
        if (newSpanX == current.spanX && newSpanY == current.spanY) return false
        if (!canResize(current, newSpanX, newSpanY)) return false
        val resized = current.copy(spanX = newSpanX, spanY = newSpanY)
        commit(items.map { if (it.id == id) resized else it })
        return true
    }

    fun remove(id: String) = commit(items.filterNot { it.id == id })

    /** Seeds page 0 once for brand-new installs; clearing all items later will not re-seed. */
    fun seedIfNeeded(appKeys: List<String>, maxCount: Int = 16) {
        if (!loaded || seeded || appKeys.isEmpty()) return
        val limit = minOf(appKeys.size, maxCount, HOME_COLS * HOME_ROWS)
        val initial = (0 until limit).map { i ->
            HomeApp(appKeys[i], page = 0, col = i % HOME_COLS, row = i / HOME_COLS)
        }
        seeded = true
        items = initial
        scope.launch {
            store.edit {
                it[KEY_ITEMS] = encode(initial)
                it[KEY_SEEDED] = true
            }
        }
    }

    fun addApp(key: String, startPage: Int) {
        if (!loaded || items.any { it is HomeApp && it.appKey == key }) return
        val probe = HomeApp(key, 0, 0, 0)
        val c = firstFree(probe, startPage, items)
        commit(items + probe.movedTo(c.page, c.col, c.row))
    }

    /**
     * Reconcile with the outside world: drop uninstalled apps and deleted widgets,
     * place widgets the controller knows about but we haven't seen yet.
     */
    fun sync(installed: Set<String>, widgetIds: List<Int>, startPage: Int, spanFor: (Int) -> Pair<Int, Int>) {
        if (!loaded) return
        val ids = widgetIds.toSet()
        var list = items.filter {
            when (it) {
                is HomeApp -> installed.isEmpty() || it.appKey in installed // empty = not loaded yet
                is HomeWidget -> it.widgetId in ids
            }
        }
        val placed = list.filterIsInstance<HomeWidget>().map { it.widgetId }.toSet()
        for (id in widgetIds) {
            if (id in placed) continue
            val (sx, sy) = spanFor(id)
            val probe = HomeWidget(id, 0, 0, 0, sx, sy)
            val c = firstFree(probe, startPage, list)
            list = list + probe.movedTo(c.page, c.col, c.row)
        }
        commit(list)
    }

    /** Remove empty pages and renumber. */
    fun compact() {
        if (!loaded) return
        val remap = items.map { it.page }.distinct().sorted().withIndex().associate { (i, p) -> p to i }
        commit(items.map { it.movedTo(remap.getValue(it.page), it.col, it.row) })
    }

    private fun commit(next: List<HomeItem>) {
        if (!loaded || next == items) return
        seeded = true
        items = next
        scope.launch {
            store.edit {
                it[KEY_ITEMS] = encode(next)
                it[KEY_SEEDED] = true
            }
        }
    }
}

private fun encode(list: List<HomeItem>): String = list.joinToString("\n") {
    when (it) {
        is HomeApp -> "A|${it.appKey}|${it.page}|${it.col}|${it.row}"
        is HomeWidget -> "W|${it.widgetId}|${it.page}|${it.col}|${it.row}|${it.spanX}|${it.spanY}"
    }
}

private fun decode(raw: String?): List<HomeItem> = raw.orEmpty().lineSequence().mapNotNull { line ->
    runCatching {
        val p = line.split('|')
        when (p[0]) {
            "A" -> HomeApp(p[1], p[2].toInt(), p[3].toInt(), p[4].toInt())
            "W" -> HomeWidget(p[1].toInt(), p[2].toInt(), p[3].toInt(), p[4].toInt(), p[5].toInt(), p[6].toInt())
            else -> null
        }
    }.getOrNull()
}.toList()
