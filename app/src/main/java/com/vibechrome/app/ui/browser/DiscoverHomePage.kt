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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private data class DiscoverNews(val title: String, val url: String)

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
    var news by remember { mutableStateOf<List<DiscoverNews>?>(null) }

    LaunchedEffect(Unit) {
        news = withContext(Dispatchers.IO) { fetchDiscoverNews() }
    }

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

            when {
                news == null -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xF0F5F8F0),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                }
                news!!.isEmpty() -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xF0F5F8F0),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "Impossible de charger les actualités",
                                color = Color(0xFF202124),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(Modifier.height(4.dp))
                            TextButton(onClick = { browserVm.openUrl("https://news.google.com/?hl=fr") }) {
                                Text("Ouvrir Google Actualités")
                            }
                        }
                    }
                }
                else -> {
                    news!!.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xF7F5F8F0),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .clickable { browserVm.openUrl(item.url) }
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                                Text(
                                    item.title,
                                    color = Color(0xFF202124),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(12.dp))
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
                                        "Google Actualités · À la une",
                                        color = Color(0xFF5F6368),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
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

private fun fetchDiscoverNews(): List<DiscoverNews> = runCatching {
    val conn = URL("https://news.google.com/rss?hl=fr&gl=FR&ceid=FR:fr").openConnection() as HttpURLConnection
    conn.connectTimeout = 8000
    conn.readTimeout = 8000
    conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36")
    val xml = conn.inputStream.bufferedReader().use { it.readText() }
    conn.disconnect()
    val itemRegex = Regex("<item>(.*?)</item>", RegexOption.DOT_MATCHES_ALL)
    val titleRegex = Regex("<title>(.*?)</title>", RegexOption.DOT_MATCHES_ALL)
    val linkRegex = Regex("<link>(.*?)</link>", RegexOption.DOT_MATCHES_ALL)
    itemRegex.findAll(xml).take(5).mapNotNull { match ->
        val body = match.groupValues[1]
        val title = titleRegex.find(body)?.groupValues?.get(1)?.let(::unescapeXml)?.trim().orEmpty()
        val link = linkRegex.find(body)?.groupValues?.get(1)?.trim().orEmpty()
        if (title.isNotEmpty() && link.startsWith("http")) DiscoverNews(title, link) else null
    }.toList()
}.getOrDefault(emptyList())

private fun unescapeXml(value: String): String {
    val withoutCdata = value.replace(Regex("^<!\\[CDATA\\[(.*)\\]\\]>$", RegexOption.DOT_MATCHES_ALL), "$1")
    return withoutCdata
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
}
