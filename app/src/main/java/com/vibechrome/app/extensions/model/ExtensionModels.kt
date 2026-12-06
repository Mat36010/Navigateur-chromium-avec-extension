package com.vibechrome.app.extensions.model

import java.io.File

enum class ExtensionFormat { CHROME, FIREFOX }

data class ContentScriptDef(
    val matches: List<String>,
    val excludeMatches: List<String> = emptyList(),
    val js: List<String>,
    val css: List<String>,
    val runAt: String
)

data class InstalledExtension(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val format: ExtensionFormat,
    val manifestVersion: Int,
    val dir: File,
    val enabled: Boolean,
    val popupPath: String?,
    val optionsPath: String?,
    val contentScripts: List<ContentScriptDef>,
    val permissions: List<String>,
    val hostPermissions: List<String> = emptyList(),
    val iconPath: String? = null,
    val manifestJson: String
)
