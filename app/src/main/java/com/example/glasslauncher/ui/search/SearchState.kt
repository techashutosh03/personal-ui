package com.example.glasslauncher.ui.search

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.example.glasslauncher.data.AppModel
import com.example.glasslauncher.data.prefs.LauncherPrefs
import com.example.glasslauncher.data.prefs.UsagePrefs
import com.example.glasslauncher.ui.Motion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * progress: 0 = closed, 1 = open. Pulling DOWN opens it (positive dy), unlike the drawer.
 * [travelPx] is how far the finger must travel for a full open; it's much shorter than the
 * screen because Spotlight is a compact overlay.
 */
@Stable
class SearchState(
    private val scope: CoroutineScope,
    private val contacts: ContactsSource,
    private val apps: StateFlow<List<AppModel>>,
    private val usagePrefs: UsagePrefs,
    private val launcherPrefs: LauncherPrefs,
) {
    val progress = Animatable(0f)
    var travelPx: Float = 600f

    var query by mutableStateOf("")
    var results by mutableStateOf<List<SearchItem>>(emptyList())
        private set

    /** True once a settle/open targets fully open. Drives keyboard + back handling. */
    val isOpen by derivedStateOf { progress.targetValue == 1f }

    private var permissionTick by mutableIntStateOf(0)

    // ---- gesture -------------------------------------------------------------------------

    /** dy in px; positive = finger moving down = opening. */
    fun dragByPx(dy: Float) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            progress.snapTo((progress.value + dy / travelPx).coerceIn(0f, 1f))
        }
    }

    /** velocityY in px/s; positive = flinging down. */
    fun settlePx(velocityY: Float) {
        val v = velocityY / travelPx // travels per second, positive = opening
        val target = when {
            v > 1.5f -> 1f
            v < -1.5f -> 0f
            progress.value > 0.5f -> 1f
            else -> 0f
        }
        animateTo(target, v)
    }

    fun open() = animateTo(1f, 0f)
    fun close() = animateTo(0f, 0f)

    private fun animateTo(target: Float, velocity: Float) {
        scope.launch {
            progress.animateTo(target, Motion.Search, initialVelocity = velocity)
            // Only reached if the spring wasn't interrupted by a new drag.
            if (target == 0f) query = ""
        }
    }

    // ---- permissions ---------------------------------------------------------------------

    fun onContactsPermissionResult() { permissionTick++ }

    // ---- search pipeline -----------------------------------------------------------------

    private var indexedSource: List<AppModel>? = null
    private var index = AppIndex(emptyList())

    private fun indexFor(list: List<AppModel>): AppIndex {
        if (indexedSource !== list) {
            index = AppIndex(list)
            indexedSource = list
        }
        return index
    }

    /** Call from a LaunchedEffect; runs until cancelled. */
    suspend fun run() {
        combine(
            snapshotFlow {
                val hidden = launcherPrefs.hiddenKeys
                val ver = usagePrefs.version
                Triple(query.trim(), permissionTick + ver, hidden)
            },
            apps,
        ) { (q, _, hidden), list ->
            Triple(q, hidden, list)
        }.collectLatest { (q, hidden, appList) ->
            if (q.isEmpty()) {
                val frequent = usagePrefs.topApps(appList, hiddenKeys = hidden, limit = 5)
                results = if (frequent.isEmpty()) {
                    emptyList()
                } else {
                    buildList {
                        add(SearchItem.Header("Frequent"))
                        frequent.forEach { add(SearchItem.App(it)) }
                    }
                }
                return@collectLatest
            }
            // Instant tier: commands + calculator + apps. Cheap enough for the main thread.
            val commands = matchCommands(q.lowercase())
            val calc = Calculator.evaluate(q)
            val appHits = indexFor(appList).search(q.lowercase())
            val granted = contacts.hasPermission()
            results = assemble(q, commands, calc, appHits, emptyList(), showGrant = !granted)

            // Slow tier: contacts, debounced and cancellable by the next keystroke.
            if (granted) {
                delay(120)
                val people = contacts.search(q)
                if (people.isNotEmpty()) {
                    results = assemble(q, commands, calc, appHits, people, showGrant = false)
                }
            }
        }
    }

    private fun matchCommands(q: String): List<SearchItem.Command> {
        val out = mutableListOf<SearchItem.Command>()
        val timerMatch = Regex("^timer\\s+(\\d{1,2})$").matchEntire(q)
        if (timerMatch != null) {
            val mins = timerMatch.groupValues[1].toInt().coerceIn(1, 60)
            out += SearchItem.Command("timer", "Start $mins-min Focus Timer", "Rotary dial countdown", mins)
        } else if ("timer".startsWith(q) && q.length >= 2) {
            out += SearchItem.Command("timer", "Start 15-min Focus Timer", "Type e.g. timer 25 for custom", 15)
        }
        val catalog = listOf(
            Triple("lock", "Lock screen", "Turn off display immediately"),
            Triple("torch", "Toggle flashlight", "Camera LED on/off"),
            Triple("wifi", "Open internet panel", "Wi-Fi & mobile data"),
            Triple("standby", "Open StandBy clock", "Full-screen OLED bedside mode"),
            Triple("default", "Icon finish: Default", "Original app colors"),
            Triple("dark", "Icon finish: Dark", "Dimmed low-glare icons"),
            Triple("tinted", "Icon finish: Tinted", "Monochrome slate finish"),
            Triple("clear", "Icon finish: Clear", "Translucent frosted glass icons"),
            Triple("work", "Focus: Work", "Default icons + quiet low-priority alerts"),
            Triple("personal", "Focus: Personal", "Tinted icons + all alerts"),
            Triple("gym", "Focus: Gym", "Dark icons + quiet low-priority alerts"),
            Triple("sleep", "Focus: Sleep", "Clear glass icons + quiet alerts"),
        )
        for ((id, title, sub) in catalog) {
            if (q.length >= 2 && (id.startsWith(q) || title.lowercase().contains(q))) {
                out += SearchItem.Command(id, title, sub)
            }
        }
        return out.take(3)
    }

    private fun assemble(
        q: String,
        commands: List<SearchItem.Command>,
        calc: String?,
        apps: List<AppModel>,
        people: List<SearchItem.Contact>,
        showGrant: Boolean,
    ): List<SearchItem> = buildList {
        if (commands.isNotEmpty()) {
            add(SearchItem.Header("Commands"))
            addAll(commands)
        }
        if (calc != null) add(SearchItem.Calc(q, calc))
        if (apps.isNotEmpty()) {
            add(SearchItem.Header("Apps"))
            apps.forEach { add(SearchItem.App(it)) }
        }
        if (people.isNotEmpty()) {
            add(SearchItem.Header("Contacts"))
            addAll(people)
        }
        add(SearchItem.Web(q))
        if (showGrant) add(SearchItem.GrantContacts)
    }
}

/** Lowercased labels and initials are computed once per app-list change, not per keystroke. */
private class AppIndex(apps: List<AppModel>) {
    private class Entry(val app: AppModel, val label: String, val initials: String)

    private val entries = apps.map { app ->
        val label = app.label.lowercase()
        val initials = buildString {
            var atWordStart = true
            for (ch in label) {
                if (ch == ' ' || ch == '-' || ch == '_' || ch == '.') atWordStart = true
                else if (atWordStart) { append(ch); atWordStart = false }
            }
        }
        Entry(app, label, initials)
    }

    fun search(q: String, limit: Int = 6): List<AppModel> =
        entries
            .mapNotNull { e -> score(e, q).takeIf { it > 0 }?.let { it to e } }
            .sortedWith(compareByDescending<Pair<Int, Entry>> { it.first }.thenBy { it.second.label })
            .take(limit)
            .map { it.second.app }

    private fun score(e: Entry, q: String): Int = when {
        e.label == q -> 100
        e.label.startsWith(q) -> 80
        e.label.contains(" $q") -> 60                         // "maps" -> "Google Maps"
        q.length >= 2 && e.initials.startsWith(q) -> 50       // "gm"   -> "Google Maps"
        e.label.contains(q) -> 30
        else -> 0
    }
}
