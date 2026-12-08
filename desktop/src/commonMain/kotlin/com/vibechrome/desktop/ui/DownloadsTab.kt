package com.vibechrome.desktop.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vibechrome.desktop.data.DownloadsController
import com.vibechrome.desktop.model.DownloadState

@Composable
fun DownloadsTab(
    controller: DownloadsController,
    onOpenFolder: () -> Unit,
    onOpenFile: (String) -> Unit
) {
    val items by controller.items.collectAsState()
    var url by remember { mutableStateOf("") }
    var confirmRemove by remember { mutableStateOf<Long?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            "T\u00e9l\u00e9chargements",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("https://\u2026 (URL du fichier \u00e0 t\u00e9l\u00e9charger)") }
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    val target = url.trim()
                    if (target.isNotEmpty()) {
                        controller.startDownload(target)
                        url = ""
                    }
                }
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("T\u00e9l\u00e9charger")
            }
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = onOpenFolder) {
                Icon(Icons.Filled.FolderOpen, contentDescription = "Ouvrir le dossier")
            }
        }

        Spacer(Modifier.height(16.dp))

        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Aucun t\u00e9l\u00e9chargement pour le moment.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(items, key = { it.id }) { item ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                when (item.state) {
                                    DownloadState.IN_PROGRESS ->
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp
                                        )
                                    DownloadState.DONE ->
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    DownloadState.FAILED ->
                                        Icon(
                                            Icons.Filled.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    DownloadState.CANCELLED ->
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        item.fileName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        item.url,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (item.state == DownloadState.DONE) {
                                    TextButton(onClick = { onOpenFile(item.filePath) }) {
                                        Text("Ouvrir")
                                    }
                                }
                                IconButton(onClick = {
                                    if (item.state == DownloadState.IN_PROGRESS) {
                                        controller.cancel(item.id)
                                    } else {
                                        confirmRemove = item.id
                                    }
                                }) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Supprimer",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (item.state == DownloadState.IN_PROGRESS) {
                                Spacer(Modifier.height(8.dp))
                                val fraction = if (item.totalBytes > 0) {
                                    (item.receivedBytes.toDouble() / item.totalBytes).toFloat()
                                } else 0f
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "${formatBytes(item.receivedBytes)}" +
                                        (if (item.totalBytes > 0) " / ${formatBytes(item.totalBytes)}" else ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    confirmRemove?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            title = { Text("Retirer de la liste ?") },
            text = { Text("L'entr\u00e9e sera retir\u00e9e de la liste. Le fichier t\u00e9l\u00e9charg\u00e9 reste sur le disque.") },
            confirmButton = {
                TextButton(onClick = {
                    controller.remove(id)
                    confirmRemove = null
                }) { Text("Retirer") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemove = null }) { Text("Annuler") }
            }
        )
    }
}

internal fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes o"
    val kb = bytes / 1024.0
    if (kb < 1024) return "${(kb * 10).toInt() / 10.0} Ko"
    val mb = kb / 1024.0
    if (mb < 1024) return "${(mb * 10).toInt() / 10.0} Mo"
    val gb = mb / 1024.0
    return "${(gb * 100).toInt() / 100.0} Go"
}
