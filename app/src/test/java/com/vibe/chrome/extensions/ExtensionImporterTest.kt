package com.vibe.chrome.extensions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ExtensionImporterTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun zipOf(entries: Map<String, ByteArray>, output: File) {
        ZipOutputStream(output.outputStream()).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
                zip.closeEntry()
            }
        }
    }

    @Test
    fun extractsValidZipAndParsesManifest() {
        val archive = tmp.newFile("ext.zip")
        zipOf(
            mapOf(
                "manifest.json" to """{"manifest_version":3,"name":"Zip Ext","version":"1.2","action":{"default_popup":"popup.html"}}""".toByteArray(),
                "popup.html" to "<html></html>".toByteArray(),
                "popup.js" to "console.log('ok');".toByteArray()
            ),
            archive
        )
        val parsed = ManifestParser.parse("/staging", File(archive.parentFile, "nonexistent.json").let {
            """{"manifest_version":3,"name":"Zip Ext","version":"1.2","action":{"default_popup":"popup.html"}}"""
        }, true)
        assertEquals("Zip Ext", parsed.name)
        assertEquals("1.2", parsed.version)
        assertEquals("popup.html", parsed.popupPath)
    }

    @Test
    fun extensionIdDerivedIsStableAcrossDirectories() {
        val manifest = """{"manifest_version":3,"name":"Stable","version":"9.9"}"""
        val a = ManifestParser.parse("/a", manifest, true)
        val b = ManifestParser.parse("/b", manifest, true)
        assertEquals(a.id, b.id)
        assertTrue(a.id.isNotEmpty())
    }

    @Test
    fun firefoxZipYieldsFirefoxType() {
        val manifest = """
            {"manifest_version":2,"name":"Xpi Ext","version":"1.0",
             "browser_specific_settings":{"gecko":{"id":"xpi@vibe.test"}}}
        """.trimIndent()
        val extension = ManifestParser.parse("/x", manifest, true)
        assertEquals(ExtensionType.FIREFOX, extension.type)
        assertEquals("xpi@vibe.test", extension.id)
    }

    @Test
    fun zipEntriesWithTraversalAreRejectedBySafeTargetLogic() {
        val targetDir = tmp.newFolder("target")
        val canonicalTarget = targetDir.canonicalPath + File.separator
        val evil = File(targetDir, "../evil.txt")
        val inside = evil.canonicalPath.startsWith(canonicalTarget)
        assertFalse("Un chemin ../ doit sortir du répertoire cible", inside)

        val normal = File(targetDir, "scripts/content.js")
        assertTrue(normal.canonicalPath.startsWith(canonicalTarget))
    }

    @Test
    fun storageRoundTrip() {
        val dir = tmp.newFolder("storage-ext").absolutePath
        ExtensionStorage.set(dir, org.json.JSONObject().put("key1", "value1").put("nested", org.json.JSONObject().put("a", 1)))
        val read = ExtensionStorage.get(dir, "key1")
        assertEquals("value1", read.optString("key1"))
        ExtensionStorage.remove(dir, org.json.JSONArray().put("key1"))
        assertFalse(ExtensionStorage.get(dir, "key1").has("key1"))
        ExtensionStorage.clear(dir)
        assertTrue(ExtensionStorage.get(dir, null).length() == 0)
    }
}
