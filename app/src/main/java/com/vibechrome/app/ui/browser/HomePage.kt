package com.vibechrome.app.ui.browser

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.vibechrome.app.data.db.HistoryEntity

private data class ShortcutTile(val label: String, val url: String)

private val defaultTiles = listOf(
    ShortcutTile("Google", "https://www.google.com"),
    ShortcutTile("YouTube", "https://www.youtube.com"),
    ShortcutTile("Wikipédia", "https://fr.wikipedia.org"),
    ShortcutTile("GitHub", "https://github.com"),
    ShortcutTile("DuckDuckGo", "https://duckduckgo.com"),
    ShortcutTile("Le Monde", "https://www.lemonde.fr"),
    ShortcutTile("Reddit", "https://www.reddit.com"),
    ShortcutTile("Framasoft", "https://framasoft.org")
)

@Composable
fun HomePage(
    browserVm: BrowserViewModel,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val settings by browserVm.settings.collectAsState()
    val history by browserVm.history.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(64.dp))

        EngineWordmark(engineName = settings.searchEngine().name)

        Spacer(Modifier.height(24.dp))

        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            androidx.compose.material3.OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Rechercher ou saisir une URL") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (query.isNotBlank()) {
                            focusManager.clearFocus()
                            browserVm.openUrl(browserVm.tabManager.resolveInput(query))
                            query = ""
                        }
                    }
                ),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = Color.Transparent,
                    focusedBorderColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(32.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Raccourcis", style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(12.dp))

        tiles.chunked(4).forEach { rowTiles ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(bottom = 16.dp)
            ) {
                rowTiles.forEach { tile ->
                    ShortcutIconTile(tile = tile, onOpen = { browserVm.openUrl(it) })
                }
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun EngineWordmark(engineName: String) {
    if (engineName == "Google") {
        Text(
            text = buildAnnotatedString {
                val colors = listOf(
                    Color(0xFF4285F4),
                    Color(0xFFEA4335),
                    Color(0xFFFBBC05),
                    Color(0xFF4285F4),
                    Color(0xFF34A853),
                    Color(0xFFEA4335)
                )
                "Google".forEachIndexed { index, char ->
                    withStyle(SpanStyle(color = colors[index])) { append(char) }
                }
            },
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(vertical = 4.dp)
        )
    } else {
        Text(
            text = engineName,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun ShortcutIconTile(tile: ShortcutTile, onOpen: (String) -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(72.dp)
            .clickable { onOpen(tile.url) }
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(MaterialTheme.colorScheme.surface, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                tile.label.firstOrNull()?.uppercase() ?: "?",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleMedium
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            tile.label,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}
