package com.vibechrome.app.extensions

import android.webkit.JavascriptInterface
import com.vibechrome.app.extensions.model.ContentScriptDef
import com.vibechrome.app.extensions.model.InstalledExtension
import org.json.JSONArray
import org.json.JSONObject

class ExtensionBridge(
    private val engine: HybridExtensionEngine,
    private val tabs: TabsBridge
) {
    @JavascriptInterface
    fun storageGet(extId: String, keysJson: String): String =
        engine.storage.get(extId, keysJson)

    @JavascriptInterface
    fun storageSet(extId: String, itemsJson: String) =
        engine.storage.set(extId, itemsJson)

    @JavascriptInterface
    fun storageRemove(extId: String, keysJson: String) =
        engine.storage.remove(extId, keysJson)

    @JavascriptInterface
    fun storageClear(extId: String) =
        engine.storage.clear(extId)

    @JavascriptInterface
    fun runtimeGetURL(extId: String, path: String): String =
        engine.runtimeGetURL(extId, path)

    @JavascriptInterface
    fun runtimeGetManifest(extId: String): String =
        engine.manifestJson(extId)

    @JavascriptInterface
    fun runtimeSendMessage(extId: String, msgJson: String): String {
        val envelope = runCatching { org.json.JSONObject(msgJson) }.getOrNull() ?: org.json.JSONObject()
        val contextId = envelope.optString("contextId", "unknown")
        val payload = envelope.optJSONObject("payload")?.toString() ?: envelope.toString()
        engine.postMessageToQueue(extId, contextId, payload)
        return "null"
    }

    @JavascriptInterface
    fun takeMessages(extId: String): String =
        engine.takeMessages(extId)

    @JavascriptInterface
    fun tabsQuery(): String = tabs.queryTabs()

    @JavascriptInterface
    fun tabsCreate(propsJson: String): String = tabs.createTab(propsJson)

    @JavascriptInterface
    fun tabsSendMessage(extId: String, tabId: String, msgJson: String): String {
        tabs.sendMessageToTab(tabId.toLongOrNull() ?: -1L, msgJson, extId)
        return "null"
    }

    @JavascriptInterface
    fun tabsExecuteScript(extId: String, tabId: String, file: String): String {
        val code = engine.readExtensionFile(extId, file) ?: return "null"
        tabs.executeScriptInTab(tabId.toLongOrNull() ?: -1L, code)
        return "null"
    }

    @JavascriptInterface
    fun addWebRequestFilter(extId: String, filterJson: String) {
        engine.addWebRequestFilter(extId, filterJson)
    }

    @JavascriptInterface
    fun updateDynamicRules(extId: String, optsJson: String) {
        engine.updateDynamicRules(extId, optsJson)
    }

    @JavascriptInterface
    fun getDynamicRules(extId: String): String = engine.getDynamicRules(extId)

    @JavascriptInterface
    fun readResource(extId: String, path: String): String =
        engine.readExtensionFile(extId, path) ?: ""
}

interface TabsBridge {
    fun queryTabs(): String
    fun createTab(propsJson: String): String
    fun sendMessageToTab(tabId: Long, msgJson: String, extId: String)
    fun executeScriptInTab(tabId: Long, code: String)
}

private fun ContentScriptDef.toMinimized(): JSONObject =
    JSONObject()
        .put("matches", JSONArray(matches))
        .put("js", JSONArray(js))
        .put("css", JSONArray(css))
        .put("run_at", runAt)

fun InstalledExtension.toMinimizedManifest(): JSONObject =
    JSONObject()
        .put("id", id)
        .put("name", name)
        .put("version", version)
        .put("description", description)
        .put("format", format.name)
        .put("manifest_version", manifestVersion)
        .put("enabled", enabled)
        .put("popup", popupPath ?: JSONObject.NULL)
        .put("options", optionsPath ?: JSONObject.NULL)
        .put("permissions", JSONArray(permissions))
        .put("content_scripts", JSONArray(contentScripts.map { it.toMinimized() }))
