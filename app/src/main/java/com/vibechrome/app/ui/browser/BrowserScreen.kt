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
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import androidx.compose.ui.viewinterop.AndroidView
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
                    var refreshing by remember(currentTab.id) { mutableStateOf(false) }
                    LaunchedEffect(currentTab.progress) {
                        if (currentTab.progress >= 100) refreshing = false
                    }
                    PullToRefreshBox(
                        isRefreshing = refreshing,
                        onRefresh = {
                            refreshing = true
                            browserVm.reload()
                        }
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
                Surface(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)) {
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
                        TextButton(onClick = { mainVm.open(Screen.DOWNLOADS) }) {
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
            modifier = Modifier.fillMaxWidth().height(3.dp)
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
            else -> {
                Box {
                    IconButton(onClick = { onPuzzleToggle(!puzzleMenuOpen) }) {
                        Icon(Icons.Outlined.Extension, contentDescription = "Extensions")
                        if (extensions.value.any { it.enabled }) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(8.dp)
                                    .background(MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.CircleShape)
                            )
                        }
                    }
                    DropdownMenu(expanded = puzzleMenuOpen, onDismissRequest = { onPuzzleToggle(false) }) {
                val list = extensions.value
                if (list.isEmpty()) {
                    DropdownMenuItem(text = { Text("Aucune extension") }, onClick = { onPuzzleToggle(false) })
                }
                list.forEach { ext ->
                    DropdownMenuItem(
                        text = { Text(ext.name) },
                        leadingIcon = {
                            Text(
                                if (ext.format == com.vibechrome.app.extensions.model.ExtensionFormat.FIREFOX) "F" else "C",
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        onClick = {
                            onPuzzleToggle(false)
                            ext.popupPath?.let { onOpenExtensionPopup(ext.id) }
                        }
                    )
                }
                    DropdownMenuItem(
                        text = { Text("Gérer les extensions") },
                        onClick = {
                            onPuzzleToggle(false)
                            onOpenScreen(Screen.EXTENSIONS)
                        }
                    )
                    }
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
                onPageInfo = { pageInfoOpen = true }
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
    onPageInfo: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(onClick = { browserVm.goBack(); onDismiss() }) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Précédent")
            }
            IconButton(onClick = { browserVm.goForward(); onDismiss() }) {
                Icon(Icons.Filled.ArrowForward, contentDescription = "Suivant")
            }
            IconButton(onClick = { browserVm.toggleBookmark(); onDismiss() }) {
                Icon(
                    if (bookmarked) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = "Favori",
                    tint = if (bookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(onClick = { browserVm.reload(); onDismiss() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Actualiser")
            }
        }
        androidx.compose.material3.HorizontalDivider()
        DropdownMenuItem(text = { Text("Infos de la page") }, leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) }, onClick = { onDismiss(); onPageInfo() })
        DropdownMenuItem(text = { Text("Nouvel onglet") }, leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) }, onClick = { browserVm.newTab(false); onDismiss() })
        DropdownMenuItem(text = { Text("Nouvel onglet de navigation privée") }, onClick = { browserVm.newTab(true); onDismiss() })
        DropdownMenuItem(text = { Text("Favoris") }, onClick = { onOpenScreen(Screen.BOOKMARKS); onDismiss() })
        DropdownMenuItem(text = { Text("Historique") }, onClick = { onOpenScreen(Screen.HISTORY); onDismiss() })
        DropdownMenuItem(
            text = { Text("Découvrir (Google)") },
            leadingIcon = { Icon(Icons.Filled.Explore, contentDescription = null) },
            onClick = {
                browserVm.openUrl("https://news.google.com/foryou?hl=fr&gl=FR&ceid=FR:fr")
                onDismiss()
            }
        )
        DropdownMenuItem(text = { Text("Téléchargements") }, onClick = { onOpenScreen(Screen.DOWNLOADS); onDismiss() })
        DropdownMenuItem(text = { Text("Extensions") }, onClick = { onOpenScreen(Screen.EXTENSIONS); onDismiss() })
        DropdownMenuItem(
            text = { Text(if (browserVm.currentTab()?.desktopMode == true) "Version mobile" else "Version pour ordinateur") },
            onClick = { browserVm.toggleDesktop(); onDismiss() }
        )
        DropdownMenuItem(text = { Text("Rechercher sur la page") }, onClick = { browserVm.showFind(); onDismiss() })
        DropdownMenuItem(
            text = { Text(if (bookmarked) "Retirer des favoris" else "Ajouter aux favoris") },
            onClick = { browserVm.toggleBookmark(); onDismiss() }
        )
        DropdownMenuItem(text = { Text("Paramètres") }, onClick = { onOpenScreen(Screen.SETTINGS); onDismiss() })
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
        tonalElevation = 6.dp
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
            OutlinedTextField(
                value = browserVm.findText,
                onValueChange = { browserVm.onFindChange(it) },
                modifier = Modifier.weight(1f),
                singleLine = true,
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
