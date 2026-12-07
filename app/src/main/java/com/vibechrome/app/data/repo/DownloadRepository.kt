package com.vibechrome.app.data.repo

import android.app.DownloadManager
import android.content.Context
import android.os.Environment
import com.vibechrome.app.diagnostics.DiagnosticCategory
import com.vibechrome.app.diagnostics.DiagnosticLevel
import com.vibechrome.app.diagnostics.DiagnosticLogger
import com.vibechrome.app.data.db.DownloadDao
import com.vibechrome.app.data.db.DownloadEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLDecoder

class DownloadRepository(
    private val context: Context,
    private val downloadDao: DownloadDao
) {

    private val lastStatuses = HashMap<Long, String>()

    fun observeAll() = downloadDao.observeAll()

    suspend fun enqueue(
        url: String,
        contentDisposition: String?,
        mimeType: String?,
        userAgent: String? = null
    ): Long = withContext(Dispatchers.IO) {
        val fileName = uniqueFileName(resolveFileName(url, contentDisposition))
        val request = DownloadManager.Request(android.net.Uri.parse(url))
            .setTitle(fileName)
            .setDescription("Téléchargement VibeChrome")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setMimeType(mimeType ?: "application/octet-stream")
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
        runCatching {
            android.webkit.CookieManager.getInstance().getCookie(url)
                ?.takeIf { it.isNotBlank() }
                ?.let { request.addRequestHeader("Cookie", it) }
        }
        if (!userAgent.isNullOrBlank()) {
            runCatching { request.addRequestHeader("User-Agent", userAgent) }
        }

        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val downloadId = try {
            manager.enqueue(request)
        } catch (e: SecurityException) {
            val fallback = DownloadManager.Request(android.net.Uri.parse(url))
                .setTitle(fileName)
                .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
            manager.enqueue(fallback)
        }

        DiagnosticLogger.log(
            DiagnosticCategory.DOWNLOADS,
            DiagnosticLevel.INFO,
            "Téléchargement démarré : $fileName"
        )
        downloadDao.insert(
            DownloadEntity(
                downloadId = downloadId,
                url = url,
                fileName = fileName,
                mimeType = mimeType ?: "application/octet-stream",
                status = "EN_COURS",
                progress = 0,
                timestamp = System.currentTimeMillis()
            )
        )
        downloadId
    }

    suspend fun refreshStatuses() = withContext(Dispatchers.IO) {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val query = DownloadManager.Query()
        val cursor = manager.query(query)
        cursor.use { c ->
            val map = HashMap<Long, Pair<Int, Int>>()
            while (c.moveToNext()) {
                val id = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID))
                val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val bytes = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                val progress = if (total > 0) ((bytes * 100) / total).toInt().coerceIn(0, 100) else 0
                map[id] = status to progress
            }
            map.forEach { (downloadId, state) ->
                val (status, progress) = state
                val label = when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> "TERMINÉ"
                    DownloadManager.STATUS_FAILED -> "ÉCHEC"
                    DownloadManager.STATUS_PAUSED -> "EN PAUSE"
                    else -> "EN_COURS"
                }
                if (lastStatuses[downloadId] != label) {
                    lastStatuses[downloadId] = label
                    val level = when (label) {
                        "ÉCHEC" -> DiagnosticLevel.ERROR
                        "TERMINÉ" -> DiagnosticLevel.INFO
                        "EN PAUSE" -> DiagnosticLevel.WARN
                        else -> DiagnosticLevel.INFO
                    }
                    DiagnosticLogger.log(DiagnosticCategory.DOWNLOADS, level, "Téléchargement $downloadId : $label ($progress%)")
                }
                downloadDao.updateStatus(downloadId, label, progress)
            }
        }
    }

    suspend fun delete(record: DownloadEntity) = downloadDao.deleteById(record.id)

    private fun uniqueFileName(fileName: String): String {
        val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val dot = fileName.lastIndexOf('.')
        val base = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot) else ""
        var candidate = fileName
        var index = 1
        while (java.io.File(publicDir, candidate).exists() && index < 100) {
            candidate = "$base ($index)$ext"
            index++
        }
        return candidate
    }

    private fun resolveFileName(url: String, contentDisposition: String?): String {
        contentDisposition?.let { cd ->
            Regex("filename\\*?=(?:UTF-8''|\")?([^\";]+)").find(cd)?.let { m ->
                return URLDecoder.decode(m.groupValues[1].trim(), "UTF-8")
            }
        }
        val lastSegment = url.substringBefore('?').substringAfterLast('/')
        return if (lastSegment.isNotBlank() && lastSegment.contains('.')) lastSegment
        else "download_${System.currentTimeMillis()}.bin"
    }
}
