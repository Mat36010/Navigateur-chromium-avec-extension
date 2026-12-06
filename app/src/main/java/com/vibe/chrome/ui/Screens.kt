package com.vibe.chrome.ui

import android.app.ActivityManager
import android.os.Build
import android.webkit.WebSettings
import android.webkit.WebView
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.vibe.chrome.browser.BrowserViewModel
import com.vibe.chrome.diagnostics.DiagnosticCategory
import com.vibe.chrome.diagnostics.DiagnosticLevel
import com.vibe.chrome.diagnostics.DiagnosticRepository
import com.vibe.chrome.downloads.DownloadState
import com.vibe.chrome.downloads.DownloadsManager
import com.vibe.chrome.settings.SearchEngines
import com.vibe.chrome.settings.SettingsRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val VERSION_TAP_TARGET = 5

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
fun SettingsScreen(
    settings: SettingsRepository,
    onThemeChanged: () -> Unit,
    onOpenDiagnostic: () -> Unit
) {
    var engineId by remember { mutableStateOf(settings.searchEngineId) }
    var homepage by remember { mutableStateOf(settings.homepage) }
    var javascriptEnabled by remember { mutableStateOf(settings.javascriptEnabled) }
    var desktopMode by remember { mutableStateOf(settings.desktopMode) }
    var blockImages by remember { mutableStateOf(settings.blockImages) }
    var themeMode by remember { mutableStateOf(settings.themeMode) }
    var extensionsEnabled by remember { mutableStateOf(settings.extensionsEnabled) }
    var developerMode by remember { mutableStateOf(settings.developerMode) }
    var versionTaps by remember { mutableIntStateOf(0) }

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

        Spacer(Modifier.height(20.dp))
        Text("À propos", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            "VibeChrome ${com.vibe.chrome.BuildConfig.VERSION_NAME} (versionCode ${com.vibe.chrome.BuildConfig.VERSION_CODE})",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clickable {
                if (developerMode) {
                    onOpenDiagnostic()
                } else {
                    versionTaps += 1
                    if (versionTaps % VERSION_TAP_TARGET == 0) {
                        developerMode = true
                        settings.developerMode = true
                        DiagnosticRepository.log(
                            DiagnosticCategory.SYSTEM,
                            DiagnosticLevel.INFO,
                            "Mode développeur activé (appui sur la version)"
                        )
                        onOpenDiagnostic()
                    }
                }
            }
        )
        if (!developerMode && versionTaps > 0) {
            val remaining = VERSION_TAP_TARGET - (versionTaps % VERSION_TAP_TARGET)
            Text(
                "Encore $remaining appui(s) pour activer le mode développeur…",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (developerMode) {
            Text(
                "Mode développeur actif — appui sur la version → Diagnostic & Outils",
                fontSize = 11.sp,
                color = SuccessColor
            )
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = onOpenDiagnostic) {
                Text("Diagnostic & Outils développeur")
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
fun DiagnosticScreen(viewModel: BrowserViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = LocalClipboardManager.current
    val allEvents by DiagnosticRepository.events.collectAsState()

    var categoryFilter by remember { mutableStateOf<DiagnosticCategory?>(null) }
    var levelFilter by remember { mutableStateOf<DiagnosticLevel?>(null) }
    var query by remember { mutableStateOf("") }
    var autoScroll by remember { mutableStateOf(true) }
    var exportMessage by remember { mutableStateOf<String?>(null) }

    val extensions by viewModel.engine.extensions.collectAsState()
    val tabs by viewModel.tabs.collectAsState()
    val filteredEvents = remember(allEvents, categoryFilter, levelFilter, query) {
        DiagnosticRepository.filtered(categoryFilter, levelFilter, query)
    }

    val activityManager = remember {
        context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as? ActivityManager
    }
    val memoryInfo = remember(allEvents.size) {
        ActivityManager.MemoryInfo().also { info ->
            runCatching { activityManager?.getMemoryInfo(info) }
        }
    }
    val webViewPackage = remember { runCatching { WebView.getCurrentWebViewPackage() }.getOrNull() }
    val defaultUa = remember { runCatching { WebSettings.getDefaultUserAgent(context) }.getOrDefault("inconnu") }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Diagnostic & Outils développeur", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SummaryRow("Appareil", "${Build.MANUFACTURER} ${Build.MODEL}")
                SummaryRow("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                SummaryRow(
                    "WebView",
                    "${webViewPackage?.versionName ?: "inconnu"} (${webViewPackage?.packageName?.substringAfterLast('.') ?: "?"})"
                )
                SummaryRow("User-Agent", defaultUa.take(60) + "…")
                SummaryRow(
                    "RAM",
                    "libre ${formatBytes(memoryInfo.availMem)} / total ${formatBytes(memoryInfo.totalMem)}"
                )
                SummaryRow("Onglets actifs", "${tabs.size} (privés: ${tabs.count { it.incognito }})")
                SummaryRow(
                    "Extensions",
                    "${extensions.size} chargée(s), ${extensions.count { it.enabled }} active(s)"
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = categoryFilter == null,
                onClick = { categoryFilter = null },
                label = { Text("Tout", fontSize = 12.sp) }
            )
            DiagnosticCategory.entries.filter { it != DiagnosticCategory.SYSTEM }.forEach { category ->
                FilterChip(
                    selected = categoryFilter == category,
                    onClick = { categoryFilter = if (categoryFilter == category) null else category },
                    label = { Text(category.label, fontSize = 12.sp) }
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = levelFilter == null,
                onClick = { levelFilter = null },
                label = { Text("Tous niveaux", fontSize = 12.sp) }
            )
            listOf(DiagnosticLevel.INFO, DiagnosticLevel.WARN, DiagnosticLevel.ERROR).forEach { level ->
                FilterChip(
                    selected = levelFilter == level,
                    onClick = { levelFilter = if (levelFilter == level) null else level },
                    label = { Text(level.name, fontSize = 12.sp) }
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Recherche dans les logs") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Spacer(Modifier.width(8.dp))
            Text("Auto-scroll", fontSize = 11.sp)
            Switch(checked = autoScroll, onCheckedChange = { autoScroll = it })
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = {
                val report = buildString {
                    appendLine("=== Rapport VibeChrome ${com.vibe.chrome.BuildConfig.VERSION_NAME} ===")
                    appendLine("Appareil: ${Build.MANUFACTURER} ${Build.MODEL} — Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    appendLine("WebView: ${webViewPackage?.versionName ?: "?"} — ${webViewPackage?.packageName ?: "?"}")
                    appendLine("User-Agent: $defaultUa")
                    appendLine("RAM: libre ${formatBytes(memoryInfo.availMem)} / total ${formatBytes(memoryInfo.totalMem)}")
                    appendLine("Onglets: ${tabs.size} (privés: ${tabs.count { it.incognito }})")
                    appendLine("Extensions (${extensions.size}):")
                    extensions.forEach { extension ->
                        appendLine("  - ${extension.name} v${extension.version} [${extension.type}] enabled=${extension.enabled} (${extension.id})")
                    }
                    appendLine()
                    appendLine("=== Logs (${filteredEvents.size}/${allEvents.size}) ===")
                    append(DiagnosticRepository.formattedLogs(filteredEvents))
                }
                clipboard.setText(AnnotatedString(report))
                exportMessage = "Rapport copié (${filteredEvents.size} lignes de logs)"
            }) { Text("Copier le rapport") }
            TextButton(onClick = {
                DiagnosticRepository.log(
                    DiagnosticCategory.SYSTEM,
                    DiagnosticLevel.INFO,
                    "Événement de test à ${SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())}"
                )
                exportMessage = "Événement de test ajouté"
            }) { Text("Tester") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = {
                val dir = java.io.File(context.getExternalFilesDir(null), "logs")
                val file = java.io.File(dir, "vibechrome-${System.currentTimeMillis()}.log")
                val ok = DiagnosticRepository.exportTo(file)
                exportMessage = if (ok) "Exporté : ${file.absolutePath}" else "Échec de l'export"
            }) { Text("Exporter") }
            TextButton(onClick = {
                DiagnosticRepository.clear()
                exportMessage = null
            }) { Text("Effacer les logs", color = MaterialTheme.colorScheme.error) }
        }
        exportMessage?.let {
            Text(it, fontSize = 11.sp, color = SuccessColor)
        }

        Spacer(Modifier.height(6.dp))
        val listState = rememberLazyListState()
        LaunchedEffect(filteredEvents.size, autoScroll) {
            if (autoScroll && filteredEvents.isNotEmpty()) {
                listState.animateScrollToItem(filteredEvents.size - 1)
            }
        }
        LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items(filteredEvents, key = { it.timestamp.toString() + "-" + it.message.hashCode() }) { event ->
                Text(
                    event.formatted(),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = when (event.level) {
                        DiagnosticLevel.ERROR -> ErrorColor
                        DiagnosticLevel.WARN -> PrimaryPurple
                        DiagnosticLevel.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(
            value,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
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
