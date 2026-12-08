package com.vibechrome.desktop.data

import com.vibechrome.desktop.model.DownloadItem
import com.vibechrome.desktop.model.DownloadState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class DesktopDownloadManager(
    private val targetDir: File,
    private val storage: FileStorage
) : DownloadsController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _items = MutableStateFlow<List<DownloadItem>>(emptyList())
    override val items: StateFlow<List<DownloadItem>> = _items

    private var nextId = System.currentTimeMillis()

    fun restore() {
        val saved = storage.loadDownloads()
        _items.value = saved.filter { it.state == DownloadState.DONE || it.state == DownloadState.FAILED }
    }

    override fun startDownload(url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return
        scope.launch {
            try {
                runDownload(cleanUrl)
            } catch (t: Throwable) {
                failCurrent(cleanUrl, t.message ?: "Erreur inconnue")
            }
        }
    }

    private fun runDownload(url: String) {
        targetDir.mkdirs()
        var connection: HttpURLConnection? = null
        try {
            var current = url
            var redirects = 0
            var fileName: String? = null
            var total: Long = -1L

            while (redirects < 5) {
                val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15000
                    readTimeout = 30000
                    setRequestProperty("User-Agent", "Mozilla/5.0 VibeChromeDesktop/1.0")
                }
                connection = conn
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank()) throw IOException("Redirection invalide")
                    current = URL(URL(current), location).toString()
                    redirects++
                    continue
                }
                if (code !in 200..299) throw IOException("HTTP $code")
                fileName = parseFileName(current, conn.getHeaderField("Content-Disposition"))
                total = conn.contentLengthLong
                break
            }

            val item = DownloadItem(
                id = nextId++,
                url = url,
                fileName = fileName ?: "download.bin",
                filePath = "",
                totalBytes = total,
                state = DownloadState.IN_PROGRESS
            )
            item.filePath = File(targetDir, item.fileName).absolutePath
            _items.update { it + item }
            storage.saveDownloads(_items.value)

            val input = connection!!.inputStream
            val outFile = uniqueFile(File(targetDir, item.fileName))
            item.fileName = outFile.name
            item.filePath = outFile.absolutePath

            var received = 0L
            input.use { ins ->
                outFile.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        if (item.state == DownloadState.CANCELLED) return
                        val read = ins.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        received += read
                        item.receivedBytes = received
                        publish(item)
                    }
                }
            }
            item.state = DownloadState.DONE
            publish(item)
            storage.saveDownloads(_items.value)
        } finally {
            connection?.disconnect()
        }
    }

    private fun publish(item: DownloadItem) {
        _items.update { list -> list.map { if (it.id == item.id) item.copy() else it } }
    }

    private fun failCurrent(url: String, message: String) {
        _items.update { list ->
            list.map {
                if (it.url == url && it.state == DownloadState.IN_PROGRESS) {
                    it.copy(state = DownloadState.FAILED)
                } else it
            }
        }
        storage.saveDownloads(_items.value)
        println("T\u00e9l\u00e9chargement \u00e9chou\u00e9 ($url) : $message")
    }

    override fun cancel(id: Long) {
        _items.update { list ->
            list.map { if (it.id == id && it.state == DownloadState.IN_PROGRESS) {
                it.copy(state = DownloadState.CANCELLED)
            } else it }
        }
        storage.saveDownloads(_items.value)
    }

    override fun remove(id: Long) {
        _items.update { list -> list.filterNot { it.id == id } }
        storage.saveDownloads(_items.value)
    }

    private fun uniqueFile(candidate: File): File {
        if (!candidate.exists()) return candidate
        val name = candidate.nameWithoutExtension
        val ext = candidate.extension
        for (i in 1..100) {
            val next = File(candidate.parentFile, "$name ($i)" + if (ext.isEmpty()) "" else ".$ext")
            if (!next.exists()) return next
        }
        return File(candidate.parentFile, "$name-${System.currentTimeMillis()}")
    }

    private fun parseFileName(url: String, contentDisposition: String?): String {
        val cd = contentDisposition
        if (!cd.isNullOrBlank()) {
            val utf8 = Regex("filename\\*=UTF-8''([^;]+)").find(cd)?.groupValues?.get(1)
            if (utf8 != null) return sanitize(java.net.URLDecoder.decode(utf8, "UTF-8"))
            val plain = Regex("filename=\"?([^\";]+)\"?").find(cd)?.groupValues?.get(1)
            if (plain != null) return sanitize(plain)
        }
        val path = url.substringBefore('?').substringBefore('#')
        val last = path.substringAfterLast('/')
        return if (last.isNotBlank()) sanitize(last) else "download-" + System.currentTimeMillis() + ".bin"
    }

    private fun sanitize(name: String): String =
        name.replace('/', '_').replace('\\', '_').ifBlank { "download.bin" }
}
