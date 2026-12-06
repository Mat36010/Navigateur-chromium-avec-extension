package com.vibe.chrome.diagnostics

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

enum class DiagnosticCategory(val label: String) {
    SYSTEM("Système"),
    WEBVIEW("WebView"),
    EXTENSION("Extensions"),
    NETWORK("Réseau"),
    DOWNLOAD("Téléchargements")
}

enum class DiagnosticLevel { INFO, WARN, ERROR }

data class DiagnosticEvent(
    val timestamp: Long,
    val category: DiagnosticCategory,
    val level: DiagnosticLevel,
    val message: String
) {
    fun formatted(): String {
        val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(timestamp))
        return "$time [${category.name}][${level.name}] $message"
    }
}

object DiagnosticRepository {

    const val MAX_EVENTS = 500

    private val buffer = ArrayDeque<DiagnosticEvent>(MAX_EVENTS)
    private val _events = MutableStateFlow<List<DiagnosticEvent>>(emptyList())
    val events: StateFlow<List<DiagnosticEvent>> = _events

    fun log(category: DiagnosticCategory, level: DiagnosticLevel, message: String) {
        val event = DiagnosticEvent(System.currentTimeMillis(), category, level, message)
        synchronized(this) {
            buffer.addLast(event)
            while (buffer.size > MAX_EVENTS) {
                buffer.removeFirst()
            }
            _events.value = buffer.toList()
        }
    }

    fun log(tag: String, message: String) {
        val (category, level) = when (tag) {
            "browser" -> DiagnosticCategory.WEBVIEW to DiagnosticLevel.INFO
            "ext" -> DiagnosticCategory.EXTENSION to DiagnosticLevel.INFO
            "inject" -> DiagnosticCategory.EXTENSION to DiagnosticLevel.INFO
            "bridge" -> DiagnosticCategory.EXTENSION to DiagnosticLevel.WARN
            "network" -> DiagnosticCategory.NETWORK to DiagnosticLevel.WARN
            "download" -> DiagnosticCategory.DOWNLOAD to DiagnosticLevel.INFO
            "crash" -> DiagnosticCategory.SYSTEM to DiagnosticLevel.ERROR
            else -> DiagnosticCategory.SYSTEM to DiagnosticLevel.INFO
        }
        log(category, level, message)
    }

    fun snapshot(): List<DiagnosticEvent> = _events.value

    fun clear() {
        synchronized(this) {
            buffer.clear()
            _events.value = emptyList()
        }
    }

    fun filtered(
        category: DiagnosticCategory?,
        level: DiagnosticLevel?,
        query: String
    ): List<DiagnosticEvent> {
        return _events.value.filter { event ->
            val categoryOk = category == null || event.category == category
            val levelOk = level == null || event.level == level
            val queryOk = query.isBlank() || event.message.contains(query, ignoreCase = true)
            categoryOk && levelOk && queryOk
        }
    }

    fun formattedLogs(filteredEvents: List<DiagnosticEvent>): String {
        return filteredEvents.joinToString(separator = "\n") { it.formatted() }
    }

    fun exportTo(file: File): Boolean {
        return try {
            file.parentFile?.mkdirs()
            file.writeText(_events.value.joinToString(separator = "\n") { it.formatted() })
            log(DiagnosticCategory.SYSTEM, DiagnosticLevel.INFO, "Logs exportés vers ${file.name}")
            true
        } catch (error: Exception) {
            log(DiagnosticCategory.SYSTEM, DiagnosticLevel.ERROR, "Export impossible: ${error.message}")
            false
        }
    }

    fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            log(DiagnosticCategory.SYSTEM, DiagnosticLevel.ERROR, "Crash Thread=${thread.name}: ${throwable.javaClass.name}: ${throwable.message}")
            val stack = throwable.stackTrace.take(25).joinToString("\n") { "    at $it" }
            log(DiagnosticCategory.SYSTEM, DiagnosticLevel.ERROR, stack)
            throwable.cause?.let { cause ->
                log(DiagnosticCategory.SYSTEM, DiagnosticLevel.ERROR, "Caused by: ${cause.javaClass.name}: ${cause.message}")
            }
            previous?.uncaughtException(thread, throwable)
        }
    }
}
