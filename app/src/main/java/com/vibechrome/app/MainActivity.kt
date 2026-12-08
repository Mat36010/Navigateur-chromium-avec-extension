package com.vibechrome.app

import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vibechrome.app.data.prefs.ThemeMode
import com.vibechrome.app.ui.MainViewModel
import com.vibechrome.app.ui.Screen
import com.vibechrome.app.ui.browser.BrowserScreen
import com.vibechrome.app.ui.browser.BrowserViewModel
import com.vibechrome.app.ui.extensions.ExtensionPopupSheet
import com.vibechrome.app.ui.screens.BookmarksScreen
import com.vibechrome.app.ui.screens.BuildInfo
import com.vibechrome.app.ui.screens.DiagnosticScreen
import com.vibechrome.app.ui.screens.DownloadsScreen
import com.vibechrome.app.ui.screens.ExtensionsScreen
import com.vibechrome.app.ui.screens.HistoryScreen
import com.vibechrome.app.ui.screens.PdfScreen
import com.vibechrome.app.ui.screens.SettingsScreen
import com.vibechrome.app.ui.settings.SettingsViewModel
import com.vibechrome.app.ui.tabs.TabsGridScreen
import com.vibechrome.app.ui.theme.VibeChromeTheme
import com.vibechrome.app.update.UpdateChecker
import com.vibechrome.app.update.UpdateInfo
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.Executors
import kotlin.coroutines.resume

class MainActivity : FragmentActivity() {

    private val notifPermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            VibeChromeRoot()
        }
    }

    override fun onStop() {
        super.onStop()
        runCatching { android.webkit.CookieManager.getInstance().flush() }
    }
}

suspend fun authenticatePrivateTabs(activity: FragmentActivity): Boolean =
    suspendCancellableCoroutine { continuation ->
        val executor = Executors.newSingleThreadExecutor()
        val prompt = androidx.biometric.BiometricPrompt(
            activity,
            executor,
            object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) {
                    if (continuation.isActive) continuation.resume(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (continuation.isActive) continuation.resume(false)
                }
            }
        )
        val info = androidx.biometric.BiometricPrompt.PromptInfo.Builder()
            .setTitle("Onglets privés verrouillés")
            .setSubtitle("Authentifiez-vous pour afficher vos onglets de navigation privée")
            .setAllowedAuthenticators(
                androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        continuation.invokeOnCancellation { executor.shutdown() }
        prompt.authenticate(info)
    }

@Composable
fun VibeChromeRoot() {
    val app = LocalContext.current.applicationContext as VibeChromeApp
    val activity = LocalContext.current as? FragmentActivity
    val settingsVm: SettingsViewModel = viewModel()
    val mainVm: MainViewModel = viewModel()
    val browserVm: BrowserViewModel = viewModel()

    val settings by settingsVm.settings.collectAsState()
    val screen = mainVm.screen
    val popupExtId = mainVm.popupExtensionId
    val pdfUrl = mainVm.pdfUrl

    LaunchedEffect(app.tabManager.pdfRequest) {
        app.tabManager.pdfRequest?.let { url ->
            mainVm.openPdf(url)
            app.tabManager.pdfRequest = null
        }
    }

    var privateUnlocked by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var startupUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    LaunchedEffect(Unit) {
        val info = UpdateChecker.check()
        if (info != null && UpdateChecker.isNewer(info.versionName, BuildInfo.VERSION_NAME)) {
            startupUpdate = info
        }
    }
    startupUpdate?.let { info ->
        AlertDialog(
            onDismissRequest = { startupUpdate = null },
            title = { Text("Mise à jour disponible") },
            text = {
                Column {
                    Text("VibeChrome ${info.versionName} est disponible (version installée : ${BuildInfo.VERSION_NAME}).")
                    if (info.notes.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(info.notes, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    UpdateChecker.downloadApk(app, info)
                    startupUpdate = null
                }) { Text("Télécharger") }
            },
            dismissButton = {
                TextButton(onClick = { startupUpdate = null }) { Text("Plus tard") }
            }
        )
    }
    val privateTabActive = screen == Screen.BROWSER &&
        app.tabManager.currentTab?.isPrivate == true
    val privateLocked = settings.lockPrivateTabs && privateTabActive && !privateUnlocked

    LaunchedEffect(settings.lockPrivateTabs, app.tabManager.currentTabId) {
        val currentActivity = activity ?: return@LaunchedEffect
        if (settings.lockPrivateTabs && privateTabActive) {
            privateUnlocked = authenticatePrivateTabs(currentActivity)
        }
    }

    val darkTheme = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    LaunchedEffect(darkTheme) {
        val currentActivity = activity ?: return@LaunchedEffect
        runCatching {
            val transparent = android.graphics.Color.TRANSPARENT
            val windowBg = if (darkTheme) {
                android.graphics.Color.parseColor("#111318")
            } else {
                android.graphics.Color.WHITE
            }
            currentActivity.window.setBackgroundDrawable(
                android.graphics.drawable.ColorDrawable(windowBg)
            )
            currentActivity.enableEdgeToEdge(
                statusBarStyle = if (darkTheme) SystemBarStyle.dark(transparent)
                else SystemBarStyle.light(transparent, transparent),
                navigationBarStyle = if (darkTheme) SystemBarStyle.dark(transparent)
                else SystemBarStyle.light(transparent, transparent)
            )
        }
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
                        style = MaterialTheme.typography.bodySmall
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
                    onCloseScreen = { mainVm.backToBrowser() },
                    onRestore = { browserVm.restoreTab(it) }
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
                Screen.PDF -> PdfScreen(
                    pdfUrl = pdfUrl ?: "",
                    onClose = { mainVm.backToBrowser() }
                )
            }

            popupExtId?.let { extId ->
                ExtensionPopupSheet(
                    extensionId = extId,
                    engine = app.extensionEngine,
                    onDismiss = { mainVm.closeExtensionPopup() }
                )
            }
        }

        if (privateLocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xE6202124)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "\uD83D\uDD12 Onglets privés verrouillés",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = {
                        scope.launch {
                            val currentActivity = activity ?: return@launch
                            if (authenticatePrivateTabs(currentActivity)) privateUnlocked = true
                        }
                    }) {
                        Text("Déverrouiller")
                    }
                }
            }
        }
    }
}
