package com.wristcomic.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class FavoriteComic(
    val albumId: String,
    val name: String,
    val author: String = "",
    val coverUrl: String = "",
    val lastChapterCount: Int = 0,
    val latestChapterName: String = "",
    val hasNewUpdate: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
)

class FavoriteStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("online_favorites", Context.MODE_PRIVATE)

    fun load(): List<FavoriteComic> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val result = ArrayList<FavoriteComic>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("albumId").trim()
                if (id.isBlank()) continue
                result += FavoriteComic(
                    albumId = id,
                    name = obj.optString("name", "未命名"),
                    author = obj.optString("author", ""),
                    coverUrl = obj.optString("coverUrl", ""),
                    lastChapterCount = obj.optInt("lastChapterCount", 0),
                    latestChapterName = obj.optString("latestChapterName", ""),
                    hasNewUpdate = obj.optBoolean("hasNewUpdate", false),
                    addedAt = obj.optLong("addedAt", 0L)
                )
            }
            result.sortedWith(
                compareByDescending<FavoriteComic> { it.hasNewUpdate }
                    .thenByDescending { it.addedAt }
            )
        }.getOrDefault(emptyList())
    }

    fun save(items: List<FavoriteComic>): List<FavoriteComic> {
        val sorted = items.distinctBy { it.albumId }
            .sortedWith(
                compareByDescending<FavoriteComic> { it.hasNewUpdate }
                    .thenByDescending { it.addedAt }
            )
        val arr = JSONArray()
        for (item in sorted) {
            arr.put(
                JSONObject()
                    .put("albumId", item.albumId)
                    .put("name", item.name)
                    .put("author", item.author)
                    .put("coverUrl", item.coverUrl)
                    .put("lastChapterCount", item.lastChapterCount)
                    .put("latestChapterName", item.latestChapterName)
                    .put("hasNewUpdate", item.hasNewUpdate)
                    .put("addedAt", item.addedAt)
            )
        }
        prefs.edit().putString(KEY_ITEMS, arr.toString()).apply()
        return sorted
    }

    private companion object {
        const val KEY_ITEMS = "items_v1"
    }
}
