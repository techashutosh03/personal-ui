package com.example.glasslauncher.ui.drawer

import androidx.compose.runtime.Immutable
import com.example.glasslauncher.data.AppCategory
import com.example.glasslauncher.data.AppModel
import java.text.Normalizer

@Immutable
sealed interface DrawerRow {
    val key: String

    data class Header(val letter: Char) : DrawerRow {
        override val key = "h:$letter"
    }

    data class Item(val app: AppModel) : DrawerRow {
        override val key = app.key
    }
}

/** Flat row list (headers + apps) plus the lookup the fast-scroll rail needs. */
@Immutable
class DrawerIndex(
    val rows: List<DrawerRow>,
    val letters: List<Char>,
    val firstIndex: Map<Char, Int>,
)

@Immutable
class LibraryGroup(val category: AppCategory, val apps: List<AppModel>)

fun buildDrawerIndex(apps: List<AppModel>): DrawerIndex {
    val grouped = apps.groupBy { sectionLetter(it.label) }
    val letters = ('A'..'Z').filter { it in grouped } + (if ('#' in grouped) listOf('#') else emptyList())

    val rows = ArrayList<DrawerRow>(apps.size + letters.size)
    val first = HashMap<Char, Int>()
    for (letter in letters) {
        first[letter] = rows.size
        rows += DrawerRow.Header(letter)
        grouped.getValue(letter).forEach { rows += DrawerRow.Item(it) }
    }
    return DrawerIndex(rows, letters, first)
}

fun buildLibraryGroups(apps: List<AppModel>): List<LibraryGroup> =
    apps.groupBy { it.category }
        .map { (category, list) -> LibraryGroup(category, list) }
        .sortedBy { it.category.ordinal }

/** Strips accents so "Éclair" files under E; anything non-Latin goes to '#'. */
private fun sectionLetter(label: String): Char {
    val c = Normalizer.normalize(label.trim(), Normalizer.Form.NFD)
        .firstOrNull()?.uppercaseChar() ?: return '#'
    return if (c in 'A'..'Z') c else '#'
}
