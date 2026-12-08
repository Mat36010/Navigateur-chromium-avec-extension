package com.vibechrome.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vibechrome.app.extensions.model.ExtensionFormat
import com.vibechrome.app.extensions.model.InstalledExtension

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtensionsScreen(
    onClose: () -> Unit,
    onOpenOptions: (String) -> Unit
) {
    val vm: ExtensionsViewModel = viewModel()
    val extensions by vm.extensions.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            vm.install(uri) { success, message ->
                scope.launch {
                    snackbar.showSnackbar(
                        if (success) "Extension « $message » installée"
                        else "Échec de l'import : $message"
                    )
                }
            }
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            vm.installFolder(uri) { success, message ->
                scope.launch {
                    snackbar.showSnackbar(
                        if (success) "Extension « $message » installée"
                        else "Échec de l'import : $message"
                    )
                }
            }
        }
    }

    fun launchImport() {
        runCatching { importLauncher.launch(arrayOf("*/*")) }
            .onFailure {
                scope.launch {
                    snackbar.showSnackbar("Impossible d\u2019ouvrir le s\u00e9lecteur de fichiers")
                }
            }
    }

    fun launchFolderImport() {
        runCatching { folderLauncher.launch(null) }
            .onFailure {
                scope.launch {
                    snackbar.showSnackbar("Impossible d\u2019ouvrir le s\u00e9lecteur de dossiers")
                }
            }
    }

    fun installUblock() {
        scope.launch { snackbar.showSnackbar("Téléchargement de uBlock Origin…") }
        vm.installUblockOrigin { success, message ->
            scope.launch {
                snackbar.showSnackbar(
                    if (success) "Extension « $message » installée"
                    else "Échec de l'installation de uBlock Origin : $message"
                )
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Extensions") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Fermer") }
                },
                actions = {
                    IconButton(onClick = { launchFolderImport() }) {
                        Icon(Icons.Filled.CreateNewFolder, contentDescription = "Importer un dossier")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { launchImport() },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Importer (.zip / .xpi)") }
            )
        }
    ) { padding ->
        if (extensions.isEmpty()) {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Aucune extension installée", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Importez un fichier .zip (extension Chrome) ou .xpi (add-on Firefox).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                UblockOriginCard(onInstall = { installUblock() })
            }
        } else {
            LazyColumn(modifier = Modifier.padding(padding)) {
                item { UblockOriginCard(onInstall = { installUblock() }) }
                items(extensions, key = { it.id }) { ext ->
                    ExtensionRow(
                        ext = ext,
                        formatLabel = vm.formatLabel(ext.format),
                        onToggle = { vm.setEnabled(ext.id, it) },
                        onDelete = { vm.delete(ext.id) },
                        onOptions = { onOpenOptions(ext.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun UblockOriginCard(onInstall: () -> Unit) {
    androidx.compose.material3.ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.Extension,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("uBlock Origin", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Bloqueur de publicités open source (gorhill). Le filtrage réseau EasyList est déjà actif nativement ; uBO ajoute son panneau et ses listes dynamiques.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            androidx.compose.material3.TextButton(onClick = onInstall) {
                Text("Installer")
            }
        }
    }
}

@Composable
private fun ExtensionRow(
    ext: InstalledExtension,
    formatLabel: String,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onOptions: () -> Unit
) {
    androidx.compose.material3.ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp)
    ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ExtensionIcon(ext = ext)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(ext.name, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(8.dp))
                    AssistChip(
                        onClick = {},
                        label = { Text(formatLabel, style = MaterialTheme.typography.labelSmall) },
                        shape = RoundedCornerShape(50)
                    )
                }
                Text(
                    "v${ext.version} · Manifest V${ext.manifestVersion}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (ext.description.isNotBlank()) {
                    Text(
                        ext.description,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2
                    )
                }
                if (ext.permissions.isNotEmpty() || ext.hostPermissions.isNotEmpty()) {
                    Text(
                        "Permissions : ${(ext.permissions + ext.hostPermissions).joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Switch(checked = ext.enabled, onCheckedChange = onToggle)
        }
        Row {
            if (ext.optionsPath != null || ext.popupPath != null) {
                TextButton(onClick = onOptions) {
                    Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.height(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (ext.optionsPath != null) "Options" else "Popup")
                }
            }
            TextButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.height(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Supprimer")
            }
        }
    }
    }
}

@Composable
private fun ExtensionIcon(ext: InstalledExtension) {
    val bitmap = remember(ext.id, ext.iconPath) {
        ext.iconPath?.let { path ->
            runCatching {
                val file = java.io.File(ext.dir, path.removePrefix("/"))
                if (file.isFile) android.graphics.BitmapFactory.decodeFile(file.absolutePath) else null
            }.getOrNull()
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = ext.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.height(40.dp).width(40.dp)
        )
    } else {
        Icon(
            Icons.Outlined.Extension,
            contentDescription = ext.name,
            modifier = Modifier.height(40.dp).width(40.dp),
            tint = MaterialTheme.colorScheme.primary
        )
    }
}
