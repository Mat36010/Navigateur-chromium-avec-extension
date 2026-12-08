package com.vibechrome.app.diagnostics

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DiagnosticCategory(val label: String) {
    SYSTEM("Système"),
    WEBVIEW("WebView"),
    EXTENSIONS("Extensions"),
    NETWORK("Réseau"),
    DOWNLOADS("Téléchargements")
}

enum class DiagnosticLevel(val label: String) {
    INFO("INFO"),
    WARN("WARN"),
    ERROR("ERROR")
}

data class DiagnosticEntry(
    val timestamp: Long,
    val category: DiagnosticCategory,
    val level: DiagnosticLevel,
    val message: String
)

object DiagnosticLogger {

    private const val PREFS = "app_flags"
    private const val KEY_DEV_MODE = "developer_mode"
    private const val DEFAULT_MAX_ENTRIES = 500

    @Volatile
    private var maxEntries: Int = DEFAULT_MAX_ENTRIES

    private val formatter = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())

    private val mutableEntries = MutableStateFlow<List<DiagnosticEntry>>(emptyList())
    val entries: StateFlow<List<DiagnosticEntry>> = mutableEntries.asStateFlow()

    fun configure(maxEntries: Int) {
        this.maxEntries = maxEntries.coerceAtLeast(50)
    }

    fun log(category: DiagnosticCategory, level: DiagnosticLevel, message: String) {
        val entry = DiagnosticEntry(System.currentTimeMillis(), category, level, message.take(500))
        synchronized(this) {
            val updated = ArrayList<DiagnosticEntry>(mutableEntries.value.size + 1)
            updated.add(entry)
            updated.addAll(mutableEntries.value)
            mutableEntries.value = updated.take(maxEntries)
        }
    }

    fun clear() {
        synchronized(this) {
            mutableEntries.value = emptyList()
        }
    }

    fun dump(entries: List<DiagnosticEntry> = mutableEntries.value): String {
        return synchronized(this) {
            entries.joinToString("\n") { entry ->
                "[${formatter.format(Date(entry.timestamp))}] ${entry.level.label}/${entry.category.label} - ${entry.message}"
            }
        }
    }

    fun isDeveloperMode(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_DEV_MODE, false)

    fun setDeveloperMode(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DEV_MODE, enabled).apply()
    }
}
