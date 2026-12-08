package com.foldmultihub

import android.content.Context
import android.graphics.drawable.Drawable
import org.json.JSONArray
import org.json.JSONObject

data class AppEntry(val label: String, val packageName: String, val icon: Drawable)
data class Workspace(val name: String, val first: String, val second: String)

class AppData(context: Context) {
    private val prefs = context.getSharedPreferences("fold_multihub", Context.MODE_PRIVATE)

    fun favorites(): Set<String> = prefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()
    fun setFavorite(pkg: String, enabled: Boolean) {
        val updated = favorites().toMutableSet()
        if (enabled) updated.add(pkg) else updated.remove(pkg)
        prefs.edit().putStringSet("favorites", updated).apply()
    }
    fun workspaces(): List<Workspace> {
        val raw = prefs.getString("workspaces", "[]") ?: "[]"
        return runCatching {
            val a = JSONArray(raw)
            (0 until a.length()).map {
                val o = a.getJSONObject(it)
                Workspace(o.getString("name"), o.getString("first"), o.getString("second"))
            }
        }.getOrDefault(emptyList())
    }
    fun addWorkspace(w: Workspace) {
        val all = (workspaces() + w).distinctBy { it.name }
        val a = JSONArray()
        all.forEach { a.put(JSONObject().put("name", it.name).put("first", it.first).put("second", it.second)) }
        prefs.edit().putString("workspaces", a.toString()).apply()
    }
    fun removeWorkspace(name: String) {
        val a = JSONArray()
        workspaces().filterNot { it.name == name }.forEach {
            a.put(JSONObject().put("name", it.name).put("first", it.first).put("second", it.second))
        }
        prefs.edit().putString("workspaces", a.toString()).apply()
    }
    fun floatingEnabled(): Boolean = prefs.getBoolean("floating_enabled", false)
    fun setFloatingEnabled(enabled: Boolean) = prefs.edit().putBoolean("floating_enabled", enabled).apply()
    fun theme(): String = prefs.getString("theme", "neon") ?: "neon"
    fun setTheme(value: String) = prefs.edit().putString("theme", value).apply()
}
