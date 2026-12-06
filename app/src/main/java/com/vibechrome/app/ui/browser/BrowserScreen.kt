package com.vibechrome.app.ui.browser

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.vibechrome.app.browser.TabState
import com.vibechrome.app.ui.Screen
import com.vibechrome.app.ui.extensions.ExtensionPopupSheet
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

@Composable
fun BrowserScreen(
    browserVm: BrowserViewModel,
    mainVm: com.vibechrome.app.ui.MainViewModel,
    settingsVm: com.vibechrome.app.ui.settings.SettingsViewModel
) {
    val settings by settingsVm.settings.collectAsState()
    val currentTabId = browserVm.tabManager.currentTabId
    val tabsVersion = browserVm.tabManager.tabsVersion
    val currentTab = remember(currentTabId, tabsVersion) { browserVm.currentTab() }
    val fullscreenView = browserVm.tabManager.fullscreenView

    LaunchedEffect(currentTab?.url) {
        browserVm.syncOmnibox()
    }

    var menuOpen by remember { mutableStateOf(false) }
    var puzzleMenuOpen by remember { mutableStateOf(false) }
    val appContext = LocalContext.current.applicationContext as com.vibechrome.app.VibeChromeApp

    BackHandler(enabled = true) {
        val activeTab = currentTab
        when {
            browserVm.tabManager.fullscreenView != null -> browserVm.tabManager.exitFullscreenVideo()
            mainVm.screen != Screen.BROWSER -> mainVm.backToBrowser()
            mainVm.popupExtensionId != null -> mainVm.closeExtensionPopup()
            browserVm.findVisible -> browserVm.hideFind()
            activeTab?.webView?.canGoBack() == true -> activeTab.webView?.goBack()
        }
    }

    if (fullscreenView != null) {
        Box(modifier = Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
            androidx.compose.ui.viewinterop.AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { fullscreenView }
            )
        }
        return
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (settings.addressBarTop) {
                ChromeOmnibox(
                    browserVm = browserVm,
                    currentTab = currentTab,
                    menuOpen = menuOpen,
                    onMenuToggle = { menuOpen = it },
                    puzzleMenuOpen = puzzleMenuOpen,
                    onPuzzleToggle = { puzzleMenuOpen = it },
                    onOpenScreen = { mainVm.open(it) },
                    onOpenExtensionPopup = { mainVm.openExtensionPopup(it) }
                )
                ProgressBarFor(currentTab)
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (currentTab != null && currentTab.url == com.vibechrome.app.browser.TabManager.START_PAGE_URL) {
                    if (settings.homeStyle == "discover") {
                        DiscoverHomePage(
                            browserVm = browserVm,
                            onOpenScreen = { mainVm.open(it) }
                        )
                    } else {
                        HomePage(browserVm = browserVm)
                    }
                } else if (currentTab != null) {
                    var pullRefreshing by remember { mutableStateOf(false) }
                    LaunchedEffect(currentTab.progress) {
                        if (currentTab.progress >= 100) pullRefreshing = false
                    }
                    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                        isRefreshing = pullRefreshing,
                        onRefresh = {
                            pullRefreshing = true
                            browserVm.reload()
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        WebViewHost(currentTab)
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                if (browserVm.findVisible) {
                    FindInPageBar(
                        browserVm = browserVm,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
                if (currentTab != null && currentTab.url != com.vibechrome.app.browser.TabManager.START_PAGE_URL) {
                    EdgeGestureStrip(
                        gesture = EdgeGesture.BACK,
                        onTrigger = { browserVm.goBack() },
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                    EdgeGestureStrip(
                        gesture = EdgeGesture.FORWARD,
                        onTrigger = { browserVm.goForward() },
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }

            val downloads by appContext.downloadRepository.observeAll().collectAsState(initial = emptyList())
            val activeDownload = downloads.firstOrNull { it.status == "EN_COURS" }
            if (activeDownload != null) {
                androidx.compose.material3.HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                )
                Surface(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    activeDownload.fileName,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "${activeDownload.progress}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { activeDownload.progress / 100f },
                                modifier = Modifier.fillMaxWidth().height(4.dp)
                            )
                        }
                        TextButton(
                            onClick = { mainVm.open(Screen.DOWNLOADS) },
                            shape = RoundedCornerShape(50)
                        ) {
                            Text("Voir")
                        }
                    }
                }
            }

            if (!settings.addressBarTop) {
                ProgressBarFor(currentTab)
                ChromeOmnibox(
                    browserVm = browserVm,
                    currentTab = currentTab,
                    menuOpen = menuOpen,
                    onMenuToggle = { menuOpen = it },
                    puzzleMenuOpen = puzzleMenuOpen,
                    onPuzzleToggle = { puzzleMenuOpen = it },
                    onOpenScreen = { mainVm.open(it) },
                    onOpenExtensionPopup = { mainVm.openExtensionPopup(it) }
                )
            }
        }
    }

    mainVm.popupExtensionId?.let { extId ->
        ExtensionPopupSheet(
            extensionId = extId,
            engine = appContext.extensionEngine,
            onDismiss = { mainVm.closeExtensionPopup() }
        )
    }
}

@Composable
private fun ProgressBarFor(tab: TabState?) {
    if (tab != null && tab.progress < 100) {
        LinearProgressIndicator(
            progress = { tab.progress / 100f },
            modifier = Modifier.fillMaxWidth().height(2.dp)
        )
    }
}

@Composable
fun ChromeOmnibox(
    browserVm: BrowserViewModel,
    currentTab: TabState?,
    menuOpen: Boolean,
    onMenuToggle: (Boolean) -> Unit,
    puzzleMenuOpen: Boolean,
    onPuzzleToggle: (Boolean) -> Unit,
    onOpenScreen: (Screen) -> Unit,
    onOpenExtensionPopup: (String) -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as com.vibechrome.app.VibeChromeApp
    val extensions = app.extensionEngine.extensions.collectAsState()
    val downloadsForMenu = app.downloadRepository.observeAll().collectAsState(initial = emptyList())
    val activeDownloads = downloadsForMenu.value.count { it.status == "EN_COURS" }
    val browserSettings by browserVm.settings.collectAsState()
    val bookmarked = browserVm.isCurrentTabBookmarked()
    val focusManager = LocalFocusManager.current
    val omniboxFocusRequester = remember { FocusRequester() }
    var pageInfoOpen by remember { mutableStateOf(false) }
    val shortcut = browserSettings.toolbarShortcut

    LaunchedEffect(browserVm.omniboxFocusTick) {
        if (browserVm.omniboxFocusTick > 0) {
            runCatching { omniboxFocusRequester.requestFocus() }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = {
                    browserVm.toggleAddressBarPosition()
                })
            }
            .pointerInput(Unit) {
                var dragTotal = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragTotal = 0f },
                    onDragEnd = {
                        if (abs(dragTotal) > 80.dp.toPx()) {
                            browserVm.switchTabRelative(if (dragTotal < 0) 1 else -1)
                        }
                    }
                ) { change, dragAmount ->
                    dragTotal += dragAmount
                    change.consume()
                }
            }
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (shortcut) {
            "new_tab" -> {
                IconButton(onClick = { browserVm.newTab(false) }) {
                    Icon(Icons.Filled.Add, contentDescription = "Nouvel onglet")
                }
            }
            "share" -> {
                IconButton(onClick = {
                    val url = browserVm.currentTab()?.url ?: return@IconButton
                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_TEXT, url)
                    }
                    context.startActivity(android.content.Intent.createChooser(intent, "Partager la page"))
                }) {
                    Icon(Icons.Filled.Share, contentDescription = "Partager")
                }
            }
            "home" -> {
                IconButton(onClick = { browserVm.goHome() }) {
                    Icon(Icons.Filled.Home, contentDescription = "Accueil")
                }
            }
        }

        val omniboxInteraction = remember { MutableInteractionSource() }
        val omniboxEditing by omniboxInteraction.collectIsFocusedAsState()

        val isLoading = currentTab != null && currentTab.progress < 100

        OutlinedTextField(
            value = if (omniboxEditing) browserVm.omniboxText else shortenUrl(browserVm.omniboxText),
            onValueChange = { browserVm.onOmniboxChange(it) },
            modifier = Modifier.weight(1f).focusRequester(omniboxFocusRequester),
            interactionSource = omniboxInteraction,
            singleLine = true,
            shape = RoundedCornerShape(50),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                cursorColor = MaterialTheme.colorScheme.primary
            ),
            placeholder = { Text("Rechercher ou saisir une URL", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
            leadingIcon = {
                Icon(
                    imageVector = if ((browserVm.omniboxText).startsWith("https://")) Icons.Filled.Lock else Icons.Filled.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = {
                IconButton(onClick = {
                    if (isLoading) browserVm.stopLoading() else browserVm.reload()
                }) {
                    Icon(
                        imageVector = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                        contentDescription = if (isLoading) "Arrêter le chargement" else "Actualiser",
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(
                onGo = {
                    focusManager.clearFocus()
                    browserVm.submitOmnibox()
                }
            )
        )

        if (currentTab?.isPrivate == true) {
            Text(
                "Privé",
                style = MaterialTheme.typography.labelSmall,
                color = androidx.compose.ui.graphics.Color(0xFFC58AF9),
                modifier = Modifier
                    .background(androidx.compose.ui.graphics.Color(0xFF3B2E58), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            )
        }

        if (browserSettings.homeButtonEnabled && shortcut != "home") {
            IconButton(onClick = { browserVm.goHome() }) {
                Icon(Icons.Filled.Home, contentDescription = "Accueil")
            }
        }

        TabCounterButton(count = browserVm.tabManager.tabs.size, onClick = { onOpenScreen(Screen.TABS) })

        Box {
            IconButton(onClick = { onMenuToggle(!menuOpen) }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Menu")
            }
            BrowserMenu(
                expanded = menuOpen,
                onDismiss = { onMenuToggle(false) },
                browserVm = browserVm,
                onOpenScreen = onOpenScreen,
                bookmarked = bookmarked,
                onPageInfo = { pageInfoOpen = true },
                activeDownloads = activeDownloads,
                extensionCount = extensions.value.size
            )
        }
    }

    if (pageInfoOpen) {
        val tab = currentTab
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pageInfoOpen = false },
            title = { Text("Infos de la page") },
            text = {
                Column {
                    Text(
                        if (tab?.url?.startsWith("https://") == true) "🔒 Connexion sécurisée (HTTPS)"
                        else "⚠️ Connexion non sécurisée",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Titre : ${tab?.title ?: "—"}", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    Text("URL : ${tab?.url ?: "—"}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { pageInfoOpen = false }) { Text("Fermer") }
            }
        )
    }
}

private enum class EdgeGesture { BACK, FORWARD }

@Composable
private fun EdgeGestureStrip(
    gesture: EdgeGesture,
    onTrigger: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(18.dp)
            .pointerInput(gesture) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var total = 0f
                    var active = false
                    val threshold = 80.dp.toPx()
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: break
                        val dx = change.positionChange().x
                        val dy = change.positionChange().y
                        if (!active) {
                            if (abs(dx) > viewConfiguration.touchSlop && abs(dx) >= abs(dy)) {
                                active = true
                            } else if (abs(dy) > viewConfiguration.touchSlop) {
                                break
                            }
                        }
                        if (active) {
                            total += dx
                            change.consume()
                        }
                        if (!change.pressed) break
                    }
                    val triggered = when (gesture) {
                        EdgeGesture.BACK -> total > threshold
                        EdgeGesture.FORWARD -> total < -threshold
                    }
                    if (active && triggered) onTrigger()
                }
            }
    )
}

private fun shortenUrl(url: String): String = when {
    url.isBlank() -> url
    url.startsWith("about:") || url.startsWith("data:") -> url
    else -> url
        .removePrefix("https://www.")
        .removePrefix("https://")
        .removePrefix("http://www.")
        .removePrefix("http://")
        .removeSuffix("/")
}

@Composable
private fun TabCounterButton(count: Int, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .border(2.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (count > 99) "99+" else count.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun BrowserMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    browserVm: BrowserViewModel,
    onOpenScreen: (Screen) -> Unit,
    bookmarked: Boolean,
    onPageInfo: () -> Unit,
    activeDownloads: Int,
    extensionCount: Int
) {
    if (!expanded) return
    val density = LocalDensity.current
    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(with(density) { 4.dp.roundToPx() }, with(density) { 52.dp.roundToPx() }),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 3.dp,
            shadowElevation = 8.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.width(268.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    QuickAction(Icons.Filled.ArrowForward, "Avancer") { browserVm.goForward(); onDismiss() }
                    QuickAction(
                        if (bookmarked) Icons.Filled.Star else Icons.Filled.StarBorder,
                        "Ajouter aux favoris",
                        tint = if (bookmarked) MaterialTheme.colorScheme.primary else null
                    ) { browserVm.toggleBookmark(); onDismiss() }
                    QuickAction(Icons.Filled.Download, "Télécharger la page") { browserVm.savePageArchive(); onDismiss() }
                    QuickAction(Icons.Filled.Info, "Infos sur la page") { onPageInfo(); onDismiss() }
                    QuickAction(Icons.Rounded.Refresh, "Actualiser") { browserVm.reload(); onDismiss() }
                }
                androidx.compose.material3.HorizontalDivider()
                MenuRow(Icons.Filled.Add, "Nouvel onglet") { browserVm.newTab(false); onDismiss() }
                MenuRow(Icons.Filled.VisibilityOff, "Nouvel onglet de navigation privée") { browserVm.newTab(true); onDismiss() }
                androidx.compose.material3.HorizontalDivider()
                MenuRow(Icons.Filled.History, "Historique") { onOpenScreen(Screen.HISTORY); onDismiss() }
                MenuRow(
                    Icons.Filled.Download,
                    "Téléchargements",
                    badge = if (activeDownloads > 0) "$activeDownloads actif" + if (activeDownloads > 1) "s" else "" else null
                ) { onOpenScreen(Screen.DOWNLOADS); onDismiss() }
                MenuRow(Icons.Filled.StarBorder, "Favoris") { onOpenScreen(Screen.BOOKMARKS); onDismiss() }
                MenuRow(Icons.Filled.Explore, "Découvrir (Google)") {
                    browserVm.openUrl("https://news.google.com/foryou?hl=fr&gl=FR&ceid=FR:fr")
                    onDismiss()
                }
                MenuRow(
                    Icons.Outlined.Extension,
                    "Extensions",
                    badge = if (extensionCount > 0) extensionCount.toString() else null
                ) { onOpenScreen(Screen.EXTENSIONS); onDismiss() }
                androidx.compose.material3.HorizontalDivider()
                MenuRow(
                    Icons.Filled.Computer,
                    if (browserVm.currentTab()?.desktopMode == true) "Version mobile" else "Version pour ordinateur"
                ) { browserVm.toggleDesktop(); onDismiss() }
                MenuRow(Icons.Filled.Search, "Rechercher sur la page") { browserVm.showFind(); onDismiss() }
                androidx.compose.material3.HorizontalDivider()
                MenuRow(Icons.Filled.Settings, "Paramètres", emphasized = true) { onOpenScreen(Screen.SETTINGS); onDismiss() }
            }
        }
    }
}

@Composable
private fun QuickAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: androidx.compose.ui.graphics.Color? = null,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
        Icon(
            icon,
            contentDescription = description,
            modifier = Modifier.size(20.dp),
            tint = tint ?: MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun MenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    badge: String? = null,
    emphasized: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(16.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasized) androidx.compose.ui.text.font.FontWeight.Medium else null,
            modifier = Modifier.weight(1f)
        )
        if (badge != null) {
            Text(
                badge,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .background(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                        RoundedCornerShape(50)
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun WebViewHost(tab: TabState) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            val webView = tab.webView
            if (webView != null) {
                (webView.parent as? ViewGroup)?.removeView(webView)
                webView
            } else {
                (context.applicationContext as com.vibechrome.app.VibeChromeApp)
                    .tabManager.ensureWebView(tab)
            }
        },
        update = { view ->
            (view.parent as? ViewGroup)?.let { parent ->
                if (parent != view.rootView && view.layoutParams == null) {
                    /* no-op: keep hierarchy stable */
                }
            }
        }
    )
}

@Composable
private fun FindInPageBar(browserVm: BrowserViewModel, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(8.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 0.dp
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
            OutlinedTextField(
                value = browserVm.findText,
                onValueChange = { browserVm.onFindChange(it) },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(50),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    cursorColor = MaterialTheme.colorScheme.primary
                ),
                placeholder = { Text("Rechercher sur la page") }
            )
            val matchCount = browserVm.currentTab()?.findMatches ?: 0
            Text(
                text = if (matchCount > 0)
                    "${browserVm.currentTab()?.findActive}/${matchCount}"
                else "0/0",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            TextButton(onClick = { browserVm.findNext(false) }) { Text("↑") }
            TextButton(onClick = { browserVm.findNext(true) }) { Text("↓") }
            IconButton(onClick = { browserVm.hideFind() }) {
                Icon(Icons.Filled.Close, contentDescription = "Fermer")
            }
        }
    }
}
