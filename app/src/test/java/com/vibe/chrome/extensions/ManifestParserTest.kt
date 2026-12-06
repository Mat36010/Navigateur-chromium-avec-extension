package com.vibe.chrome.extensions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ManifestParserTest {

    @Test
    fun parsesChromeMv3Manifest() {
        val manifest = """
            {
              "manifest_version": 3,
              "name": "Vibe Dark Mode",
              "version": "1.0.0",
              "description": "Test",
              "permissions": ["storage"],
              "action": { "default_popup": "popup.html" },
              "content_scripts": [
                { "matches": ["<all_urls>"], "js": ["content.js"], "css": ["content.css"], "run_at": "document_idle" }
              ]
            }
        """.trimIndent()
        val extension = ManifestParser.parse("/data/ext/dark", manifest, enabled = true)
        assertEquals(ExtensionType.CHROME, extension.type)
        assertEquals(3, extension.manifestVersion)
        assertEquals("Vibe Dark Mode", extension.name)
        assertEquals("1.0.0", extension.version)
        assertEquals("popup.html", extension.popupPath)
        assertEquals(1, extension.contentScripts.size)
        assertEquals(listOf("content.js"), extension.contentScripts[0].jsFiles)
        assertTrue(extension.enabled)
        assertEquals(16, extension.id.length)
        assertTrue(extension.id.all { it in 'a'..'p' })
    }

    @Test
    fun detectsFirefoxGeckoId() {
        val manifest = """
            {
              "manifest_version": 2,
              "name": "Inspector",
              "version": "2.1",
              "browser_specific_settings": {
                "gecko": { "id": "inspector@vibe.test" }
              },
              "browser_action": { "default_popup": "popup.html" },
              "permissions": ["storage", "activeTab"]
            }
        """.trimIndent()
        val extension = ManifestParser.parse("/data/ext/insp", manifest, enabled = false)
        assertEquals(ExtensionType.FIREFOX, extension.type)
        assertEquals("inspector@vibe.test", extension.id)
        assertEquals("popup.html", extension.popupPath)
        assertFalse(extension.enabled)
        assertEquals(listOf("storage", "activeTab"), extension.permissions)
    }

    @Test
    fun detectsFirefoxFromApplicationsGecko() {
        val manifest = """
            {
              "manifest_version": 2,
              "name": "Legacy",
              "version": "0.1",
              "applications": { "gecko": { "id": "legacy@vibe.test" } }
            }
        """.trimIndent()
        val extension = ManifestParser.parse("/x", manifest, true)
        assertEquals(ExtensionType.FIREFOX, extension.type)
        assertEquals("legacy@vibe.test", extension.id)
    }

    @Test
    fun parsesOptionsPageBothStyles() {
        val mv3 = ManifestParser.parse(
            "/x",
            """{"manifest_version":3,"name":"a","version":"1","options_ui":{"page":"options.html"}}""",
            true
        )
        assertNotNull(mv3.optionsPath)
        assertEquals("options.html", mv3.optionsPath)

        val mv2 = ManifestParser.parse(
            "/y",
            """{"manifest_version":2,"name":"b","version":"1","options_page":"opts.html"}""",
            true
        )
        assertEquals("opts.html", mv2.optionsPath)
    }

    @Test
    fun chromeIdIsDeterministic() {
        val manifest = """{"manifest_version":3,"name":"Same","version":"1"}"""
        val first = ManifestParser.parse("/a", manifest, true)
        val second = ManifestParser.parse("/b", manifest, true)
        assertEquals(first.id, second.id)
    }
}
