package com.vibechrome.app.update

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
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
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "VibeChrome-${info.versionName}.apk")
                setMimeType("application/vnd.android.package-archive")
            }
            dm.enqueue(request)
            Toast.makeText(
                context,
                "Téléchargement de VibeChrome ${info.versionName} lancé",
                Toast.LENGTH_SHORT
            ).show()
        }.onFailure {
            Toast.makeText(context, "Échec du téléchargement : ${it.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
