package com.vibechrome.desktop.model

import kotlinx.serialization.Serializable

@Serializable
data class DownloadItem(
    val id: Long,
    val url: String,
    var fileName: String,
    var filePath: String,
    var receivedBytes: Long = 0L,
    var totalBytes: Long = -1L,
    var state: DownloadState = DownloadState.IN_PROGRESS,
    var startedAt: Long = 0L
)

@Serializable
enum class DownloadState {
    IN_PROGRESS, DONE, FAILED, CANCELLED
}

@Serializable
data class HistoryEntry(
    val url: String,
    val title: String,
    val visitedAt: Long
)

@Serializable
data class Bookmark(
    val url: String,
    val title: String,
    val addedAt: Long
)
