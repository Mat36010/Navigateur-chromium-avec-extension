package com.vibe.chrome

import android.app.Application
import com.vibe.chrome.diagnostics.DiagnosticRepository

class VibeChromeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        DiagnosticRepository.installCrashHandler()
        DiagnosticRepository.log("app", "VibeChrome ${BuildConfig.VERSION_NAME} démarré")
    }
}
