package com.vibe.chrome

import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.vibe.chrome.browser.BrowserViewModel
import com.vibe.chrome.browser.Tab
import com.vibe.chrome.diagnostics.DiagnosticRepository
import com.vibe.chrome.extensions.ExtensionPopupSheet
import com.vibe.chrome.extensions.ExtensionsScreen
import com.vibe.chrome.extensions.InstalledExtension
import com.vibe.chrome.ui.DiagnosticScreen
import com.vibe.chrome.ui.DownloadsScreen
import com.vibe.chrome.ui.SettingsScreen
import com.vibe.chrome.ui.ThemeMode
import com.vibe.chrome.ui.VibeChromeTheme
import kotlinx.coroutines.flow.MutableStateFlow

enum class Screen { BROWSER, EXTENSIONS, DOWNLOADS, SETTINGS, DIAGNOSTICS }

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val browserViewModel: BrowserViewModel = androidx.lifecycle.ViewModelProvider(this@MainActivity).get(BrowserViewModel::class.java)
            var themeMode by remember { mutableStateOf(browserViewModel.settings.themeMode) }
            VibeChromeTheme(themeMode) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    VibeChromeApp(browserViewModel, onThemeChanged = { themeMode = browserViewModel.settings.themeMode })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VibeChromeApp(viewModel: BrowserViewModel, onThemeChanged: () -> Unit) {
    var screen by remember { mutableStateOf(Screen.BROWSER) }
    var showTabsSheet by remember { mutableStateOf(false) }
    var showExtQuickAccess by remember { mutableStateOf(false) }
    var popupExtension by remember { mutableStateOf<InstalledExtension?>(null) }
    var optionsExtension by remember { mutableStateOf<InstalledExtension?>(null) }

    val extensions by viewModel.engine.extensions.collectAsState()

    when (screen) {
        Screen.BROWSER -> BrowserScreen(
            viewModel = viewModel,
            onOpenScreen = { screen = it },
            onShowTabs = { showTabsSheet = true },
            onShowExtensions = { showExtQuickAccess = true }
        )
        Screen.EXTENSIONS -> ExtensionsScreen(
            viewModel = viewModel.engine,
            onOpenOptions = { optionsExtension = it }
        )
        Screen.DOWNLOADS -> DownloadsScreen(viewModel.downloads)
        Screen.SETTINGS -> SettingsScreen(
            settings = viewModel.settings,
            onThemeChanged = onThemeChanged,
            onOpenDiagnostic = { screen = Screen.DIAGNOSTICS }
        )
        Screen.DIAGNOSTICS -> DiagnosticScreen(viewModel)
    }

    if (screen != Screen.BROWSER) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = { screen = Screen.BROWSER }) { Text("← Navigateur") }
        }
    }

    if (showTabsSheet) {
        TabsSheet(
            viewModel = viewModel,
            onDismiss = { showTabsSheet = false }
        )
    }

    if (showExtQuickAccess) {
        ModalBottomSheet(onDismissRequest = { showExtQuickAccess = false }) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Extensions actives", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                val withPopup = extensions.filter { it.enabled && it.popupPath != null }
                if (withPopup.isEmpty()) {
                    Text(
                        "Aucune extension active avec popup. Ouvrez l'écran Extensions pour en importer.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                withPopup.forEach { extension ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showExtQuickAccess = false
                                popupExtension = extension
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(extension.name, fontSize = 14.sp)
                    }
                }
                TextButton(onClick = {
                    showExtQuickAccess = false
                    screen = Screen.EXTENSIONS
                }) { Text("Gérer les extensions") }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    popupExtension?.let { extension ->
        val popupPath = extension.popupPath
        if (popupPath != null) {
            ExtensionPopupSheet(
                extension = extension,
                pagePath = extension.directory + "/" + popupPath.trimStart('/'),
                pageTitle = "Popup",
                router = viewModel.router,
                onDismiss = { popupExtension = null }
            )
        }
    }

    optionsExtension?.let { extension ->
        val optionsPath = extension.optionsPath
        if (optionsPath != null) {
            ExtensionPopupSheet(
                extension = extension,
                pagePath = extension.directory + "/" + optionsPath.trimStart('/'),
                pageTitle = "Options",
                router = viewModel.router,
                onDismiss = { optionsExtension = null }
            )
        }
    }
}

@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    onOpenScreen: (Screen) -> Unit,
    onShowTabs: () -> Unit,
    onShowExtensions: () -> Unit
) {
    val tabs by viewModel.tabs.collectAsState()
    val activeTabId by viewModel.activeTabId.collectAsState()
    val loadingStates by viewModel.loadingStates.collectAsState()
    val activeTab = tabs.firstOrNull { it.id == activeTabId }
    var omnibox by remember(activeTabId, activeTab?.url) { mutableStateOf(activeTab?.url ?: "") }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = omnibox,
                onValueChange = { omnibox = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("Recherche ou URL", fontSize = 13.sp) },
                textStyle = MaterialTheme.typography.bodySmall,
                shape = RoundedCornerShape(22.dp)
            )
            if (activeTab?.incognito == true) {
                Icon(
                    Icons.Filled.VisibilityOff,
                    contentDescription = "Onglet privé",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(start = 6.dp).size(20.dp)
                )
            }
            IconButton(onClick = onShowExtensions) {
                Icon(Icons.Filled.Extension, contentDescription = "Extensions")
            }
            IconButton(onClick = { onOpenScreen(Screen.SETTINGS) }) {
                Icon(Icons.Filled.Settings, contentDescription = "Paramètres")
            }
            IconButton(onClick = { onOpenScreen(Screen.DIAGNOSTICS) }) {
                Icon(Icons.Filled.Info, contentDescription = "Diagnostic")
            }
        }

        if (loadingStates[activeTabId] == true) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
        }

        Box(modifier = Modifier.weight(1f)) {
            if (activeTab != null) {
                val tab = activeTab
                androidx.compose.runtime.key(tab.id) {
                    AndroidView(
                        factory = { _ ->
                            viewModel.obtainWebView(tab.id, tab.incognito).apply {
                                (parent as? ViewGroup)?.removeView(this)
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                if (activeTab != null && !viewModel.goBack(activeTab.id)) {
                    DiagnosticRepository.log("browser", "Pas d'historique arrière")
                }
            }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour") }
            IconButton(onClick = {
                if (activeTab != null) viewModel.goForward(activeTab.id)
            }) { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Avancer") }
            IconButton(onClick = {
                if (activeTab != null) viewModel.goHome(activeTab.id)
            }) { Icon(Icons.Filled.Home, contentDescription = "Accueil") }
            IconButton(onClick = {
                if (activeTab != null) viewModel.reload(activeTab.id)
            }) { Icon(Icons.Filled.Refresh, contentDescription = "Recharger") }
            IconButton(onClick = { onOpenScreen(Screen.DOWNLOADS) }) {
                Icon(Icons.Filled.Delete, contentDescription = "Téléchargements")
            }
            IconButton(onClick = onShowTabs) {
                Icon(Icons.Filled.Tab, contentDescription = "Onglets")
                Box(
                    modifier = Modifier.size(14.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(tabs.size.toString(), fontSize = 9.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }

        BackHandler(enabled = activeTab != null) {
            val id = activeTabId
            if (id != 0 && !viewModel.goBack(id)) {
                viewModel.closeTab(id)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabsSheet(viewModel: BrowserViewModel, onDismiss: () -> Unit) {
    val tabs by viewModel.tabs.collectAsState()
    val activeTabId by viewModel.activeTabId.collectAsState()

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Onglets (${tabs.size})", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Row {
                    TextButton(onClick = { viewModel.newTab(incognito = false) }) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Text("Normal")
                    }
                    TextButton(onClick = { viewModel.newTab(incognito = true) }) {
                        Icon(Icons.Filled.VisibilityOff, contentDescription = null)
                        Text("Privé")
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(tabs, key = { it.id }) { tab ->
                    TabRow(
                        tab = tab,
                        active = tab.id == activeTabId,
                        onSelect = {
                            viewModel.setActiveTab(tab.id)
                            onDismiss()
                        },
                        onClose = { viewModel.closeTab(tab.id) }
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun TabRow(tab: Tab, active: Boolean, onSelect: () -> Unit, onClose: () -> Unit) {
    Surface(
        color = if (active) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().clickable { onSelect() }
    ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.Tab,
                contentDescription = null,
                tint = if (tab.incognito) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(tab.title.ifBlank { tab.url }, fontSize = 13.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                Text(tab.url, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Fermer")
            }
        }
    }
}