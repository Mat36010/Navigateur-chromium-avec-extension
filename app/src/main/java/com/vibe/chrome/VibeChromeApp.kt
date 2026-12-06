package com.vibe.chrome

import android.app.Application
import com.vibe.chrome.diagnostics.DiagnosticBuffer

class VibeChromeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        DiagnosticBuffer.installCrashHandler()
        DiagnosticBuffer.log("app", "VibeChrome ${BuildConfig.VERSION_NAME} démarré")
    }
}
