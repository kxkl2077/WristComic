package com.wristcomic.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.util.Locale

data class ScannedComic(
    val comic: Comic,
    val cover: Bitmap?
)

class ComicRepository(context: Context) {
    private val appContext = context.applicationContext
    private val libraryPrefs = appContext.getSharedPreferences("library", Context.MODE_PRIVATE)

    val comicsDir: File
        get() {
            val base = appContext.getExternalFilesDir(null) ?: appContext.filesDir
            return File(base, "Comics").also { if (!it.exists()) it.mkdirs() }
        }

    val storagePath: String get() = comicsDir.absolutePath

    private data class CachedScanItem(
        val stamp: String,
        val entry: ScannedComic
    )

    // Scanning decodes a cover per comic, so both the full scan and individual comic entries
    // are cached by file stamp. Adding/removing one comic only decodes that single delta.
    private val scanLock = Any()
    private var cachedKey: String? = null
    private var cachedEntries: List<ScannedComic>? = null
    private val itemCache = HashMap<String, CachedScanItem>()

    fun invalidate() {
        synchronized(scanLock) {
            cachedKey = null
            cachedEntries = null
            itemCache.clear()
        }
    }

    private fun entryStamp(file: File): String {
        val size = if (file.isDirectory) folderStamp(file) else file.length()
        return "${file.name}:$size:${file.lastModified()}"
    }

    private fun fingerprint(files: List<File>): String {
        val demo = if (libraryPrefs.getBoolean("demo_removed", false)) "0" else "1"
        val items = files.joinToString("|") { entryStamp(it) }
        return "$demo#${files.size}#$items"
    }

    private fun folderStamp(dir: File): Long = runCatching {
        dir.listFiles().orEmpty().sumOf { child ->
            child.lastModified() xor child.length() xor (child.name.hashCode().toLong())
        }
    }.getOrDefault(0L)

    suspend fun scan(force: Boolean = false): List<ScannedComic> = withContext(Dispatchers.IO) {
        val files = comicsDir.listFiles()
            ?.sortedBy { it.name.lowercase(Locale.ROOT) }
            .orEmpty()
        val key = fingerprint(files)
        synchronized(scanLock) {
            val cached = cachedEntries
            if (!force && cached != null && cachedKey == key) return@withContext cached
        }
        val fresh = scanNow(files, force)
        synchronized(scanLock) {
            cachedEntries = fresh
            cachedKey = key
        }
        fresh
    }

    private fun scanNow(files: List<File>, force: Boolean): List<ScannedComic> {
        val result = ArrayList<ScannedComic>()
        val activeIds = HashSet<String>()

        if (!libraryPrefs.getBoolean("demo_removed", false)) {
            val demoId = "demo:stardust"
            activeIds += demoId
            val cachedDemo = if (!force) synchronized(scanLock) { itemCache[demoId]?.entry } else null
            val demo = cachedDemo ?: runCatching { scanDemo() }.getOrNull()?.also { entry ->
                synchronized(scanLock) { itemCache[demoId] = CachedScanItem("demo", entry) }
            }
            if (demo != null) result += demo
        }

        for (file in files) {
            when {
                file.isDirectory -> {
                    val id = "folder:${file.name}"
                    val stamp = entryStamp(file)
                    val cached = if (!force) {
                        synchronized(scanLock) { itemCache[id]?.takeIf { it.stamp == stamp }?.entry }
                    } else null
                    if (cached != null) {
                        activeIds += id
                        result += cached
                        continue
                    }
                    runCatching {
                        FolderComicSource(file).use { source ->
                            if (source.pageCount > 0) {
                                val scanned = ScannedComic(
                                    comic = Comic(
                                        id = id,
                                        title = prettyTitle(file.name),
                                        kind = ComicKind.FOLDER,
                                        location = file.absolutePath,
                                        pageCount = source.pageCount
                                    ),
                                    cover = decodeCover(source)
                                )
                                activeIds += id
                                synchronized(scanLock) { itemCache[id] = CachedScanItem(stamp, scanned) }
                                result += scanned
                            }
                        }
                    }
                }

                file.isFile && file.extension.lowercase(Locale.ROOT) in ARCHIVE_EXTENSIONS -> {
                    val id = "archive:${file.name}"
                    val stamp = entryStamp(file)
                    val cached = if (!force) {
                        synchronized(scanLock) { itemCache[id]?.takeIf { it.stamp == stamp }?.entry }
                    } else null
                    if (cached != null) {
                        activeIds += id
                        result += cached
                        continue
                    }
                    runCatching {
                        ArchiveComicSource(file).use { source ->
                            if (source.pageCount > 0) {
                                val scanned = ScannedComic(
                                    comic = Comic(
                                        id = id,
                                        title = prettyTitle(file.name),
                                        kind = ComicKind.ARCHIVE,
                                        location = file.absolutePath,
                                        pageCount = source.pageCount
                                    ),
                                    cover = decodeCover(source)
                                )
                                activeIds += id
                                synchronized(scanLock) { itemCache[id] = CachedScanItem(stamp, scanned) }
                                result += scanned
                            }
                        }
                    }
                }
            }
        }

        synchronized(scanLock) {
            itemCache.keys.retainAll(activeIds)
        }
        return result
    }

    fun open(comic: Comic): ComicSource = when (comic.kind) {
        ComicKind.DEMO -> AssetsComicSource(appContext)
        ComicKind.ARCHIVE -> ArchiveComicSource(File(comic.location))
        ComicKind.FOLDER -> FolderComicSource(File(comic.location))
        ComicKind.ONLINE -> throw IllegalStateException("在线漫画由 MainViewModel 单独打开")
    }

    suspend fun delete(comic: Comic) = withContext(Dispatchers.IO) {
        if (comic.kind == ComicKind.DEMO) {
            check(libraryPrefs.edit().putBoolean("demo_removed", true).commit()) { "移除示例漫画失败" }
            invalidate()
            return@withContext
        }
        require(comic.kind == ComicKind.ARCHIVE || comic.kind == ComicKind.FOLDER) { "请在书架删除本地漫画" }
        val root = comicsDir.canonicalFile
        val target = File(comic.location).absoluteFile
        require(target.parentFile?.canonicalFile == root && target.canonicalFile.parentFile == root) {
            "漫画位置发生变化，请刷新书架后重试"
        }
        if (target.exists()) {
            // walkFileTree does not follow symbolic links: a link inside a
            // comic folder is deleted as a link, without touching its target.
            java.nio.file.Files.walkFileTree(target.toPath(), object : java.nio.file.SimpleFileVisitor<java.nio.file.Path>() {
                override fun visitFile(path: java.nio.file.Path, attrs: java.nio.file.attribute.BasicFileAttributes): java.nio.file.FileVisitResult {
                    java.nio.file.Files.delete(path)
                    return java.nio.file.FileVisitResult.CONTINUE
                }
                override fun postVisitDirectory(path: java.nio.file.Path, error: java.io.IOException?): java.nio.file.FileVisitResult {
                    if (error != null) throw error
                    java.nio.file.Files.delete(path)
                    return java.nio.file.FileVisitResult.CONTINUE
                }
            })
            check(!target.exists()) { "删除未完成，请刷新书架后重试" }
        }
        synchronized(scanLock) {
            cachedKey = null
            cachedEntries = null
            itemCache.remove(comic.id)
        }
    }

    private fun scanDemo(): ScannedComic? {
        return AssetsComicSource(appContext).use { source ->
            if (source.pageCount == 0) {
                null
            } else {
                ScannedComic(
                    comic = Comic(
                        id = "demo:stardust",
                        title = "星尘快递员",
                        kind = ComicKind.DEMO,
                        location = "assets:demo",
                        pageCount = source.pageCount
                    ),
                    cover = decodeCover(source)
                )
            }
        }
    }

    private fun decodeCover(source: ComicSource): Bitmap? {
        if (source.pageCount == 0) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            source.openPage(0).use { stream ->
                BufferedInputStream(stream, 8 * 1024).use { BitmapFactory.decodeStream(it, null, bounds) }
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            val options = BitmapFactory.Options().apply {
                inSampleSize = PageCache.computeSampleSize(bounds.outWidth, bounds.outHeight, COVER_WIDTH)
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            source.openPage(0).use { stream ->
                BufferedInputStream(stream, 8 * 1024).use { BitmapFactory.decodeStream(it, null, options) }
            }
        }.getOrNull()
    }

    private fun prettyTitle(name: String): String {
        val withoutExtension = if (name.substringAfterLast('.', "").lowercase(Locale.ROOT) in ARCHIVE_EXTENSIONS) {
            name.substringBeforeLast('.')
        } else {
            name
        }
        return withoutExtension
            .replace('_', ' ')
            .replace('.', ' ')
            .trim()
            .ifEmpty { "未命名漫画" }
    }

    private companion object {
        val ARCHIVE_EXTENSIONS = setOf("cbz", "zip")
        const val COVER_WIDTH = 320
    }
}
