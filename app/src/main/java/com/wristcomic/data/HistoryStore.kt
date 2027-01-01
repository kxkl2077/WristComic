package com.wristcomic.data

import android.content.Context
import androidx.wear.tiles.TileService
import com.wristcomic.tile.WristComicTileService
import org.json.JSONArray
import org.json.JSONObject

data class HistoryEntry(
    val key: String,
    val isOnline: Boolean,
    val comicId: String,
    val title: String,
    val chapterId: String = "",
    val chapterTitle: String = "",
    val page: Int = 0,
    val pageCount: Int = 0,
    val coverUrl: String = "",
    val timestamp: Long = System.currentTimeMillis()
) {
    val progress: Float
        get() = if (pageCount <= 0) 0f else ((page + 1).toFloat() / pageCount.toFloat()).coerceIn(0f, 1f)
}

class HistoryStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext
        .getSharedPreferences("reading_history", Context.MODE_PRIVATE)

    @Synchronized
    fun load(): List<HistoryEntry> {
        val raw = prefs.getString(KEY_ITEMS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            val result = ArrayList<HistoryEntry>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val key = obj.optString("key")
                val comicId = obj.optString("comicId")
                val title = obj.optString("title")
                if (key.isBlank() || comicId.isBlank() || title.isBlank()) continue
                result += HistoryEntry(
                    key = key,
                    isOnline = obj.optBoolean("isOnline", false),
                    comicId = comicId,
                    title = title,
                    chapterId = obj.optString("chapterId"),
                    chapterTitle = obj.optString("chapterTitle"),
                    page = obj.optInt("page", 0).coerceAtLeast(0),
                    pageCount = obj.optInt("pageCount", 0).coerceAtLeast(0),
                    coverUrl = obj.optString("coverUrl"),
                    timestamp = obj.optLong("timestamp", 0L)
                )
            }
            result.sortedByDescending { it.timestamp }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun record(entry: HistoryEntry): List<HistoryEntry> {
        val current = load().filterNot { it.key == entry.key }
        val updated = (listOf(entry) + current).take(MAX_ITEMS)
        save(updated)
        return updated
    }

    @Synchronized
    fun remove(key: String): List<HistoryEntry> {
        val updated = load().filterNot { it.key == key }
        save(updated)
        return updated
    }

    @Synchronized
    fun clearAll(): List<HistoryEntry> {
        prefs.edit().remove(KEY_ITEMS).apply()
        return emptyList()
    }

    private fun save(items: List<HistoryEntry>) {
        val array = JSONArray()
        for (item in items) {
            array.put(
                JSONObject()
                    .put("key", item.key)
                    .put("isOnline", item.isOnline)
                    .put("comicId", item.comicId)
                    .put("title", item.title)
                    .put("chapterId", item.chapterId)
                    .put("chapterTitle", item.chapterTitle)
                    .put("page", item.page)
                    .put("pageCount", item.pageCount)
                    .put("coverUrl", item.coverUrl)
                    .put("timestamp", item.timestamp)
            )
        }
        prefs.edit().putString(KEY_ITEMS, array.toString()).apply()
        runCatching {
            TileService.getUpdater(appContext).requestUpdate(WristComicTileService::class.java)
        }
    }

    private companion object {
        const val KEY_ITEMS = "items_v1"
        const val MAX_ITEMS = 50
    }
}
