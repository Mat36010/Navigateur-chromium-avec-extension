package com.vibechrome.app.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String,
    val notes: String
)

object UpdateChecker {

    private const val MANIFEST_URL =
        "https://mat36010.github.io/Navigateur-chromium-avec-extension/latest.json"

    suspend fun check(): UpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = URL(MANIFEST_URL).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("Cache-Control", "no-cache")
            try {
                if (conn.responseCode != 200) return@runCatching null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                UpdateInfo(
                    versionName = json.getString("versionName"),
                    versionCode = json.optInt("versionCode", 0),
                    apkUrl = json.getString("apkUrl"),
                    notes = json.optString("notes", "")
                )
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    fun isNewer(remote: String, local: String): Boolean {
        val r = remote.split('.').map { it.trim().toIntOrNull() ?: 0 }
        val l = local.split('.').map { it.trim().toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(r.size, l.size)) {
            val rv = r.getOrElse(i) { 0 }
            val lv = l.getOrElse(i) { 0 }
            if (rv != lv) return rv > lv
        }
        return false
    }

    fun downloadApk(context: Context, info: UpdateInfo) {
        runCatching {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val request = DownloadManager.Request(Uri.parse(info.apkUrl)).apply {
                setTitle("VibeChrome-${info.versionName}.apk")
                setDescription("Mise à jour de VibeChrome")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "VibeChrome-${info.versionName}.apk")
                setMimeType("application/vnd.android.package-archive")
            }
            val downloadId = dm.enqueue(request)
            Toast.makeText(
                context,
                "Téléchargement de VibeChrome ${info.versionName} lancé — l'installation s'ouvrira à la fin",
                Toast.LENGTH_LONG
            ).show()
            observeAndInstall(context, info, downloadId)
        }.onFailure {
            Toast.makeText(context, "Échec du téléchargement : ${it.message}", Toast.LENGTH_LONG).show()
            openInBrowser(context, info.apkUrl)
        }
    }

    private fun observeAndInstall(context: Context, info: UpdateInfo, downloadId: Long) {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val handler = Handler(Looper.getMainLooper())
        val appContext = context.applicationContext
        val deadline = android.os.SystemClock.elapsedRealtime() + 10 * 60_000L

        fun poll() {
            val finished = runCatching {
                val cursor = dm.query(DownloadManager.Query().setFilterById(downloadId))
                var done = false
                if (cursor != null && cursor.moveToFirst()) {
                    val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    when (status) {
                        DownloadManager.STATUS_SUCCESSFUL -> {
                            done = true
                            openInstaller(appContext, info)
                        }
                        DownloadManager.STATUS_FAILED -> {
                            done = true
                            Toast.makeText(
                                appContext,
                                "Téléchargement de la mise à jour échoué — réessaie ou télécharge depuis le site",
                                Toast.LENGTH_LONG
                            ).show()
                            openInBrowser(appContext, info.apkUrl)
                        }
                        DownloadManager.STATUS_PAUSED -> {
                            if (SystemClock.elapsedRealtime() > deadline) {
                                done = true
                                Toast.makeText(
                                    appContext,
                                    "Téléchargement bloqué — ouvre la mise à jour depuis le site",
                                    Toast.LENGTH_LONG
                                ).show()
                                openInBrowser(appContext, info.apkUrl)
                            }
                        }
                    }
                }
                cursor?.close()
                done
            }.getOrDefault(true)
            if (!finished && SystemClock.elapsedRealtime() <= deadline) {
                handler.postDelayed({ poll() }, 1000)
            }
        }
        handler.postDelayed({ poll() }, 1000)
    }

    private fun openInstaller(context: Context, info: UpdateInfo) {
        runCatching {
            val file = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                "VibeChrome-${info.versionName}.apk"
            )
            if (!file.isFile) error("APK introuvable : ${file.absolutePath}")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(
                context,
                "APK téléchargé — ouvre-le depuis les Téléchargements pour l'installer",
                Toast.LENGTH_LONG
            ).show()
            openInBrowser(context, info.apkUrl)
        }
    }

    private fun openInBrowser(context: Context, url: String) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
