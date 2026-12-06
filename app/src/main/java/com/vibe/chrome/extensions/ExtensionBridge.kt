package com.vibe.chrome.extensions

import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.vibe.chrome.diagnostics.DiagnosticCategory
import com.vibe.chrome.diagnostics.DiagnosticLevel
import com.vibe.chrome.diagnostics.DiagnosticRepository
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object ExtensionStorage {

    fun storageFile(extensionDirectory: String): File = File(extensionDirectory, "__storage.json")

    @Synchronized
    fun get(extensionDirectory: String, keys: Any?): JSONObject {
        val all = readAll(extensionDirectory)
        val result = JSONObject()
        when (keys) {
            null -> return JSONObject(all.toString())
            is String -> {
                if (all.has(keys)) result.put(keys, all.opt(keys))
            }
            is JSONArray -> {
                for (i in 0 until keys.length()) {
                    val key = keys.optString(i)
                    if (all.has(key)) result.put(key, all.opt(key))
                }
            }
            is JSONObject -> {
                keys.keys().forEach { key ->
                    result.put(key, if (all.has(key)) all.opt(key) else keys.opt(key))
                }
            }
        }
        return result
    }

    @Synchronized
    fun set(extensionDirectory: String, items: JSONObject) {
        val all = readAll(extensionDirectory)
        items.keys().forEach { key -> all.put(key, items.opt(key)) }
        writeAll(extensionDirectory, all)
    }

    @Synchronized
    fun remove(extensionDirectory: String, keys: JSONArray) {
        val all = readAll(extensionDirectory)
        for (i in 0 until keys.length()) {
            all.remove(keys.optString(i))
        }
        writeAll(extensionDirectory, all)
    }

    @Synchronized
    fun clear(extensionDirectory: String) {
        storageFile(extensionDirectory).delete()
    }

    private fun readAll(extensionDirectory: String): JSONObject {
        val file = storageFile(extensionDirectory)
        if (!file.isFile) return JSONObject()
        return try {
            JSONObject(file.readText())
        } catch (error: Exception) {
            JSONObject()
        }
    }

    private fun writeAll(extensionDirectory: String, all: JSONObject) {
        try {
            storageFile(extensionDirectory).writeText(all.toString())
        } catch (error: Exception) {
            DiagnosticRepository.log("ext", "Écriture storage échouée: ${error.message}")
        }
    }
}

class ExtensionTabInfo(val tabId: Int, val url: String, val title: String)

class ExtensionHostInterface(
    private val ownerWebView: WebView,
    private val router: ExtensionRouter,
    private val extensionLookup: (String) -> InstalledExtension?
) {

    @JavascriptInterface
    fun callHost(method: String, extensionId: String, callId: String, argsJson: String?) {
        val extension = extensionLookup(extensionId)
        if (extension == null) {
            DiagnosticRepository.log(
                DiagnosticCategory.EXTENSION,
                DiagnosticLevel.WARN,
                "Bridge: extension inconnue: $extensionId"
            )
            respond(callId, null)
            return
        }
        val args: Any? = try {
            if (argsJson.isNullOrBlank()) null else JSONObject(argsJson)
        } catch (error: Exception) {
            argsJson
        }
        try {
            when (method) {
                "storageGet" -> respond(callId, ExtensionStorage.get(extension.directory, args))
                "storageSet" -> {
                    val items = when (args) {
                        is JSONObject -> args
                        else -> JSONObject()
                    }
                    ExtensionStorage.set(extension.directory, items)
                    respond(callId, JSONObject())
                }
                "storageRemove" -> {
                    val keys = when (args) {
                        is JSONObject -> keysOf(args)
                        else -> JSONArray()
                    }
                    ExtensionStorage.remove(extension.directory, keys)
                    respond(callId, JSONObject())
                }
                "storageClear" -> {
                    ExtensionStorage.clear(extension.directory)
                    respond(callId, JSONObject())
                }
                "runtimeSendMessage" -> {
                    val message = (args as? JSONObject)?.opt("message") ?: JSONObject()
                    router.sendRuntimeMessage(extensionId, ownerWebView, message.toString(), callId)
                }
                "tabsQuery" -> {
                    val tab = router.currentTab()
                    val array = JSONArray()
                    if (tab != null) {
                        array.put(JSONObject().put("id", tab.tabId).put("url", tab.url).put("title", tab.title))
                    }
                    respond(callId, array)
                }
                "tabsSendMessage" -> {
                    val obj = args as? JSONObject
                    val message = obj?.opt("message") ?: JSONObject()
                    router.sendToActiveTab(extensionId, ownerWebView, message.toString(), callId)
                }
                "tabMessageResponse" -> {
                    val obj = args as? JSONObject
                    val originalCallId = obj?.optString("callId", "") ?: ""
                    val payload = obj?.opt("result")?.toString() ?: "null"
                    router.deliverResponse(originalCallId, payload)
                }
                else -> respond(callId, null)
            }
        } catch (error: Exception) {
            DiagnosticRepository.log(
                DiagnosticCategory.EXTENSION,
                DiagnosticLevel.ERROR,
                "Bridge $method($extensionId): ${error.message}"
            )
            respond(callId, null)
        }
    }

    @JavascriptInterface
    fun getURL(extensionId: String, path: String): String {
        val extension = extensionLookup(extensionId) ?: return ""
        val clean = path.trimStart('/')
        val resolved = File(extension.directory, clean).canonicalFile
        val root = File(extension.directory).canonicalFile
        if (!resolved.path.startsWith(root.path)) return ""
        return "file://${resolved.path}"
    }

    @JavascriptInterface
    fun getManifest(extensionId: String): String =
        extensionLookup(extensionId)?.manifestRaw ?: "{}"

    @JavascriptInterface
    fun readFile(extensionId: String, path: String): String {
        val extension = extensionLookup(extensionId) ?: return ""
        val clean = path.trimStart('/')
        val resolved = File(extension.directory, clean).canonicalFile
        val root = File(extension.directory).canonicalFile
        if (!resolved.path.startsWith(root.path) || !resolved.isFile) return ""
        return resolved.readText()
    }

    private fun keysOf(obj: JSONObject): JSONArray {
        val array = JSONArray()
        obj.keys().forEach { key -> array.put(key) }
        return array
    }

    private fun respond(callId: String, value: Any?) {
        val payload = when (value) {
            null -> "null"
            is String -> value
            else -> value.toString()
        }
        val quoted = JSONArray().put(payload).toString().trimStart('[').trimEnd(']')
        runOnOwner("window.__vibeHostDeliver('$callId', $quoted);")
    }

    private fun runOnOwner(script: String) {
        ownerWebView.post {
            try {
                ownerWebView.evaluateJavascript(script, null)
            } catch (error: Exception) {
                DiagnosticRepository.log("bridge", "Réponse perdue: ${error.message}")
            }
        }
    }
}

class ExtensionRouter(
    private val currentTabProvider: () -> Pair<WebView, ExtensionTabInfo>?
) {

    private val pendingResponses = java.util.concurrent.ConcurrentHashMap<String, WebView>()

    fun currentTab(): ExtensionTabInfo? = currentTabProvider()?.second

    fun sendRuntimeMessage(senderExtensionId: String, senderWebView: WebView, payloadJson: String, callId: String) {
        val target = currentTabProvider()
        if (target == null) {
            deliverTo(senderWebView, callId, "null")
            return
        }
        dispatchAndRespond(target.first, senderExtensionId, payloadJson, callId, senderWebView)
    }

    fun sendToActiveTab(senderExtensionId: String, senderWebView: WebView, payloadJson: String, callId: String) {
        val target = currentTabProvider()
        if (target == null) {
            deliverTo(senderWebView, callId, "null")
            return
        }
        dispatchAndRespond(target.first, senderExtensionId, payloadJson, callId, senderWebView)
    }

    fun deliverResponse(callId: String, payloadJson: String) {
        val sender = pendingResponses.remove(callId) ?: return
        deliverTo(sender, callId, payloadJson)
    }

    private fun dispatchAndRespond(
        targetWebView: WebView,
        senderExtensionId: String,
        payloadJson: String,
        callId: String,
        senderWebView: WebView
    ) {
        pendingResponses[callId] = senderWebView
        val script = "window.__vibeOnMessageDispatch(${JSONObject.quote(payloadJson)}, ${JSONObject.quote(senderExtensionId)})" +
            ".then(function(r){ var out = (r === undefined) ? null : r; " +
            "window.VibeHost.callHost('$senderExtensionId', 'tabMessageResponse', '$callId', " +
            "JSON.stringify({callId: '$callId', result: out})); });"
        targetWebView.post {
            try {
                targetWebView.evaluateJavascript(script, null)
            } catch (error: Exception) {
                pendingResponses.remove(callId)
                deliverTo(senderWebView, callId, "null")
            }
        }
        DiagnosticRepository.log("bridge", "Message $senderExtensionId -> onglet actif")
    }

    private fun deliverTo(webView: WebView, callId: String, payloadJson: String) {
        webView.post {
            try {
                webView.evaluateJavascript("window.__vibeHostDeliver('$callId', ${JSONObject.quote(payloadJson)});", null)
            } catch (error: Exception) {
                DiagnosticRepository.log("bridge", "Réponse non délivrée: ${error.message}")
            }
        }
    }
}

object BridgeJs {

    fun source(extensionId: String): String {
        val extJson = JSONObject.quote(extensionId)
        return """
            |(function(){
            |  if (window.__vibeBridgeInstalled) { return; }
            |  window.__vibeBridgeInstalled = true;
            |  var EXT_ID = $extJson;
            |  var cbSeq = 0;
            |  var cbs = {};
            |  window.__vibeHostDeliver = function(callId, resultJson){
            |    var cb = cbs[callId];
            |    if (!cb) { return; }
            |    delete cbs[callId];
            |    var value = null;
            |    try { value = (resultJson && resultJson !== 'null') ? JSON.parse(resultJson) : null; } catch(e) { value = null; }
            |    try { cb(value); } catch(e) {}
            |  };
            |  function callHost(method, args, cb){
            |    var callId = 'c' + (++cbSeq);
            |    if (cb) { cbs[callId] = cb; }
            |    var payload = null;
            |    if (args !== undefined) { payload = JSON.stringify(args); }
            |    try { window.VibeHost.callHost(EXT_ID, method, callId, payload); }
            |    catch(e) { if (cb) { var f = cb; setTimeout(function(){ f(null); }, 0); } }
            |  }
            |  var listeners = [];
            |  window.__vibeOnMessageDispatch = function(payloadJson, senderExtId){
            |    var msg = null;
            |    try { msg = JSON.parse(payloadJson); } catch(e) { return Promise.resolve(undefined); }
            |    var sender = { id: senderExtId };
            |    var promises = listeners.map(function(l){
            |      return new Promise(function(resolve){
            |        var settled = false;
            |        try {
            |          var r = l(msg, sender, function(resp){ settled = true; resolve(resp); });
            |          if (r && typeof r.then === 'function') { r.then(resolve); }
            |          else if (!settled) { setTimeout(function(){ resolve(undefined); }, 0); }
            |        } catch(e) { resolve(undefined); }
            |      });
            |    });
            |    return Promise.all(promises).then(function(arr){
            |      for (var i = 0; i < arr.length; i++) { if (arr[i] !== undefined) { return arr[i]; } }
            |      return undefined;
            |    });
            |  };
            |  var runtime = {
            |    id: EXT_ID,
            |    getURL: function(path){ return window.VibeHost.getURL(EXT_ID, path || ''); },
            |    getManifest: function(){ try { return JSON.parse(window.VibeHost.getManifest(EXT_ID)); } catch(e) { return {}; } },
            |    sendMessage: function(msg, cb){ callHost('runtimeSendMessage', {message: msg}, cb); },
            |    onMessage: { addListener: function(fn){ listeners.push(fn); } }
            |  };
            |  var storageLocal = {
            |    get: function(keys, cb){ callHost('storageGet', keys === undefined ? null : keys, cb); },
            |    set: function(items, cb){ callHost('storageSet', items, cb); },
            |    remove: function(keys, cb){ callHost('storageRemove', keys, cb); },
            |    clear: function(cb){ callHost('storageClear', null, cb); }
            |  };
            |  var tabs = {
            |    query: function(info, cb){ callHost('tabsQuery', info, cb); },
            |    sendMessage: function(tabId, msg, cb){ callHost('tabsSendMessage', {tabId: tabId, message: msg}, cb); }
            |  };
            |  window.chrome = window.chrome || {};
            |  window.chrome.storage = window.chrome.storage || {};
            |  window.chrome.storage.local = storageLocal;
            |  window.chrome.runtime = runtime;
            |  window.chrome.tabs = tabs;
            |  function promisify(fn){
            |    return function(){
            |      var args = Array.prototype.slice.call(arguments);
            |      return new Promise(function(resolve){ fn.apply(null, args.concat([resolve])); });
            |    };
            |  }
            |  window.browser = window.browser || {};
            |  window.browser.storage = window.browser.storage || {};
            |  window.browser.storage.local = {
            |    get: promisify(storageLocal.get),
            |    set: promisify(storageLocal.set),
            |    remove: promisify(storageLocal.remove),
            |    clear: promisify(storageLocal.clear)
            |  };
            |  window.browser.runtime = {
            |    id: EXT_ID,
            |    getURL: runtime.getURL,
            |    getManifest: runtime.getManifest,
            |    sendMessage: function(msg){ return new Promise(function(resolve){ callHost('runtimeSendMessage', {message: msg}, resolve); }); },
            |    onMessage: runtime.onMessage
            |  };
            |  window.browser.tabs = {
            |    query: promisify(tabs.query),
            |    sendMessage: function(tabId, msg){ return new Promise(function(resolve){ callHost('tabsSendMessage', {tabId: tabId, message: msg}, resolve); }); }
            |  };
            |})();
        """.trimMargin()
    }
}
