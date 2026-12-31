package com.example.glasslauncher.data.prefs

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.glasslauncher.data.AppModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException
import kotlin.math.exp

private val Context.usageStore by preferencesDataStore("app_usage")
private val KEY_STATS = stringPreferencesKey("stats")

private data class LaunchStat(val count: Int, val lastMs: Long)

/**
 * 100% offline, zero-permission app prediction based on recency-weighted launch counts.
 * Avoids PACKAGE_USAGE_STATS and background polling completely.
 */
@Stable
class UsagePrefs(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val store = context.applicationContext.usageStore

    private var stats by mutableStateOf<Map<String, LaunchStat>>(emptyMap())
    var version by mutableStateOf(0)
        private set

    init {
        scope.launch {
            val raw = try {
                store.data.first()[KEY_STATS]
            } catch (_: IOException) {
                null
            }
            stats = decode(raw)
            version++
        }
    }

    fun recordLaunch(appKey: String) {
        val prev = stats[appKey]
        val next = stats + (appKey to LaunchStat((prev?.count ?: 0) + 1, System.currentTimeMillis()))
        stats = next
        version++
        scope.launch {
            store.edit { it[KEY_STATS] = encode(next) }
        }
    }

    fun topApps(
        allApps: List<AppModel>,
        hiddenKeys: Set<String> = emptySet(),
        limit: Int = 5,
    ): List<AppModel> {
        val current = stats
        if (current.isEmpty() || allApps.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        val byKey = allApps.associateBy { it.key }
        // Half-life of ~7 days so recently used apps naturally rise without forgetting staples.
        val halfLifeMs = 7.0 * 24.0 * 3600.0 * 1000.0
        return current.entries
            .asSequence()
            .filter { it.key !in hiddenKeys }
            .mapNotNull { (key, stat) ->
                val app = byKey[key] ?: return@mapNotNull null
                val ageMs = (now - stat.lastMs).coerceAtLeast(0L).toDouble()
                val recencyBoost = 1.0 + 2.0 * exp(-ageMs / halfLifeMs)
                val score = stat.count.toDouble() * recencyBoost
                app to score
            }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
            .toList()
    }

    private fun encode(map: Map<String, LaunchStat>): String =
        map.entries.joinToString("\n") { (k, v) -> "$k|${v.count}|${v.lastMs}" }

    private fun decode(raw: String?): Map<String, LaunchStat> =
        raw.orEmpty().lineSequence().mapNotNull { line ->
            val p = line.split('|')
            if (p.size != 3) return@mapNotNull null
            val c = p[1].toIntOrNull() ?: return@mapNotNull null
            val t = p[2].toLongOrNull() ?: return@mapNotNull null
            p[0] to LaunchStat(c, t)
        }.toMap()
}
