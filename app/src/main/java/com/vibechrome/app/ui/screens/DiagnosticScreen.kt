package com.vibechrome.app.ui.screens

import android.app.ActivityManager
import android.content.ClipData
import android.content.Context
import android.os.Build
import android.content.ClipboardManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.vibechrome.app.VibeChromeApp
import com.vibechrome.app.diagnostics.DiagnosticCategory
import com.vibechrome.app.diagnostics.DiagnosticEntry
import com.vibechrome.app.diagnostics.DiagnosticLevel
import com.vibechrome.app.diagnostics.DiagnosticLogger
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as VibeChromeApp
    val entries by DiagnosticLogger.entries.collectAsState()

    var categoryFilter by remember { mutableStateOf<DiagnosticCategory?>(null) }
    var levelFilter by remember { mutableStateOf<DiagnosticLevel?>(null) }
    var search by remember { mutableStateOf("") }
    var autoScroll by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val filtered = remember(entries, categoryFilter, levelFilter, search) {
        entries.filter { entry ->
            (categoryFilter == null || entry.category == categoryFilter) &&
                (levelFilter == null || entry.level == levelFilter) &&
                (search.isBlank() || entry.message.contains(search, ignoreCase = true))
        }
    }

    if (autoScroll) {
        LaunchedEffect(filtered.size) {
            if (filtered.isNotEmpty()) listState.animateScrollToItem(0)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Diagnostic & Outils développeur") },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        DiagnosticLogger.log(
                            DiagnosticCategory.SYSTEM,
                            DiagnosticLevel.INFO,
                            "Événement de test généré depuis l'écran Diagnostic"
                        )
                    }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Générer un événement de test")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            item {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        "Résumé",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(4.dp))
                    DiagnosticsSummary.buildSystemInfo(app, context).forEach { line ->
                        Text(line, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Journal : ${filtered.size} entrée(s) affichée(s) sur ${entries.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = categoryFilter == null,
                            onClick = { categoryFilter = null },
                            label = { Text("Tout") }
                        )
                        FilterChip(
                            selected = categoryFilter == DiagnosticCategory.WEBVIEW,
                            onClick = { categoryFilter = DiagnosticCategory.WEBVIEW },
                            label = { Text("WebView") }
                        )
                        FilterChip(
                            selected = categoryFilter == DiagnosticCategory.EXTENSIONS,
                            onClick = { categoryFilter = DiagnosticCategory.EXTENSIONS },
                            label = { Text("Extensions") }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = categoryFilter == DiagnosticCategory.NETWORK,
                            onClick = { categoryFilter = DiagnosticCategory.NETWORK },
                            label = { Text("Réseau") }
                        )
                        FilterChip(
                            selected = categoryFilter == DiagnosticCategory.DOWNLOADS,
                            onClick = { categoryFilter = DiagnosticCategory.DOWNLOADS },
                            label = { Text("Téléch.") }
                        )
                        FilterChip(
                            selected = categoryFilter == DiagnosticCategory.SYSTEM,
                            onClick = { categoryFilter = DiagnosticCategory.SYSTEM },
                            label = { Text("Système") }
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = levelFilter == null,
                            onClick = { levelFilter = null },
                            label = { Text("Niveau") }
                        )
                        DiagnosticLevel.entries.forEach { level ->
                            FilterChip(
                                selected = levelFilter == level,
                                onClick = { levelFilter = if (levelFilter == level) null else level },
                                label = { Text(level.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text("Rechercher dans les logs") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Défilement automatique", modifier = Modifier.weight(1f))
                        Switch(checked = autoScroll, onCheckedChange = { autoScroll = it })
                    }
                    Row {
                        TextButton(onClick = {
                            val clipboard =
                                context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(
                                ClipData.newPlainText(
                                    "VibeChrome diagnostic",
                                    DiagnosticsSummary.buildFullReport(app, context, filtered)
                                )
                            )
                        }) { Text("Copier le rapport") }
                        TextButton(onClick = { DiagnosticLogger.clear() }) {
                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.height(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Effacer les logs")
                        }
                    }
                }
            }
            items(filtered, key = { it.timestamp.toString() + "-" + it.message.hashCode() }) { entry ->
                LogRow(entry)
            }
            if (filtered.isEmpty()) {
                item {
                    Text(
                        "Aucun événement correspondant.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun LogRow(entry: DiagnosticEntry) {
    val time = remember(entry.timestamp) {
        SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date(entry.timestamp))
    }
    val levelColor = when (entry.level) {
        DiagnosticLevel.ERROR -> Color(0xFFE57373)
        DiagnosticLevel.WARN -> Color(0xFFFFB74D)
        DiagnosticLevel.INFO -> Color(0xFF81C784)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    entry.level.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = levelColor,
                    modifier = Modifier
                        .background(levelColor.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    entry.category.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    time,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(entry.message, style = MaterialTheme.typography.bodySmall)
        }
    }
}

object DiagnosticsSummary {

    fun buildSystemInfo(app: VibeChromeApp, context: Context): List<String> = buildList {
        add("Appareil : ${Build.MANUFACTURER} ${Build.MODEL}")
        add("Android : ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        val webviewPackage = WebView.getCurrentWebViewPackage()
        add("WebView : ${webviewPackage?.versionName ?: "inconnue"} (${webviewPackage?.packageName ?: "n/a"})")
        add("User-Agent : ${WebSettings.getDefaultUserAgent(context)}")
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (activityManager != null) {
            val memoryInfo = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(memoryInfo)
            val usedMo = (memoryInfo.totalMem - memoryInfo.availMem) / (1024 * 1024)
            val totalMo = memoryInfo.totalMem / (1024 * 1024)
            add("RAM : ${memoryInfo.availMem / (1024 * 1024)} Mo libres / $usedMo Mo utilisés sur $totalMo Mo")
        }
        add("Onglets actifs : ${app.tabManager.tabs.size}")
        val extensions = app.extensionEngine.extensions.value
        add("Extensions : ${extensions.size} chargée(s), ${extensions.count { it.enabled }} active(s)")
        add("VibeChrome ${BuildInfo.VERSION_NAME} (${BuildInfo.VERSION_CODE})")
    }

    fun buildFullReport(app: VibeChromeApp, context: Context, filtered: List<DiagnosticEntry>): String =
        buildString {
            appendLine("=== Rapport de diagnostic VibeChrome ${BuildInfo.VERSION_NAME} ===")
            buildSystemInfo(app, context).forEach { appendLine(it) }
            appendLine()
            appendLine("=== Journal filtré (${filtered.size} entrées) ===")
            appendLine(DiagnosticLogger.dump(filtered))
        }
}
