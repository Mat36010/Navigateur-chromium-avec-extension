package com.vibechrome.app

import android.app.Application
import androidx.room.Room
import com.vibechrome.app.browser.TabManager
import com.vibechrome.app.diagnostics.DiagnosticLogger
import com.vibechrome.app.browser.TrackerBlocker
import com.vibechrome.app.data.db.VibeChromeDatabase
import com.vibechrome.app.data.prefs.BrowserSettings
import com.vibechrome.app.data.prefs.SettingsRepository
import com.vibechrome.app.data.repo.BookmarkRepository
import com.vibechrome.app.data.repo.DownloadRepository
import com.vibechrome.app.data.repo.HistoryRepository
import com.vibechrome.app.extensions.HybridExtensionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class VibeChromeApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: VibeChromeDatabase by lazy {
        Room.databaseBuilder(this, VibeChromeDatabase::class.java, "vibechrome.db")
            .fallbackToDestructiveMigration()
            .build()
    }

    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val historyRepository: HistoryRepository by lazy { HistoryRepository(database.historyDao()) }
    val bookmarkRepository: BookmarkRepository by lazy { BookmarkRepository(database.bookmarkDao()) }
    val downloadRepository: DownloadRepository by lazy { DownloadRepository(this, database.downloadDao()) }
    val trackerBlocker: TrackerBlocker by lazy { TrackerBlocker() }
    val extensionEngine: HybridExtensionEngine by lazy { HybridExtensionEngine(this) }

    @Volatile
    var latestSettings: BrowserSettings = BrowserSettings()
        private set

    val tabManager: TabManager by lazy {
        TabManager(
            context = this,
            settingsProvider = { latestSettings },
            engine = extensionEngine,
            blocker = trackerBlocker,
            historyRepository = historyRepository,
            downloadRepository = downloadRepository
        )
    }

    override fun onCreate() {
        super.onCreate()
        DiagnosticLogger.configure(maxEntries = 500)
        CrashReporter.install(this)
        appScope.launch {
            settingsRepository.settings.collectLatest { latestSettings = it }
        }
        appScope.launch {
            val prefs = getSharedPreferences("app_flags", MODE_PRIVATE)
            if (!prefs.getBoolean("extensions_installed", false)) {
                extensionEngine.installBundledExtensions()
                prefs.edit().putBoolean("extensions_installed", true).apply()
            }
        }
    }
}
