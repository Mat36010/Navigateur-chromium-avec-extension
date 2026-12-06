package com.vibechrome.app.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vibechrome.app.VibeChromeApp
import com.vibechrome.app.data.db.BookmarkEntity
import com.vibechrome.app.data.db.DownloadEntity
import com.vibechrome.app.data.db.HistoryEntity
import com.vibechrome.app.extensions.model.ExtensionFormat
import com.vibechrome.app.extensions.model.InstalledExtension
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as VibeChromeApp

    val history: StateFlow<List<HistoryEntity>> =
        app.historyRepository.observeAll().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    fun deleteAll() = viewModelScope.launch { app.historyRepository.clearSince(com.vibechrome.app.data.repo.ClearPeriod.ALL_TIME) }
}

class BookmarksViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as VibeChromeApp

    val bookmarks: StateFlow<List<BookmarkEntity>> =
        app.bookmarkRepository.observeAll().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    fun remove(url: String) = viewModelScope.launch { app.bookmarkRepository.remove(url) }
}

class DownloadsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as VibeChromeApp

    val downloads: StateFlow<List<DownloadEntity>> =
        app.downloadRepository.observeAll().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    fun startPolling() {
        viewModelScope.launch {
            while (isActive) {
                app.downloadRepository.refreshStatuses()
                delay(1000)
            }
        }
    }

    fun delete(record: DownloadEntity) = viewModelScope.launch { app.downloadRepository.delete(record) }
}

class ExtensionsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as VibeChromeApp

    val extensions: StateFlow<List<InstalledExtension>> = app.extensionEngine.extensions

    fun install(uri: android.net.Uri, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = app.extensionEngine.installFromUri(uri)
            onResult(
                result.isSuccess,
                result.exceptionOrNull()?.message ?: result.getOrNull()?.name ?: ""
            )
        }
    }

    fun installFolder(uri: android.net.Uri, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = app.extensionEngine.installFromDirectoryUri(uri)
            onResult(
                result.isSuccess,
                result.exceptionOrNull()?.message ?: result.getOrNull()?.name ?: ""
            )
        }
    }

    fun setEnabled(id: String, enabled: Boolean) = app.extensionEngine.setEnabled(id, enabled)

    fun delete(id: String) = app.extensionEngine.delete(id)

    fun formatLabel(format: ExtensionFormat): String =
        when (format) {
            ExtensionFormat.CHROME -> "Chrome"
            ExtensionFormat.FIREFOX -> "Firefox (XPI)"
        }
}
