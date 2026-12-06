package com.vibechrome.app.ui.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.vibechrome.app.browser.TabState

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (showPrivate) "Onglets privés" else "Onglets") },
                navigationIcon = {
                    IconButton(onClick = onCloseScreen) {
                        Icon(Icons.Filled.Close, contentDescription = "Fermer")
                    }
                },
                actions = {
                    IconButton(onClick = { showPrivate = !showPrivate }) {
                        Icon(
                            if (showPrivate) Icons.Filled.LockOpen else Icons.Filled.Lock,
                            contentDescription = "Basculer navigation privée"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onNewTab(showPrivate) }) {
                Icon(Icons.Filled.Add, contentDescription = "Nouvel onglet")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            if (visibleTabs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(if (showPrivate) "Aucun onglet privé" else "Aucun onglet")
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 150.dp),
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(visibleTabs, key = { it.id }) { tab ->
                        TabCard(
                            tab = tab,
                            isCurrent = tab.id == currentTabId,
                            onSelect = { onSelect(tab.id) },
                            onClose = { onClose(tab.id) }
                        )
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
    onSelect: () -> Unit,
    onClose: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isCurrent) 6.dp else 2.dp)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tab.title.take(30),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    modifier = Modifier.weight(1f).padding(4.dp)
                )
                IconButton(onClick = onClose, modifier = Modifier.height(32.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Fermer l'onglet", modifier = Modifier.height(16.dp))
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.85f)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tab.url.take(40),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    maxLines = 3
                )
            }
        }
    }
}
