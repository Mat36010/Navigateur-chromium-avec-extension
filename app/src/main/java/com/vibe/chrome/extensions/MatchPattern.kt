package com.vibe.chrome.extensions

data class MatchPattern(val scheme: String, val hostPattern: String, val pathPattern: String) {

    fun matches(url: String): Boolean {
        val trimmed = url.trim()
        val isHttp = trimmed.startsWith("http://")
        val isHttps = trimmed.startsWith("https://")
        val schemeOk = when (scheme) {
            ANY_SCHEME, WILDCARD_SCHEME -> isHttp || isHttps
            else -> trimmed.startsWith("$scheme://")
        }
        if (!schemeOk) return false

        val withoutScheme = trimmed.substringAfter("://")
        val host = withoutScheme.substringBefore('/')
        val path = "/" + withoutScheme.substringAfter('/', "")
        return hostMatches(host) && pathMatches(path)
    }

    private fun hostMatches(host: String): Boolean {
        val pattern = hostPattern
        if (pattern == "*") return true
        if (pattern.startsWith("*.")) {
            val suffix = pattern.removePrefix("*")
            return host.endsWith(suffix) || host == suffix.removePrefix(".")
        }
        return host.equals(pattern, ignoreCase = true)
    }

    private fun pathMatches(path: String): Boolean {
        return globToRegex(pathPattern).matches(path)
    }

    companion object {
        const val ANY_SCHEME = "<all_urls>"
        const val WILDCARD_SCHEME = "*"

        fun parse(pattern: String): MatchPattern? {
            val trimmed = pattern.trim()
            if (trimmed.isEmpty()) return null
            if (trimmed == ANY_SCHEME) {
                return MatchPattern("*", "*", "/*")
            }
            val schemeSeparator = trimmed.indexOf("://")
            if (schemeSeparator <= 0) return null
            val scheme = trimmed.substring(0, schemeSeparator)
            if (scheme != "*" && scheme != "http" && scheme != "https" && scheme != "file" && scheme != "ftp") return null
            val rest = trimmed.substring(schemeSeparator + 3)
            val slashIndex = rest.indexOf('/')
            val host = if (slashIndex >= 0) rest.substring(0, slashIndex) else rest
            val path = if (slashIndex >= 0) rest.substring(slashIndex) else "/*"
            return MatchPattern(scheme, host.ifBlank { "*" }, path.ifBlank { "/*" })
        }

        fun globToRegex(glob: String): Regex {
            val builder = StringBuilder("^")
            glob.forEach { char ->
                when (char) {
                    '*' -> builder.append(".*")
                    '?' -> builder.append('.')
                    '.', '(', ')', '[', ']', '{', '}', '+', '^', '$', '|', '\\' -> {
                        builder.append('\\').append(char)
                    }
                    else -> builder.append(char)
                }
            }
            builder.append('$')
            return Regex(builder.toString())
        }
    }
}
