package com.readerv1.app.core.data

import android.content.Context
import org.json.JSONArray

class SearchHistoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getHistory(scope: String): List<String> {
        val raw = prefs.getString("history_$scope", "[]") ?: "[]"
        val arr = JSONArray(raw)
        return List(arr.length()) { arr.getString(it) }
    }

    fun addQuery(scope: String, query: String): List<String> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return getHistory(scope)
        val updated = (listOf(trimmed) + getHistory(scope).filterNot { it.equals(trimmed, ignoreCase = true) })
            .take(MAX_ITEMS)
        save(scope, updated)
        return updated
    }

    fun removeQuery(scope: String, query: String): List<String> {
        val updated = getHistory(scope).filterNot { it == query }
        save(scope, updated)
        return updated
    }

    fun clear(scope: String): List<String> {
        save(scope, emptyList())
        return emptyList()
    }

    private fun save(scope: String, items: List<String>) {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        prefs.edit().putString("history_$scope", arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "readerv1_search_history"
        private const val MAX_ITEMS = 12
    }
}
