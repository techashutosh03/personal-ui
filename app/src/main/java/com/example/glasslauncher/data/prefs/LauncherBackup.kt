package com.example.glasslauncher.data.prefs

import org.json.JSONArray
import org.json.JSONObject

/**
 * Versioned JSON serializer for all launcher preferences and home layout (apps + folders).
 * Uses Android's built-in org.json so zero extra dependencies or storage permissions are needed.
 */
object LauncherBackup {
    private const val VERSION = 1

    fun exportJson(
        themePrefs: ThemePrefs,
        gesturePrefs: GesturePrefs,
        launcherPrefs: LauncherPrefs,
        pins: DockPins,
        layout: HomeLayout,
    ): String {
        val root = JSONObject()
        root.put("version", VERSION)
        root.put("theme", themePrefs.mode.name)
        root.put("swipeDown", gesturePrefs.swipeDown.name)
        root.put("gridPreset", launcherPrefs.gridPreset.name)
        root.put("iconShape", launcherPrefs.iconShape.name)
        root.put("iconPack", launcherPrefs.iconPackPackage.orEmpty())

        root.put("hiddenKeys", JSONArray(launcherPrefs.hiddenKeys.sorted()))
        root.put("dockKeys", JSONArray(pins.currentKeys()))

        val itemsArr = JSONArray()
        for (item in layout.items) {
            when (item) {
                is HomeApp -> itemsArr.put(
                    JSONObject()
                        .put("type", "app")
                        .put("key", item.appKey)
                        .put("page", item.page)
                        .put("col", item.col)
                        .put("row", item.row),
                )
                is HomeFolder -> itemsArr.put(
                    JSONObject()
                        .put("type", "folder")
                        .put("id", item.folderId)
                        .put("title", item.title)
                        .put("keys", JSONArray(item.appKeys))
                        .put("page", item.page)
                        .put("col", item.col)
                        .put("row", item.row),
                )
                is HomeWidget -> Unit // Android widgetIds are host-instance specific
            }
        }
        root.put("homeItems", itemsArr)
        return root.toString(2)
    }

    fun importJson(
        raw: String,
        themePrefs: ThemePrefs,
        gesturePrefs: GesturePrefs,
        launcherPrefs: LauncherPrefs,
        pins: DockPins,
        layout: HomeLayout,
    ): Result<Int> = runCatching {
        val root = JSONObject(raw)

        root.optString("theme").takeIf { it.isNotBlank() }?.let {
            runCatching { GlassTheme.valueOf(it) }.getOrNull()?.let(themePrefs::select)
        }
        root.optString("swipeDown").takeIf { it.isNotBlank() }?.let {
            runCatching { SwipeDownAction.valueOf(it) }.getOrNull()?.let(gesturePrefs::selectSwipeDown)
        }

        val grid = root.optString("gridPreset").let {
            runCatching { GridPreset.valueOf(it) }.getOrNull()
        } ?: launcherPrefs.gridPreset
        val shape = root.optString("iconShape").let {
            runCatching { IconShapeOption.valueOf(it) }.getOrNull()
        } ?: launcherPrefs.iconShape
        val pack = root.optString("iconPack").takeIf { it.isNotBlank() }

        val hidden = buildSet {
            val arr = root.optJSONArray("hiddenKeys")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }
        launcherPrefs.restoreAll(grid, shape, pack, hidden)
        layout.setGrid(grid.cols, grid.rows)

        root.optJSONArray("dockKeys")?.let { arr ->
            val keys = buildList {
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                }
            }
            pins.restoreKeys(keys)
        }

        val restoredItems = buildList<HomeItem> {
            val arr = root.optJSONArray("homeItems") ?: return@buildList
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val page = obj.optInt("page", 0).coerceAtLeast(0)
                val col = obj.optInt("col", 0).coerceAtLeast(0)
                val row = obj.optInt("row", 0).coerceAtLeast(0)
                when (obj.optString("type")) {
                    "app" -> {
                        val key = obj.optString("key")
                        if (key.isNotBlank()) add(HomeApp(key, page, col, row))
                    }
                    "folder" -> {
                        val id = obj.optString("id").ifBlank { "f$i" }
                        val title = obj.optString("title").ifBlank { "Folder" }
                        val keysArr = obj.optJSONArray("keys")
                        val keys = buildList {
                            if (keysArr != null) {
                                for (j in 0 until keysArr.length()) {
                                    keysArr.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                                }
                            }
                        }
                        if (keys.isNotEmpty()) add(HomeFolder(id, title, keys, page, col, row))
                    }
                }
            }
        }
        if (restoredItems.isNotEmpty()) {
            layout.restoreNonWidgetItems(restoredItems)
        }
        restoredItems.size
    }
}
