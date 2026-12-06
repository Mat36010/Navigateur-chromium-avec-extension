package com.vibe.chrome.diagnostics

import java.io.File
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

object DiagnosticBuffer {

    private const val MAX_LINES = 800
    private val lines = ArrayDeque<String>(MAX_LINES)
    private val timestampFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    @Volatile
    var version: Int = 0
        private set

    @Synchronized
    fun log(tag: String, message: String) {
        val line = "${timestampFormat.format(Date())} [$tag] $message"
        lines.addLast(line)
        while (lines.size > MAX_LINES) {
            lines.removeFirst()
        }
        version++
    }

    @Synchronized
    fun snapshot(): List<String> = lines.toList()

    @Synchronized
    fun clear() {
        lines.clear()
        version++
    }

    @Synchronized
    fun exportTo(file: File): Boolean {
        return try {
            file.parentFile?.mkdirs()
            file.writeText(lines.joinToString(separator = "\n"))
            true
        } catch (error: Exception) {
            log("diag", "Export impossible: ${error.message}")
            false
        }
    }

    fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            log("crash", "Thread=${thread.name}: ${throwable.javaClass.name}: ${throwable.message}")
            val stack = throwable.stackTrace.take(25).joinToString("\n") { "    at $it" }
            log("crash", stack)
            throwable.cause?.let { cause ->
                log("crash", "Caused by: ${cause.javaClass.name}: ${cause.message}")
            }
            previous?.uncaughtException(thread, throwable)
        }
    }
}
