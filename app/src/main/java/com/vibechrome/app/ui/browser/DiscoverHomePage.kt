package com.vibechrome.app.ui.browser

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.vibechrome.app.ui.Screen

private val googleColors = listOf(
    Color(0xFF4285F4),
    Color(0xFFEA4335),
    Color(0xFFFBBC05),
    Color(0xFF4285F4),
    Color(0xFF34A853),
    Color(0xFFEA4335)
)

@Composable
fun DiscoverHomePage(
    browserVm: BrowserViewModel,
    onOpenScreen: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val history by browserVm.history.collectAsState()
    var discoverLoading by remember { mutableStateOf(true) }

    val tiles = remember(history) {
        runCatching {
            val fromHistory = history
                .filter { it.url.startsWith("http") }
                .groupingBy { entry ->
                    runCatching { Uri.parse(entry.url).host ?: entry.url }.getOrDefault(entry.url)
                }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(8)
                .map { (host, _) -> ShortcutTile(host.removePrefix("www."), "https://$host") }
            val merged = LinkedHashMap<String, ShortcutTile>()
            fromHistory.forEach { merged.putIfAbsent(it.url, it) }
            defaultTiles.forEach { merged.putIfAbsent(it.url, it) }
            merged.values.take(8)
        }.getOrDefault(defaultTiles)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF4A7A2A), Color(0xFF2D6B1E), Color(0xFF3A7A2A), Color(0xFF1A5A1A))
                )
            )
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(Color(0x668B6914), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(120f, 160f),
                        radius = 700f
                    )
                )
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(Color(0x551A6B1A), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(60f, 600f),
                        radius = 800f
                    )
                )
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(Color(0x443A8A3A), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(350f, 850f),
                        radius = 700f
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(32.dp))

            GoogleLogoCard()

            Spacer(Modifier.height(24.dp))

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { browserVm.focusOmniboxForSearch() }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Color(0xFF5F6368))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Rechercher sur Google ou saisir une URL",
                        color = Color(0xFF5F6368),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(12.dp))
                    Icon(Icons.Filled.Mic, contentDescription = null, tint = Color(0xFF5F6368))
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DiscoverActionButton(
                    icon = { Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFF202124)) },
                    label = "Favoris",
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenScreen(Screen.BOOKMARKS) }
                )
                DiscoverActionButton(
                    icon = { Icon(Icons.Filled.History, contentDescription = null, tint = Color(0xFF202124)) },
                    label = "Historique",
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenScreen(Screen.HISTORY) }
                )
            }

            Spacer(Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xF0F0F4EE),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    tiles.forEach { tile ->
                        DiscoverShortcut(tile = tile, onOpen = { browserVm.openUrl(it) })
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xF7F5F8F0),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "G",
                                color = Color(0xFF4285F4),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Google Discover",
                            color = Color(0xFF202124),
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(460.dp)) {
                        if (discoverLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.align(Alignment.Center).size(28.dp)
                            )
                        }
                        androidx.compose.ui.viewinterop.AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                android.webkit.WebView(ctx).apply {
                                    layoutParams = android.view.ViewGroup.LayoutParams(
                                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                        android.view.ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    webViewClient = object : android.webkit.WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            view: android.webkit.WebView,
                                            request: android.webkit.WebResourceRequest
                                        ): Boolean {
                                            val target = request.url.toString()
                                            return if (request.isForMainFrame &&
                                                target.startsWith("https://news.google.com")
                                            ) {
                                                false
                                            } else {
                                                browserVm.openUrl(target)
                                                true
                                            }
                                        }

                                        override fun onPageFinished(view: android.webkit.WebView, url: String?) {
                                            discoverLoading = false
                                        }
                                    }
                                    loadUrl("https://news.google.com/foryou?hl=fr&gl=FR&ceid=FR:fr")
                                }
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun GoogleLogoCard() {
    Box(
        modifier = Modifier
            .width(272.dp)
            .height(92.dp)
            .background(Color(0xFF1A1A2E), RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(Color(0x404285F4), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(60f, 30f),
                        radius = 220f
                    )
                )
        )
        Text(
            text = buildAnnotatedString {
                "Google".forEachIndexed { index, char ->
                    withStyle(SpanStyle(color = googleColors[index])) { append(char) }
                }
            },
            style = MaterialTheme.typography.displaySmall,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DiscoverActionButton(
    icon: @Composable () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
        shadowElevation = 2.dp,
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
        ) {
            icon()
            Spacer(Modifier.width(8.dp))
            Text(label, color = Color(0xFF202124), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun DiscoverShortcut(tile: ShortcutTile, onOpen: (String) -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(72.dp)
            .clickable { onOpen(tile.url) }
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(Color(0xFFE8EAED), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                tile.label.firstOrNull()?.uppercase() ?: "?",
                color = Color(0xFF3C4043),
                style = MaterialTheme.typography.titleMedium
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            tile.label,
            color = Color(0xFF202124),
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
