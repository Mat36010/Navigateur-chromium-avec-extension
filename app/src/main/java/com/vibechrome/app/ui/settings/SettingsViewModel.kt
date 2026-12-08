package com.vibechrome.app.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vibechrome.app.VibeChromeApp
import com.vibechrome.app.data.prefs.BrowserSettings
import com.vibechrome.app.data.prefs.SearchEngine
import com.vibechrome.app.data.prefs.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VibeChromeApp
    private val repository = app.settingsRepository

    val settings: StateFlow<BrowserSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, BrowserSettings())

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { repository.setThemeMode(mode) }
    fun setAddressBarTop(top: Boolean) = viewModelScope.launch { repository.setAddressBarTop(top) }
    fun setTextZoom(percent: Int) = viewModelScope.launch { repository.setTextZoom(percent) }
    fun setForceDark(enabled: Boolean) = viewModelScope.launch { repository.setForceDark(enabled) }
    fun setSearchEngine(id: String) = viewModelScope.launch { repository.setSearchEngine(id) }
    fun setTrackerBlocking(enabled: Boolean) = viewModelScope.launch { repository.setTrackerBlocking(enabled) }
    fun setAdBlocking(enabled: Boolean) = viewModelScope.launch { repository.setAdBlocking(enabled) }
    fun setRedirectBlocking(enabled: Boolean) = viewModelScope.launch { repository.setRedirectBlocking(enabled) }
    fun setHttpsOnly(enabled: Boolean) = viewModelScope.launch { repository.setHttpsOnly(enabled) }
    fun setDoNotTrack(enabled: Boolean) = viewModelScope.launch { repository.setDoNotTrack(enabled) }
    fun setDesktopByDefault(enabled: Boolean) = viewModelScope.launch { repository.setDesktopByDefault(enabled) }
    fun setCleanUserAgent(enabled: Boolean) = viewModelScope.launch { repository.setCleanUserAgent(enabled) }
    fun setHomeButtonEnabled(enabled: Boolean) = viewModelScope.launch { repository.setHomeButtonEnabled(enabled) }
    fun setHomepageUrl(url: String) = viewModelScope.launch { repository.setHomepageUrl(url) }
    fun setHomeStyle(style: String) = viewModelScope.launch { repository.setHomeStyle(style) }
    fun setLanguage(code: String) = viewModelScope.launch { repository.setLanguage(code) }
    fun setJavascript(enabled: Boolean) = viewModelScope.launch { repository.setJavascript(enabled) }
    fun setCookies(enabled: Boolean) = viewModelScope.launch { repository.setCookies(enabled) }
    fun setPopupsAllowed(enabled: Boolean) = viewModelScope.launch { repository.setPopupsAllowed(enabled) }
    fun setLocationAllowed(enabled: Boolean) = viewModelScope.launch { repository.setLocationAllowed(enabled) }
    fun setCameraAllowed(enabled: Boolean) = viewModelScope.launch { repository.setCameraAllowed(enabled) }
    fun setMicAllowed(enabled: Boolean) = viewModelScope.launch { repository.setMicAllowed(enabled) }
    fun setNotificationsAllowed(enabled: Boolean) = viewModelScope.launch { repository.setNotificationsAllowed(enabled) }
    fun setDownloadWifiOnly(enabled: Boolean) = viewModelScope.launch { repository.setDownloadWifiOnly(enabled) }
    fun setSafeBrowsing(enabled: Boolean) = viewModelScope.launch { repository.setSafeBrowsing(enabled) }
    fun setAskDownloadLocation(enabled: Boolean) = viewModelScope.launch { repository.setAskDownloadLocation(enabled) }
    fun setToolbarShortcut(value: String) = viewModelScope.launch { repository.setToolbarShortcut(value) }
    fun setThirdPartyCookies(value: String) = viewModelScope.launch { repository.setThirdPartyCookies(value) }
    fun setPreloadPages(value: String) = viewModelScope.launch { repository.setPreloadPages(value) }
    fun setLockPrivateTabs(enabled: Boolean) = viewModelScope.launch { repository.setLockPrivateTabs(enabled) }
    fun setJsOptimized(enabled: Boolean) = viewModelScope.launch { repository.setJsOptimized(enabled) }
    fun setAutoCloseTabs(value: String) = viewModelScope.launch { repository.setAutoCloseTabs(value) }
    fun setSecureDns(value: String) = viewModelScope.launch { repository.setSecureDns(value) }
    fun setDownloadNotifications(enabled: Boolean) = viewModelScope.launch { repository.setDownloadNotifications(enabled) }
    fun setPrivateTabNotifications(enabled: Boolean) = viewModelScope.launch { repository.setPrivateTabNotifications(enabled) }
    fun runSecurityCheck() = viewModelScope.launch { repository.setSecurityCheckTime(System.currentTimeMillis()) }
    fun addJsException(domain: String) = viewModelScope.launch { repository.addJsException(domain) }
    fun removeJsException(domain: String) = viewModelScope.launch { repository.removeJsException(domain) }

    fun addCustomEngine(name: String, template: String) =
        viewModelScope.launch { repository.addCustomEngine(name, template) }

    fun removeCustomEngine(id: String) =
        viewModelScope.launch { repository.removeCustomEngine(id) }
}
