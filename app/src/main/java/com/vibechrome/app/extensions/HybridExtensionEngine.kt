package com.vibechrome.app.extensions

import android.content.Context
import android.net.Uri
import com.vibechrome.app.diagnostics.DiagnosticCategory
import com.vibechrome.app.diagnostics.DiagnosticLevel
import com.vibechrome.app.diagnostics.DiagnosticLogger
import com.vibechrome.app.extensions.model.ContentScriptDef
import com.vibechrome.app.extensions.model.ExtensionFormat
import com.vibechrome.app.extensions.model.InstalledExtension
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipFile

class HybridExtensionEngine(private val context: Context) {

    val storage = ExtensionStorageRepository(context)
    val bridge: ExtensionBridge by lazy { ExtensionBridge(this, tabsBridge) }

    var tabsBridge: TabsBridge = object : TabsBridge {
        override fun queryTabs(): String = "[]"
        override fun createTab(propsJson: String): String = "null"
        override fun sendMessageToTab(tabId: Long, msgJson: String, extId: String) {}
        override fun executeScriptInTab(tabId: Long, code: String) {}
    }

    private val _extensions = MutableStateFlow<List<InstalledExtension>>(emptyList())
    val extensions: StateFlow<List<InstalledExtension>> = _extensions

    private val enabledFlagPrefs: android.content.SharedPreferences =
        context.getSharedPreferences("ext_enabled_flags", Context.MODE_PRIVATE)

    private val messageQueues = HashMap<String, MutableList<String>>()

    val extensionsRoot: File
        get() = File(context.filesDir, "extensions")

    init {
        reload()
    }

    fun reload() {
        val list = mutableListOf<InstalledExtension>()
        val root = extensionsRoot
        if (root.isDirectory) {
            root.listFiles { f -> f.isDirectory }?.forEach { dir ->
                val manifestFile = File(dir, "manifest.json")
                if (manifestFile.isFile) {
                    runCatching { parseManifest(dir, manifestFile.readText()) }
                        .onSuccess { list += it }
                        .onFailure { e ->
                            DiagnosticLogger.log(
                                DiagnosticCategory.EXTENSIONS,
                                DiagnosticLevel.ERROR,
                                "manifest.json illisible (${dir.name}) : ${e.message}"
                            )
                        }
                }
            }
        }
        _extensions.value = list
        if (list.isNotEmpty()) {
            DiagnosticLogger.log(
                DiagnosticCategory.EXTENSIONS,
                DiagnosticLevel.INFO,
                "${list.size} extension(s) chargée(s), ${list.count { it.enabled }} active(s)"
            )
        }
    }

    private fun isEnabled(id: String): Boolean = enabledFlagPrefs.getBoolean(id, true)

    fun setEnabled(id: String, enabled: Boolean) {
        enabledFlagPrefs.edit().putBoolean(id, enabled).apply()
        DiagnosticLogger.log(
            DiagnosticCategory.EXTENSIONS,
            DiagnosticLevel.INFO,
            "Extension $id ${if (enabled) "activée" else "désactivée"}"
        )
        reload()
    }

    fun get(id: String): InstalledExtension? = _extensions.value.firstOrNull { it.id == id }

    fun activeExtensions(): List<InstalledExtension> = _extensions.value.filter { it.enabled }

    fun manifestJson(extId: String): String =
        get(extId)?.manifestJson ?: "{}"

    fun runtimeGetURL(extId: String, path: String): String {
        val ext = get(extId) ?: return "about:blank"
        val clean = path.removePrefix("/")
        return Uri.fromFile(File(ext.dir, clean)).toString()
    }

    fun readExtensionFile(extId: String, path: String): String? {
        val ext = get(extId) ?: return null
        val file = File(ext.dir, path.removePrefix("/"))
        if (!file.isFile) return null
        return runCatching { file.readText() }.getOrNull()
    }

    fun popupFile(extId: String): File? {
        val ext = get(extId) ?: return null
        val popup = ext.popupPath ?: return null
        val f = File(ext.dir, popup)
        return if (f.isFile) f else null
    }

    suspend fun installFromUri(uri: Uri): Result<InstalledExtension> = withContext(Dispatchers.IO) {
        runCatching {
            val tempZip = File(context.cacheDir, "import_${System.currentTimeMillis()}.zip")
            context.contentResolver.openInputStream(uri)?.use { input ->
                tempZip.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Impossible de lire le fichier sélectionné")

            val tempDir = File(context.cacheDir, "extract_${System.currentTimeMillis()}")
            unzip(tempZip, tempDir)
            tempZip.delete()

            val manifestFile = findManifest(tempDir)
                ?: error("manifest.json introuvable dans l'archive")
            val manifestText = manifestFile.readText()
            val manifestRoot = manifestFile.parentFile ?: tempDir

            val installed = parseManifest(manifestRoot, manifestText)
            val target = File(extensionsRoot, installed.id)
            if (target.exists()) target.deleteRecursively()
            target.parentFile?.mkdirs()
            manifestRoot.copyRecursively(target, overwrite = true)
            tempDir.deleteRecursively()
            reload()
            DiagnosticLogger.log(
                DiagnosticCategory.EXTENSIONS,
                DiagnosticLevel.INFO,
                "Extension installée depuis l'archive : ${installed.name} (${installed.format})"
            )
            get(installed.id) ?: installed
        }.onFailure { e ->
            DiagnosticLogger.log(
                DiagnosticCategory.EXTENSIONS,
                DiagnosticLevel.ERROR,
                "Échec d'installation (archive) : ${e.message}"
            )
        }
    }

    suspend fun installFromDirectoryUri(treeUri: Uri): Result<InstalledExtension> = withContext(Dispatchers.IO) {
        runCatching {
            val rootDocId = android.provider.DocumentsContract.getTreeDocumentId(treeUri)
            val rootDocUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            val tempDir = File(context.cacheDir, "extract_${System.currentTimeMillis()}")
            tempDir.mkdirs()
            copyDocumentTree(rootDocUri, tempDir)

            val manifestFile = findManifest(tempDir)
                ?: error("manifest.json introuvable dans le dossier")
            val manifestText = manifestFile.readText()
            val manifestRoot = manifestFile.parentFile ?: tempDir

            val installed = parseManifest(manifestRoot, manifestText)
            val target = File(extensionsRoot, installed.id)
            if (target.exists()) target.deleteRecursively()
            target.parentFile?.mkdirs()
            manifestRoot.copyRecursively(target, overwrite = true)
            tempDir.deleteRecursively()
            reload()
            DiagnosticLogger.log(
                DiagnosticCategory.EXTENSIONS,
                DiagnosticLevel.INFO,
                "Extension installée depuis le dossier : ${installed.name} (${installed.format})"
            )
            get(installed.id) ?: installed
        }.onFailure { e ->
            DiagnosticLogger.log(
                DiagnosticCategory.EXTENSIONS,
                DiagnosticLevel.ERROR,
                "Échec d'installation (dossier) : ${e.message}"
            )
        }
    }

    private fun copyDocumentTree(parentUri: Uri, targetDir: File) {
        val resolver = context.contentResolver
        val childrenUri = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(
            parentUri,
            android.provider.DocumentsContract.getDocumentId(parentUri)
        )
        val cursor = resolver.query(childrenUri, null, null, null, null) ?: return
        cursor.use { c ->
            while (c.moveToNext()) {
                val docId = c.getString(c.getColumnIndexOrThrow(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID))
                val name = c.getString(c.getColumnIndexOrThrow(android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME))
                val mime = c.getString(c.getColumnIndexOrThrow(android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE))
                val childUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(parentUri, docId)
                val safeName = name.replace(Regex("[/\\\\\"<>|:*?\u0000-\u001f]"), "_").ifBlank { "file" }
                if (mime == android.provider.DocumentsContract.Document.MIME_TYPE_DIR) {
                    val sub = File(targetDir, safeName)
                    sub.mkdirs()
                    copyDocumentTree(childUri, sub)
                } else {
                    val outFile = File(targetDir, safeName)
                    runCatching {
                        resolver.openInputStream(childUri)?.use { input ->
                            outFile.outputStream().use { output -> input.copyTo(output) }
                        }
                    }
                }
            }
        }
    }

    suspend fun installBundledExtensions() = withContext(Dispatchers.IO) {
        runCatching {
            val assetRoot = "extensions"
            context.assets.list(assetRoot)?.forEach { folder ->
                val target = File(extensionsRoot, folder)
                val manifestFile = File(target, "manifest.json")
                if (!manifestFile.isFile) {
                    target.deleteRecursively()
                    copyAssetDir("$assetRoot/$folder", target)
                    return@forEach
                }
                val declared = runCatching {
                    val json = JSONObject(manifestFile.readText())
                    val files = mutableListOf<String>()
                    json.optJSONArray("content_scripts")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            val cs = arr.optJSONObject(i) ?: continue
                            listOf("js", "css").forEach { key ->
                                cs.optJSONArray(key)?.let { a ->
                                    for (j in 0 until a.length()) files.add(a.optString(j))
                                }
                            }
                        }
                    }
                    files
                }.getOrDefault(emptyList<String>())
                if (declared.any { !File(target, it.removePrefix("/")).isFile }) {
                    target.deleteRecursively()
                    copyAssetDir("$assetRoot/$folder", target)
                    DiagnosticLogger.log(
                        DiagnosticCategory.EXTENSIONS,
                        DiagnosticLevel.INFO,
                        "Extension pré-packagée réparée : $folder"
                    )
                }
            }
            reload()
        }
    }

    fun delete(extId: String) {
        val name = get(extId)?.name ?: extId
        File(extensionsRoot, extId).deleteRecursively()
        storage.clear(extId)
        enabledFlagPrefs.edit().remove(extId).apply()
        DiagnosticLogger.log(
            DiagnosticCategory.EXTENSIONS,
            DiagnosticLevel.INFO,
            "Extension supprimée : $name"
        )
        reload()
    }

    private fun copyAssetDir(assetPath: String, target: File) {
        target.mkdirs()
        val children = context.assets.list(assetPath) ?: return
        if (children.isEmpty()) {
            context.assets.open(assetPath).use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            return
        }
        children.forEach { child ->
            copyAssetDir("$assetPath/$child", File(target, child))
        }
    }

    private fun unzip(zipFile: File, targetDir: File) {
        targetDir.mkdirs()
        val canonicalTarget = targetDir.canonicalPath + File.separator
        ZipFile(zipFile).use { zip ->
            zip.entries().asSequence().forEach { entry ->
                val out = File(targetDir, entry.name)
                if (!out.canonicalPath.startsWith(canonicalTarget) && out.canonicalPath != targetDir.canonicalPath) {
                    return@forEach
                }
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input ->
                        out.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }
        }
    }

    private fun findManifest(dir: File): File? {
        val direct = File(dir, "manifest.json")
        if (direct.isFile) return direct
        val subDirs = dir.listFiles { f -> f.isDirectory } ?: return null
        if (subDirs.size == 1) {
            val nested = File(subDirs[0], "manifest.json")
            if (nested.isFile) return nested
        }
        return null
    }

    private fun parseManifest(dir: File, manifestText: String): InstalledExtension {
        val json = JSONObject(manifestText)
        val manifestVersion = json.optInt("manifest_version", 2)
        val format = detectFormat(json)
        val name = json.optString("name", "Extension")
        val version = json.optString("version", "1.0")
        val description = json.optString("description", "")

        val id = when (format) {
            ExtensionFormat.FIREFOX -> {
                val gecko = json.optJSONObject("browser_specific_settings")
                    ?.optJSONObject("gecko")
                    ?: json.optJSONObject("applications")?.optJSONObject("gecko")
                (gecko?.optString("id")?.takeIf { it.isNotBlank() }
                    ?: sanitizeId("$name@$version"))
            }
            ExtensionFormat.CHROME -> sanitizeId("$name-$version")
        }

        val actionPopup = when (manifestVersion) {
            3 -> json.optJSONObject("action")?.optString("default_popup")
            else -> json.optJSONObject("browser_action")?.optString("default_popup")
                ?: json.optJSONObject("page_action")?.optString("default_popup")
        }?.takeIf { it.isNotBlank() }

        val optionsPath = (
            json.optJSONObject("options_ui")?.optString("page")
                ?: json.optString("options_page")
            )?.takeIf { it.isNotBlank() }

        val contentScripts = mutableListOf<ContentScriptDef>()
        json.optJSONArray("content_scripts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val cs = arr.optJSONObject(i) ?: continue
                contentScripts += ContentScriptDef(
                    matches = cs.optJSONArray("matches")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
                    excludeMatches = cs.optJSONArray("exclude_matches")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
                    js = cs.optJSONArray("js")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
                    css = cs.optJSONArray("css")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
                    runAt = cs.optString("run_at", "document_idle")
                )
            }
        }

        val permissions = json.optJSONArray("permissions")?.let { a ->
            (0 until a.length()).map { a.optString(it) }
        } ?: emptyList()

        val hostPermissions = json.optJSONArray("host_permissions")?.let { a ->
            (0 until a.length()).map { a.optString(it) }
        } ?: emptyList()

        val iconPath = resolveIconPath(dir, json.optJSONObject("icons"))

        return InstalledExtension(
            id = id,
            name = name,
            version = version,
            description = description,
            format = format,
            manifestVersion = manifestVersion,
            dir = dir,
            enabled = isEnabled(id),
            popupPath = actionPopup,
            optionsPath = optionsPath,
            contentScripts = contentScripts,
            permissions = permissions,
            hostPermissions = hostPermissions,
            iconPath = iconPath,
            manifestJson = manifestText
        )
    }

    private fun resolveIconPath(dir: File, icons: JSONObject?): String? {
        icons ?: return null
        val candidates = icons.keys().asSequence()
            .mapNotNull { key -> key.toIntOrNull()?.let { it to icons.optString(key) } }
            .filter { it.second.isNotBlank() }
            .sortedByDescending { it.first }
            .map { it.second.removePrefix("/") }
            .toList()
        return candidates.firstOrNull { File(dir, it).isFile } ?: candidates.firstOrNull()
    }

    private fun detectFormat(json: JSONObject): ExtensionFormat {
        val isFirefox = json.has("browser_specific_settings") ||
            json.has("applications") ||
            (json.has("browser_action") && json.optInt("manifest_version", 2) == 2)
        return if (isFirefox) ExtensionFormat.FIREFOX else ExtensionFormat.CHROME
    }

    private fun sanitizeId(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9._@-]+"), "_").take(80)

    fun postMessageToQueue(extId: String, senderContext: String, msgJson: String) {
        synchronized(messageQueues) {
            val queue = messageQueues.getOrPut(extId) { mutableListOf() }
            queue += JSONObject().put("sentFrom", senderContext).put("message", msgJson).toString()
            while (queue.size > 50) queue.removeAt(0)
        }
    }

    fun takeMessages(extId: String): String {
        synchronized(messageQueues) {
            val queue = messageQueues.remove(extId) ?: return "[]"
            val arr = JSONArray()
            queue.forEach { arr.put(JSONObject(it)) }
            return arr.toString()
        }
    }

    fun addWebRequestFilter(extId: String, filterJson: String) {
        val current = storage.getString(extId, "webrequest_filters")
        val arr = current?.let { runCatching { JSONArray(it) }.getOrNull() } ?: JSONArray()
        val filter = runCatching { JSONObject(filterJson) }.getOrNull() ?: return
        arr.put(filter)
        storage.putString(extId, "webrequest_filters", arr.toString())
    }

    fun updateDynamicRules(extId: String, optsJson: String) {
        val opts = runCatching { JSONObject(optsJson) }.getOrNull() ?: return
        val existing = storage.getString(extId, "dnr_rules")
            ?.let { runCatching { JSONArray(it) }.getOrNull() } ?: JSONArray()

        opts.optJSONArray("removeRuleIds")?.let { removeIds ->
            val ids = (0 until removeIds.length()).map { removeIds.optInt(it) }
            val kept = JSONArray()
            for (i in 0 until existing.length()) {
                val rule = existing.optJSONObject(i) ?: continue
                if (rule.optInt("id") !in ids) kept.put(rule)
            }
            while (existing.length() > 0) existing.remove(0)
            for (i in 0 until kept.length()) existing.put(kept.get(i))
        }

        opts.optJSONArray("addRules")?.let { add ->
            for (i in 0 until add.length()) {
                add.optJSONObject(i)?.let { existing.put(it) }
            }
        }
        storage.putString(extId, "dnr_rules", existing.toString())
    }

    fun getDynamicRules(extId: String): String =
        storage.getString(extId, "dnr_rules") ?: "[]"

    fun blockedUrlPatterns(): List<String> {
        val patterns = mutableListOf<String>()
        activeExtensions().forEach { ext ->
            storage.getString(ext.id, "dnr_rules")?.let { rulesText ->
                runCatching {
                    val arr = JSONArray(rulesText)
                    for (i in 0 until arr.length()) {
                        val rule = arr.optJSONObject(i) ?: continue
                        val condition = rule.optJSONObject("condition") ?: continue
                        condition.optString("urlFilter").takeIf { it.isNotBlank() }?.let { patterns += it }
                    }
                }
            }
            storage.getString(ext.id, "webrequest_filters")?.let { filtersText ->
                runCatching {
                    val arr = JSONArray(filtersText)
                    for (i in 0 until arr.length()) {
                        val filter = arr.optJSONObject(i) ?: continue
                        filter.optJSONArray("urls")?.let { urls ->
                            for (j in 0 until urls.length()) {
                                patterns += urls.optString(j).removePrefix("*://").removeSuffix("*")
                            }
                        }
                    }
                }
            }
        }
        return patterns.filter { it.isNotBlank() }
    }
}
