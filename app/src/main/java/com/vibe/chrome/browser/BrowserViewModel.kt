package com.vibe.chrome.browser

import android.app.Application
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vibe.chrome.diagnostics.DiagnosticCategory
import com.vibe.chrome.diagnostics.DiagnosticLevel
import com.vibe.chrome.diagnostics.DiagnosticRepository
import com.vibe.chrome.downloads.DownloadsManager
import com.vibe.chrome.extensions.BridgeJs
import com.vibe.chrome.extensions.ExtensionEngine
import com.vibe.chrome.extensions.ExtensionHostInterface
import com.vibe.chrome.extensions.ExtensionRouter
import com.vibe.chrome.extensions.ExtensionTabInfo
import com.vibe.chrome.extensions.ScriptInjector
import com.vibe.chrome.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

data class Tab(
    val id: Int,
    val incognito: Boolean,
    val url: String,
    val title: String,
    val createdAt: Long = System.currentTimeMillis()
)

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    val settings = SettingsRepository(application)
    val engine = ExtensionEngine(application)
    val downloads = DownloadsManager(File(application.filesDir, "Downloads"))
    val injector = ScriptInjector()

    private val tabCounter = AtomicInteger(1)
    private val webViews = ConcurrentHashMap<Int, WebView>()

    private val _tabs = MutableStateFlow<List<Tab>>(emptyList())
    val tabs: StateFlow<List<Tab>> = _tabs

    private val _activeTabId = MutableStateFlow<Int>(0)
    val activeTabId: StateFlow<Int> = _activeTabId

    private val _loadingStates = MutableStateFlow<Map<Int, Boolean>>(emptyMap())
    val loadingStates: StateFlow<Map<Int, Boolean>> = _loadingStates

    val router: ExtensionRouter = ExtensionRouter {
        val id = _activeTabId.value
        val webView = webViews[id]
        val tab = _tabs.value.firstOrNull { it.id == id }
        if (webView != null && tab != null) {
            Pair(webView, ExtensionTabInfo(tab.id, tab.url, tab.title))
        } else {
            null
        }
    }

    init {
        viewModelScope.launch { engine.loadInstalled() }
        viewModelScope.launch(Dispatchers.Main) {
            newTab(incognito = false)
        }
        DiagnosticRepository.log("browser", "VibeChrome initialisé")
    }

    fun activeTab(): Tab? = _tabs.value.firstOrNull { it.id == _activeTabId.value }

    fun webViewFor(tabId: Int): WebView? = webViews[tabId]

    fun setActiveTab(tabId: Int) {
        _activeTabId.value = tabId
        DiagnosticRepository.log("browser", "Onglet actif #$tabId")
    }

    fun newTab(incognito: Boolean, startUrl: String? = null) {
        val id = tabCounter.getAndIncrement()
        val url = startUrl ?: if (incognito) "about:blank" else settings.homepage
        _tabs.value = _tabs.value + Tab(id, incognito, url, if (incognito) "Onglet privé" else "Nouvel onglet")
        _activeTabId.value = id
        DiagnosticRepository.log("browser", "Nouvel onglet #$id${if (incognito) " (privé)" else ""}")
    }

    fun closeTab(tabId: Int) {
        webViews.remove(tabId)?.destroyCompat()
        val remaining = _tabs.value.filterNot { it.id == tabId }
        _tabs.value = remaining
        if (_activeTabId.value == tabId) {
            _activeTabId.value = remaining.lastOrNull()?.id ?: 0
        }
        if (remaining.isEmpty()) {
            newTab(incognito = false)
        }
        DiagnosticRepository.log("browser", "Onglet #$tabId fermé")
    }

    fun navigate(tabId: Int, rawInput: String) {
        val url = settings.urlForQuery(rawInput)
        updateTab(tabId) { it.copy(url = url) }
        viewModelScope.launch(Dispatchers.Main) {
            webViews[tabId]?.loadUrl(url)
        }
    }

    fun reload(tabId: Int) {
        viewModelScope.launch(Dispatchers.Main) { webViews[tabId]?.reload() }
    }

    fun stop(tabId: Int) {
        viewModelScope.launch(Dispatchers.Main) { webViews[tabId]?.stopLoading() }
    }

    fun goBack(tabId: Int): Boolean {
        val webView = webViews[tabId] ?: return false
        return if (webView.canGoBack()) {
            webView.goBack()
            true
        } else {
            false
        }
    }

    fun goForward(tabId: Int): Boolean {
        val webView = webViews[tabId] ?: return false
        return if (webView.canGoForward()) {
            webView.goForward()
            true
        } else {
            false
        }
    }

    fun goHome(tabId: Int) {
        navigate(tabId, settings.homepage)
    }

    fun applySettingsToActive() {
        val id = _activeTabId.value
        val webView = webViews[id] ?: return
        configureSettings(webView)
    }

    fun clearIncognitoData(tabId: Int) {
        val webView = webViews[tabId] ?: return
        webView.apply {
            clearCache(true)
            clearFormData()
            clearHistory()
            clearSslPreferences()
        }
        CookieManager.getInstance().removeSessionCookies(null)
        android.webkit.WebStorage.getInstance().deleteAllData()
    }

    fun updateTab(tabId: Int, transform: (Tab) -> Tab) {
        _tabs.value = _tabs.value.map { if (it.id == tabId) transform(it) else it }
    }

    fun setLoading(tabId: Int, loading: Boolean) {
        _loadingStates.value = _loadingStates.value + (tabId to loading)
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun obtainWebView(tabId: Int, incognito: Boolean): WebView {
        webViews[tabId]?.let { return it }
        val context = getApplication<Application>()
        val webView = WebView(context)
        configureSettings(webView)
        webView.setBackgroundColor(android.graphics.Color.TRANSPARENT)

        webView.webViewClient = object : WebViewClient() {

            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): android.webkit.WebResourceResponse? {
                if (settings.blockImages && request.url.toString().isImageUrl()) {
                    DiagnosticRepository.log(
                        DiagnosticCategory.NETWORK,
                        DiagnosticLevel.WARN,
                        "Bloqué (image): ${request.url}"
                    )
                    return android.webkit.WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
                }
                return null
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: android.webkit.WebResourceError
            ) {
                super.onReceivedError(view, request, error)
                if (request.isForMainFrame) {
                    DiagnosticRepository.log(
                        DiagnosticCategory.WEBVIEW,
                        DiagnosticLevel.ERROR,
                        "Erreur de chargement: ${error.description} (${request.url})"
                    )
                }
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: android.webkit.WebResourceResponse
            ) {
                super.onReceivedHttpError(view, request, errorResponse)
                if (request.isForMainFrame) {
                    DiagnosticRepository.log(
                        DiagnosticCategory.WEBVIEW,
                        DiagnosticLevel.WARN,
                        "HTTP ${errorResponse.statusCode}: ${request.url}"
                    )
                }
            }

            override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                DiagnosticRepository.log(
                    DiagnosticCategory.WEBVIEW,
                    DiagnosticLevel.ERROR,
                    "Rendu interrompu (didCrash=${detail.didCrash()}) — onglet #$tabId recréé au prochain affichage"
                )
                webViews.remove(tabId)?.destroyCompat()
                return true
            }

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                setLoading(tabId, true)
                updateTab(tabId) { it.copy(url = url) }
                DiagnosticRepository.log("browser", "Chargement: $url")
                if (settings.extensionsEnabled && !incognito) {
                    engine.activeExtensions().forEach { extension ->
                        view.evaluateJavascript(BridgeJs.source(extension.id), null)
                    }
                }
            }

            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                setLoading(tabId, false)
                updateTab(tabId) { it.copy(url = url, title = view.title ?: it.title) }
                if (settings.extensionsEnabled && !incognito) {
                    try {
                        injector.inject(view, url, engine.extensions.value)
                    } catch (error: Exception) {
                        DiagnosticRepository.log("inject", "Échec injection: ${error.message}")
                    }
                }
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                updateTab(tabId) { it.copy(url = url) }
                if (!isReload) {
                    DiagnosticRepository.log(DiagnosticCategory.WEBVIEW, DiagnosticLevel.INFO, "Navigation: $url")
                }
            }
        }

        webView.setDownloadListener(DownloadListener { url, _, contentDisposition, mimeType, _ ->
            val name = android.webkit.URLUtil.guessFileName(url, contentDisposition, mimeType)
            downloads.startDownload(url, name)
        })

        webView.addJavascriptInterface(
            ExtensionHostInterface(
                ownerWebView = webView,
                router = router,
                extensionLookup = { id -> engine.extensions.value.firstOrNull { it.id == id } }
            ),
            "VibeHost"
        )

        webViews[tabId] = webView
        webView.loadUrl(activeTab()?.url ?: settings.homepage)
        DiagnosticRepository.log("browser", "WebView #$tabId créé (privé=$incognito)")
        return webView
    }

    private fun configureSettings(webView: WebView) {
        webView.settings.apply {
            javaScriptEnabled = settings.javascriptEnabled
            domStorageEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            supportZoom()
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            allowFileAccess = true
            userAgentString = if (settings.desktopMode) {
                val desktopUa = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
                DiagnosticRepository.log(DiagnosticCategory.WEBVIEW, DiagnosticLevel.INFO, "User-Agent: mode bureau")
                desktopUa
            } else {
                userAgentString.replace("; wv", "")
            }
            blockNetworkImage = settings.blockImages
        }
    }

    private fun String.isImageUrl(): Boolean {
        val lower = lowercase()
        return lower.substringBefore('?').let { path ->
            path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".jpeg") ||
                path.endsWith(".gif") || path.endsWith(".webp") || path.endsWith(".svg")
        }
    }

    private fun WebView.destroyCompat() {
        try {
            stopLoading()
            loadUrl("about:blank")
            clearHistory()
            (parent as? android.view.ViewGroup)?.removeView(this)
            destroy()
        } catch (error: Exception) {
            DiagnosticRepository.log("browser", "Destruction WebView: ${error.message}")
        }
    }

    fun handleExternalLink(uri: Uri): Boolean {
        DiagnosticRepository.log("browser", "Lien externe non géré: $uri")
        return false
    }
}
