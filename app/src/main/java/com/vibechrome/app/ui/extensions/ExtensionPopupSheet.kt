package com.vibechrome.app.ui.extensions

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.vibechrome.app.extensions.ChromeBridgeJs
import com.vibechrome.app.extensions.HybridExtensionEngine
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtensionPopupSheet(
    extensionId: String,
    engine: HybridExtensionEngine,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val extension = remember(extensionId) { engine.get(extensionId) }

    if (extension == null) {
        ModalBottomSheet(onDismissRequest = onDismiss) {
            Text(
                text = "Extension introuvable",
                modifier = Modifier.padding(24.dp)
            )
        }
        return
    }

    val popupFile = remember(extensionId) { engine.popupFile(extensionId) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = extension.name,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        if (popupFile != null) {
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp),
                factory = { ctx -> createPopupWebView(ctx, engine, extensionId, popupFile) }
            )
        } else {
            Text(
                text = "Cette extension n'a pas de popup définie.",
                modifier = Modifier.padding(24.dp)
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createPopupWebView(
    context: android.content.Context,
    engine: HybridExtensionEngine,
    extensionId: String,
    popupFile: File
): WebView {
    return WebView(context).apply {
        layoutParams = android.view.ViewGroup.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.MATCH_PARENT
        )
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = true
        settings.loadWithOverviewMode = true
        addJavascriptInterface(engine.bridge, "VibeChromeBridge")
        webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                view.evaluateJavascript(ChromeBridgeJs.build(extensionId), null)
            }

            override fun onPageFinished(view: WebView, url: String) {
                view.evaluateJavascript(ChromeBridgeJs.build(extensionId), null)
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: android.webkit.WebResourceRequest): Boolean {
                if (request.url.scheme == "file") return false
                runCatching {
                    context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, request.url))
                }
                return true
            }
        }
        loadUrl(popupFile.toURI().toString())
    }
}
