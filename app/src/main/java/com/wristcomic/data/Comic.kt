package com.wristcomic.data

import android.graphics.Bitmap

enum class ComicKind { DEMO, ARCHIVE, FOLDER, ONLINE }

data class Comic(
    val id: String,
    val title: String,
    val kind: ComicKind,
    val location: String,
    val pageCount: Int
)

data class ComicEntry(
    val comic: Comic,
    val cover: Bitmap?,
    val lastPage: Int,
    val lastOpenedAt: Long
) {
    val progress: Float
        get() = if (comic.pageCount <= 0) {
            0f
        } else {
            ((lastPage + 1).toFloat() / comic.pageCount.toFloat()).coerceIn(0f, 1f)
        }

    val hasStarted: Boolean
        get() = lastOpenedAt > 0L
}