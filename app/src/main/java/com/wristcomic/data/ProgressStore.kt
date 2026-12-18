package com.wristcomic.data

import android.content.Context

class ProgressStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("reading_progress", Context.MODE_PRIVATE)

    fun lastPage(comicId: String): Int = prefs.getInt(pageKey(comicId), 0)

    fun setLastPage(comicId: String, page: Int) {
        prefs.edit().putInt(pageKey(comicId), page.coerceAtLeast(0)).apply()
    }

    fun lastChapterId(comicId: String): String? = prefs.getString(chapterKey(comicId), null)

    fun setLastChapterId(comicId: String, chapterId: String) {
        prefs.edit().putString(chapterKey(comicId), chapterId).apply()
    }

    fun lastOpenedAt(comicId: String): Long = prefs.getLong(openedKey(comicId), 0L)

    fun markOpened(comicId: String) {
        prefs.edit().putLong(openedKey(comicId), System.currentTimeMillis()).apply()
    }

    fun clear(comicId: String, chapterIds: List<String> = emptyList()) {
        val editor = prefs.edit()
            .remove(pageKey(comicId))
            .remove(openedKey(comicId))
            .remove(chapterKey(comicId))
        for (chapterId in chapterIds) {
            editor.remove(pageKey(chapterId))
            editor.remove(openedKey(chapterId))
        }
        editor.apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun pageKey(id: String) = "page:$id"
    private fun openedKey(id: String) = "opened:$id"
    private fun chapterKey(id: String) = "chapter:$id"
}
