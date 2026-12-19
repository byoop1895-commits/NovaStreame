package com.novastream.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class Store(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("novastream", Context.MODE_PRIVATE)

    fun favorites(): List<Media> = read("fav") { Media.fromJson(it) }
    fun saveFavorites(list: List<Media>) = write("fav", list.map { it.toJson() })

    fun history(): List<Watch> = read("history") { Watch.fromJson(it) }
    fun saveHistory(list: List<Watch>) = write("history", list.map { it.toJson() })

    private fun <T> read(key: String, parse: (JSONObject) -> T): List<T> = try {
        val arr = JSONArray(prefs.getString(key, "[]"))
        List(arr.length()) { parse(arr.getJSONObject(it)) }
    } catch (e: Exception) {
        emptyList()
    }

    private fun write(key: String, items: List<JSONObject>) {
        prefs.edit().putString(key, JSONArray(items).toString()).apply()
    }
}
