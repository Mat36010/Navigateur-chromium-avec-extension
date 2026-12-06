package com.vibe.chrome.extensions

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

@Composable
fun ExtensionTypeBadge(type: ExtensionType, manifestVersion: Int) {
    val (label, color) = when (type) {
        ExtensionType.CHROME -> "Chrome MV$manifestVersion" to androidx.compose.ui.graphics.Color(0xFF4FC3F7)
        ExtensionType.FIREFOX -> "Firefox" to androidx.compose.ui.graphics.Color(0xFFFF9800)
    }
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(label, fontSize = 10.sp, color = color, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ExtensionIcon(extension: InstalledExtension, size: Int = 36) {
    val bitmap = remember(extension.id) {
        extension.iconPath()?.let { path ->
            runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = extension.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(size.dp)
        )
    } else {
        Icon(
            imageVector = Icons.Filled.Extension,
            contentDescription = extension.name,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(size.dp)
        )
    }
}

@Composable
fun ExtensionsScreen(
    viewModel: ExtensionEngine,
    onOpenOptions: (InstalledExtension) -> Unit
) {
    val extensions by viewModel.extensions.collectAsState()
    val lastError by viewModel.lastError.collectAsState()
    var pendingDelete by remember { mutableStateOf<InstalledExtension?>(null) }

    val zipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importUri(uri)
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) importDirectoryFromTree(viewModel, context, uri)
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Extensions", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Row {
                TextButton(onClick = {
                    zipLauncher.launch(arrayOf("application/zip", "application/x-xpinstall", "application/octet-stream", "*/*"))
                }) { Text("Importer .zip/.xpi") }
                TextButton(onClick = { folderLauncher.launch(null) }) { Text("Dossier") }
            }
        }
        Text(
            "Formats : extensions Chrome (Manifest V2/V3) et add-ons Firefox (.xpi).",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        lastError?.let { error ->
            Spacer(Modifier.height(6.dp))
            Text("Erreur : $error", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(12.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(extensions, key = { it.id }) { extension ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExtensionIcon(extension)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(extension.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text(
                                    "v${extension.version} — ${extension.id}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ExtensionTypeBadge(extension.type, extension.manifestVersion)
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = extension.enabled,
                                onCheckedChange = { viewModel.setEnabled(extension.id, it) }
                            )
                        }
                        if (extension.description.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(extension.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (extension.permissions.isNotEmpty() || extension.hostPermissions.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            val all = (extension.permissions + extension.hostPermissions).joinToString(", ")
                            Text("Permissions : $all", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (extension.optionsPath != null) {
                                IconButton(onClick = { onOpenOptions(extension) }) {
                                    Icon(Icons.Filled.Settings, contentDescription = "Options")
                                }
                                Text("Options", fontSize = 13.sp, modifier = Modifier.clickable { onOpenOptions(extension) })
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { pendingDelete = extension }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.width(4.dp))
                                Text("Supprimer", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Supprimer ${target.name} ?") },
            text = { Text("Les fichiers et les données locales de cette extension seront effacés.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.remove(target.id)
                    pendingDelete = null
                }) { Text("Supprimer", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Annuler") }
            }
        )
    }
}

private fun importDirectoryFromTree(viewModel: ExtensionEngine, context: android.content.Context, treeUri: android.net.Uri) {
    try {
        val resolver = context.contentResolver
        val treeDocId = android.provider.DocumentsContract.getTreeDocumentId(treeUri)
        val staging = File(context.cacheDir, "extdir_${System.currentTimeMillis()}")
        staging.mkdirs()
        copyTreeFromSaf(resolver, treeUri, treeDocId, staging)
        val manifest = File(staging, "manifest.json")
        if (!manifest.isFile) {
            staging.deleteRecursively()
            com.vibe.chrome.diagnostics.DiagnosticRepository.log("ext", "Import dossier: manifest.json introuvable")
            return
        }
        val parsed = ManifestParser.parse(staging.absolutePath, manifest.readText(), true)
        val finalDir = File(viewModel.extensionsRoot(), parsed.id)
        if (finalDir.exists()) finalDir.deleteRecursively()
        if (!staging.renameTo(finalDir)) {
            staging.copyRecursively(finalDir, overwrite = true)
            staging.deleteRecursively()
        }
        val installed = parsed.copy(directory = finalDir.absolutePath, enabled = true)
        viewModel.registerImported(installed)
    } catch (error: Exception) {
        com.vibe.chrome.diagnostics.DiagnosticRepository.log("ext", "Import dossier échoué: ${error.message}")
    }
}

private fun copyTreeFromSaf(
    resolver: android.content.ContentResolver,
    treeUri: android.net.Uri,
    documentId: String,
    target: File
) {
    val childrenUri = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)
    val projection = arrayOf(
        android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE
    )
    resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
        while (cursor.moveToNext()) {
            val docId = cursor.getString(0)
            val name = cursor.getString(1)
            val mime = cursor.getString(2)
            if (name.isNullOrBlank()) continue
            val docUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            if (mime == android.provider.DocumentsContract.Document.MIME_TYPE_DIR) {
                copyTreeFromSaf(resolver, treeUri, docId, File(target, name))
            } else {
                val outFile = File(target, name)
                try {
                    resolver.openInputStream(docUri)?.use { input ->
                        outFile.outputStream().use { output -> input.copyTo(output) }
                    }
                } catch (error: Exception) {
                    com.vibe.chrome.diagnostics.DiagnosticRepository.log("ext", "Fichier ignoré ($name): ${error.message}")
                }
            }
        }
    }
}
