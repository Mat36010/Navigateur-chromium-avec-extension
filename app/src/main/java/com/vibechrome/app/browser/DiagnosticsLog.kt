package com.vibechrome.app.browser

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DiagnosticsLog {

    data class Entry(val timestamp: Long, val kind: String, val message: String)

    private const val MAX_ENTRIES = 200
    private val formatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private val mutableEntries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = mutableEntries.asStateFlow()

    fun log(kind: String, message: String) {
        synchronized(this) {
            val updated = ArrayList<Entry>(mutableEntries.value.size + 1)
            updated.add(Entry(System.currentTimeMillis(), kind, message))
            updated.addAll(mutableEntries.value)
            mutableEntries.value = updated.take(MAX_ENTRIES)
        }
    }

    fun clear() {
        synchronized(this) {
            mutableEntries.value = emptyList()
        }
    }

    fun dump(): String {
        return synchronized(this) {
            mutableEntries.value.joinToString("\n") { entry ->
                "[${formatter.format(Date(entry.timestamp))}] ${entry.kind} - ${entry.message}"
            }
        }
    }
}
