package com.pratyush.roadbrowse.gameexp

/**
 * Represents a lightweight in-memory browser tab hosted inside the single Activity.
 */
data class BrowserTab(
    val id: Long,
    val title: String = "New Tab",
    val url: String = UrlNavigator.HOME_SENTINEL,
    val isHome: Boolean = true,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false
)

data class BookmarkItem(
    val title: String,
    val url: String
)

data class RecentSite(
    val title: String,
    val url: String,
    val visitedAtMs: Long
)

object AutomotiveBrowserDefaults {
    val shortcuts = listOf(
        BookmarkItem("DuckDuckGo", "https://duckduckgo.com"),
        BookmarkItem("Wikipedia", "https://en.wikipedia.org"),
        BookmarkItem("Google News", "https://news.google.com"),
        BookmarkItem("GitHub", "https://github.com"),
        BookmarkItem("Example", "https://example.com")
    )

    val initialBookmarks = listOf(
        BookmarkItem("DuckDuckGo", "https://duckduckgo.com"),
        BookmarkItem("Wikipedia", "https://en.wikipedia.org"),
        BookmarkItem("Android Developers", "https://developer.android.com")
    )
}
