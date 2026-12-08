package com.vibechrome.app.browser

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vibechrome.app.data.prefs.AvailableLanguages
import com.vibechrome.app.data.prefs.BrowserSettings
import com.vibechrome.app.diagnostics.DiagnosticCategory
import com.vibechrome.app.diagnostics.DiagnosticLevel
import com.vibechrome.app.diagnostics.DiagnosticLogger
import com.vibechrome.app.data.repo.HistoryRepository
import com.vibechrome.app.data.repo.DownloadRepository
import com.vibechrome.app.extensions.ChromeBridgeJs
import com.vibechrome.app.extensions.HybridExtensionEngine
import com.vibechrome.app.extensions.TabsBridge
import com.vibechrome.app.extensions.UrlPatternMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class TabState(val id: Long, val isPrivate: Boolean) {
    var url by mutableStateOf("about:blank")
    var title by mutableStateOf("Nouvel onglet")
    var progress by mutableStateOf(100)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var desktopMode by mutableStateOf(false)
    var findMatches by mutableStateOf(0)
    var findActive by mutableStateOf(0)
    var lastActiveAt by mutableStateOf(System.currentTimeMillis())
    var webView: WebView? = null
    val visitedHosts: MutableSet<String> = java.util.Collections.synchronizedSet(HashSet())
}

class TabManager(
    private val context: Context,
    private val settingsProvider: () -> BrowserSettings,
    private val engine: HybridExtensionEngine,
    private val blocker: TrackerBlocker,
    private val historyRepository: HistoryRepository,
    private val downloadRepository: DownloadRepository
) : TabsBridge {

    val tabs = mutableListOf<TabState>()
    var currentTabId by mutableStateOf<Long?>(null)
    var tabsVersion by mutableStateOf(0)
    var fullscreenView by mutableStateOf<android.view.View?>(null)
        private set
    var pdfRequest by mutableStateOf<String?>(null)
    var sslPrompt by mutableStateOf<SslPrompt?>(null)

    data class SslPrompt(val host: String?, val url: String, val handler: android.webkit.SslErrorHandler)

    private val trustedSslHosts = HashSet<String>()

    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(Dispatchers.Main)
    private var nextTabId = 1L

    init {
        engine.tabsBridge = this
    }

    val currentTab: TabState?
        get() = tabs.firstOrNull { it.id == currentTabId }

    fun createTab(isPrivate: Boolean, url: String? = null): TabState {
        val tab = TabState(nextTabId++, isPrivate)
        tab.desktopMode = settingsProvider().desktopByDefault
        tabs.add(tab)
        tabsVersion++
        currentTabId = tab.id
        ensureWebView(tab)
        if (url != null) load(tab, url)
        return tab
    }

    fun selectTab(id: Long) {
        val previous = currentTab
        currentTabId = id
        currentTab?.lastActiveAt = System.currentTimeMillis()
        tabsVersion++
        if (previous?.isPrivate == true && currentTab?.isPrivate != true && previous.visitedHosts.isNotEmpty()) {
            clearCookiesForHosts(previous.visitedHosts)
        }
    }

    fun pruneOldTabs() {
        val mode = settingsProvider().autoCloseTabs
        if (mode == "never") return
        val maxAgeMs = if (mode == "day") 24L * 60 * 60 * 1000 else 7L * 24 * 60 * 60 * 1000
        val now = System.currentTimeMillis()
        tabs.filter { !it.isPrivate && it.id != currentTabId && now - it.lastActiveAt > maxAgeMs }
            .forEach { tab ->
                closeTab(tab.id)
                DiagnosticLogger.log(DiagnosticCategory.WEBVIEW, DiagnosticLevel.INFO, "Onglet inactif fermé : ${tab.url}")
            }
    }

    fun exitFullscreenVideo() {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        fullscreenView?.let { view ->
            (view.parent as? ViewGroup)?.removeView(view)
        }
        fullscreenView = null
    }

    fun jsHardenedFor(url: String): Boolean {
        val settings = settingsProvider()
        if (settings.jsOptimized) return false
        val host = runCatching { java.net.URI(url).host?.lowercase() }.getOrNull() ?: return !settings.jsOptimized
        return settings.jsExceptions.none { exception -> host == exception || host.endsWith(".$exception") }
    }

    fun closeTab(id: Long) {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return
        val tab = tabs.removeAt(index)
        tab.webView?.apply {
            stopLoading()
            destroy()
        }
        tab.webView = null
        if (tab.isPrivate && tab.visitedHosts.isNotEmpty()) {
            clearCookiesForHosts(tab.visitedHosts)
        }
        tabsVersion++
        if (currentTabId == id) {
            currentTabId = tabs.lastOrNull()?.id
            tabsVersion++
        }
        if (tabs.isEmpty()) createTab(isPrivate = false)
    }

    fun closeAll() {
        tabs.toList().forEach { closeTab(it.id) }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun ensureWebView(tab: TabState): WebView {
        tab.webView?.let { return it }
        val settings = settingsProvider()
        val webView = WebView(context)
        webView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        webView.settings.apply {
            javaScriptEnabled = settings.javascriptEnabled
            domStorageEnabled = true
            loadsImagesAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = settings.popupsAllowed
            mediaPlaybackRequiresUserGesture = true
            allowFileAccess = true
            textZoom = settings.textZoomPercent
            setSafeBrowsingEnabled(settings.safeBrowsing)
            userAgentString = when {
                tab.desktopMode -> DESKTOP_USER_AGENT
                settings.cleanUserAgent -> mobileUserAgent()
                else -> WebSettings.getDefaultUserAgent(context)
            }
            if (settings.forceDark) {
                @Suppress("DEPRECATION")
                this@apply.forceDark = WebSettings.FORCE_DARK_ON
            }
        }
        if (!tab.isPrivate) {
            CookieManager.getInstance().setAcceptCookie(settings.cookiesEnabled)
            CookieManager.getInstance().setAcceptThirdPartyCookies(webView, thirdPartyAllowed(settings))
        } else {
            CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)
        }
        webView.settings.cacheMode = if (settings.preloadPages == "none")
            WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
        webView.addJavascriptInterface(engine.bridge, "VibeChromeBridge")
        webView.webViewClient = createClient(tab)
        webView.webChromeClient = createChromeClient(tab)
        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            scope.launch {
                if (settings.downloadWifiOnly && !isOnWifi()) {
                    DiagnosticLogger.log(
                        DiagnosticCategory.DOWNLOADS,
                        DiagnosticLevel.WARN,
                        "Téléchargement annulé (Wi-Fi uniquement) : $url"
                    )
                    return@launch
                }
                downloadRepository.enqueue(url, contentDisposition, mimeType, userAgent)
            }
        }
        webView.setFindListener { activeMatch, nbMatches, _ ->
            tab.findActive = activeMatch
            tab.findMatches = nbMatches
        }
        tab.webView = webView
        return webView
    }

    private fun createClient(tab: TabState): WebViewClient {
        return object : WebViewClient() {

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url.toString()
                val scheme = request.url.scheme?.lowercase()
                if (scheme !in listOf("http", "https", "about", "file", "data")) {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, request.url))
                    }
                    return true
                }
                if (request.isForMainFrame && url.substringBefore('?').lowercase().endsWith(".pdf")) {
                    pdfRequest = url
                    return true
                }
                val settings = settingsProvider()
                if (settings.httpsOnly && scheme == "http") {
                    val upgraded = url.replaceFirst("http://", "https://")
                    view.loadUrl(upgraded, dntHeaders())
                    return true
                }
                // Bloqueur de redirections : annule toute navigation vers une source
                // publicitaire/traqueur (redirections JavaScript, liens de cloaking,
                // meta-refresh — les redirections serveur 3xx sont couvertes dans
                // shouldInterceptRequest via request.isRedirect).
                if (settings.redirectBlocking &&
                    AdBlockEngine.shouldBlock(url, tab.url, request.requestHeaders["Accept"])
                ) {
                    DiagnosticLogger.log(DiagnosticCategory.NETWORK, DiagnosticLevel.WARN, "Redirection bloquée : $url")
                    mainHandler.post {
                        runCatching {
                            Toast.makeText(context, "Redirection bloquée", Toast.LENGTH_SHORT).show()
                        }
                    }
                    return true
                }
                return false
            }

            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                if (url == "about:blank") return
                tab.url = url
                if (tab.isPrivate) trackPrivateHost(tab, url)
                tab.progress = 10
                injectForPage(view, url, runAt = "document_start")
                if (url.startsWith("http")) view.evaluateJavascript(EMBEDDED_BANNER_JS, null)
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (url == "about:blank") return
                tab.url = url
                tab.title = view.title ?: url
                tab.progress = 100
                tab.canGoBack = view.canGoBack()
                tab.canGoForward = view.canGoForward()
                injectForPage(view, url, runAt = "document_end")
                if (url.startsWith("http")) view.evaluateJavascript(EMBEDDED_BANNER_JS, null)
                mainHandler.postDelayed({
                    injectForPage(view, url, runAt = "document_end")
                    injectForPage(view, url, runAt = "document_idle")
                    if (url.startsWith("http")) view.evaluateJavascript(EMBEDDED_BANNER_JS, null)
                }, 250)
                if (!tab.isPrivate && url.startsWith("http")) {
                    val pageTitle = view.title ?: url
                    scope.launch(Dispatchers.IO) {
                        historyRepository.record(url, pageTitle)
                    }
                }
            }

            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                val settings = settingsProvider()
                val urlToCheck = request.url.toString()
                if (urlToCheck.contains("/cdn-cgi/") || urlToCheck.contains("challenges.cloudflare.com")) {
                    return null
                }
                val blocked = if (settings.trackerBlocking) {
                    blocker.shouldBlock(urlToCheck, engine.blockedUrlPatterns())
                } else {
                    val patterns = engine.blockedUrlPatterns()
                    patterns.isNotEmpty() && blocker.shouldBlock(urlToCheck, patterns)
                }
                // NB : shouldInterceptRequest tourne sur un thread d'arrière-plan —
                // aucune méthode WebView (view.url…) ne doit être appelée ici.
                // tab.url est un état Compose tenu à jour par les callbacks de page.
                val adOrRedirect = AdBlockEngine.shouldBlock(urlToCheck, tab.url, request.requestHeaders["Accept"])
                val adBlocked = settings.adBlocking && adOrRedirect
                // request.isRedirect : la requête résulte d'une redirection serveur (3xx)
                val redirectBlocked = settings.redirectBlocking && request.isRedirect && adOrRedirect
                if (blocked || adBlocked || redirectBlocked) {
                    DiagnosticLogger.log(
                        DiagnosticCategory.NETWORK, DiagnosticLevel.WARN,
                        "URL bloquée${if (redirectBlocked && !blocked && !adBlocked) " (redirection)" else if (adBlocked && !blocked) " (pub)" else ""} : $urlToCheck"
                    )
                    if (redirectBlocked && request.isForMainFrame && !blocked && !adBlocked) {
                        // Page principale redirigée vers une source publicitaire :
                        // on rend une page d'information au lieu d'un contenu vide.
                        val html = "<html><body style=\"font-family:sans-serif;background:#111318;color:#eee;\"" +
                            " text=\"#eeeeee\"><p style=\"padding:24px\">🛡️ Redirection publicitaire bloquée." +
                            " Appuyez sur Retour pour revenir à la page précédente.</p></body></html>"
                        return WebResourceResponse(
                            "text/html", "utf-8",
                            java.io.ByteArrayInputStream(html.toByteArray(Charsets.UTF_8))
                        )
                    }
                    return WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
                }
                return null
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                if (url == "about:blank") return
                if (url != tab.url && !isReload) {
                    DiagnosticLogger.log(DiagnosticCategory.WEBVIEW, DiagnosticLevel.INFO, "Navigation : $url")
                }
                tab.url = url
                if (tab.isPrivate) trackPrivateHost(tab, url)
                tab.canGoBack = view.canGoBack()
                tab.canGoForward = view.canGoForward()
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (request.isForMainFrame) {
                    DiagnosticLogger.log(DiagnosticCategory.WEBVIEW, DiagnosticLevel.ERROR, "${error.description} - ${request.url}")
                }
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: WebResourceResponse
            ) {
                if (request.isForMainFrame) {
                    DiagnosticLogger.log(DiagnosticCategory.WEBVIEW, DiagnosticLevel.WARN, "HTTP ${errorResponse.statusCode} - ${request.url}")
                }
            }

            override fun onReceivedSslError(
                view: WebView,
                handler: android.webkit.SslErrorHandler,
                error: android.net.http.SslError
            ) {
                val host = runCatching {
                    java.net.URI(error.url.ifBlank { tab.url }).host
                }.getOrNull()
                if (host != null && host in trustedSslHosts) {
                    handler.proceed()
                    return
                }
                sslPrompt = SslPrompt(host, error.url.ifBlank { tab.url }, handler)
                DiagnosticLogger.log(
                    DiagnosticCategory.WEBVIEW,
                    DiagnosticLevel.WARN,
                    "Erreur de certificat SSL (code ${error.primaryError}) : ${error.url}"
                )
            }

            override fun onRenderProcessGone(
                view: WebView,
                detail: android.webkit.RenderProcessGoneDetail
            ): Boolean {
                DiagnosticLogger.log(
                    DiagnosticCategory.WEBVIEW,
                    DiagnosticLevel.ERROR,
                    "Processus de rendu interrompu (crash=${detail.didCrash()}) sur ${tab.url}"
                )
                tab.webView = null
                tabsVersion++
                runCatching { view.destroy() }
                mainHandler.post {
                    val rebuilt = ensureWebView(tab)
                    rebuilt.loadUrl(tab.url, dntHeaders())
                }
                return true
            }
        }
    }

    private fun createChromeClient(tab: TabState): WebChromeClient {
        return object : WebChromeClient() {

            override fun onProgressChanged(view: WebView, newProgress: Int) {
                tab.progress = newProgress
            }

            override fun onReceivedTitle(view: WebView, title: String?) {
                tab.title = title ?: view.url ?: "Sans titre"
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String,
                callback: GeolocationPermissions.Callback
            ) {
                val allowed = settingsProvider().locationAllowed
                callback.invoke(origin, allowed, false)
            }

            override fun onPermissionRequest(request: PermissionRequest) {
                val settings = settingsProvider()
                val resources = request.resources.filter {
                    (it == PermissionRequest.RESOURCE_VIDEO_CAPTURE && settings.cameraAllowed) ||
                        (it == PermissionRequest.RESOURCE_AUDIO_CAPTURE && settings.micAllowed)
                }
                mainHandler.post {
                    if (resources.isNotEmpty()) request.grant(resources.toTypedArray())
                    else request.deny()
                }
            }

            override fun onShowCustomView(
                view: android.view.View,
                callback: CustomViewCallback
            ) {
                if (fullscreenView != null) {
                    callback.onCustomViewHidden()
                    return
                }
                fullscreenView = view
                fullscreenCallback = callback
                DiagnosticLogger.log(DiagnosticCategory.WEBVIEW, DiagnosticLevel.INFO, "Vidéo plein écran activée")
            }

            override fun onHideCustomView() {
                fullscreenView?.let { view -> (view.parent as? ViewGroup)?.removeView(view) }
                fullscreenView = null
                fullscreenCallback = null
            }

            override fun onCreateWindow(
                view: WebView,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message
            ): Boolean {
                val parentUrl = view.url
                // WebView temporaire jetable pour résoudre l'URL cible du pop-up
                val temp = WebView(view.context)
                temp.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        v: WebView,
                        request: WebResourceRequest
                    ): Boolean {
                        val target = request.url.toString()
                        v.destroy()
                        handlePopup(tab, parentUrl, target)
                        return true
                    }
                }
                (resultMsg.obj as? WebView.WebViewTransport)?.webView = temp
                resultMsg.sendToTarget()
                return true
            }
        }
    }

    /**
     * Traite une fenêtre pop-up : bloquée si elle pointe vers une source
     * publicitaire/traqueur, sinon ouverte dans un nouvel onglet (comportement
     * Chrome Android pour les liens target=_blank).
     */
    private fun handlePopup(parentTab: TabState, parentUrl: String?, url: String) {
        if (AdBlockEngine.shouldBlockPopup(url, parentUrl)) {
            DiagnosticLogger.log(DiagnosticCategory.WEBVIEW, DiagnosticLevel.INFO, "Pop-up bloqué : $url")
            mainHandler.post {
                runCatching {
                    Toast.makeText(context, "Pop-up bloqué", Toast.LENGTH_SHORT).show()
                }
            }
            return
        }
        scope.launch { createTab(isPrivate = parentTab.isPrivate, url = url) }
    }

    private fun dntHeaders(): Map<String, String> {
        val headers = HashMap<String, String>()
        if (settingsProvider().doNotTrack) headers["DNT"] = "1"
        AvailableLanguages.acceptLanguageHeader(settingsProvider().language)?.let { headers["Accept-Language"] = it }
        return headers
    }

    fun injectForPage(view: WebView, url: String, runAt: String) {
        if (!url.startsWith("http")) return
        val active = engine.activeExtensions()
        active.forEach { ext ->
            val matching = ext.contentScripts.filter {
                UrlPatternMatcher.matchesAny(url, it.matches) &&
                    !UrlPatternMatcher.matchesAny(url, it.excludeMatches)
            }
            if (matching.isEmpty()) return@forEach
            view.evaluateJavascript(ChromeBridgeJs.build(ext.id), null)
            val defs = matching.filter { it.runAt == runAt }
            defs.forEach { def ->
                def.js.forEach { file ->
                    val code = engine.readExtensionFile(ext.id, file)
                    if (code == null) {
                        DiagnosticLogger.log(DiagnosticCategory.EXTENSIONS, DiagnosticLevel.ERROR, "${ext.name} : fichier JS illisible '$file'")
                    } else {
                        try {
                            view.evaluateJavascript(wrapUserCode(ext.id, code), null)
                            DiagnosticLogger.log(DiagnosticCategory.EXTENSIONS, DiagnosticLevel.INFO, "${ext.name} : JS '$file' injecté ($runAt)")
                        } catch (e: Exception) {
                            DiagnosticLogger.log(DiagnosticCategory.EXTENSIONS, DiagnosticLevel.ERROR, "${ext.name} : échec JS '$file' - ${e.message}")
                        }
                    }
                }
                def.css.forEach { file ->
                    val css = engine.readExtensionFile(ext.id, file)
                    if (css == null) {
                        DiagnosticLogger.log(DiagnosticCategory.EXTENSIONS, DiagnosticLevel.ERROR, "${ext.name} : fichier CSS illisible '$file'")
                    } else {
                        try {
                            view.evaluateJavascript(injectCss(css), null)
                            DiagnosticLogger.log(DiagnosticCategory.EXTENSIONS, DiagnosticLevel.INFO, "${ext.name} : CSS '$file' injecté ($runAt)")
                        } catch (e: Exception) {
                            DiagnosticLogger.log(DiagnosticCategory.EXTENSIONS, DiagnosticLevel.ERROR, "${ext.name} : échec CSS '$file' - ${e.message}")
                        }
                    }
                }
            }
        }
    }

    private fun wrapUserCode(extId: String, code: String): String =
        "(function(){ try {" +
            "window.__vibeExtId = '$extId';" +
            "var __vibeApis = (window.__vibeBridges || {})['$extId'];" +
            "if (__vibeApis) { var chrome = __vibeApis.chrome; var browser = __vibeApis.browser; }" +
            "\n$code\n" +
        "} catch(e) { console.error('Extension error', e); } })();"

    private fun injectCss(css: String): String =
        "(function(){ var s=document.createElement('style'); s.textContent=${JSONObject.quote(css)}; document.head.appendChild(s); })();"

    fun load(tab: TabState, rawInput: String) {
        val target = resolveInput(rawInput)
        tab.url = target
        val webView = ensureWebView(tab)
        if (target == START_PAGE_URL) {
            webView.loadUrl("about:blank")
        } else {
            webView.loadUrl(target, dntHeaders())
        }
    }

    fun resolveInput(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return homeUrl()
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        if (trimmed.startsWith("about:") || trimmed.startsWith("file:")) return trimmed
        val looksLikeUrl = trimmed.matches(Regex("^[a-zA-Z0-9][a-zA-Z0-9.-]*\\.[a-zA-Z]{2,}(/.*)?$"))
        if (looksLikeUrl) {
            val withScheme = "https://$trimmed"
            return if (settingsProvider().httpsOnly) withScheme else withScheme
        }
        return settingsProvider().searchEngine().searchUrl(trimmed)
    }

    fun homeUrl(): String {
        val homepage = settingsProvider().homepageUrl.trim()
        return homepage.ifBlank { START_PAGE_URL }
    }

    fun toggleDesktop(tab: TabState) {
        tab.desktopMode = !tab.desktopMode
        tab.webView?.settings?.userAgentString = when {
            tab.desktopMode -> DESKTOP_USER_AGENT
            settingsProvider().cleanUserAgent -> mobileUserAgent()
            else -> WebSettings.getDefaultUserAgent(context)
        }
        DiagnosticLogger.log(
            DiagnosticCategory.WEBVIEW,
            DiagnosticLevel.INFO,
            "User-Agent ${if (tab.desktopMode) "bureau" else "mobile"} activé"
        )
        tab.webView?.reload()
    }

    fun findInPage(tab: TabState, text: String) {
        val webView = tab.webView ?: return
        if (text.isBlank()) {
            webView.clearMatches()
            tab.findMatches = 0
        } else {
            webView.findAllAsync(text)
        }
    }

    fun findNext(tab: TabState, forward: Boolean) {
        if (forward) tab.webView?.findNext(true) else tab.webView?.findNext(false)
    }

    fun applySettings(settings: BrowserSettings) {
        tabs.forEach { tab ->
            tab.webView?.settings?.apply {
                javaScriptEnabled = settings.javascriptEnabled
                textZoom = settings.textZoomPercent
                if (settings.forceDark) {
                    @Suppress("DEPRECATION")
                    forceDark = WebSettings.FORCE_DARK_ON
                } else {
                    @Suppress("DEPRECATION")
                    forceDark = WebSettings.FORCE_DARK_OFF
                }
                if (!tab.desktopMode) {
                    userAgentString = when {
                        settings.cleanUserAgent -> mobileUserAgent()
                        else -> WebSettings.getDefaultUserAgent(context)
                    }
                }
                setSafeBrowsingEnabled(settings.safeBrowsing)
            }
            tab.webView?.let { webView ->
                if (!tab.isPrivate) {
                    CookieManager.getInstance().setAcceptCookie(settings.cookiesEnabled)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(webView, thirdPartyAllowed(settings))
                } else {
                    CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)
                }
                webView.settings.cacheMode = if (settings.preloadPages == "none")
                    WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
            }
        }
    }

    fun thirdPartyAllowed(settings: BrowserSettings): Boolean = when (settings.thirdPartyCookies) {
        "allow" -> true
        "block" -> false
        else -> true
    }

    fun proceedSslPrompt(prompt: SslPrompt) {
        prompt.host?.let { trustedSslHosts.add(it) }
        sslPrompt = null
        runCatching { prompt.handler.proceed() }
        DiagnosticLogger.log(DiagnosticCategory.WEBVIEW, DiagnosticLevel.WARN, "Certificat accepté manuellement : ${prompt.host ?: prompt.url}")
    }

    fun cancelSslPrompt(prompt: SslPrompt) {
        sslPrompt = null
        runCatching { prompt.handler.cancel() }
    }

    private fun trackPrivateHost(tab: TabState, url: String) {
        if (!url.startsWith("http")) return
        runCatching { java.net.URI(url).host?.lowercase() }.getOrNull()?.let { tab.visitedHosts.add(it) }
    }

    private fun clearCookiesForHosts(hosts: Collection<String>) {
        if (hosts.isEmpty()) return
        mainHandler.post {
            val cm = CookieManager.getInstance()
            var cleared = false
            hosts.forEach { host ->
                runCatching {
                    val raw = cm.getCookie("https://$host/") ?: return@runCatching
                    raw.split(";").forEach { cookie ->
                        val name = cookie.trim().substringBefore('=')
                        if (name.isNotBlank()) {
                            cm.setCookie("https://$host/", "$name=; Max-Age=0; Path=/")
                            cleared = true
                        }
                    }
                }
            }
            if (cleared) cm.flush()
            DiagnosticLogger.log(
                DiagnosticCategory.WEBVIEW,
                DiagnosticLevel.INFO,
                "Cookies de navigation privée purgés (${hosts.size} hôtes)"
            )
        }
    }

    fun flushCookies() {
        runCatching { CookieManager.getInstance().flush() }
    }

    fun clearBrowsingData(history: Boolean, cookies: Boolean, cache: Boolean, since: Long) {
        if (history) {
            scope.launch {
                historyRepository.clearSince(
                    if (since <= 0L) com.vibechrome.app.data.repo.ClearPeriod.ALL_TIME
                    else com.vibechrome.app.data.repo.ClearPeriod.LAST_DAY
                )
            }
        }
        if (cookies) {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
        if (cache) {
            tabs.forEach { it.webView?.clearCache(true) }
        }
    }

    override fun sendMessageToTab(tabId: Long, msgJson: String, extId: String) {
        val tab = tabs.firstOrNull { it.id == tabId } ?: currentTab
        val webView = tab?.webView ?: return
        val payload = runCatching {
            JSONObject(msgJson).let { envelope ->
                envelope.optJSONObject("payload")?.toString() ?: msgJson
            }
        }.getOrDefault(msgJson)
        mainHandler.post {
            webView.evaluateJavascript(
                "window.__vibeDispatchMessage && window.__vibeDispatchMessage('$extId', ${JSONObject.quote(payload)});",
                null
            )
        }
    }

    override fun executeScriptInTab(tabId: Long, code: String) {
        val tab = tabs.firstOrNull { it.id == tabId } ?: currentTab
        tab?.webView?.let { webView ->
            mainHandler.post {
                webView.evaluateJavascript(code, null)
            }
        }
    }

    override fun queryTabs(): String {
        val arr = JSONArray()
        tabs.forEach { tab ->
            arr.put(
                JSONObject()
                    .put("id", tab.id)
                    .put("title", tab.title)
                    .put("url", tab.url)
                    .put("active", tab.id == currentTabId)
                    .put("incognito", tab.isPrivate)
            )
        }
        return arr.toString()
    }

    override fun createTab(propsJson: String): String {
        val props = runCatching { JSONObject(propsJson) }.getOrNull()
        val url = props?.optString("url")?.takeIf { it.isNotBlank() }
        val tab = createTab(isPrivate = false, url = url)
        return JSONObject().put("id", tab.id).put("url", tab.url).toString()
    }

    private fun isOnWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)
    }

    private fun mobileUserAgent(): String =
        WebSettings.getDefaultUserAgent(context)
            .replace("; wv", "")
            .replace("Version/4.0 ", "")

    companion object {
        const val START_PAGE_URL = "about:vibechrome-start"

        val EMBEDDED_BANNER_JS = """
            (function() {
              if (window.__vibeAntiBanner) return;
              window.__vibeAntiBanner = true;
              var rx = /(navigateur\s+int\u00e9gr\u00e9|navigateur\s+de\s+l'application|in[-\s]?app\s+browser|embedded\s+browser|open\s+in\s+the?\s*app|open\s+in\s+browser|ouvr(ez|ir)\s+dans\s+l'application|ouvr(ez|ir)\s+dans\s+le\s+navigateur|t\u00e9l\u00e9chargez\s+l'application|get\s+the\s+app|use\s+the\s+app)/i;
              var keyRx = /(smartbanner|smart[-_]?banner|app[-_]?banner|open[-_]?app|in[-_]?app|deeplink|deep[-_]?link|mobile[-_]?banner|install[-_]?banner|pwa[-_]?banner)/i;
              function scan() {
                try {
                  var byKey = document.querySelectorAll('[class],[id]');
                  for (var i = 0; i < byKey.length; i++) {
                    var el = byKey[i];
                    var key = (el.getAttribute('class') || '') + ' ' + (el.getAttribute('id') || '');
                    if (keyRx.test(key)) {
                      var s = getComputedStyle(el);
                      if (s.position === 'fixed' || s.position === 'sticky' || el.offsetHeight > 0) {
                        el.style.setProperty('display', 'none', 'important');
                      }
                    }
                  }
                  var nodes = document.querySelectorAll('div,section,aside,header,a,button,span,p');
                  for (var j = 0; j < nodes.length; j++) {
                    var n = nodes[j];
                    if (n.childElementCount > 3) continue;
                    var t = (n.textContent || '').trim();
                    if (t.length > 0 && t.length < 220 && rx.test(t)) {
                      n.style.setProperty('display', 'none', 'important');
                    }
                  }
                } catch (e) {}
              }
              scan();
              [400, 1200, 3000, 6000, 10000].forEach(function(d) { setTimeout(scan, d); });
            })();
        """.trimIndent()
        const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
    }
}
