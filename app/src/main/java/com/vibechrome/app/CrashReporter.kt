package com.vibechrome.app

import android.content.Context
import com.vibechrome.app.diagnostics.DiagnosticCategory
import com.vibechrome.app.diagnostics.DiagnosticLevel
import com.vibechrome.app.diagnostics.DiagnosticLogger
import com.vibechrome.app.ui.screens.BuildInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

object CrashReporter {

    data class Report(val message: String, val stackTrace: String, val timestamp: Long)

    private const val FILE_NAME = "last_crash.txt"

    private val mutableReport = MutableStateFlow<Report?>(null)
    val report: StateFlow<Report?> = mutableReport.asStateFlow()

    fun install(context: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                save(context, throwable)
                DiagnosticLogger.log(
                    DiagnosticCategory.SYSTEM,
                    DiagnosticLevel.ERROR,
                    "Crash : ${throwable.message ?: throwable.javaClass.simpleName}"
                )
            }
            previous?.uncaughtException(thread, throwable)
        }
        load(context)
    }

    fun consume(): Report? {
        val current = mutableReport.value
        mutableReport.value = null
        return current
    }

    fun clear(context: Context) {
        mutableReport.value = null
        File(context.filesDir, FILE_NAME).delete()
    }

    fun format(r: Report): String =
        "VibeChrome ${BuildInfo.VERSION_NAME}\n${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(r.timestamp))}\n\n${r.stackTrace}"

    private fun save(context: Context, throwable: Throwable) {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        File(context.filesDir, FILE_NAME).writeText(sw.toString())
    }

    private fun load(context: Context) {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.isFile) return
        val trace = runCatching { file.readText() }.getOrNull() ?: return
        if (trace.isBlank()) return
        val message = trace.lineSequence().firstOrNull()?.take(120) ?: "Erreur inconnue"
        mutableReport.value = Report(message = message, stackTrace = trace, timestamp = file.lastModified())
        DiagnosticLogger.log(DiagnosticCategory.SYSTEM, DiagnosticLevel.ERROR, "Crash précédent restauré : $message")
    }
}
