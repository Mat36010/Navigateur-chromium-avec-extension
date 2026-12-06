package com.vibe.chrome.extensions

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtensionPopupSheet(
    extension: InstalledExtension,
    pagePath: String,
    pageTitle: String,
    router: ExtensionRouter,
    onDismiss: () -> Unit
) {
    val lookup = remember(extension.id) {
        { id: String -> if (id == extension.id) extension else null }
    }
    val pageUrl = remember(extension.id, pagePath) {
        "file://" + pagePath.trimStart('/')
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                ExtensionIcon(extension, size = 28)
                Text(
                    "$pageTitle — ${extension.name}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = true
                        settings.loadWithOverviewMode = true
                        addJavascriptInterface(
                            ExtensionHostInterface(
                                ownerWebView = this,
                                router = router,
                                extensionLookup = lookup
                            ),
                            "VibeHost"
                        )
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                view.evaluateJavascript(BridgeJs.source(extension.id), null)
                            }
                        }
                        loadUrl(pageUrl)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
            )
            Text(
                "Bridge chrome.* / browser.* actif pour ${extension.id}",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
    }
}
