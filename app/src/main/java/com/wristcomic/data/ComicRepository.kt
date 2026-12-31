package com.wristcomic.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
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

    private data class CachedCover(
        val stamp: String,
        val bitmap: Bitmap?
    )

    private data class ChapterMeta(
        val albumId: String?,
        val albumName: String?,
        val chapterId: String?,
        val chapterName: String?,
        val sort: Int
    )

    private data class SeriesBucket(
        val id: String,
        var title: String,
        var albumId: String?,
        var rootDir: File?,
        val chapters: MutableList<ComicChapter> = mutableListOf()
    )

    private val scanLock = Any()
    private var cachedKey: String? = null
    private var cachedEntries: List<ScannedComic>? = null
    private val coverCache = HashMap<String, CachedCover>()

    fun invalidate() {
        synchronized(scanLock) {
            cachedKey = null
            cachedEntries = null
            coverCache.clear()
        }
    }

    private fun entryStamp(file: File): String {
        val size = if (file.isDirectory) folderStamp(file, depth = 2) else file.length()
        return "${file.name}:$size:${file.lastModified()}"
    }

    private fun fingerprint(files: List<File>): String {
        val demo = if (libraryPrefs.getBoolean("demo_removed", false)) "0" else "1"
        val items = files.joinToString("|") { entryStamp(it) }
        return "$demo#${files.size}#$items"
    }

    private fun folderStamp(dir: File, depth: Int): Long = runCatching {
        dir.listFiles().orEmpty().sumOf { child ->
            val own = child.lastModified() xor child.length() xor (child.name.hashCode().toLong())
            if (depth > 1 && child.isDirectory) own xor folderStamp(child, depth - 1) else own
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
        val activeCoverKeys = HashSet<String>()
        val seriesBuckets = LinkedHashMap<String, SeriesBucket>()
        val ungroupedCandidates = ArrayList<Pair<File, ComicChapter>>()

        if (!libraryPrefs.getBoolean("demo_removed", false)) {
            val demo = runCatching { scanDemo(force) }.getOrNull()
            if (demo != null) {
                activeCoverKeys += "demo:cat_whale"
                result += demo
            }
        }

        for (file in files) {
            when {
                file.isDirectory -> {
                    val albumMeta = readAlbumMeta(File(file, "album.json"))
                    val childChapters = scanChildChapters(file, albumMeta)
                    val hasSeriesMarker = albumMeta != null || childChapters.isNotEmpty()

                    if (hasSeriesMarker) {
                        if (childChapters.isNotEmpty()) {
                            val discoveredAlbumId = albumMeta?.first?.takeIf { it.isNotBlank() }
                                ?: childChapters.firstOrNull { it.id.startsWith("chapter:") }
                                    ?.id?.split(':')?.getOrNull(1)?.takeIf { it.isNotBlank() }
                            val discoveredAlbumName = albumMeta?.second?.takeIf { it.isNotBlank() }
                                ?: readFirstChildAlbumName(file)
                            val seriesTitle = discoveredAlbumName ?: prettyTitle(file.name)
                            val bucketKey = seriesKey(discoveredAlbumId, seriesTitle)
                            val bucket = seriesBuckets.getOrPut(bucketKey) {
                                SeriesBucket(
                                    id = bucketKey,
                                    title = seriesTitle,
                                    albumId = discoveredAlbumId,
                                    rootDir = file
                                )
                            }
                            if (bucket.rootDir == null) bucket.rootDir = file
                            if (bucket.albumId.isNullOrBlank() && !discoveredAlbumId.isNullOrBlank()) {
                                bucket.albumId = discoveredAlbumId
                            }
                            bucket.chapters += childChapters
                        }
                        continue
                    }

                    // Flat chapter folder (standalone comic or legacy `album - chapter` download)
                    val directPages = countFolderPages(file)
                    if (directPages > 0) {
                        val meta = readChapterMeta(File(file, "meta.json"))
                        if (meta != null && (!meta.albumId.isNullOrBlank() || !meta.albumName.isNullOrBlank())) {
                            val seriesTitle = meta.albumName?.takeIf { it.isNotBlank() }
                                ?: prettyTitle(file.name.substringBefore(" - "))
                            val bucketKey = seriesKey(meta.albumId, seriesTitle)
                            val bucket = seriesBuckets.getOrPut(bucketKey) {
                                SeriesBucket(
                                    id = bucketKey,
                                    title = seriesTitle,
                                    albumId = meta.albumId?.takeIf { it.isNotBlank() },
                                    rootDir = null
                                )
                            }
                            if (bucket.albumId.isNullOrBlank() && !meta.albumId.isNullOrBlank()) {
                                bucket.albumId = meta.albumId
                            }
                            val chTitle = meta.chapterName?.takeIf { it.isNotBlank() }
                                ?: file.name.substringAfter(" - ", prettyTitle(file.name))
                            val chId = meta.chapterId?.takeIf { it.isNotBlank() }
                                ?.let { "chapter:${meta.albumId.orEmpty()}:$it" }
                                ?: "folder:${file.name}"
                            bucket.chapters += ComicChapter(
                                id = chId,
                                title = chTitle,
                                kind = ComicKind.FOLDER,
                                location = file.absolutePath,
                                pageCount = directPages,
                                sortOrder = meta.sort
                            )
                        } else {
                            // Standalone folder or legacy flat folder without meta.json
                            val chapter = ComicChapter(
                                id = "folder:${file.name}",
                                title = prettyTitle(file.name),
                                kind = ComicKind.FOLDER,
                                location = file.absolutePath,
                                pageCount = directPages
                            )
                            ungroupedCandidates += file to chapter
                        }
                    }
                }

                file.isFile && file.extension.lowercase(Locale.ROOT) in ARCHIVE_EXTENSIONS -> {
                    val pages = countArchivePages(file)
                    if (pages > 0) {
                        val chapter = ComicChapter(
                            id = "archive:${file.name}",
                            title = prettyTitle(file.name),
                            kind = ComicKind.ARCHIVE,
                            location = file.absolutePath,
                            pageCount = pages
                        )
                        ungroupedCandidates += file to chapter
                    }
                }
            }
        }

        // Group ungrouped flat items sharing "<SeriesName> - <ChapterName>" prefix when 2+ match
        val prefixGroups = HashMap<String, MutableList<Pair<File, ComicChapter>>>()
        val standaloneItems = ArrayList<Pair<File, ComicChapter>>()

        for (pair in ungroupedCandidates) {
            val baseName = if (pair.first.isFile) pair.first.nameWithoutExtension else pair.first.name
            val sepIndex = baseName.indexOf(" - ")
            if (sepIndex > 0 && sepIndex + 3 < baseName.length) {
                val prefix = baseName.substring(0, sepIndex).trim()
                if (prefix.isNotEmpty()) {
                    prefixGroups.getOrPut(prefix) { mutableListOf() }.add(pair)
                    continue
                }
            }
            standaloneItems += pair
        }

        for ((prefix, list) in prefixGroups) {
            val existingKey = seriesKey(null, prefix)
            if (list.size >= 2 || seriesBuckets.containsKey(existingKey)) {
                val bucket = seriesBuckets.getOrPut(existingKey) {
                    SeriesBucket(
                        id = existingKey,
                        title = prettyTitle(prefix),
                        albumId = null,
                        rootDir = null
                    )
                }
                for ((file, ch) in list) {
                    val baseName = if (file.isFile) file.nameWithoutExtension else file.name
                    val chName = baseName.substringAfter(" - ").trim().ifEmpty { ch.title }
                    bucket.chapters += ch.copy(title = prettyTitle(chName))
                }
            } else {
                standaloneItems += list
            }
        }

        // Emit grouped series comics
        for (bucket in seriesBuckets.values) {
            val unique = bucket.chapters.distinctBy { it.location }
            val hasSuspectSort = unique.any { ch ->
                ch.sortOrder == Int.MAX_VALUE || (ch.sortOrder <= 0 && (extractFirstNumber(ch.title) ?: 0) > 1)
            }
            val sortedChapters = if (hasSuspectSort) {
                unique.sortedWith { a, b -> naturalCompare(a.title, b.title) }
            } else {
                unique.sortedWith(
                    compareBy<ComicChapter> { it.sortOrder }
                        .thenComparator { a, b -> naturalCompare(a.title, b.title) }
                )
            }
            if (sortedChapters.isEmpty()) continue
            val totalPages = sortedChapters.sumOf { it.pageCount }
            val firstChapter = sortedChapters.first()
            val seriesCoverFile = bucket.rootDir?.let { dir ->
                COVER_EXTENSIONS.asSequence()
                    .map { File(dir, "cover.$it") }
                    .firstOrNull { it.isFile && it.length() > 0L }
            }
            val coverKey = seriesCoverFile?.let { "coverfile:${it.absolutePath}" }
                ?: "cover:${firstChapter.location}"
            val coverStamp = seriesCoverFile?.let { entryStamp(it) }
                ?: entryStamp(File(firstChapter.location))
            activeCoverKeys += coverKey
            val cover = cachedOrDecodeCover(coverKey, coverStamp, force) {
                if (seriesCoverFile != null) {
                    PageCache.decodeSampled(seriesCoverFile, COVER_WIDTH)
                } else {
                    openChapter(firstChapter).use { decodeCover(it) }
                }
            }
            val comic = Comic(
                id = bucket.id,
                title = bucket.title,
                kind = ComicKind.SERIES,
                location = bucket.rootDir?.absolutePath ?: firstChapter.location,
                pageCount = totalPages,
                chapters = sortedChapters,
                albumId = bucket.albumId
            )
            result += ScannedComic(comic = comic, cover = cover)
        }

        // Emit standalone single-chapter comics
        for ((file, chapter) in standaloneItems) {
            val coverKey = "cover:${file.absolutePath}"
            val coverStamp = entryStamp(file)
            activeCoverKeys += coverKey
            val cover = cachedOrDecodeCover(coverKey, coverStamp, force) {
                openChapter(chapter).use { decodeCover(it) }
            }
            val comic = Comic(
                id = chapter.id,
                title = chapter.title,
                kind = chapter.kind,
                location = chapter.location,
                pageCount = chapter.pageCount
            )
            result += ScannedComic(comic = comic, cover = cover)
        }

        synchronized(scanLock) {
            coverCache.keys.retainAll(activeCoverKeys)
        }
        return result
    }

    private fun seriesKey(albumId: String?, title: String): String {
        val cleanId = albumId?.trim()?.takeIf { it.isNotEmpty() }
        return if (cleanId != null) "series:copy:$cleanId" else "series:name:${title.lowercase(Locale.ROOT)}"
    }

    private fun scanChildChapters(
        seriesDir: File,
        albumMeta: Pair<String?, String?>?
    ): List<ComicChapter> {
        val childChapters = ArrayList<ComicChapter>()
        val fallbackAlbumId = albumMeta?.first?.takeIf { it.isNotBlank() }.orEmpty()
        val children = seriesDir.listFiles().orEmpty()
            .sortedWith(Comparator { a, b -> naturalCompare(a.name, b.name) })

        for (child in children) {
            when {
                child.isDirectory -> {
                    val pages = countFolderPages(child)
                    if (pages > 0) {
                        val meta = readChapterMeta(File(child, "meta.json"))
                        val effectiveAlbumId = meta?.albumId?.takeIf { it.isNotBlank() } ?: fallbackAlbumId
                        val chTitle = meta?.chapterName?.takeIf { it.isNotBlank() }
                            ?: prettyTitle(child.name)
                        val chId = meta?.chapterId?.takeIf { it.isNotBlank() }
                            ?.let { "chapter:$effectiveAlbumId:$it" }
                            ?: "folder:${seriesDir.name}/${child.name}"
                        childChapters += ComicChapter(
                            id = chId,
                            title = chTitle,
                            kind = ComicKind.FOLDER,
                            location = child.absolutePath,
                            pageCount = pages,
                            sortOrder = meta?.sort ?: Int.MAX_VALUE
                        )
                    }
                }

                child.isFile && child.extension.lowercase(Locale.ROOT) in ARCHIVE_EXTENSIONS -> {
                    val pages = countArchivePages(child)
                    if (pages > 0) {
                        childChapters += ComicChapter(
                            id = "archive:${seriesDir.name}/${child.name}",
                            title = prettyTitle(child.name),
                            kind = ComicKind.ARCHIVE,
                            location = child.absolutePath,
                            pageCount = pages
                        )
                    }
                }
            }
        }
        return childChapters
    }

    private fun readFirstChildAlbumName(seriesDir: File): String? {
        return seriesDir.listFiles()
            ?.firstOrNull { it.isDirectory && File(it, "meta.json").isFile }
            ?.let { readChapterMeta(File(it, "meta.json"))?.albumName }
    }

    private fun countFolderPages(dir: File): Int = runCatching {
        FolderComicSource(dir).use { it.pageCount }
    }.getOrDefault(0)

    private fun countArchivePages(file: File): Int = runCatching {
        ArchiveComicSource(file).use { it.pageCount }
    }.getOrDefault(0)

    private fun readAlbumMeta(file: File): Pair<String?, String?>? {
        if (!file.isFile) return null
        return runCatching {
            val json = JSONObject(file.readText())
            json.optString("albumId").takeIf { it.isNotBlank() } to
                json.optString("albumName").takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun readChapterMeta(file: File): ChapterMeta? {
        if (!file.isFile) return null
        return runCatching {
            val json = JSONObject(file.readText())
            val sortVal = if (json.has("sort")) json.optInt("sort", Int.MAX_VALUE) else Int.MAX_VALUE
            ChapterMeta(
                albumId = json.optString("albumId").takeIf { it.isNotBlank() },
                albumName = json.optString("albumName").takeIf { it.isNotBlank() },
                chapterId = json.optString("chapterId").takeIf { it.isNotBlank() },
                chapterName = json.optString("chapterName").takeIf { it.isNotBlank() },
                sort = sortVal
            )
        }.getOrNull()
    }

    private fun cachedOrDecodeCover(
        key: String,
        stamp: String,
        force: Boolean,
        decode: () -> Bitmap?
    ): Bitmap? {
        if (!force) {
            synchronized(scanLock) {
                coverCache[key]?.takeIf { it.stamp == stamp && it.bitmap?.isRecycled != true }?.let {
                    return it.bitmap
                }
            }
        }
        val bitmap = runCatching { decode() }.getOrNull()
        synchronized(scanLock) {
            coverCache[key] = CachedCover(stamp, bitmap)
        }
        return bitmap
    }

    fun open(comic: Comic): ComicSource = when (comic.kind) {
        ComicKind.DEMO -> AssetsComicSource(appContext)
        ComicKind.ARCHIVE -> ArchiveComicSource(File(comic.location))
        ComicKind.FOLDER -> FolderComicSource(File(comic.location))
        ComicKind.SERIES -> {
            val first = comic.chapters.firstOrNull()
                ?: throw IllegalStateException("该漫画没有可读章节")
            openChapter(first)
        }
        ComicKind.ONLINE -> throw IllegalStateException("在线漫画由 MainViewModel 单独打开")
    }

    fun openChapter(chapter: ComicChapter): ComicSource = when (chapter.kind) {
        ComicKind.DEMO -> AssetsComicSource(appContext)
        ComicKind.ARCHIVE -> ArchiveComicSource(File(chapter.location))
        ComicKind.FOLDER -> FolderComicSource(File(chapter.location))
        ComicKind.SERIES, ComicKind.ONLINE -> throw IllegalStateException("不支持直接打开章节类型: ${chapter.kind}")
    }

    suspend fun delete(comic: Comic) = withContext(Dispatchers.IO) {
        if (comic.kind == ComicKind.DEMO) {
            check(libraryPrefs.edit().putBoolean("demo_removed", true).commit()) { "移除示例漫画失败" }
            invalidate()
            return@withContext
        }
        require(
            comic.kind == ComicKind.ARCHIVE ||
                comic.kind == ComicKind.FOLDER ||
                comic.kind == ComicKind.SERIES
        ) { "请在书架删除本地漫画" }

        val root = comicsDir.canonicalFile
        val targets = LinkedHashSet<File>()

        if (comic.kind == ComicKind.SERIES) {
            val loc = File(comic.location).absoluteFile
            if (loc.parentFile?.canonicalFile == root) {
                targets += loc
            }
            for (chapter in comic.chapters) {
                var current: File? = File(chapter.location).absoluteFile
                while (current != null && current.parentFile?.canonicalFile != root) {
                    current = current.parentFile
                }
                if (current != null && current.parentFile?.canonicalFile == root) {
                    targets += current
                }
            }
        } else {
            targets += File(comic.location).absoluteFile
        }

        require(targets.isNotEmpty()) { "漫画位置发生变化，请刷新书架后重试" }
        for (target in targets) {
            require(target.parentFile?.canonicalFile == root && target.canonicalFile.parentFile == root) {
                "漫画位置发生变化，请刷新书架后重试"
            }
        }

        for (target in targets) {
            if (target.exists()) {
                java.nio.file.Files.walkFileTree(
                    target.toPath(),
                    object : java.nio.file.SimpleFileVisitor<java.nio.file.Path>() {
                        override fun visitFile(
                            path: java.nio.file.Path,
                            attrs: java.nio.file.attribute.BasicFileAttributes
                        ): java.nio.file.FileVisitResult {
                            java.nio.file.Files.delete(path)
                            return java.nio.file.FileVisitResult.CONTINUE
                        }

                        override fun postVisitDirectory(
                            path: java.nio.file.Path,
                            error: java.io.IOException?
                        ): java.nio.file.FileVisitResult {
                            if (error != null) throw error
                            java.nio.file.Files.delete(path)
                            return java.nio.file.FileVisitResult.CONTINUE
                        }
                    }
                )
                check(!target.exists()) { "删除未完成，请刷新书架后重试" }
            }
        }

        synchronized(scanLock) {
            cachedKey = null
            cachedEntries = null
            coverCache.clear()
        }
    }

    suspend fun deleteChapter(comic: Comic, chapter: ComicChapter) = withContext(Dispatchers.IO) {
        require(comic.kind == ComicKind.SERIES) { "仅多章节漫画支持单独删除章节" }
        val root = comicsDir.canonicalFile
        val target = File(chapter.location).absoluteFile
        val canonicalTarget = target.canonicalFile
        require(canonicalTarget.toPath().startsWith(root.toPath()) && canonicalTarget != root) {
            "章节位置发生变化，请刷新书架后重试"
        }
        if (target.exists()) {
            deleteRecursivelyNoFollow(target)
            check(!target.exists()) { "删除章节未完成，请刷新书架后重试" }
        }
        // Clean up empty nested series directory if no chapters remain
        val parent = target.parentFile
        if (parent != null && parent.canonicalFile != root && parent.canonicalFile.parentFile == root) {
            val remaining = parent.listFiles().orEmpty().filterNot {
                it.name == "album.json" || it.name.startsWith("cover.")
            }
            if (remaining.isEmpty()) {
                deleteRecursivelyNoFollow(parent)
            }
        }
        synchronized(scanLock) {
            cachedKey = null
            cachedEntries = null
            coverCache.clear()
        }
    }

    private fun deleteRecursivelyNoFollow(target: File) {
        java.nio.file.Files.walkFileTree(
            target.toPath(),
            object : java.nio.file.SimpleFileVisitor<java.nio.file.Path>() {
                override fun visitFile(
                    path: java.nio.file.Path,
                    attrs: java.nio.file.attribute.BasicFileAttributes
                ): java.nio.file.FileVisitResult {
                    java.nio.file.Files.delete(path)
                    return java.nio.file.FileVisitResult.CONTINUE
                }

                override fun postVisitDirectory(
                    path: java.nio.file.Path,
                    error: java.io.IOException?
                ): java.nio.file.FileVisitResult {
                    if (error != null) throw error
                    java.nio.file.Files.delete(path)
                    return java.nio.file.FileVisitResult.CONTINUE
                }
            }
        )
    }

    private fun scanDemo(force: Boolean): ScannedComic? {
        return AssetsComicSource(appContext).use { source ->
            if (source.pageCount == 0) {
                null
            } else {
                val cover = cachedOrDecodeCover("demo:cat_whale", "demo", force) {
                    decodeCover(source)
                }
                ScannedComic(
                    comic = Comic(
                        id = "demo:cat_whale",
                        title = "极其猫与大肥鱼",
                        kind = ComicKind.DEMO,
                        location = "assets:demo",
                        pageCount = source.pageCount
                    ),
                    cover = cover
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

    private fun extractFirstNumber(text: String): Int? {
        val match = Regex("\\d+").find(text) ?: return null
        return match.value.toIntOrNull()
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
        val COVER_EXTENSIONS = listOf("webp", "jpg", "jpeg", "png")
        const val COVER_WIDTH = 320
    }
}
