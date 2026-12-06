package com.vibe.chrome.extensions

import android.content.Context
import com.vibe.chrome.diagnostics.DiagnosticCategory
import com.vibe.chrome.diagnostics.DiagnosticLevel
import com.vibe.chrome.diagnostics.DiagnosticRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File

class ExtensionEngine(private val context: Context) {

    private val prefs = context.getSharedPreferences("vibe_chrome_extensions", Context.MODE_PRIVATE)
    private val importer = ExtensionImporter(context)

    private val _extensions = MutableStateFlow<List<InstalledExtension>>(emptyList())
    val extensions: StateFlow<List<InstalledExtension>> = _extensions

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError

    fun extensionsRoot(): File = File(context.filesDir, "extensions")

    suspend fun loadInstalled() {
        withContext(Dispatchers.IO) {
            ensureDemoExtensions()
            val root = extensionsRoot()
            val loaded = root.listFiles()?.filter { it.isDirectory }?.mapNotNull { dir ->
                val manifestFile = File(dir, "manifest.json")
                if (!manifestFile.isFile) return@mapNotNull null
                try {
                    ManifestParser.parse(
                        directory = dir.absolutePath,
                        manifestText = manifestFile.readText(),
                        enabled = prefs.getBoolean(dir.name, true)
                    )
                } catch (error: Exception) {
                    DiagnosticRepository.log(
                        DiagnosticCategory.EXTENSION,
                        DiagnosticLevel.ERROR,
                        "Manifest illisible (${dir.name}): ${error.message}"
                    )
                    null
                }
            } ?: emptyList()
            _extensions.value = loaded.sortedBy { it.name.lowercase() }
            DiagnosticRepository.log("ext", "${loaded.size} extension(s) chargée(s)")
        }
    }

    fun importUri(uri: android.net.Uri) {
        when (val result = importer.importFromUri(uri)) {
            is ImportResult.Success -> {
                prefs.edit().putBoolean(result.extension.id, true).apply()
                _extensions.value = _extensions.value.filterNot { it.id == result.extension.id } + result.extension
                _lastError.value = null
                DiagnosticRepository.log("ext", "Installée: ${result.extension.name} (${result.extension.type})")
            }
            is ImportResult.Failure -> {
                _lastError.value = result.reason
                DiagnosticRepository.log("ext", "Import refusé: ${result.reason}")
            }
        }
    }

    fun registerImported(extension: InstalledExtension) {
        prefs.edit().putBoolean(extension.id, true).apply()
        _extensions.value = _extensions.value.filterNot { it.id == extension.id } + extension
        _lastError.value = null
        DiagnosticRepository.log("ext", "Installée (dossier): ${extension.name} (${extension.type})")
    }

    fun setEnabled(id: String, enabled: Boolean) {
        prefs.edit().putBoolean(id, enabled).apply()
        _extensions.value = _extensions.value.map { if (it.id == id) it.copy(enabled = enabled) else it }
        DiagnosticRepository.log("ext", "$id ${if (enabled) "activée" else "désactivée"}")
    }

    fun remove(id: String) {
        val target = _extensions.value.firstOrNull { it.id == id }
        File(context.filesDir, "extensions/$id").deleteRecursively()
        prefs.edit().remove(id).apply()
        _extensions.value = _extensions.value.filterNot { it.id == id }
        DiagnosticRepository.log("ext", "Supprimée: ${target?.name ?: id}")
    }

    fun activeExtensions(): List<InstalledExtension> =
        _extensions.value.filter { it.enabled }

    private fun ensureDemoExtensions() {
        val root = extensionsRoot()
        root.mkdirs()
        listOf(
            "dark-mode-chrome" to "assets/extensions/dark-mode-chrome",
            "page-inspector-firefox" to "assets/extensions/page-inspector-firefox"
        ).forEach { (dirName, assetPath) ->
            val target = File(root, dirName)
            if (File(target, "manifest.json").isFile) return@forEach
            try {
                copyAssetDir(assetPath, target)
                DiagnosticRepository.log("ext", "Extension de démonstration installée: $dirName")
            } catch (error: Exception) {
                DiagnosticRepository.log("ext", "Démo $dirName indisponible: ${error.message}")
            }
        }
    }

    private fun copyAssetDir(assetPath: String, target: File) {
        val assets = context.assets
        val children = assets.list(assetPath) ?: return
        target.mkdirs()
        if (children.isEmpty()) {
            assets.open(assetPath).use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            return
        }
        children.forEach { child ->
            copyAssetDir("$assetPath/$child", File(target, child))
        }
    }
}
