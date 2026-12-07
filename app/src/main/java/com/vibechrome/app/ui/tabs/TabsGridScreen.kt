package com.vibechrome.app.ui.tabs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vibechrome.app.browser.TabState
import kotlinx.coroutines.launch
import kotlin.math.abs

private val PrivateBg = Color(0xFF202124)
private val PrivateCard = Color(0xFF2B2C2F)
private val PrivateBorder = Color(0xFF3C4043)

@Composable
fun TabsGridScreen(
    tabs: List<TabState>,
    currentTabId: Long?,
    onSelect: (Long) -> Unit,
    onClose: (Long) -> Unit,
    onNewTab: (Boolean) -> Unit,
    onCloseScreen: () -> Unit,
    onRestore: (TabState) -> Unit
) {
    var showPrivate by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun closeWithUndo(tab: TabState) {
        onClose(tab.id)
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "Onglet fermé — ${tab.title.take(32)}",
                actionLabel = "Annuler",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) onRestore(tab)
        }
    }

    val visibleTabs = tabs.filter { it.isPrivate == showPrivate }
    val isPrivateTheme = showPrivate
    val barColor = if (isPrivateTheme) PrivateBg else MaterialTheme.colorScheme.surface
    val contentColor = if (isPrivateTheme) Color.White else MaterialTheme.colorScheme.onSurface

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = if (isPrivateTheme) PrivateBg else MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(barColor)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable { onNewTab(showPrivate) }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        if (showPrivate) "Nouvel onglet privé" else "Nouvel onglet",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }

                Spacer(Modifier.weight(1f))

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isPrivateTheme) PrivateCard else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .padding(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    TabModeButton(
                        label = "Standard (${tabs.count { !it.isPrivate }})",
                        selected = !showPrivate,
                        selectedColor = if (isPrivateTheme) PrivateBorder else MaterialTheme.colorScheme.surface,
                        textColor = if (isPrivateTheme) Color.White else MaterialTheme.colorScheme.onSurface
                    ) { showPrivate = false }
                    TabModeButton(
                        label = "Privé (${tabs.count { it.isPrivate }})",
                        selected = showPrivate,
                        selectedColor = if (isPrivateTheme) PrivateBorder else MaterialTheme.colorScheme.surface,
                        textColor = if (isPrivateTheme) Color.White else MaterialTheme.colorScheme.onSurface
                    ) { showPrivate = true }
                }

                IconButton(onClick = onCloseScreen) {
                    Icon(Icons.Filled.Close, contentDescription = "Fermer", tint = contentColor)
                }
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
                    modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visibleTabs, key = { it.id }) { tab ->
                        TabCard(
                            tab = tab,
                            isCurrent = tab.id == currentTabId,
                            isPrivateTheme = isPrivateTheme,
                            onSelect = { onSelect(tab.id) },
                            onClose = { closeWithUndo(tab) },
                            onSwipeDismiss = { closeWithUndo(tab) }
                        )
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
        }
    }
}

@Composable
private fun TabModeButton(
    label: String,
    selected: Boolean,
    selectedColor: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) selectedColor else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (label.startsWith("Privé")) {
                Icon(
                    Icons.Filled.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = textColor
                )
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = textColor)
        }
    }
}

@Composable
private fun TabCard(
    tab: TabState,
    isCurrent: Boolean,
    isPrivateTheme: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit,
    onSwipeDismiss: () -> Unit
) {
    val cardColor = if (isPrivateTheme) PrivateCard else MaterialTheme.colorScheme.surfaceContainerLow
    val titleColor = if (isPrivateTheme) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (isPrivateTheme) Color(0xFF9AA0A6) else MaterialTheme.colorScheme.onSurfaceVariant
    var swipeX by remember(tab.id) { mutableStateOf(0f) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { translationX = swipeX }
            .pointerInput(tab.id) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        swipeX += dragAmount
                    },
                    onDragEnd = {
                        if (abs(swipeX) > size.width * 0.45f) onSwipeDismiss() else swipeX = 0f
                    },
                    onDragCancel = { swipeX = 0f }
                )
            }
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
                    .background(if (isPrivateTheme) Color(0xFF17181A) else MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tab.url.removePrefix("https://").removePrefix("http://").take(60),
                    style = MaterialTheme.typography.bodySmall,
                    color = subColor,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }
    }
}
