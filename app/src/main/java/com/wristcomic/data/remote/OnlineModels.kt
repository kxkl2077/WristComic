package com.wristcomic.data.remote

data class OnlineSearchItem(
    val id: String,
    val name: String,
    val author: String,
    val coverUrl: String
)

data class OnlineSearchResult(
    val items: List<OnlineSearchItem>,
    val total: Int,
    val page: Int
)

data class OnlineChapterGroup(
    val pathWord: String,
    val name: String,
    val count: Int
)

data class OnlineChapter(
    val chapterId: String,
    val name: String,
    val sort: Int,
    val groupPathWord: String = "default",
    val pageCount: Int = 0
)

data class OnlineAlbum(
    val id: String,
    val name: String,
    val author: String,
    val status: String,
    val brief: String,
    val tags: List<String>,
    val groups: List<OnlineChapterGroup>,
    val activeGroup: String,
    val chapters: List<OnlineChapter>,
    val coverUrl: String
)

data class OnlineImage(
    val url: String,
    val filename: String
)

data class OnlineChapterDetail(
    val chapterId: String,
    val name: String,
    val images: List<OnlineImage>
)

/** 下载任务在 UI 上的状态。 */
data class DownloadTask(
    val key: String,
    val albumId: String,
    val albumName: String,
    val chapterId: String,
    val chapterName: String,
    val sort: Int = 0,
    val totalPages: Int = 0,
    val donePages: Int = 0,
    val state: DownloadState = DownloadState.QUEUED,
    val message: String? = null,
    val folderPath: String? = null
) {
    val progress: Float
        get() = if (totalPages <= 0) 0f else donePages.toFloat() / totalPages.toFloat()
}

enum class DownloadState { QUEUED, RUNNING, DONE, FAILED }
