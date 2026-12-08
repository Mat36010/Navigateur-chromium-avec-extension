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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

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

    /**
     * Télécharge et installe la dernière version officielle de uBlock Origin
     * (build Chromium, GitHub gorhill/uBlock). Le filtrage réseau reste assuré
     * par le bloqueur natif AdBlockEngine (EasyList) ; uBO apporte son popup,
     * ses listes dynamiques et son interface.
     */
    fun installUblockOrigin(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val api = URL("https://api.github.com/repos/gorhill/uBlock/releases/latest")
                    val conn = api.openConnection() as HttpURLConnection
                    conn.connectTimeout = 10000
                    conn.readTimeout = 10000
                    conn.setRequestProperty("Accept", "application/vnd.github+json")
                    val json = conn.inputStream.bufferedReader().use { JSONObject(it.readText()) }
                    conn.disconnect()
                    val assets = json.optJSONArray("assets") ?: error("Aucune version disponible")
                    var zipUrl: String? = null
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name")
                        if (name.endsWith(".chromium.zip")) {
                            zipUrl = asset.optString("browser_download_url")
                            break
                        }
                    }
                    zipUrl ?: error("Build Chromium introuvable dans la dernière version")
                    val zip = File(app.cacheDir, "ublock_origin.chromium.zip")
                    val dl = URL(zipUrl).openConnection() as HttpURLConnection
                    dl.connectTimeout = 10000
                    dl.readTimeout = 60000
                    dl.inputStream.use { input ->
                        zip.outputStream().use { output -> input.copyTo(output) }
                    }
                    dl.disconnect()
                    val installed = app.extensionEngine.installFromUri(android.net.Uri.fromFile(zip))
                    zip.delete()
                    installed.getOrThrow()
                }
            }
            onResult(
                result.isSuccess,
                result.exceptionOrNull()?.message ?: result.getOrNull()?.name ?: "uBlock Origin"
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
