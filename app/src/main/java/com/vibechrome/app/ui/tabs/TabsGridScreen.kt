package com.vibechrome.app.ui.tabs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vibechrome.app.browser.TabState

private val PrivateBg = Color(0xFF202124)
private val PrivateCard = Color(0xFF2B2C2F)
private val PrivateBorder = Color(0xFF3C4043)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabsGridScreen(
    tabs: List<TabState>,
    currentTabId: Long?,
    onSelect: (Long) -> Unit,
    onClose: (Long) -> Unit,
    onNewTab: (Boolean) -> Unit,
    onCloseScreen: () -> Unit
) {
    var showPrivate by remember { mutableStateOf(false) }

    val visibleTabs = tabs.filter { it.isPrivate == showPrivate }
    val isPrivateTheme = showPrivate

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = if (isPrivateTheme) PrivateBg else MaterialTheme.colorScheme.background
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = { Text(if (showPrivate) "Onglets privés" else "Onglets") },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = if (isPrivateTheme) PrivateBg else MaterialTheme.colorScheme.surface,
                        titleContentColor = if (isPrivateTheme) Color.White else MaterialTheme.colorScheme.onSurface
                    ),
                    navigationIcon = {
                        IconButton(onClick = onCloseScreen) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Fermer",
                                tint = if (isPrivateTheme) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { onNewTab(showPrivate) },
                    containerColor = if (isPrivateTheme) PrivateCard else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (isPrivateTheme) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(if (showPrivate) "Nouvel onglet privé" else "Nouvel onglet") }
                )
            }
        ) { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !showPrivate,
                        onClick = { showPrivate = false },
                        label = { Text("Standard (${tabs.count { !it.isPrivate }})") },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = if (isPrivateTheme) PrivateCard else MaterialTheme.colorScheme.surfaceVariant
                        )
                    )
                    FilterChip(
                        selected = showPrivate,
                        onClick = { showPrivate = true },
                        label = { Text("Privé (${tabs.count { it.isPrivate }})") },
                        leadingIcon = {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = if (isPrivateTheme) PrivateCard else MaterialTheme.colorScheme.surfaceVariant
                        )
                    )
                }

                if (visibleTabs.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            if (showPrivate) "Aucun onglet privé" else "Aucun onglet",
                            color = if (isPrivateTheme) Color(0xFF9AA0A6) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(visibleTabs, key = { it.id }) { tab ->
                            TabCard(
                                tab = tab,
                                isCurrent = tab.id == currentTabId,
                                isPrivateTheme = isPrivateTheme,
                                onSelect = { onSelect(tab.id) },
                                onClose = { onClose(tab.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabCard(
    tab: TabState,
    isCurrent: Boolean,
    isPrivateTheme: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit
) {
    val cardColor = if (isPrivateTheme) PrivateCard else MaterialTheme.colorScheme.surfaceVariant
    val titleColor = if (isPrivateTheme) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (isPrivateTheme) Color(0xFF9AA0A6) else MaterialTheme.colorScheme.onSurfaceVariant

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = if (isCurrent) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, if (isPrivateTheme) PrivateBorder else MaterialTheme.colorScheme.outlineVariant)
        },
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .background(
                            if (tab.isPrivate) Color(0xFF8AB4F8) else MaterialTheme.colorScheme.primary,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "•",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = tab.title.ifBlank { tab.url },
                    style = MaterialTheme.typography.labelMedium,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose, modifier = Modifier.height(28.dp).width(28.dp)) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Fermer l'onglet",
                        modifier = Modifier.size(16.dp),
                        tint = subColor
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.9f)
                    .background(if (isPrivateTheme) Color(0xFF17181A) else Color.White),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tab.url.removePrefix("https://").removePrefix("http://").take(60),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }
    }
}
