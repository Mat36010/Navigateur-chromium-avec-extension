package com.vibechrome.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppLanguage(val code: String, val label: String) {
    fun isSystem(): Boolean = code == "system"
}

object AvailableLanguages {
    val all = listOf(
        AppLanguage("system", "Langue du système"),
        AppLanguage("fr", "Français"),
        AppLanguage("en", "English"),
        AppLanguage("es", "Español"),
        AppLanguage("de", "Deutsch"),
        AppLanguage("it", "Italiano"),
        AppLanguage("pt", "Português"),
        AppLanguage("ar", "العربية"),
        AppLanguage("ja", "日本語")
    )

    fun forCode(code: String): AppLanguage = all.firstOrNull { it.code == code } ?: all[0]

    fun acceptLanguageHeader(code: String): String? {
        if (code == "system") return null
        return when (code) {
            "en" -> "en-US,en;q=0.9"
            else -> "$code-${code.uppercase()},$code;q=0.9"
        }
    }
}

data class SearchEngine(
    val id: String,
    val name: String,
    val template: String,
    val custom: Boolean = false
) {
    fun searchUrl(query: String): String = template.replace("%s", java.net.URLEncoder.encode(query, "UTF-8"))
}

object DefaultSearchEngines {
    val all = listOf(
        SearchEngine("google", "Google", "https://www.google.com/search?q=%s"),
        SearchEngine("google_images", "Google Images", "https://www.google.com/search?q=%s&tbm=isch"),
        SearchEngine("google_news", "Google Actualités", "https://news.google.com/search?q=%s&hl=fr&gl=FR&ceid=FR:fr"),
        SearchEngine("google_videos", "Google Vidéos", "https://www.google.com/search?q=%s&tbm=vid"),
        SearchEngine("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q=%s"),
        SearchEngine("qwant", "Qwant", "https://www.qwant.com/?q=%s"),
        SearchEngine("brave", "Brave Search", "https://search.brave.com/search?q=%s"),
        SearchEngine("ecosia", "Ecosia", "https://www.ecosia.org/search?q=%s"),
        SearchEngine("startpage", "Startpage", "https://www.startpage.com/sp/search?query=%s"),
        SearchEngine("bing", "Bing", "https://www.bing.com/search?q=%s")
    )
}

data class BrowserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val addressBarTop: Boolean = true,
    val textZoomPercent: Int = 100,
    val forceDark: Boolean = false,
    val searchEngineId: String = "google",
    val customEngines: List<SearchEngine> = emptyList(),
    val trackerBlocking: Boolean = true,
    val adBlocking: Boolean = true,
    val redirectBlocking: Boolean = true,
    val safeBrowsing: Boolean = true,
    val httpsOnly: Boolean = false,
    val doNotTrack: Boolean = false,
    val desktopByDefault: Boolean = false,
    val cleanUserAgent: Boolean = true,
    val homeButtonEnabled: Boolean = true,
    val homepageUrl: String = "",
    val homeStyle: String = "chrome",
    val language: String = "system",
    val javascriptEnabled: Boolean = true,
    val cookiesEnabled: Boolean = true,
    val popupsAllowed: Boolean = false,
    val locationAllowed: Boolean = false,
    val cameraAllowed: Boolean = false,
    val micAllowed: Boolean = false,
    val notificationsAllowed: Boolean = false,
    val downloadWifiOnly: Boolean = false,
    val askDownloadLocation: Boolean = false,
    val toolbarShortcut: String = "new_tab",
    val thirdPartyCookies: String = "block_private",
    val preloadPages: String = "standard",
    val lockPrivateTabs: Boolean = false,
    val jsOptimized: Boolean = true,
    val jsExceptions: List<String> = emptyList(),
    val autoCloseTabs: String = "never",
    val secureDns: String = "auto",
    val downloadNotifications: Boolean = true,
    val privateTabNotifications: Boolean = false,
    val securityCheckTime: Long = 0L
) {
    fun searchEngine(): SearchEngine =
        DefaultSearchEngines.all.firstOrNull { it.id == searchEngineId }
            ?: customEngines.firstOrNull { it.id == searchEngineId }
            ?: DefaultSearchEngines.all[1]

    fun allEngines(): List<SearchEngine> = DefaultSearchEngines.all + customEngines
}

private val Context.dataStore by preferencesDataStore(name = "vibechrome_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val themeMode = stringPreferencesKey("theme_mode")
        val addressBarTop = booleanPreferencesKey("address_bar_top")
        val textZoom = intPreferencesKey("text_zoom")
        val forceDark = booleanPreferencesKey("force_dark")
        val searchEngineId = stringPreferencesKey("search_engine_id")
        val customEngines = stringPreferencesKey("custom_engines")
        val trackerBlocking = booleanPreferencesKey("tracker_blocking")
        val adBlocking = booleanPreferencesKey("ad_blocking")
        val redirectBlocking = booleanPreferencesKey("redirect_blocking")
        val safeBrowsing = booleanPreferencesKey("safe_browsing")
        val httpsOnly = booleanPreferencesKey("https_only")
        val doNotTrack = booleanPreferencesKey("do_not_track")
        val desktopByDefault = booleanPreferencesKey("desktop_by_default")
        val cleanUserAgent = booleanPreferencesKey("clean_user_agent")
        val homeButtonEnabled = booleanPreferencesKey("home_button_enabled")
        val homepageUrl = stringPreferencesKey("homepage_url")
        val homeStyle = stringPreferencesKey("home_style")
        val language = stringPreferencesKey("language")
        val javascript = booleanPreferencesKey("javascript_enabled")
        val cookies = booleanPreferencesKey("cookies_enabled")
        val popups = booleanPreferencesKey("popups_allowed")
        val location = booleanPreferencesKey("location_allowed")
        val camera = booleanPreferencesKey("camera_allowed")
        val mic = booleanPreferencesKey("mic_allowed")
        val notifications = booleanPreferencesKey("notifications_allowed")
        val downloadWifiOnly = booleanPreferencesKey("download_wifi_only")
        val askDownloadLocation = booleanPreferencesKey("ask_download_location")
        val toolbarShortcut = stringPreferencesKey("toolbar_shortcut")
        val thirdPartyCookies = stringPreferencesKey("third_party_cookies")
        val preloadPages = stringPreferencesKey("preload_pages")
        val lockPrivateTabs = booleanPreferencesKey("lock_private_tabs")
        val jsOptimized = booleanPreferencesKey("js_optimized")
        val jsExceptions = stringPreferencesKey("js_exceptions")
        val autoCloseTabs = stringPreferencesKey("auto_close_tabs")
        val secureDns = stringPreferencesKey("secure_dns")
        val downloadNotifications = booleanPreferencesKey("download_notifications")
        val privateTabNotifications = booleanPreferencesKey("private_tab_notifications")
        val securityCheckTime = longPreferencesKey("security_check_time")
    }

    val settings: Flow<BrowserSettings> = context.dataStore.data
        .catch { e ->
            android.util.Log.e("VibeChrome", "DataStore illisible, valeurs par défaut appliquées", e)
            emit(androidx.datastore.preferences.core.emptyPreferences())
        }
        .map { p ->
        BrowserSettings(
            themeMode = runCatching { ThemeMode.valueOf(p[Keys.themeMode] ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
            addressBarTop = p[Keys.addressBarTop] ?: true,
            textZoomPercent = p[Keys.textZoom] ?: 100,
            forceDark = p[Keys.forceDark] ?: false,
            searchEngineId = p[Keys.searchEngineId] ?: "google",
            customEngines = parseEngines(p[Keys.customEngines] ?: "[]"),
            trackerBlocking = p[Keys.trackerBlocking] ?: true,
            adBlocking = p[Keys.adBlocking] ?: true,
            redirectBlocking = p[Keys.redirectBlocking] ?: true,
            safeBrowsing = p[Keys.safeBrowsing] ?: true,
            httpsOnly = p[Keys.httpsOnly] ?: false,
            doNotTrack = p[Keys.doNotTrack] ?: false,
            desktopByDefault = p[Keys.desktopByDefault] ?: false,
            cleanUserAgent = p[Keys.cleanUserAgent] ?: true,
            homeButtonEnabled = p[Keys.homeButtonEnabled] ?: true,
            homepageUrl = p[Keys.homepageUrl] ?: "",
            homeStyle = p[Keys.homeStyle] ?: "chrome",
            language = p[Keys.language] ?: "system",
            javascriptEnabled = p[Keys.javascript] ?: true,
            cookiesEnabled = p[Keys.cookies] ?: true,
            popupsAllowed = p[Keys.popups] ?: false,
            locationAllowed = p[Keys.location] ?: false,
            cameraAllowed = p[Keys.camera] ?: false,
            micAllowed = p[Keys.mic] ?: false,
            notificationsAllowed = p[Keys.notifications] ?: false,
            downloadWifiOnly = p[Keys.downloadWifiOnly] ?: false,
            askDownloadLocation = p[Keys.askDownloadLocation] ?: false,
            toolbarShortcut = p[Keys.toolbarShortcut] ?: "new_tab",
            thirdPartyCookies = p[Keys.thirdPartyCookies] ?: "block_private",
            preloadPages = p[Keys.preloadPages] ?: "standard",
            lockPrivateTabs = p[Keys.lockPrivateTabs] ?: false,
            jsOptimized = p[Keys.jsOptimized] ?: true,
            jsExceptions = parseList(p[Keys.jsExceptions] ?: "[]"),
            autoCloseTabs = p[Keys.autoCloseTabs] ?: "never",
            secureDns = p[Keys.secureDns] ?: "auto",
            downloadNotifications = p[Keys.downloadNotifications] ?: true,
            privateTabNotifications = p[Keys.privateTabNotifications] ?: false,
            securityCheckTime = p[Keys.securityCheckTime] ?: 0L
        )
    }

    suspend fun current(): BrowserSettings = settings.first()

    private fun parseEngines(json: String): List<SearchEngine> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            SearchEngine(
                id = o.optString("id"),
                name = o.optString("name"),
                template = o.optString("template"),
                custom = true
            )
        }
    }.getOrDefault(emptyList())

    private fun enginesJson(engines: List<SearchEngine>): String {
        val arr = JSONArray()
        engines.forEach { e ->
            arr.put(JSONObject().put("id", e.id).put("name", e.name).put("template", e.template))
        }
        return arr.toString()
    }

    suspend fun setThemeMode(mode: ThemeMode) = context.dataStore.edit { it[Keys.themeMode] = mode.name }
    suspend fun setAddressBarTop(top: Boolean) = context.dataStore.edit { it[Keys.addressBarTop] = top }
    suspend fun setTextZoom(percent: Int) = context.dataStore.edit { it[Keys.textZoom] = percent }
    suspend fun setForceDark(enabled: Boolean) = context.dataStore.edit { it[Keys.forceDark] = enabled }
    suspend fun setSearchEngine(id: String) = context.dataStore.edit { it[Keys.searchEngineId] = id }
    suspend fun setTrackerBlocking(enabled: Boolean) = context.dataStore.edit { it[Keys.trackerBlocking] = enabled }
    suspend fun setAdBlocking(enabled: Boolean) = context.dataStore.edit { it[Keys.adBlocking] = enabled }
    suspend fun setRedirectBlocking(enabled: Boolean) = context.dataStore.edit { it[Keys.redirectBlocking] = enabled }
    suspend fun setHttpsOnly(enabled: Boolean) = context.dataStore.edit { it[Keys.httpsOnly] = enabled }
    suspend fun setDoNotTrack(enabled: Boolean) = context.dataStore.edit { it[Keys.doNotTrack] = enabled }
    suspend fun setDesktopByDefault(enabled: Boolean) = context.dataStore.edit { it[Keys.desktopByDefault] = enabled }
    suspend fun setCleanUserAgent(enabled: Boolean) = context.dataStore.edit { it[Keys.cleanUserAgent] = enabled }
    suspend fun setHomeButtonEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.homeButtonEnabled] = enabled }
    suspend fun setHomepageUrl(url: String) = context.dataStore.edit { it[Keys.homepageUrl] = url.trim() }
    suspend fun setHomeStyle(style: String) = context.dataStore.edit { it[Keys.homeStyle] = style }
    suspend fun setLanguage(code: String) = context.dataStore.edit { it[Keys.language] = code }
    suspend fun setJavascript(enabled: Boolean) = context.dataStore.edit { it[Keys.javascript] = enabled }
    suspend fun setCookies(enabled: Boolean) = context.dataStore.edit { it[Keys.cookies] = enabled }
    suspend fun setPopupsAllowed(enabled: Boolean) = context.dataStore.edit { it[Keys.popups] = enabled }
    suspend fun setLocationAllowed(enabled: Boolean) = context.dataStore.edit { it[Keys.location] = enabled }
    suspend fun setCameraAllowed(enabled: Boolean) = context.dataStore.edit { it[Keys.camera] = enabled }
    suspend fun setMicAllowed(enabled: Boolean) = context.dataStore.edit { it[Keys.mic] = enabled }
    suspend fun setNotificationsAllowed(enabled: Boolean) = context.dataStore.edit { it[Keys.notifications] = enabled }
    suspend fun setDownloadWifiOnly(enabled: Boolean) = context.dataStore.edit { it[Keys.downloadWifiOnly] = enabled }
    suspend fun setSafeBrowsing(enabled: Boolean) = context.dataStore.edit { it[Keys.safeBrowsing] = enabled }
    suspend fun setAskDownloadLocation(enabled: Boolean) = context.dataStore.edit { it[Keys.askDownloadLocation] = enabled }

    private fun parseList(json: String): List<String> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
    }.getOrDefault(emptyList())

    private fun listJson(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }

    suspend fun setToolbarShortcut(value: String) = context.dataStore.edit { it[Keys.toolbarShortcut] = value }
    suspend fun setThirdPartyCookies(value: String) = context.dataStore.edit { it[Keys.thirdPartyCookies] = value }
    suspend fun setPreloadPages(value: String) = context.dataStore.edit { it[Keys.preloadPages] = value }
    suspend fun setLockPrivateTabs(enabled: Boolean) = context.dataStore.edit { it[Keys.lockPrivateTabs] = enabled }
    suspend fun setJsOptimized(enabled: Boolean) = context.dataStore.edit { it[Keys.jsOptimized] = enabled }
    suspend fun setAutoCloseTabs(value: String) = context.dataStore.edit { it[Keys.autoCloseTabs] = value }
    suspend fun setSecureDns(value: String) = context.dataStore.edit { it[Keys.secureDns] = value }
    suspend fun setDownloadNotifications(enabled: Boolean) = context.dataStore.edit { it[Keys.downloadNotifications] = enabled }
    suspend fun setPrivateTabNotifications(enabled: Boolean) = context.dataStore.edit { it[Keys.privateTabNotifications] = enabled }
    suspend fun setSecurityCheckTime(timeMs: Long) = context.dataStore.edit { it[Keys.securityCheckTime] = timeMs }

    suspend fun addJsException(domain: String) {
        val d = domain.trim().lowercase().removePrefix("https://").removePrefix("http://").trimEnd('/')
        if (d.isBlank()) return
        val existing = current().jsExceptions
        if (existing.none { it == d }) {
            context.dataStore.edit { it[Keys.jsExceptions] = listJson(existing + d) }
        }
    }

    suspend fun removeJsException(domain: String) {
        val existing = current().jsExceptions
        context.dataStore.edit { it[Keys.jsExceptions] = listJson(existing.filterNot { e -> e == domain }) }
    }

    suspend fun addCustomEngine(name: String, template: String) {
        val existing = current().customEngines
        val id = "custom_" + name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_")
        context.dataStore.edit {
            it[Keys.customEngines] = enginesJson(existing + SearchEngine(id, name.trim(), template.trim(), custom = true))
        }
    }

    suspend fun removeCustomEngine(id: String) {
        val currentSettings = current()
        context.dataStore.edit {
            it[Keys.customEngines] = enginesJson(currentSettings.customEngines.filterNot { e -> e.id == id })
            if (currentSettings.searchEngineId == id) it[Keys.searchEngineId] = "google"
        }
    }
}
