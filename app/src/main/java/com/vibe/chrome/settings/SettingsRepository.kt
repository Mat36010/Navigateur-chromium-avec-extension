package com.vibe.chrome.settings

import android.content.Context
import android.content.SharedPreferences
import com.vibe.chrome.ui.ThemeMode

data class SearchEngine(val id: String, val label: String, val queryTemplate: String)

object SearchEngines {
    val ALL = listOf(
        SearchEngine("google", "Google", "https://www.google.com/search?q=%s"),
        SearchEngine("bing", "Bing", "https://www.bing.com/search?q=%s"),
        SearchEngine("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q=%s"),
        SearchEngine("qwant", "Qwant", "https://www.qwant.com/?q=%s"),
        SearchEngine("startpage", "Startpage", "https://www.startpage.com/sp/search?query=%s"),
        SearchEngine("brave", "Brave", "https://search.brave.com/search?q=%s")
    )

    fun byId(id: String): SearchEngine = ALL.firstOrNull { it.id == id } ?: ALL.first()
}

class SettingsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("vibe_chrome_settings", Context.MODE_PRIVATE)

    var searchEngineId: String
        get() = prefs.getString(KEY_SEARCH_ENGINE, "google") ?: "google"
        set(value) = prefs.edit().putString(KEY_SEARCH_ENGINE, value).apply()

    var homepage: String
        get() = prefs.getString(KEY_HOMEPAGE, "https://www.google.com") ?: "https://www.google.com"
        set(value) = prefs.edit().putString(KEY_HOMEPAGE, value).apply()

    var javascriptEnabled: Boolean
        get() = prefs.getBoolean(KEY_JAVASCRIPT, true)
        set(value) = prefs.edit().putBoolean(KEY_JAVASCRIPT, value).apply()

    var desktopMode: Boolean
        get() = prefs.getBoolean(KEY_DESKTOP_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_DESKTOP_MODE, value).apply()

    var blockImages: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_IMAGES, false)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_IMAGES, value).apply()

    var themeMode: ThemeMode
        get() = runCatching {
            ThemeMode.valueOf(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM)
        set(value) = prefs.edit().putString(KEY_THEME, value.name).apply()

    var extensionsEnabled: Boolean
        get() = prefs.getBoolean(KEY_EXTENSIONS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_EXTENSIONS_ENABLED, value).apply()

    var developerMode: Boolean
        get() = prefs.getBoolean(KEY_DEVELOPER_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_DEVELOPER_MODE, value).apply()

    fun urlForQuery(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return homepage
        val looksLikeUrl = trimmed.startsWith("http://") ||
            trimmed.startsWith("https://") ||
            trimmed.startsWith("file://") ||
            (trimmed.contains(".") && !trimmed.contains(" "))
        return if (looksLikeUrl) {
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("file://")) {
                trimmed
            } else {
                "https://$trimmed"
            }
        } else {
            SearchEngines.byId(searchEngineId).queryTemplate.replace("%s", java.net.URLEncoder.encode(trimmed, "UTF-8"))
        }
    }

    private companion object {
        const val KEY_SEARCH_ENGINE = "search_engine"
        const val KEY_HOMEPAGE = "homepage"
        const val KEY_JAVASCRIPT = "javascript_enabled"
        const val KEY_DESKTOP_MODE = "desktop_mode"
        const val KEY_BLOCK_IMAGES = "block_images"
        const val KEY_THEME = "theme_mode"
        const val KEY_EXTENSIONS_ENABLED = "extensions_enabled"
        const val KEY_DEVELOPER_MODE = "developer_mode"
    }
}
