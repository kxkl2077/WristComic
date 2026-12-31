package com.wristcomic.data.remote

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

/**
 * 把在线章节并发下载到本地漫画目录。
 * 按「作品目录 / 章节目录」分层存放，避免书架出现一章一本的碎片。
 */
class ChapterDownloader(private val comicsDir: File) {
    companion object {
        private const val PARALLELISM = 5
        private const val PAGE_ATTEMPTS = 3
        private val EXTENSIONS = listOf("webp", "jpg", "jpeg", "png", "gif")

        fun detectImageExtension(bytes: ByteArray): String? = when {
            bytes.size >= 12 &&
                bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
                bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
                bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte() -> "webp"

            bytes.size >= 3 &&
                bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte() -> "jpg"

            bytes.size >= 8 &&
                bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
                bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte() -> "png"

            bytes.size >= 4 &&
                bytes[0] == 'G'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() && bytes[3] == '8'.code.toByte() -> "gif"

            else -> null
        }

        fun findDownloadedPage(folder: File, index: Int): File? {
            if (!folder.isDirectory) return null
            val prefix = "%03d.".format(index + 1)
            for (ext in EXTENSIONS) {
                val candidate = File(folder, "$prefix$ext")
                if (candidate.isFile && candidate.length() > 0L) return candidate
            }
            return null
        }
    }

    fun albumFolder(albumName: String): File =
        File(comicsDir, safeName(albumName))

    /**
     * The folder a chapter will be written to.
     * Reuses a legacy flat folder (`album - chapter`) if it already exists on disk;
     * otherwise stores chapters cleanly under `Comics/<album>/<chapter>`.
     */
    fun chapterFolder(albumName: String, chapter: OnlineChapter): File {
        val legacy = File(comicsDir, safeName("$albumName - ${chapter.name}"))
        if (legacy.isDirectory) return legacy
        return File(albumFolder(albumName), safeName(chapter.name))
    }

    suspend fun download(
        albumId: String,
        albumName: String,
        chapter: OnlineChapter,
        api: CopyMangaApi,
        coverUrl: String? = null,
        onProgress: (done: Int, total: Int) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val detail = api.chapter(albumId, chapter.chapterId)
        if (detail.images.isEmpty()) {
            throw CopyMangaApiException("章节没有可下载的图片")
        }

        val folder = chapterFolder(albumName, chapter)
        if (!folder.exists() && !folder.mkdirs()) {
            throw CopyMangaApiException("无法创建下载目录")
        }

        // Write album metadata & cover into the series root when using nested layout
        val parentDir = folder.parentFile
        if (parentDir != null && parentDir != comicsDir) {
            writeAlbumMeta(File(parentDir, "album.json"), albumId, albumName)
            saveCoverIfMissing(parentDir, coverUrl, api)
        }

        val total = detail.images.size
        folder.listFiles { file -> file.name.endsWith(".tmp") }?.forEach { it.delete() }

        val metaFile = File(folder, "meta.json")
        if (!metaFile.exists()) {
            writeMeta(metaFile, albumId, albumName, chapter, total, completed = false)
        }

        val done = AtomicInteger(0)
        val gate = Semaphore(PARALLELISM)
        val failures = Collections.synchronizedList(mutableListOf<String>())
        coroutineScope {
            detail.images.mapIndexed { index, image ->
                async {
                    if (findDownloadedPage(folder, index) == null) {
                        var lastError: Throwable? = null
                        for (attempt in 0 until PAGE_ATTEMPTS) {
                            try {
                                gate.withPermit {
                                    fetchAndWrite(api, image, folder, index)
                                }
                                lastError = null
                                break
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Throwable) {
                                lastError = error
                                if (attempt < PAGE_ATTEMPTS - 1) {
                                    delay(400L * (attempt + 1))
                                }
                            }
                        }
                        if (lastError != null) {
                            failures += "第 ${index + 1} 页"
                        }
                    }
                    onProgress(done.incrementAndGet(), total)
                }
            }.awaitAll()
        }
        if (failures.isNotEmpty()) {
            throw CopyMangaApiException("有 ${failures.size} 页下载失败（${failures.take(3).joinToString("、")}），可点重试补下")
        }

        writeMeta(metaFile, albumId, albumName, chapter, total, completed = true)
        folder
    }

    private fun saveCoverIfMissing(seriesDir: File, coverUrl: String?, api: CopyMangaApi) {
        if (coverUrl.isNullOrBlank()) return
        val existing = EXTENSIONS.any { File(seriesDir, "cover.$it").let { f -> f.isFile && f.length() > 0L } }
        if (existing) return
        runCatching {
            val bytes = api.fetchImage(coverUrl)
            val ext = detectImageExtension(bytes) ?: "jpg"
            val target = File(seriesDir, "cover.$ext")
            val temp = File(seriesDir, "cover.$ext.tmp")
            temp.writeBytes(bytes)
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }
    }

    private fun writeAlbumMeta(metaFile: File, albumId: String, albumName: String) {
        runCatching {
            val meta = JSONObject()
                .put("albumId", albumId)
                .put("albumName", albumName)
            metaFile.writeText(meta.toString())
        }
    }

    private fun writeMeta(
        metaFile: File,
        albumId: String,
        albumName: String,
        chapter: OnlineChapter,
        pages: Int,
        completed: Boolean
    ) {
        runCatching {
            val existingSort = if (metaFile.isFile) {
                runCatching { JSONObject(metaFile.readText()).optInt("sort", -1) }.getOrDefault(-1)
            } else {
                -1
            }
            val effectiveSort = when {
                chapter.sort > 0 -> chapter.sort
                existingSort > 0 -> existingSort
                else -> chapter.sort
            }
            val meta = JSONObject()
                .put("albumId", albumId)
                .put("albumName", albumName)
                .put("chapterId", chapter.chapterId)
                .put("chapterName", chapter.name)
                .put("sort", effectiveSort)
                .put("pages", pages)
                .put("completed", completed)
            metaFile.writeText(meta.toString())
        }
    }

    private fun fetchAndWrite(
        api: CopyMangaApi,
        image: OnlineImage,
        folder: File,
        index: Int
    ) {
        val bytes = api.fetchImage(image.url)
        val detectedExt = detectImageExtension(bytes)
        val targetExt = detectedExt ?: "jpg"
        val target = File(folder, "%03d.%s".format(index + 1, targetExt))
        val temp = File(folder, "${target.name}.tmp")
        try {
            if (detectedExt != null) {
                temp.writeBytes(bytes)
            } else {
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: throw CopyMangaApiException("第 ${index + 1} 页图片解码失败")
                try {
                    FileOutputStream(temp).use { output ->
                        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)) {
                            throw CopyMangaApiException("第 ${index + 1} 页写入失败")
                        }
                        output.flush()
                    }
                } finally {
                    bitmap.recycle()
                }
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        } catch (throwable: Throwable) {
            temp.delete()
            throw throwable
        }
    }

    private fun safeName(raw: String): String {
        return raw.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(64)
            .ifBlank { "未命名章节" }
    }
}
