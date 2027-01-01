package com.example.glasslauncher.ui.search

import androidx.compose.runtime.Immutable
import com.example.glasslauncher.data.AppModel

@Immutable
sealed interface SearchItem {
    val key: String

    data class Header(val title: String) : SearchItem {
        override val key = "h:$title"
    }

    data class Calc(val expression: String, val result: String) : SearchItem {
        override val key = "calc"
    }

    data class Command(
        val id: String,
        val title: String,
        val subtitle: String,
        val arg: Int = 0,
    ) : SearchItem {
        override val key = "cmd:$id:$arg"
    }

    data class App(val app: AppModel) : SearchItem {
        override val key = "app:${app.key}"
    }

    data class Contact(val id: Long, val lookupKey: String, val name: String) : SearchItem {
        override val key = "c:$id"
    }

    data class Web(val query: String) : SearchItem {
        override val key = "web"
    }

    data object GrantContacts : SearchItem {
        override val key = "grant"
    }
}
