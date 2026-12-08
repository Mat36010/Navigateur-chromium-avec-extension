package com.vibechrome.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.vibechrome.app.VibeChromeApp

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VibeChromeApp

    var screen by mutableStateOf(Screen.BROWSER)
        private set

    var popupExtensionId by mutableStateOf<String?>(null)
        private set

    var pdfUrl by mutableStateOf<String?>(null)
        private set

    fun open(target: Screen) {
        screen = target
    }

    fun backToBrowser() {
        screen = Screen.BROWSER
        pdfUrl = null
    }

    fun openExtensionPopup(extId: String) {
        popupExtensionId = extId
    }

    fun closeExtensionPopup() {
        popupExtensionId = null
    }

    fun openUrlInNewTab(url: String) {
        app.tabManager.createTab(isPrivate = false, url = url)
        screen = Screen.BROWSER
    }

    fun openPdf(url: String) {
        pdfUrl = url
        screen = Screen.PDF
    }

    fun clearBrowsingData(history: Boolean, cookies: Boolean, cache: Boolean, since: Long) {
        app.tabManager.clearBrowsingData(history, cookies, cache, since)
    }
}
