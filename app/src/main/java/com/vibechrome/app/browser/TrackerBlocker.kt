package com.vibechrome.app.browser

import android.net.Uri

class TrackerBlocker {

    val engineName: String
        get() = if (NativeTrackerFilter.available) {
            runCatching { NativeTrackerFilter.nativeVersion() }.getOrDefault("rust")
        } else {
            "kotlin"
        }

    private val blockedHosts = setOf(
        "doubleclick.net", "googlesyndication.com", "google-analytics.com",
        "googletagmanager.com", "googletagservices.com", "googleadservices.com",
        "adnxs.com", "adsystem.com", "amazon-adsystem.com", "taboola.com",
        "outbrain.com", "criteo.com", "criteo.net", "scorecardresearch.com",
        "quantserve.com", "quantcount.com", "pubmatic.com", "rubiconproject.com",
        "openx.net", "moatads.com", "adsrvr.org", "casalemedia.com",
        "smartadserver.com", "zedo.com", "adcolony.com", "applovin.com",
        "chartboost.com", "inmobi.com", "mopub.com", "unityads.unity3d.com",
        "hotjar.com", "mixpanel.com", "segment.io", "segment.com",
        "amplitude.com", "fullstory.com", "mouseflow.com", "crazyegg.com",
        "optimizely.com", "crashlytics.com", "exelator.com", "krxd.net",
        "demdex.net", "omtrdc.com", "everesttech.net", "yieldmo.com",
        "sharethrough.com", "teads.tv", "spotxchange.com", "tremorhub.com",
        "bidswitch.net", "districtm.io", "indexww.com", "lijit.com"
    )

    private val suspiciousPrefixes = listOf("ads.", "ads2.", "ads3.", "tracker.", "analytics.", "tracking.")

    fun shouldBlock(url: String, extraPatterns: List<String> = emptyList()): Boolean {
        val host = Uri.parse(url).host?.lowercase() ?: return false
        if (NativeTrackerFilter.available) {
            return runCatching {
                NativeTrackerFilter.shouldBlock(
                    url,
                    host,
                    extraPatterns.filter { it.isNotBlank() }.joinToString("\n")
                )
            }.getOrDefault(false)
        }
        return kotlinShouldBlock(url, host, extraPatterns)
    }

    private fun kotlinShouldBlock(
        url: String,
        host: String,
        extraPatterns: List<String>
    ): Boolean {
        blockedHosts.forEach { blocked ->
            if (host == blocked || host.endsWith(".$blocked")) return true
        }
        suspiciousPrefixes.forEach { prefix ->
            if (host.startsWith(prefix)) return true
        }
        extraPatterns.forEach { pattern ->
            if (pattern.isNotBlank() && url.contains(pattern, ignoreCase = true)) return true
        }
        return false
    }
}
