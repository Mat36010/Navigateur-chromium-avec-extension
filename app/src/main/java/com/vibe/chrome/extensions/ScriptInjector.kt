package com.vibe.chrome.extensions

import com.vibe.chrome.diagnostics.DiagnosticCategory
import com.vibe.chrome.diagnostics.DiagnosticLevel
import com.vibe.chrome.diagnostics.DiagnosticRepository
import java.io.File

data class InjectionPlan(
    val extensionId: String,
    val jsFiles: List<String>,
    val cssFiles: List<String>
)

class ScriptInjector {

    fun planForUrl(url: String, extensions: List<InstalledExtension>): List<InjectionPlan> {
        val plans = mutableListOf<InjectionPlan>()
        extensions.filter { it.enabled }.forEach { extension ->
            val js = mutableListOf<String>()
            val css = mutableListOf<String>()
            extension.contentScripts.forEach { rule ->
                if (ruleMatches(rule, url)) {
                    js += rule.jsFiles
                    css += rule.cssFiles
                }
            }
            if (js.isNotEmpty() || css.isNotEmpty()) {
                plans += InjectionPlan(extension.id, js, css)
            }
        }
        return plans
    }

    fun inject(webView: android.webkit.WebView, url: String, extensions: List<InstalledExtension>) {
        val plans = planForUrl(url, extensions)
        plans.forEach { plan ->
            val extension = extensions.first { it.id == plan.extensionId }
            plan.cssFiles.forEach { cssPath ->
                val file = File(extension.directory, cssPath.trimStart('/'))
                if (file.isFile) {
                    val css = file.readText()
                        .replace("\\", "\\\\")
                        .replace("`", "\\`")
                        .replace("$", "\\$")
                    evaluate(webView, extension.id, cssScript(css), cssPath)
                }
            }
            plan.jsFiles.forEach { jsPath ->
                val file = File(extension.directory, jsPath.trimStart('/'))
                if (file.isFile) {
                    evaluate(webView, extension.id, file.readText(), jsPath)
                    DiagnosticRepository.log(
                        DiagnosticCategory.EXTENSION,
                        DiagnosticLevel.INFO,
                        "Injecté $jsPath (${extension.id})"
                    )
                } else {
                    DiagnosticRepository.log(
                        DiagnosticCategory.EXTENSION,
                        DiagnosticLevel.WARN,
                        "Fichier absent: $jsPath (${extension.id})"
                    )
                }
            }
        }
    }

    private fun ruleMatches(rule: ContentScriptRule, url: String): Boolean {
        if (rule.matches.isEmpty()) return false
        val included = rule.matches.any { pattern ->
            MatchPattern.parse(pattern)?.matches(url) == true
        }
        if (!included) return false
        val excluded = rule.excludeMatches.any { pattern ->
            MatchPattern.parse(pattern)?.matches(url) == true
        }
        return !excluded
    }

    private fun cssScript(css: String): String =
        "(function(){try{var s=document.createElement('style');s.setAttribute('data-vibe-ext','1');s.textContent=`$css`;document.head.appendChild(s);}catch(e){}})();"

    private fun evaluate(webView: android.webkit.WebView, extensionId: String, script: String, source: String) {
        try {
            webView.evaluateJavascript(wrapScript(extensionId, script), null)
        } catch (error: Exception) {
            DiagnosticRepository.log(
                DiagnosticCategory.EXTENSION,
                DiagnosticLevel.ERROR,
                "Erreur injection $source ($extensionId): ${error.message}"
            )
        }
    }

    private fun wrapScript(extensionId: String, script: String): String =
        "(function(){try{ $script }catch(e){ if(window.console){console.warn('[vibe-ext:$extensionId]', e.message);} }})();"
}
