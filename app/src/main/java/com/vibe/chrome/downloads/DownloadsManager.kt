package com.vibe.chrome.downloads

import com.vibe.chrome.diagnostics.DiagnosticCategory
import com.vibe.chrome.diagnostics.DiagnosticLevel
import com.vibe.chrome.diagnostics.DiagnosticRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

enum class DownloadState { ACTIVE, DONE, FAILED, CANCELLED }

data class DownloadItem(
    val id: Long,
    val url: String,
    val fileName: String,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val state: DownloadState,
    val error: String? = null
) {
    val progress: Float
        get() = if (totalBytes > 0) (bytesDownloaded.toDouble() / totalBytes).toFloat().coerceIn(0f, 1f) else 0f
}

class DownloadsManager(private val downloadDir: File) {

    private val jobs = ConcurrentHashMap<Long, Job>()
    private val counter = AtomicLong(System.currentTimeMillis())

    private val _items = MutableStateFlow<List<DownloadItem>>(emptyList())
    val items: StateFlow<List<DownloadItem>> = _items

    fun startDownload(url: String, suggestedName: String? = null): Long {
        val id = counter.incrementAndGet()
        val fileName = sanitizeFileName(suggestedName ?: guessFileName(url))
        updateItem { existing -> if (existing.id == id) itemFor(id, url, fileName) else existing }
        _items.value = _items.value.filterNot { it.id == id } + DownloadItem(id, url, fileName, 0L, -1L, DownloadState.ACTIVE)
        DiagnosticRepository.log("download", "Démarrage: $fileName ($url)")
        jobs[id] = CoroutineScope(Dispatchers.IO).launch {
            runDownload(id, url, fileName)
        }
        return id
    }

    fun cancel(id: Long) {
        jobs[id]?.cancel()
        updateItem { if (it.id == id) it.copy(state = DownloadState.CANCELLED, error = "Annulé") else it }
        DiagnosticRepository.log("download", "Annulé #$id")
    }

    fun clearFinished() {
        _items.value = _items.value.filter { it.state == DownloadState.ACTIVE }
    }

    fun completedFiles(): List<File> {
        return downloadDir.listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()
    }

    private suspend fun runDownload(id: Long, url: String, fileName: String) {
        var connection: HttpURLConnection? = null
        var target = url
        try {
            withContext(Dispatchers.IO) {
                downloadDir.mkdirs()
                val outFile = File(downloadDir, fileName)
                var redirects = 0
                while (true) {
                    val conn = URL(target).openConnection() as HttpURLConnection
                    connection = conn
                    conn.instanceFollowRedirects = false
                    conn.connectTimeout = 15000
                    conn.readTimeout = 30000
                    val code = conn.responseCode
                    if (code in 300..399) {
                        redirects++
                        if (redirects > 10) throw IOException("Trop de redirections")
                        target = conn.getHeaderField("Location") ?: throw IOException("Redirection sans Location")
                        conn.disconnect()
                        continue
                    }
                    if (code !in 200..299) throw IOException("HTTP $code")
                    val total = conn.contentLengthLong
                    updateItem { if (it.id == id) it.copy(totalBytes = total) else it }
                    conn.inputStream.use { input ->
                        outFile.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var read = input.read(buffer)
                            var bytes = 0L
                            while (read >= 0) {
                                if (!currentCoroutineContext().isActive) {
                                    throw IOException("Annulé")
                                }
                                output.write(buffer, 0, read)
                                bytes += read
                                updateItem {
                                    if (it.id == id) it.copy(bytesDownloaded = bytes, totalBytes = if (total > 0) total else -1L) else it
                                }
                                read = input.read(buffer)
                            }
                        }
                    }
                    break
                }
                updateItem { if (it.id == id) it.copy(state = DownloadState.DONE) else it }
                DiagnosticRepository.log("download", "Terminé: $fileName")
                saveToPublicDownloads(outFile)
            }
        } catch (error: Exception) {
            val state = if (error.message == "Annulé") DownloadState.CANCELLED else DownloadState.FAILED
            updateItem { if (it.id == id) it.copy(state = state, error = error.message ?: "Erreur inconnue") else it }
            DiagnosticRepository.log(
                DiagnosticCategory.DOWNLOAD,
                if (state == DownloadState.CANCELLED) DiagnosticLevel.WARN else DiagnosticLevel.ERROR,
                "Échec $fileName: ${error.message}"
            )
        } finally {
            connection?.disconnect()
            jobs.remove(id)
        }
    }

    private fun saveToPublicDownloads(file: File) {
        try {
            val downloads = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
            if (!downloads.canWrite()) return
            val target = File(downloads, file.name)
            file.copyTo(target, overwrite = true)
            DiagnosticRepository.log("download", "Copié dans Download/: ${target.name}")
        } catch (error: Exception) {
            DiagnosticRepository.log("download", "Copie Download/ ignorée: ${error.message}")
        }
    }

    private fun updateItem(transform: (DownloadItem) -> DownloadItem) {
        _items.value = _items.value.map(transform)
    }

    private fun itemFor(id: Long, url: String, fileName: String): DownloadItem =
        DownloadItem(id, url, fileName, 0L, -1L, DownloadState.ACTIVE)

    private fun guessFileName(url: String): String {
        val path = url.substringBefore('?').substringBefore('#')
        val name = path.substringAfterLast('/')
        return if (name.isNotBlank() && name.contains('.')) name else "download_${System.currentTimeMillis()}.bin"
    }

    private fun sanitizeFileName(name: String): String {
        return name.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "download.bin" }
    }
}
