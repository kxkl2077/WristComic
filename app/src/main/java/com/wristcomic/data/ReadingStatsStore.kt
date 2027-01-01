package com.wristcomic.data

import android.content.Context
import java.time.LocalDate

data class ReadingStats(
    val totalPagesRead: Int = 0,
    val todayPagesRead: Int = 0,
    val totalReadMinutes: Int = 0,
    val completedChapters: Int = 0
)

class ReadingStatsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("reading_stats", Context.MODE_PRIVATE)

    fun load(): ReadingStats {
        val todayKey = LocalDate.now().toString()
        val savedDate = prefs.getString(KEY_TODAY_DATE, "")
        val todayPages = if (savedDate == todayKey) prefs.getInt(KEY_TODAY_PAGES, 0) else 0
        return ReadingStats(
            totalPagesRead = prefs.getInt(KEY_TOTAL_PAGES, 0),
            todayPagesRead = todayPages,
            totalReadMinutes = prefs.getInt(KEY_TOTAL_MINUTES, 0),
            completedChapters = prefs.getInt(KEY_COMPLETED_CHAPTERS, 0)
        )
    }

    fun recordPageTurn(delta: Int = 1): ReadingStats {
        if (delta <= 0) return load()
        val todayKey = LocalDate.now().toString()
        val savedDate = prefs.getString(KEY_TODAY_DATE, "")
        val prevToday = if (savedDate == todayKey) prefs.getInt(KEY_TODAY_PAGES, 0) else 0
        val nextTotal = prefs.getInt(KEY_TOTAL_PAGES, 0) + delta
        val nextToday = prevToday + delta
        prefs.edit()
            .putString(KEY_TODAY_DATE, todayKey)
            .putInt(KEY_TODAY_PAGES, nextToday)
            .putInt(KEY_TOTAL_PAGES, nextTotal)
            .apply()
        return load()
    }

    fun recordReadMinutes(minutes: Int): ReadingStats {
        if (minutes <= 0) return load()
        val next = prefs.getInt(KEY_TOTAL_MINUTES, 0) + minutes
        prefs.edit().putInt(KEY_TOTAL_MINUTES, next).apply()
        return load()
    }

    fun recordChapterCompleted(chapterKey: String): ReadingStats {
        val doneSet = prefs.getStringSet(KEY_DONE_SET, emptySet()).orEmpty().toMutableSet()
        if (doneSet.add(chapterKey)) {
            if (doneSet.size > 500) {
                // Keep bounded while preserving total counter
                val trimmed = doneSet.drop(doneSet.size - 400).toSet()
                doneSet.clear()
                doneSet.addAll(trimmed)
            }
            val nextCount = prefs.getInt(KEY_COMPLETED_CHAPTERS, 0) + 1
            prefs.edit()
                .putStringSet(KEY_DONE_SET, doneSet)
                .putInt(KEY_COMPLETED_CHAPTERS, nextCount)
                .apply()
        }
        return load()
    }

    private companion object {
        const val KEY_TOTAL_PAGES = "total_pages"
        const val KEY_TODAY_PAGES = "today_pages"
        const val KEY_TODAY_DATE = "today_date"
        const val KEY_TOTAL_MINUTES = "total_minutes"
        const val KEY_COMPLETED_CHAPTERS = "completed_chapters"
        const val KEY_DONE_SET = "completed_chapter_keys"
    }
}
