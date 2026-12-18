package com.wristcomic.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.wristcomic.data.remote.ChapterDownloader
import com.wristcomic.data.remote.CopyMangaApi
import com.wristcomic.data.remote.OnlineChapterDetail
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * 边看边下的在线阅读源。
 *
 * 页面读取顺序：
 * 1. 下载目录里已有的页（缓存下载正在跑或已完成的部分）——直接按目标宽度采样解码；
 * 2. 没有则按需从远端取图、原子写入下载目录，并直接返回降采样后的 Bitmap 给 PageCache。
 */
class DownloadAwareComicSource(
    private val api: CopyMangaApi,
    private val albumId: String,
    private val albumName: String,
    private val chapterSort: Int,
    private val detail: OnlineChapterDetail,
    private val downloadFolder: File?
) : ComicSource {

    private val pageLocks = ConcurrentHashMap<Int, Any>()
    @Volatile
    private var metaInitialized = false
    @Volatile
    private var closed = false

    override val pageCount: Int get() = detail.images.size

    val chapterName: String get() = detail.name
    val chapterId: String get() = detail.chapterId

    private fun downloadedPage(index: Int): File? =
        downloadFolder?.let { ChapterDownloader.findDownloadedPage(it, index) }

    override fun decodeBitmap(index: Int, targetWidth: Int): Bitmap? {
        require(index in 0 until pageCount) { "Page $index is outside 0..${pageCount - 1}" }
        if (closed) return null

        val lock = pageLocks.computeIfAbsent(index) { Any() }
        synchronized(lock) {
            if (closed) return null

            downloadedPage(index)?.let { file ->
                PageCache.decodeSampled(file, targetWidth)?.let { return it }
            }

            val image = detail.images[index]
            val bytes = api.fetchImage(image.url)
            persistImage(index, bytes)
            return PageCache.decodeSampled(bytes, targetWidth)
        }
    }

    override fun openPage(index: Int): InputStream {
        require(index in 0 until pageCount) { "Page $index is outside 0..${pageCount - 1}" }
        val lock = pageLocks.computeIfAbsent(index) { Any() }
        synchronized(lock) {
            downloadedPage(index)?.let { return FileInputStream(it) }

            val image = detail.images[index]
            val bytes = api.fetchImage(image.url)
            val ext = ChapterDownloader.detectImageExtension(bytes)
            if (ext != null) {
                persistImage(index, bytes)
                return ByteArrayInputStream(bytes)
            }

            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: return ByteArrayInputStream(bytes)
            return try {
                persistBitmap(index, decoded)
                val buffer = ByteArrayOutputStream()
                decoded.compress(Bitmap.CompressFormat.JPEG, 92, buffer)
                ByteArrayInputStream(buffer.toByteArray())
            } finally {
                if (!decoded.isRecycled) decoded.recycle()
            }
        }
    }

    private fun ensureMetaInitialized(folder: File) {
        if (metaInitialized) return
        synchronized(this) {
            if (metaInitialized) return
            runCatching {
                val metaFile = File(folder, "meta.json")
                if (!metaFile.exists()) {
                    val meta = JSONObject()
                        .put("albumId", albumId)
                        .put("albumName", albumName)
                        .put("chapterId", detail.chapterId)
                        .put("chapterName", detail.name)
                        .put("sort", chapterSort)
                        .put("pages", detail.images.size)
                        .put("completed", false)
                    metaFile.writeText(meta.toString())
                }
            }
            metaInitialized = true
        }
    }

    private fun persistBitmap(index: Int, bitmap: Bitmap) {
        val folder = downloadFolder ?: return
        if (!folder.isDirectory) return
        ensureMetaInitialized(folder)
        val target = File(folder, "%03d.jpg".format(index + 1))
        val temp = File(folder, "%03d.jpg.tmp".format(index + 1))
        runCatching {
            FileOutputStream(temp).use { output ->
                if (bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)) {
                    output.flush()
                } else {
                    temp.delete()
                    return
                }
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }.onFailure { temp.delete() }
    }

    private fun persistImage(index: Int, bytes: ByteArray) {
        val folder = downloadFolder ?: return
        if (!folder.isDirectory) return
        val ext = ChapterDownloader.detectImageExtension(bytes)
        if (ext != null) {
            ensureMetaInitialized(folder)
            val target = File(folder, "%03d.%s".format(index + 1, ext))
            val temp = File(folder, "${target.name}.tmp")
            runCatching {
                temp.writeBytes(bytes)
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
            }.onFailure { temp.delete() }
        } else {
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return
            try {
                persistBitmap(index, decoded)
            } finally {
                if (!decoded.isRecycled) decoded.recycle()
            }
        }
    }

    override fun close() {
        closed = true
        pageLocks.clear()
    }
}
