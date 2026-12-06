package com.vibechrome.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vibechrome.app.data.prefs.ThemeMode
import com.vibechrome.app.ui.MainViewModel
import com.vibechrome.app.ui.Screen
import com.vibechrome.app.ui.browser.BrowserScreen
import com.vibechrome.app.ui.browser.BrowserViewModel
import com.vibechrome.app.ui.extensions.ExtensionPopupSheet
import com.vibechrome.app.ui.screens.BookmarksScreen
import com.vibechrome.app.ui.screens.DiagnosticScreen
import com.vibechrome.app.ui.screens.DownloadsScreen
import com.vibechrome.app.ui.screens.ExtensionsScreen
import com.vibechrome.app.ui.screens.HistoryScreen
import com.vibechrome.app.ui.screens.SettingsScreen
import com.vibechrome.app.ui.settings.SettingsViewModel
import com.vibechrome.app.ui.tabs.TabsGridScreen
import com.vibechrome.app.ui.theme.VibeChromeTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VibeChromeRoot()
        }
    }
}

@Composable
fun VibeChromeRoot() {
    val app = LocalContext.current.applicationContext as VibeChromeApp
    val settingsVm: SettingsViewModel = viewModel()
    val mainVm: MainViewModel = viewModel()
    val browserVm: BrowserViewModel = viewModel()

    val settings by settingsVm.settings.collectAsState()
    val screen = mainVm.screen
    val popupExtId = mainVm.popupExtensionId

    val darkTheme = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    VibeChromeTheme(darkTheme = darkTheme) {
        val crashReport by CrashReporter.report.collectAsState()
        crashReport?.let { report ->
            AlertDialog(
                onDismissRequest = { CrashReporter.clear(app) },
                title = { Text("VibeChrome a planté") },
                text = {
                    Text(
                        CrashReporter.format(report),
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val clipboard = app.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(
                            android.content.ClipData.newPlainText("VibeChrome crash", CrashReporter.format(report))
                        )
                    }) { Text("Copier") }
                },
                dismissButton = {
                    TextButton(onClick = { CrashReporter.clear(app) }) { Text("Fermer") }
                }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
        when (screen) {
            Screen.BROWSER -> BrowserScreen(
                browserVm = browserVm,
                mainVm = mainVm,
                settingsVm = settingsVm
            )
            Screen.TABS -> TabsGridScreen(
                tabs = app.tabManager.tabs,
                currentTabId = app.tabManager.currentTabId,
                onSelect = { browserVm.selectTab(it); mainVm.backToBrowser() },
                onClose = { browserVm.closeTab(it) },
                onNewTab = { browserVm.newTab(it); mainVm.backToBrowser() },
                onCloseScreen = { mainVm.backToBrowser() }
            )
            Screen.HISTORY -> HistoryScreen(
                onClose = { mainVm.backToBrowser() },
                onOpenUrl = { mainVm.openUrlInNewTab(it) }
            )
            Screen.BOOKMARKS -> BookmarksScreen(
                onClose = { mainVm.backToBrowser() },
                onOpenUrl = { mainVm.openUrlInNewTab(it) }
            )
            Screen.DOWNLOADS -> DownloadsScreen(onClose = { mainVm.backToBrowser() })
            Screen.EXTENSIONS -> ExtensionsScreen(
                onClose = { mainVm.backToBrowser() },
                onOpenOptions = { mainVm.openExtensionPopup(it) }
            )
            Screen.SETTINGS -> SettingsScreen(
                settingsVm = settingsVm,
                mainVm = mainVm,
                onClose = { mainVm.backToBrowser() }
            )
            Screen.DIAGNOSTIC -> DiagnosticScreen(onClose = { mainVm.backToBrowser() })
        }

        popupExtId?.let { extId ->
            ExtensionPopupSheet(
                extensionId = extId,
                engine = app.extensionEngine,
                onDismiss = { mainVm.closeExtensionPopup() }
            )
        }
        }
    }
}
