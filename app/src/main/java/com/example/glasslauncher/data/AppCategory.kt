package com.example.glasslauncher.data

import android.content.pm.ApplicationInfo

/** Declaration order = display order in the Library. */
enum class AppCategory(val title: String) {
    Social("Social"),
    Productivity("Productivity"),
    Entertainment("Entertainment"),
    Games("Games"),
    Finance("Finance"),
    Explore("Travel & News"),
    Utilities("Utilities"),
    Other("Other");

    companion object {
        // Checked in this order, so put the more specific groups first.
        private val keywords: List<Pair<AppCategory, List<String>>> = listOf(
            Social to listOf(
                "whatsapp", "telegram", "instagram", "facebook", "twitter", "snapchat",
                "discord", "reddit", "tiktok", "linkedin", "securesms", "messenger",
                "pinterest", "mastodon", "viber", "threads",
            ),
            Finance to listOf(
                "bank", "paypal", "revolut", "wallet", "finance", "invest", "trading",
                "coinbase", "binance", "venmo", "paytm", "monzo",
            ),
            Explore to listOf(
                "maps", "waze", "uber", "lyft", "booking", "airbnb", "news", "weather",
                "transit", "flight", "expedia", "tripadvisor",
            ),
            Productivity to listOf(
                "docs", "sheets", "slides", "drive", "calendar", "android.gm", "outlook",
                "office", "notion", "keep", "slack", "zoom", "teams", "evernote",
                "todoist", "trello", "dropbox", "onenote",
            ),
            Entertainment to listOf(
                "spotify", "netflix", "youtube", "music", "video", "podcast", "twitch",
                "disney", "hulu", "avod", "soundcloud", "shazam", "camera", "gallery", "photos",
            ),
            Utilities to listOf(
                "calculator", "clock", "settings", "dialer", "contacts", "files",
                "documentsui", "chrome", "firefox", "browser", "brave",
            ),
        )

        @Suppress("DEPRECATION")
        fun classify(packageName: String, category: Int, flags: Int): AppCategory {
            when (category) {
                ApplicationInfo.CATEGORY_GAME -> return Games
                ApplicationInfo.CATEGORY_SOCIAL -> return Social
                ApplicationInfo.CATEGORY_AUDIO,
                ApplicationInfo.CATEGORY_VIDEO,
                ApplicationInfo.CATEGORY_IMAGE -> return Entertainment
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> return Productivity
                ApplicationInfo.CATEGORY_NEWS,
                ApplicationInfo.CATEGORY_MAPS -> return Explore
            }
            if (flags and ApplicationInfo.FLAG_IS_GAME != 0) return Games

            val p = packageName.lowercase()
            for ((cat, words) in keywords) {
                if (words.any { it in p }) return cat
            }
            return if (flags and ApplicationInfo.FLAG_SYSTEM != 0) Utilities else Other
        }
    }
}
