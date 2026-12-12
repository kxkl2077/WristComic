package com.wristcomic.data

import android.content.Context

class ProgressStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("reading_progress", Context.MODE_PRIVATE)

    fun lastPage(comicId: String): Int = prefs.getInt(pageKey(comicId), 0)

    fun setLastPage(comicId: String, page: Int) {
        prefs.edit().putInt(pageKey(comicId), page.coerceAtLeast(0)).apply()
    }

    fun lastOpenedAt(comicId: String): Long = prefs.getLong(openedKey(comicId), 0L)

    fun markOpened(comicId: String) {
        prefs.edit().putLong(openedKey(comicId), System.currentTimeMillis()).apply()
    }

    fun clear(comicId: String) {
        prefs.edit()
            .remove(pageKey(comicId))
            .remove(openedKey(comicId))
            .apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun pageKey(id: String) = "page:$id"
    private fun openedKey(id: String) = "opened:$id"
}