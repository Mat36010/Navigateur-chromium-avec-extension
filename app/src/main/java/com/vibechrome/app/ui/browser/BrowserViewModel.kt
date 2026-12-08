package com.vibechrome.app.ui.browser

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vibechrome.app.VibeChromeApp
import com.vibechrome.app.browser.TabManager
import com.vibechrome.app.browser.TabState
import com.vibechrome.app.data.prefs.BrowserSettings
import com.vibechrome.app.data.repo.BookmarkRepository
import com.vibechrome.app.data.repo.HistoryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VibeChromeApp
    val tabManager: TabManager = app.tabManager
    private val bookmarkRepository: BookmarkRepository = app.bookmarkRepository
    private val historyRepository: HistoryRepository = app.historyRepository

    var omniboxText by mutableStateOf("")
        private set

    var findVisible by mutableStateOf(false)
        private set

    var findText by mutableStateOf("")
        private set

    val bookmarks: StateFlow<List<com.vibechrome.app.data.db.BookmarkEntity>> =
        bookmarkRepository.observeAll().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val history: StateFlow<List<com.vibechrome.app.data.db.HistoryEntity>> =
        historyRepository.observeAll().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val settings: StateFlow<BrowserSettings> =
        app.settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, BrowserSettings())

    init {
        if (tabManager.currentTab == null) {
            tabManager.createTab(isPrivate = false, url = tabManager.homeUrl())
        }
        tabManager.pruneOldTabs()
        val startUrl = tabManager.currentTab?.url ?: ""
        omniboxText = if (startUrl == TabManager.START_PAGE_URL) "" else startUrl
    }

    fun toggleAddressBarPosition() {
        val current = settings.value.addressBarTop
        viewModelScope.launch { app.settingsRepository.setAddressBarTop(!current) }
    }

    fun currentTab(): TabState? = tabManager.currentTab

    var omniboxFocusTick by mutableStateOf(0)

    fun focusOmniboxForSearch() {
        omniboxText = ""
        omniboxFocusTick++
    }

    fun onOmniboxChange(value: String) {
        omniboxText = value
    }

    fun syncOmnibox() {
        val url = currentTab()?.url ?: ""
        omniboxText = if (url == TabManager.START_PAGE_URL) "" else url
    }

    fun submitOmnibox() {
        val tab = currentTab() ?: return
        tabManager.load(tab, omniboxText)
        syncOmnibox()
    }

    fun newTab(isPrivate: Boolean) {
        tabManager.createTab(isPrivate = isPrivate, url = tabManager.homeUrl())
    }

    fun closeTab(id: Long) {
        tabManager.closeTab(id)
        syncOmnibox()
    }

    fun selectTab(id: Long) {
        tabManager.selectTab(id)
        syncOmnibox()
    }

    fun restoreTab(tab: TabState) {
        val url = if (tab.url == TabManager.START_PAGE_URL || tab.url == "about:blank") null else tab.url
        tabManager.createTab(isPrivate = tab.isPrivate, url = url)
        syncOmnibox()
    }

    fun switchTabRelative(offset: Int) {
        val tabs = tabManager.tabs
        if (tabs.isEmpty()) return
        val currentId = currentTab()?.id
        val idx = tabs.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        val next = ((idx + offset) % tabs.size + tabs.size) % tabs.size
        selectTab(tabs[next].id)
    }

    fun goBack() {
        currentTab()?.webView?.goBack()
    }

    fun goForward() {
        currentTab()?.webView?.goForward()
    }

    fun stopLoading() {
        val tab = currentTab() ?: return
        tab.webView?.stopLoading()
        tab.progress = 100
    }

    fun reload() {
        currentTab()?.webView?.reload()
    }

    fun goHome() {
        val tab = currentTab() ?: return
        tabManager.load(tab, tabManager.homeUrl())
    }

    fun openUrl(url: String) {
        val tab = currentTab() ?: return
        tabManager.load(tab, url)
        syncOmnibox()
    }

    fun savePageArchive() {
        val tab = currentTab() ?: return
        val view = tab.webView ?: return
        if (!tab.url.startsWith("http")) return
        val context = getApplication<Application>()
        val dir = context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
        val safeName = (tab.title ?: "page")
            .replace(Regex("[^a-zA-Z0-9\\-_ ]"), "")
            .trim()
            .take(60)
            .ifBlank { "page" }
        val file = java.io.File(dir, "$safeName-${System.currentTimeMillis()}.mht")
        runCatching {
            view.saveWebArchive(file.absolutePath)
            android.widget.Toast.makeText(context, "Page enregistrée : ${file.name}", android.widget.Toast.LENGTH_LONG).show()
        }.onFailure {
            android.widget.Toast.makeText(context, "Échec de l'enregistrement de la page", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    fun toggleDesktop() {
        val tab = currentTab() ?: return
        tabManager.toggleDesktop(tab)
    }

    fun toggleBookmark() {
        val tab = currentTab() ?: return
        viewModelScope.launch {
            if (bookmarks.value.any { it.url == tab.url }) {
                bookmarkRepository.remove(tab.url)
            } else {
                bookmarkRepository.add(tab.url, tab.title)
            }
        }
    }

    fun isCurrentTabBookmarked(): Boolean {
        val tab = currentTab() ?: return false
        return bookmarks.value.any { it.url == tab.url }
    }

    fun showFind() {
        findVisible = true
    }

    fun hideFind() {
        findVisible = false
        currentTab()?.webView?.clearMatches()
        findText = ""
    }

    fun onFindChange(text: String) {
        findText = text
        currentTab()?.let { tabManager.findInPage(it, text) }
    }

    fun findNext(forward: Boolean) {
        currentTab()?.let { tabManager.findNext(it, forward) }
    }
}
