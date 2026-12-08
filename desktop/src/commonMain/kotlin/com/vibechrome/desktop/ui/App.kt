package com.vibechrome.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vibechrome.desktop.data.DownloadsController
import com.multiplatform.webview.web.LoadingState
import com.multiplatform.webview.web.WebContent
import com.multiplatform.webview.web.WebView
import com.multiplatform.webview.web.WebViewNavigator
import com.multiplatform.webview.web.WebViewState

private const val START_PAGE_URL = "https://duckduckgo.com/"

private fun urlEncodeQuery(value: String): String {
    val bytes = value.encodeToByteArray()
    val sb = StringBuilder(bytes.size)
    for (raw in bytes) {
        val c = raw.toInt() and 0xFF
        when {
            c in '0'.code..'9'.code || c in 'a'.code..'z'.code || c in 'A'.code..'Z'.code ||
                c == '-'.code || c == '_'.code || c == '.'.code || c == '~'.code ->
                sb.append(c.toChar())
            c == ' '.code -> sb.append('+')
            else -> sb.append('%').append(c.toString(16).padStart(2, '0').uppercase())
        }
    }
    return sb.toString()
}

internal fun normalizeInput(input: String): String {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return START_PAGE_URL
    val looksLikeUrl = trimmed.startsWith("http://") ||
        trimmed.startsWith("https://") ||
        (trimmed.contains('.') && !trimmed.contains(' '))
    return if (looksLikeUrl) {
        if (trimmed.startsWith("http")) trimmed else "https://$trimmed"
    } else {
        "https://duckduckgo.com/?q=" + urlEncodeQuery(trimmed)
    }
}

internal class VibeTab(
    val id: Long,
    val state: com.multiplatform.webview.web.WebViewState,
    val navigator: WebViewNavigator
)

@Composable
fun AppRoot(
    downloads: DownloadsController,
    engineReady: Boolean,
    engineProgress: Float?,
    onOpenFolder: () -> Unit,
    onOpenFile: (String) -> Unit
) {
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (!engineReady) {
                EngineLoading(engineProgress)
                return@Surface
            }
            BrowserChrome(downloads, onOpenFolder, onOpenFile)
        }
    }
}

@Composable
private fun EngineLoading(progress: Float?) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "VibeChrome Desktop",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(12.dp))
            if (progress != null && progress > 0f) {
                Text(
                    "T\u00e9l\u00e9chargement du moteur Chromium : ${progress.toInt()} %",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    "Initialisation du moteur Chromium\u2026",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BrowserChrome(
    downloads: DownloadsController,
    onOpenFolder: () -> Unit,
    onOpenFile: (String) -> Unit
) {
    val tabs = remember { mutableStateListOf<VibeTab>() }
    var showDownloads by rememberSaveable { mutableStateOf(false) }
    var currentTabId by rememberSaveable { mutableStateOf(-1L) }
    var nextId by rememberSaveable { mutableStateOf(1L) }
    var address by rememberSaveable { mutableStateOf("") }

    val navScope = rememberCoroutineScope()

    fun newTab(url: String = START_PAGE_URL) {
        val state = WebViewState(WebContent.Url(url, emptyMap()))
        val navigator = WebViewNavigator(navScope)
        val tab = VibeTab(nextId, state, navigator)
        nextId++
        tabs.add(tab)
        currentTabId = tab.id
        showDownloads = false
        address = if (url == START_PAGE_URL) "" else url
    }

    val current = tabs.firstOrNull { it.id == currentTabId }

    Column(Modifier.fillMaxSize()) {
        TabStrip(
            tabs = tabs,
            currentTabId = currentTabId,
            showDownloads = showDownloads,
            onSelect = {
                showDownloads = false
                currentTabId = it
                address = tabs.firstOrNull { t -> t.id == it }?.state?.lastLoadedUrl ?: ""
            },
            onClose = { id ->
                val idx = tabs.indexOfFirst { it.id == id }
                if (idx >= 0) {
                    tabs.removeAt(idx)
                    if (currentTabId == id) {
                        val last = tabs.lastOrNull()?.id ?: -1L
                        currentTabId = last
                        if (last == -1L) showDownloads = true
                    }
                }
            },
            onNewTab = { newTab() },
            onShowDownloads = { showDownloads = true }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { current?.navigator?.navigateBack() },
                enabled = current?.navigator?.canGoBack == true
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Pr\u00e9c\u00e9dent")
            }
            IconButton(
                onClick = { current?.navigator?.navigateForward() },
                enabled = current?.navigator?.canGoForward == true
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Suivant")
            }
            IconButton(onClick = { current?.navigator?.reload() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Actualiser")
            }
            Spacer(Modifier.width(4.dp))
            TextField(
                value = address,
                onValueChange = { address = it },
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                singleLine = true,
                placeholder = { Text("Rechercher ou saisir une URL") },
                shape = RoundedCornerShape(24.dp),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                )
            )
            IconButton(onClick = {
                val target = normalizeInput(address)
                if (current == null) newTab(target) else current.navigator.loadUrl(target)
            }) {
                Text("Go", style = MaterialTheme.typography.labelLarge)
            }
            IconButton(onClick = {
                val url = current?.state?.lastLoadedUrl ?: return@IconButton
                downloads.startDownload(url)
            }) {
                Icon(Icons.Filled.Download, contentDescription = "T\u00e9l\u00e9charger la page courante")
            }
        }

        val loadingProgress = current?.state?.loadingState
        if (loadingProgress is LoadingState.Loading) {
            androidx.compose.material3.LinearProgressIndicator(
                progress = { loadingProgress.progress },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Box(Modifier.fillMaxSize()) {
            if (showDownloads) {
                DownloadsTab(downloads, onOpenFolder, onOpenFile)
            } else if (current != null) {
                WebView(
                    state = current.state,
                    navigator = current.navigator,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                StartPage { newTab() }
            }
        }
    }
}

@Composable
private fun TabStrip(
    tabs: List<VibeTab>,
    currentTabId: Long,
    showDownloads: Boolean,
    onSelect: (Long) -> Unit,
    onClose: (Long) -> Unit,
    onNewTab: () -> Unit,
    onShowDownloads: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { tab ->
            val selected = tab.id == currentTabId && !showDownloads
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (selected) MaterialTheme.colorScheme.surface
                else MaterialTheme.colorScheme.surfaceVariant,
                tonalElevation = if (selected) 4.dp else 0.dp,
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .widthIn(min = 120.dp, max = 200.dp)
                    .clickable { onSelect(tab.id) }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        tab.state.pageTitle ?: tab.state.lastLoadedUrl ?: "Nouvel onglet",
                        modifier = Modifier
                            .padding(start = 10.dp, top = 6.dp, bottom = 6.dp)
                            .width(150.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = { onClose(tab.id) },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Fermer l'onglet",
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        IconButton(onClick = onNewTab) {
            Text("+", style = MaterialTheme.typography.titleLarge)
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (showDownloads) MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = if (showDownloads) 4.dp else 0.dp,
            modifier = Modifier
                .padding(horizontal = 2.dp)
                .clickable { onShowDownloads() }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Icon(
                    Icons.Filled.Download,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "T\u00e9l\u00e9chargements",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun StartPage(onNewTab: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "\uD83C\uDF10 VibeChrome Desktop",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Saisissez une adresse ou une recherche dans la barre ci-dessus.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            androidx.compose.material3.Button(onClick = onNewTab) {
                Text("Nouvel onglet")
            }
        }
    }
}
