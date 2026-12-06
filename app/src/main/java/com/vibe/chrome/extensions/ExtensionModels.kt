package com.vibe.chrome.extensions

import org.json.JSONObject

enum class ExtensionType { CHROME, FIREFOX }

data class ContentScriptRule(
    val matches: List<String>,
    val excludeMatches: List<String>,
    val jsFiles: List<String>,
    val cssFiles: List<String>,
    val runAt: String
)

data class InstalledExtension(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val type: ExtensionType,
    val manifestVersion: Int,
    val directory: String,
    val popupPath: String?,
    val optionsPath: String?,
    val icons: Map<String, String>,
    val contentScripts: List<ContentScriptRule>,
    val permissions: List<String>,
    val hostPermissions: List<String>,
    val enabled: Boolean,
    val manifestRaw: String
) {
    fun iconPath(): String? {
        val entry = icons["128"] ?: icons["64"] ?: icons["48"] ?: icons["32"] ?: icons["16"] ?: icons.values.firstOrNull()
        return entry?.let { "$directory/${it.trimStart('/')}" }
    }
}

object ManifestParser {

    fun parse(directory: String, manifestText: String, enabled: Boolean): InstalledExtension {
        val root = JSONObject(manifestText)
        val manifestVersion = root.optInt("manifest_version", 2)

        val geckoId = root.optJSONObject("browser_specific_settings")
            ?.optJSONObject("gecko")?.optString("id")?.takeIf { it.isNotBlank() }
            ?: root.optJSONObject("applications")
                ?.optJSONObject("gecko")?.optString("id")?.takeIf { it.isNotBlank() }
        val type = if (geckoId != null || manifestText.contains("browser_specific_settings")) {
            ExtensionType.FIREFOX
        } else {
            ExtensionType.CHROME
        }

        val action = root.optJSONObject("action")
            ?: root.optJSONObject("browser_action")
            ?: root.optJSONObject("page_action")
        val popupPath = action?.optString("default_popup")?.takeIf { it.isNotBlank() }

        val optionsObj = root.optJSONObject("options_ui")
        val optionsPath = optionsObj?.optString("page")?.takeIf { it.isNotBlank() }
            ?: root.optString("options_page").takeIf { it.isNotBlank() }

        val icons = mutableMapOf<String, String>()
        root.optJSONObject("icons")?.let { iconObj ->
            iconObj.keys().forEach { key -> icons[key] = iconObj.optString(key) }
        }

        val contentScripts = mutableListOf<ContentScriptRule>()
        root.optJSONArray("content_scripts")?.let { array ->
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                contentScripts += ContentScriptRule(
                    matches = stringList(item.optJSONArray("matches")),
                    excludeMatches = stringList(item.optJSONArray("exclude_matches")),
                    jsFiles = stringList(item.optJSONArray("js")),
                    cssFiles = stringList(item.optJSONArray("css")),
                    runAt = item.optString("run_at", "document_idle")
                )
            }
        }

        val id = geckoId ?: deriveChromeId(manifestText, root)

        return InstalledExtension(
            id = id,
            name = root.optString("name", id),
            version = root.optString("version", "0"),
            description = root.optString("description", ""),
            type = type,
            manifestVersion = manifestVersion,
            directory = directory,
            popupPath = popupPath,
            optionsPath = optionsPath,
            icons = icons,
            contentScripts = contentScripts,
            permissions = stringList(root.optJSONArray("permissions")),
            hostPermissions = stringList(root.optJSONArray("host_permissions")),
            enabled = enabled,
            manifestRaw = manifestText
        )
    }

    fun deriveChromeId(manifestText: String, root: JSONObject): String {
        val key = root.optString("key", "")
        val digestInput = if (key.isNotBlank()) key else manifestText
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(digestInput.toByteArray())
        return digest.take(16).joinToString("") { byte ->
            (('a'.code + (byte.toInt() and 0x0F)).toChar()).toString()
        }
    }

    private fun stringList(array: org.json.JSONArray?): List<String> {
        if (array == null) return emptyList()
        val result = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val value = array.optString(i)
            if (value.isNotBlank()) result += value
        }
        return result
    }
}
