package com.vibechrome.app.extensions

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

class ExtensionStorageRepository(private val context: Context) {

    private fun prefs(extId: String): SharedPreferences =
        context.getSharedPreferences("ext_storage_$extId", Context.MODE_PRIVATE)

    fun all(extId: String): JSONObject {
        val obj = JSONObject()
        prefs(extId).all.forEach { (k, v) ->
            when (v) {
                is String -> obj.put(k, v)
                is Boolean -> obj.put(k, v)
                is Int -> obj.put(k, v)
                is Long -> obj.put(k, v)
                is Float -> obj.put(k, v.toDouble())
            }
        }
        return obj
    }

    fun get(extId: String, keysJson: String): String {
        val result = JSONObject()
        val store = all(extId)
        if (keysJson.trim().isEmpty() || keysJson == "null") return store.toString()
        val keys = runCatching { JSONArray(keysJson) }.getOrNull()
        if (keys != null) {
            for (i in 0 until keys.length()) {
                val k = keys.optString(i)
                result.put(k, store.opt(k) ?: JSONObject.NULL)
            }
        } else {
            val o = runCatching { JSONObject(keysJson) }.getOrNull()
            if (o != null) {
                o.keys().forEach { k ->
                    val requested = o.opt(k)
                    result.put(k, store.opt(k) ?: requested ?: JSONObject.NULL)
                }
            } else {
                val k = keysJson.trim().removeSurrounding("\"")
                result.put(k, store.opt(k) ?: JSONObject.NULL)
            }
        }
        return result.toString()
    }

    fun set(extId: String, itemsJson: String) {
        val items = runCatching { JSONObject(itemsJson) }.getOrNull() ?: return
        prefs(extId).edit().apply {
            items.keys().forEach { k ->
                when (val v = items.opt(k)) {
                    is Boolean -> putBoolean(k, v)
                    is Int -> putInt(k, v)
                    is Long -> putLong(k, v)
                    is Double -> putString(k, v.toString())
                    else -> putString(k, v?.toString() ?: "")
                }
            }
        }.apply()
    }

    fun remove(extId: String, keysJson: String) {
        val keys = runCatching { JSONArray(keysJson) }.getOrNull()
        val edit = prefs(extId).edit()
        if (keys != null) {
            for (i in 0 until keys.length()) edit.remove(keys.optString(i))
        } else {
            edit.remove(keysJson.trim().removeSurrounding("\""))
        }
        edit.apply()
    }

    fun clear(extId: String) {
        prefs(extId).edit().clear().apply()
    }

    fun putString(extId: String, key: String, value: String) {
        prefs(extId).edit().putString(key, value).apply()
    }

    fun getString(extId: String, key: String): String? =
        prefs(extId).getString(key, null)
}
