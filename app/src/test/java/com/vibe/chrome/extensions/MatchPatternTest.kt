package com.vibe.chrome.extensions

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchPatternTest {

    @Test
    fun allUrlsMatchesHttpAndHttps() {
        val pattern = MatchPattern.parse("<all_urls>")
        assertNotNull(pattern)
        assertTrue(pattern!!.matches("https://example.com/page"))
        assertTrue(pattern.matches("http://sub.example.com/"))
        assertFalse(pattern.matches("file:///etc/passwd"))
    }

    @Test
    fun schemeWildcardHostAndPath() {
        val pattern = MatchPattern.parse("*://*.example.com/*")
        assertTrue(pattern!!.matches("https://www.example.com/index.html"))
        assertTrue(pattern.matches("http://example.com/deep/path?q=1"))
        assertFalse(pattern.matches("https://notexample.com/"))
        assertFalse(pattern.matches("https://example.org/"))
    }

    @Test
    fun specificSchemeIsRespected() {
        val httpsOnly = MatchPattern.parse("https://*.exemple.com/*")
        assertTrue(httpsOnly!!.matches("https://www.exemple.com/a"))
        assertFalse(httpsOnly.matches("http://www.exemple.com/a"))
    }

    @Test
    fun exactHostWithoutWildcard() {
        val pattern = MatchPattern.parse("https://api.mysite.io/v1/*")
        assertTrue(pattern!!.matches("https://api.mysite.io/v1/users"))
        assertFalse(pattern.matches("https://other.mysite.io/v1/users"))
        assertFalse(pattern.matches("https://api.mysite.io/v2/users"))
    }

    @Test
    fun invalidPatternsReturnNull() {
        assertNull(MatchPattern.parse(""))
        assertNull(MatchPattern.parse("notaurl"))
        assertNull(MatchPattern.parse("ftp2://host/*"))
    }

    @Test
    fun contentScriptRuleExclusion() {
        val rule = ContentScriptRule(
            matches = listOf("*://*/*"),
            excludeMatches = listOf("*://*.google.com/*"),
            jsFiles = listOf("content.js"),
            cssFiles = emptyList(),
            runAt = "document_idle"
        )
        val injector = ScriptInjector()
        val extension = InstalledExtension(
            id = "test-ext",
            name = "Test",
            version = "1",
            description = "",
            type = ExtensionType.CHROME,
            manifestVersion = 3,
            directory = "/tmp/test-ext",
            popupPath = null,
            optionsPath = null,
            icons = emptyMap(),
            contentScripts = listOf(rule),
            permissions = emptyList(),
            hostPermissions = emptyList(),
            enabled = true,
            manifestRaw = "{}"
        )
        val plans = injector.planForUrl("https://duckduckgo.com/?q=test", listOf(extension))
        assertTrue(plans.isNotEmpty())
        val blocked = injector.planForUrl("https://www.google.com/search?q=test", listOf(extension))
        assertTrue(blocked.isEmpty())
    }
}
