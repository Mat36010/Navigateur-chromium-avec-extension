package com.vibechrome.desktop.data

import com.vibechrome.desktop.model.DownloadItem
import kotlinx.coroutines.flow.StateFlow

interface DownloadsController {
    val items: StateFlow<List<DownloadItem>>
    fun startDownload(url: String)
    fun cancel(id: Long)
    fun remove(id: Long)
}
