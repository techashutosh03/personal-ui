package com.example.glasslauncher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.core.graphics.drawable.toBitmap
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

@Immutable
data class IconPackInfo(
    val packageName: String,
    val label: String,
)

/**
 * Discovers standard ADW / Nova / Go third-party icon packs and parses their appfilter.xml
 * off the main thread with an in-memory LruCache. Zero runtime permissions needed.
 */
class IconPackLoader(private val context: Context) {

    private val pm = context.packageManager
    private var loadedPackage: String? = null
    private var packRes: Resources? = null
    private var componentMap: Map<String, String> = emptyMap()
    private val bitmapCache = LruCache<String, Bitmap>(256)

    fun listInstalledPacks(): List<IconPackInfo> {
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.gau.go.launcherex.theme",
        )
        val seen = LinkedHashMap<String, IconPackInfo>()
        for (action in actions) {
            val resolved = runCatching {
                pm.queryIntentActivities(Intent(action), 0)
            }.getOrDefault(emptyList())
            for (ri in resolved) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg !in seen) {
                    val label = runCatching { ri.loadLabel(pm).toString() }.getOrDefault(pkg)
                    seen[pkg] = IconPackInfo(pkg, label)
                }
            }
        }
        return seen.values.sortedBy { it.label.lowercase() }
    }

    /** Call on Dispatchers.Default / IO before resolving icons. */
    fun prepare(packageName: String?) {
        if (packageName == loadedPackage) return
        bitmapCache.evictAll()
        loadedPackage = packageName
        if (packageName.isNullOrBlank()) {
            packRes = null
            componentMap = emptyMap()
            return
        }
        val res = runCatching { pm.getResourcesForApplication(packageName) }.getOrNull()
        packRes = res
        componentMap = if (res != null) parseAppFilter(res, packageName) else emptyMap()
    }

    fun loadIcon(component: ComponentName, sizePx: Int): Bitmap? {
        val pkg = loadedPackage ?: return null
        val res = packRes ?: return null
        val compKey = "ComponentInfo{${component.packageName}/${component.className}}"
        val drawableName = componentMap[compKey] ?: return null
        val cacheKey = "$pkg:$drawableName:$sizePx"
        bitmapCache.get(cacheKey)?.let { return it }

        val resId = res.getIdentifier(drawableName, "drawable", pkg)
        if (resId == 0) return null
        val bmp = runCatching {
            res.getDrawable(resId, null)?.toBitmap(sizePx, sizePx)
        }.getOrNull() ?: return null
        bitmapCache.put(cacheKey, bmp)
        return bmp
    }

    private fun parseAppFilter(res: Resources, pkg: String): Map<String, String> {
        val map = HashMap<String, String>(512)
        val xmlId = res.getIdentifier("appfilter", "xml", pkg)
        if (xmlId != 0) {
            runCatching {
                res.getXml(xmlId).use { parser -> readItems(parser, map) }
            }
            if (map.isNotEmpty()) return map
        }
        runCatching {
            res.assets.open("appfilter.xml").use { stream ->
                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser()
                parser.setInput(stream, "UTF-8")
                readItems(parser, map)
            }
        }
        return map
    }

    private fun readItems(parser: XmlPullParser, out: MutableMap<String, String>) {
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                val comp = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (!comp.isNullOrBlank() && !drawable.isNullOrBlank()) {
                    out[comp] = drawable
                }
            }
            event = parser.next()
        }
    }
}
