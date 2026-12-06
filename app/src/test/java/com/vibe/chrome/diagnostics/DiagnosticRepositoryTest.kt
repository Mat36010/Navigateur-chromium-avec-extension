package com.vibe.chrome.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticRepositoryTest {

    private fun reset() {
        DiagnosticRepository.clear()
    }

    @Test
    fun legacyTagsMapToExpectedCategoryAndLevel() {
        reset()
        DiagnosticRepository.log("browser", "Chargement: https://example.com")
        DiagnosticRepository.log("inject", "Injecté content.js (ext-1)")
        DiagnosticRepository.log("bridge", "Bridge storageGet")
        DiagnosticRepository.log("download", "Démarrage: fichier.zip")
        DiagnosticRepository.log("crash", "NullPointerException")
        DiagnosticRepository.log("network", "Bloqué (image): https://x/y.png")

        val events = DiagnosticRepository.snapshot()
        assertEquals(6, events.size)
        assertEquals(DiagnosticCategory.WEBVIEW, events[0].category)
        assertEquals(DiagnosticLevel.INFO, events[0].level)
        assertEquals(DiagnosticCategory.EXTENSION, events[1].category)
        assertEquals(DiagnosticCategory.EXTENSION, events[2].category)
        assertEquals(DiagnosticLevel.WARN, events[2].level)
        assertEquals(DiagnosticCategory.DOWNLOAD, events[3].category)
        assertEquals(DiagnosticCategory.SYSTEM, events[4].category)
        assertEquals(DiagnosticLevel.ERROR, events[4].level)
        assertEquals(DiagnosticCategory.NETWORK, events[5].category)
        assertEquals(DiagnosticLevel.WARN, events[5].level)
    }

    @Test
    fun ringBufferKeepsOnlyLastMaxEvents() {
        reset()
        repeat(DiagnosticRepository.MAX_EVENTS + 120) { index ->
            DiagnosticRepository.log(DiagnosticCategory.SYSTEM, DiagnosticLevel.INFO, "event-$index")
        }
        val events = DiagnosticRepository.snapshot()
        assertEquals(DiagnosticRepository.MAX_EVENTS, events.size)
        assertEquals("event-${DiagnosticRepository.MAX_EVENTS + 119}", events.last().message)
        assertEquals("event-120", events.first().message)
    }

    @Test
    fun filteredByCategoryLevelAndQuery() {
        reset()
        DiagnosticRepository.log(DiagnosticCategory.EXTENSION, DiagnosticLevel.ERROR, "Erreur injection content.js")
        DiagnosticRepository.log(DiagnosticCategory.EXTENSION, DiagnosticLevel.INFO, "Injecté content.js")
        DiagnosticRepository.log(DiagnosticCategory.WEBVIEW, DiagnosticLevel.ERROR, "Erreur de chargement page")
        DiagnosticRepository.log(DiagnosticCategory.DOWNLOAD, DiagnosticLevel.INFO, "Terminé fichier.zip")

        val extensionErrors = DiagnosticRepository.filtered(DiagnosticCategory.EXTENSION, DiagnosticLevel.ERROR, "")
        assertEquals(1, extensionErrors.size)
        assertTrue(extensionErrors[0].message.contains("injection"))

        val allErrors = DiagnosticRepository.filtered(null, DiagnosticLevel.ERROR, "")
        assertEquals(2, allErrors.size)

        val byQuery = DiagnosticRepository.filtered(null, null, "fichier.zip")
        assertEquals(1, byQuery.size)
        assertEquals(DiagnosticCategory.DOWNLOAD, byQuery[0].category)
    }

    @Test
    fun formattedLogsIncludeCategoryLevelAndMessage() {
        reset()
        DiagnosticRepository.log(DiagnosticCategory.WEBVIEW, DiagnosticLevel.WARN, "HTTP 404: url")
        val formatted = DiagnosticRepository.formattedLogs(DiagnosticRepository.snapshot())
        assertTrue(formatted.contains("[WEBVIEW][WARN]"))
        assertTrue(formatted.contains("HTTP 404: url"))
    }

    @Test
    fun clearEmptiesEverything() {
        reset()
        DiagnosticRepository.log(DiagnosticCategory.SYSTEM, DiagnosticLevel.INFO, "à effacer")
        DiagnosticRepository.clear()
        assertEquals(0, DiagnosticRepository.snapshot().size)
    }
}
