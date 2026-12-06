package com.vibe.chrome.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibe.chrome.diagnostics.DiagnosticBuffer
import com.vibe.chrome.downloads.DownloadState
import com.vibe.chrome.downloads.DownloadsManager
import com.vibe.chrome.settings.SearchEngines
import com.vibe.chrome.settings.SettingsRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DownloadsScreen(downloads: DownloadsManager) {
    val items by downloads.items.collectAsState()
    val completed = remember(items) { downloads.completedFiles() }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Téléchargements", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = { downloads.clearFinished() }) { Text("Nettoyer") }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items, key = { it.id }) { item ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.fileName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    when (item.state) {
                                        DownloadState.ACTIVE ->
                                            "${formatBytes(item.bytesDownloaded)}" +
                                                (if (item.totalBytes > 0) " / ${formatBytes(item.totalBytes)}" else "") +
                                                (if (item.totalBytes > 0) " (${(item.progress * 100).toInt()}%)" else "")
                                        DownloadState.DONE -> "Terminé"
                                        DownloadState.CANCELLED -> "Annulé"
                                        DownloadState.FAILED -> "Échec : ${item.error ?: "inconnu"}"
                                    },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (item.state == DownloadState.ACTIVE) {
                                IconButton(onClick = { downloads.cancel(item.id) }) {
                                    Icon(Icons.Filled.Cancel, contentDescription = "Annuler", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        if (item.state == DownloadState.ACTIVE) {
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { if (item.totalBytes > 0) item.progress else 0f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
            if (completed.isNotEmpty()) {
                item {
                    Text(
                        "Fichiers disponibles dans Download/ :",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                items(completed, key = { it.absolutePath }) { file ->
                    Text(
                        "• ${file.name} (${formatBytes(file.length())})",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(settings: SettingsRepository, onThemeChanged: () -> Unit) {
    var engineId by remember { mutableStateOf(settings.searchEngineId) }
    var homepage by remember { mutableStateOf(settings.homepage) }
    var javascriptEnabled by remember { mutableStateOf(settings.javascriptEnabled) }
    var desktopMode by remember { mutableStateOf(settings.desktopMode) }
    var blockImages by remember { mutableStateOf(settings.blockImages) }
    var themeMode by remember { mutableStateOf(settings.themeMode) }
    var extensionsEnabled by remember { mutableStateOf(settings.extensionsEnabled) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Paramètres", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))

        Text("Moteur de recherche", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            SearchEngines.ALL.take(3).forEach { engine ->
                FilterChip(
                    selected = engineId == engine.id,
                    onClick = {
                        engineId = engine.id
                        settings.searchEngineId = engine.id
                    },
                    label = { Text(engine.label, fontSize = 12.sp) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            SearchEngines.ALL.drop(3).forEach { engine ->
                FilterChip(
                    selected = engineId == engine.id,
                    onClick = {
                        engineId = engine.id
                        settings.searchEngineId = engine.id
                    },
                    label = { Text(engine.label, fontSize = 12.sp) }
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = homepage,
            onValueChange = {
                homepage = it
                settings.homepage = it
            },
            label = { Text("Page d'accueil") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(Modifier.height(10.dp))
        SettingSwitch("JavaScript", javascriptEnabled) {
            javascriptEnabled = it
            settings.javascriptEnabled = it
        }
        SettingSwitch("Mode bureau (user-agent desktop)", desktopMode) {
            desktopMode = it
            settings.desktopMode = it
        }
        SettingSwitch("Bloquer les images (économie de données)", blockImages) {
            blockImages = it
            settings.blockImages = it
        }
        SettingSwitch("Moteur d'extensions actif", extensionsEnabled) {
            extensionsEnabled = it
            settings.extensionsEnabled = it
        }

        Spacer(Modifier.height(12.dp))
        Text("Thème", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                ThemeMode.SYSTEM to "Système",
                ThemeMode.DARK to "Sombre",
                ThemeMode.LIGHT to "Clair"
            ).forEach { (mode, label) ->
                FilterChip(
                    selected = themeMode == mode,
                    onClick = {
                        themeMode = mode
                        settings.themeMode = mode
                        onThemeChanged()
                    },
                    label = { Text(label, fontSize = 12.sp) }
                )
            }
        }
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun DiagnosticsScreen() {
    var version by remember { mutableStateOf(DiagnosticBuffer.version) }
    val logs = remember(version) { DiagnosticBuffer.snapshot() }
    var filter by remember { mutableStateOf("") }
    var exportMessage by remember { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current
    val context = androidx.compose.ui.platform.LocalContext.current

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Diagnostic", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Row {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(logs.joinToString("\n")))
                }) { Text("Copier") }
                TextButton(onClick = {
                    val dir = java.io.File(context.getExternalFilesDir(null), "logs")
                    val file = java.io.File(dir, "vibechrome-${System.currentTimeMillis()}.log")
                    val ok = DiagnosticBuffer.exportTo(file)
                    exportMessage = if (ok) "Exporté : ${file.absolutePath}" else "Échec de l'export"
                    version = DiagnosticBuffer.version
                }) { Text("Exporter") }
                TextButton(onClick = {
                    DiagnosticBuffer.clear()
                    version = DiagnosticBuffer.version
                }) { Text("Effacer") }
            }
        }
        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            label = { Text("Filtrer (tag ou texte)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        exportMessage?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, fontSize = 11.sp, color = SuccessColor)
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items(logs.filter { filter.isBlank() || it.contains(filter, ignoreCase = true) }) { line ->
                Text(
                    line,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = when {
                        line.contains("[crash]") || line.contains("[inject] Erreur") -> ErrorColor
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 0) return "?"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1 -> String.format(Locale.US, "%.1f Mo", mb)
        kb >= 1 -> String.format(Locale.US, "%.0f Ko", kb)
        else -> "$bytes o"
    }
}

