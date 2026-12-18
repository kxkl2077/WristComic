package com.wristcomic.data

import android.graphics.Bitmap

enum class ComicKind { DEMO, ARCHIVE, FOLDER, SERIES, ONLINE }

data class ComicChapter(
    val id: String,
    val title: String,
    val kind: ComicKind,
    val location: String,
    val pageCount: Int,
    val sortOrder: Int = Int.MAX_VALUE
)

data class Comic(
    val id: String,
    val title: String,
    val kind: ComicKind,
    val location: String,
    val pageCount: Int,
    val chapters: List<ComicChapter> = emptyList(),
    val albumId: String? = null
) {
    val isMultiChapter: Boolean
        get() = chapters.size > 1

    val chapterCount: Int
        get() = chapters.size.coerceAtLeast(1)
}

data class ComicEntry(
    val comic: Comic,
    val cover: Bitmap?,
    val lastPage: Int,
    val lastOpenedAt: Long,
    val lastChapterId: String? = null,
    val lastChapterTitle: String? = null,
    val lastChapterPageCount: Int = comic.pageCount
) {
    val progress: Float
        get() = if (lastChapterPageCount <= 0) {
            0f
        } else {
            ((lastPage + 1).toFloat() / lastChapterPageCount.toFloat()).coerceIn(0f, 1f)
        }

    val hasStarted: Boolean
        get() = lastOpenedAt > 0L
}
