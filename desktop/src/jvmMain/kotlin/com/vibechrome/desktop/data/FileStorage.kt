package com.vibechrome.desktop.data

import com.vibechrome.desktop.model.DownloadItem
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class FileStorage(private val baseDir: File) {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    init {
        baseDir.mkdirs()
    }

    private val downloadsFile: File get() = File(baseDir, "downloads.json")

    fun loadDownloads(): List<DownloadItem> =
        runCatching {
            if (downloadsFile.exists()) {
                json.decodeFromString<List<DownloadItem>>(downloadsFile.readText())
            } else emptyList()
        }.getOrDefault(emptyList())

    fun saveDownloads(items: List<DownloadItem>) {
        runCatching {
            downloadsFile.writeText(json.encodeToString(items))
        }
    }
}
