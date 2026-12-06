package com.vibechrome.app.extensions

import android.net.Uri

object UrlPatternMatcher {

    fun matches(url: String, pattern: String): Boolean {
        if (pattern == "<all_urls>") return true
        val schemeSep = pattern.indexOf("://")
        if (schemeSep <= 0) return false
        val scheme = pattern.substring(0, schemeSep)
        val rest = pattern.substring(schemeSep + 3)
        val slash = rest.indexOf('/')
        val hostPattern = if (slash >= 0) rest.substring(0, slash) else rest
        val pathPattern = if (slash >= 0) rest.substring(slash) else "/*"

        val uri = Uri.parse(url)
        val urlScheme = uri.scheme ?: return false
        if (scheme != "*" && scheme != urlScheme) return false
        if (scheme == "*" && urlScheme != "http" && urlScheme != "https") return false

        if (!hostMatches(uri.host ?: "", hostPattern)) return false

        val path = uri.path ?: "/"
        return wildcardToRegex(pathPattern).matches(path)
    }

    fun matchesAny(url: String, patterns: List<String>): Boolean =
        patterns.any { matches(url, it) }

    private fun hostMatches(host: String, hostPattern: String): Boolean {
        if (hostPattern == "*") return true
        if (hostPattern.startsWith("*.")) {
            val base = hostPattern.substring(2)
            return host == base || host.endsWith(".$base")
        }
        return host == hostPattern
    }

    private fun wildcardToRegex(pattern: String): Regex {
        val sb = StringBuilder()
        pattern.forEach { c ->
            when (c) {
                '*' -> sb.append(".*")
                '.' -> sb.append("\\.")
                else -> sb.append(c)
            }
        }
        return Regex(sb.toString())
    }
}
