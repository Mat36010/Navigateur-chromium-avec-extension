package com.vibechrome.app.browser

object NativeTrackerFilter {

    @Volatile
    var available: Boolean = false
        private set

    init {
        runCatching { System.loadLibrary("trackerfilter") }
            .onSuccess { available = true }
    }

    external fun shouldBlock(url: String, host: String, extraPatterns: String): Boolean

    external fun nativeVersion(): String
}
