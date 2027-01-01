package com.wristcomic

import android.app.Application
import android.graphics.Bitmap
import android.util.LruCache
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wristcomic.data.AccentTheme
import com.wristcomic.data.Comic
import com.wristcomic.data.ComicChapter
import com.wristcomic.data.ComicEntry
import com.wristcomic.data.ComicKind
import com.wristcomic.data.ComicRepository
import com.wristcomic.data.ComicSource
import com.wristcomic.data.DownloadAwareComicSource
import com.wristcomic.data.FavoriteComic
import com.wristcomic.data.FavoriteStore
import com.wristcomic.data.HistoryEntry
import com.wristcomic.data.HistoryStore
import com.wristcomic.data.PageCache
import com.wristcomic.data.PageFitMode
import com.wristcomic.data.ProgressStore
import com.wristcomic.data.ReaderBackground
import com.wristcomic.data.ReaderSettings
import com.wristcomic.data.ReadingDirection
import com.wristcomic.data.ReadingMode
import com.wristcomic.data.ReadingStats
import com.wristcomic.data.ReadingStatsStore
import com.wristcomic.data.SettingsStore
import com.wristcomic.data.remote.ChapterDownloader
import com.wristcomic.data.remote.CopyMangaApi
import com.wristcomic.data.remote.DownloadState
import com.wristcomic.data.remote.DownloadTask
import com.wristcomic.data.remote.OnlineAlbum
import com.wristcomic.data.remote.OnlineChapter
import com.wristcomic.data.remote.OnlineChapterDetail
import com.wristcomic.data.remote.OnlineSearchItem
import com.wristcomic.data.remote.OpdsConfig
import com.wristcomic.data.remote.OpdsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class LibraryUiState(
    val isLoading: Boolean = true,
    val items: List<ComicEntry> = emptyList(),
    val storagePath: String = "",
    val error: String? = null
)

enum class DiscoverMode { POPULAR, SEARCH }

data class StorageSummary(
    val comicsBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val readChaptersCount: Int = 0
)

data class OnlineUiState(
    val query: String = "",
    val mode: DiscoverMode = DiscoverMode.POPULAR,
    val searching: Boolean = false,
    val items: List<OnlineSearchItem> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val hasMore: Boolean = false,
    val hasLoaded: Boolean = false,
    val error: String? = null,
    val album: OnlineAlbum? = null,
    val albumLoading: Boolean = false,
    val albumError: String? = null,
    val chaptersLoading: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private companion object {
        /** A watch screen fits only a few rows per page. */
        const val SEARCH_PAGE_SIZE = 5

        val LIBRARY_ORDER = compareByDescending<ComicEntry> { it.lastOpenedAt }
            .thenByDescending { it.comic.kind == ComicKind.DEMO }
            .thenBy { it.comic.title }
    }

    private val repository = ComicRepository(application)
    private val progress = ProgressStore(application)
    private val historyStore = HistoryStore(application)
    private val favoriteStore = FavoriteStore(application)
    private val statsStore = ReadingStatsStore(application)
    private val opdsStore = OpdsStore(application)
    private val settingsStore = SettingsStore(application)
    private val downloader = ChapterDownloader(repository.comicsDir)

    val comicsDir: java.io.File get() = repository.comicsDir

    private val _opdsConfig = MutableStateFlow(opdsStore.load())
    val opdsConfig: StateFlow<OpdsConfig> = _opdsConfig.asStateFlow()

    fun saveOpdsConfig(config: OpdsConfig) {
        opdsStore.save(config)
        _opdsConfig.value = config
    }

    private val _library = MutableStateFlow(LibraryUiState(storagePath = repository.storagePath))
    val library: StateFlow<LibraryUiState> = _library.asStateFlow()

    private val _history = MutableStateFlow(historyStore.load())
    val history: StateFlow<List<HistoryEntry>> = _history.asStateFlow()

    private val _favorites = MutableStateFlow(favoriteStore.load())
    val favorites: StateFlow<List<FavoriteComic>> = _favorites.asStateFlow()

    private val _checkingFavorites = MutableStateFlow(false)
    val checkingFavorites: StateFlow<Boolean> = _checkingFavorites.asStateFlow()

    private val _readingStats = MutableStateFlow(statsStore.load())
    val readingStats: StateFlow<ReadingStats> = _readingStats.asStateFlow()

    private val _storageSummary = MutableStateFlow(StorageSummary())
    val storageSummary: StateFlow<StorageSummary> = _storageSummary.asStateFlow()

    private val _settings = MutableStateFlow(settingsStore.load())
    val settings: StateFlow<ReaderSettings> = _settings.asStateFlow()

    private val _apiBase = MutableStateFlow(settingsStore.apiBase)
    val apiBase: StateFlow<String> = _apiBase.asStateFlow()

    private val _online = MutableStateFlow(OnlineUiState())
    val online: StateFlow<OnlineUiState> = _online.asStateFlow()

    private val _downloads = MutableStateFlow<List<DownloadTask>>(emptyList())
    val downloads: StateFlow<List<DownloadTask>> = _downloads.asStateFlow()

    private val apiLock = Any()
    @Volatile
    private var cachedApi: CopyMangaApi? = null
    @Volatile
    private var cachedApiKey: String? = null

    private val downloadGate = Semaphore(2)
    private val downloadJobs = ConcurrentHashMap<String, Job>()
    private val prefetchedChapters = ConcurrentHashMap<String, OnlineChapterDetail>()
    private val prefetchingKeys = ConcurrentHashMap.newKeySet<String>()

    private var refreshJob: Job? = null
    private var discoverJob: Job? = null
    private var albumJob: Job? = null
    private var activeQuery: String = ""

    init {
        refresh()
    }

    private fun invalidateApi() {
        synchronized(apiLock) {
            cachedApi = null
            cachedApiKey = null
        }
    }

    private fun api(): CopyMangaApi {
        val base = settingsStore.apiBase
        synchronized(apiLock) {
            val current = cachedApi
            if (current != null && cachedApiKey == base) return current
            val created = CopyMangaApi(base)
            cachedApi = created
            cachedApiKey = base
            return created
        }
    }

    // ---------------- 本地书架 ----------------

    fun refresh(showLoading: Boolean = true) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            if (showLoading) {
                _library.update { it.copy(isLoading = true) }
            }

            val scanned = runCatching { repository.scan() }
            scanned.exceptionOrNull()?.let { error ->
                if (error is CancellationException) throw error
                _library.update {
                    it.copy(
                        isLoading = false,
                        storagePath = repository.storagePath,
                        error = error.message ?: "读取漫画目录失败"
                    )
                }
                return@launch
            }

            val entries = scanned.getOrNull().orEmpty().map { item ->
                buildEntry(item.comic, item.cover)
            }.sortedWith(LIBRARY_ORDER)

            _library.value = LibraryUiState(
                isLoading = false,
                items = entries,
                storagePath = repository.storagePath,
                error = null
            )
        }
    }

    private fun buildEntry(comic: Comic, cover: Bitmap?): ComicEntry {
        val openedAt = progress.lastOpenedAt(comic.id)
        if (comic.chapters.isNotEmpty()) {
            val savedChapterId = progress.lastChapterId(comic.id)
            val activeChapter = comic.chapters.firstOrNull { it.id == savedChapterId }
                ?: comic.chapters.first()
            val chapterPages = activeChapter.pageCount
            val lastPage = progress.lastPage(activeChapter.id)
                .coerceIn(0, (chapterPages - 1).coerceAtLeast(0))
            return ComicEntry(
                comic = comic,
                cover = cover,
                lastPage = lastPage,
                lastOpenedAt = openedAt,
                lastChapterId = activeChapter.id,
                lastChapterTitle = activeChapter.title,
                lastChapterPageCount = chapterPages
            )
        }
        val pageCount = comic.pageCount
        val lastPage = progress
            .lastPage(comic.id)
            .coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        return ComicEntry(
            comic = comic,
            cover = cover,
            lastPage = lastPage,
            lastOpenedAt = openedAt,
            lastChapterId = null,
            lastChapterTitle = null,
            lastChapterPageCount = pageCount
        )
    }

    /**
     * Reader progress changed: patch that one row instead of rescanning the
     * directory, so leaving a comic never re-decodes every cover.
     */
    fun refreshProgress(comicId: String) {
        _library.update { state ->
            if (state.items.none { it.comic.id == comicId }) return@update state
            state.copy(
                items = state.items.map { entry ->
                    if (entry.comic.id != comicId) entry
                    else buildEntry(entry.comic, entry.cover)
                }.sortedWith(LIBRARY_ORDER)
            )
        }
    }

    fun comic(id: String): Comic? =
        _library.value.items.firstOrNull { it.comic.id == id }?.comic

    fun openSource(comic: Comic): ComicSource = repository.open(comic)

    fun openChapterSource(chapter: ComicChapter): ComicSource = repository.openChapter(chapter)

    fun lastChapterIndex(comic: Comic): Int {
        if (comic.chapters.isEmpty()) return 0
        val savedId = progress.lastChapterId(comic.id) ?: return 0
        return comic.chapters.indexOfFirst { it.id == savedId }.coerceAtLeast(0)
    }

    fun saveCurrentChapter(comicId: String, chapterId: String) {
        progress.setLastChapterId(comicId, chapterId)
        progress.markOpened(comicId)
    }

    fun lastPage(comicId: String): Int = progress.lastPage(comicId)

    fun markOpened(comicId: String) = progress.markOpened(comicId)

    fun savePage(comicId: String, page: Int, pageCount: Int = 0) {
        val prev = progress.lastPage(comicId)
        progress.setLastPage(comicId, page)
        if (page != prev && page > 0) {
            _readingStats.value = statsStore.recordPageTurn(1)
        }
        if (pageCount > 1 && page >= pageCount - 1) {
            _readingStats.value = statsStore.recordChapterCompleted(comicId)
        }
    }

    fun recordReadingMinutes(minutes: Int) {
        if (minutes > 0) {
            _readingStats.value = statsStore.recordReadMinutes(minutes)
        }
    }

    fun refreshStorageSummary() {
        viewModelScope.launch(Dispatchers.IO) {
            val comicsBytes = folderSize(repository.comicsDir)
            val cacheBytes = folderSize(getApplication<Application>().cacheDir)
            val readChapters = countReadChapters()
            _storageSummary.value = StorageSummary(
                comicsBytes = comicsBytes,
                cacheBytes = cacheBytes,
                readChaptersCount = readChapters
            )
        }
    }

    suspend fun clearTempCache(): Long = withContext(Dispatchers.IO) {
        val cacheDir = getApplication<Application>().cacheDir
        val before = folderSize(cacheDir)
        PageCache.clear()
        imageCache.evictAll()
        runCatching {
            cacheDir.listFiles().orEmpty().forEach { it.deleteRecursively() }
        }
        refreshStorageSummary()
        before
    }

    suspend fun cleanupReadChapters(): Int = withContext(Dispatchers.IO) {
        var deleted = 0
        for (entry in _library.value.items) {
            val comic = entry.comic
            if (!comic.isMultiChapter || comic.chapters.size <= 1) continue
            val candidates = comic.chapters.dropLast(1)
            for (ch in candidates) {
                val last = progress.lastPage(ch.id)
                if (ch.pageCount > 0 && last >= ch.pageCount - 1) {
                    if (runCatching { repository.deleteChapter(comic, ch) }.isSuccess) {
                        progress.clear(ch.id)
                        deleted++
                    }
                }
            }
        }
        if (deleted > 0) {
            refresh()
        }
        refreshStorageSummary()
        deleted
    }

    private fun countReadChapters(): Int {
        var count = 0
        for (entry in _library.value.items) {
            val comic = entry.comic
            if (!comic.isMultiChapter || comic.chapters.size <= 1) continue
            for (ch in comic.chapters.dropLast(1)) {
                val last = progress.lastPage(ch.id)
                if (ch.pageCount > 0 && last >= ch.pageCount - 1) {
                    count++
                }
            }
        }
        return count
    }

    private fun folderSize(dir: java.io.File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles().orEmpty().sumOf { folderSize(it) }
    }

    fun clearAllProgress() {
        progress.clearAll()
        PageCache.clear()
        _library.update { state ->
            state.copy(items = state.items.map { entry ->
                val firstChapter = entry.comic.chapters.firstOrNull()
                entry.copy(
                    lastPage = 0,
                    lastOpenedAt = 0L,
                    lastChapterId = firstChapter?.id,
                    lastChapterTitle = firstChapter?.title,
                    lastChapterPageCount = firstChapter?.pageCount ?: entry.comic.pageCount
                )
            })
        }
    }

    fun lastOnlineChapterId(albumId: String): String? =
        progress.lastChapterId("online:$albumId")

    fun saveOnlineAlbumChapter(albumId: String, chapterId: String) {
        progress.setLastChapterId("online:$albumId", chapterId)
        progress.markOpened("online:$chapterId")
    }

    fun recordLocalHistory(
        comic: Comic,
        chapter: ComicChapter?,
        page: Int,
        pageCount: Int
    ) {
        val entry = HistoryEntry(
            key = "local:${comic.id}",
            isOnline = false,
            comicId = comic.id,
            title = comic.title,
            chapterId = chapter?.id.orEmpty(),
            chapterTitle = chapter?.title.orEmpty(),
            page = page.coerceAtLeast(0),
            pageCount = pageCount.coerceAtLeast(0),
            timestamp = System.currentTimeMillis()
        )
        _history.value = historyStore.record(entry)
    }

    fun recordOnlineHistory(
        albumId: String,
        albumName: String,
        coverUrl: String,
        chapterId: String,
        chapterName: String,
        page: Int,
        pageCount: Int
    ) {
        if (albumId.isBlank()) return
        val entry = HistoryEntry(
            key = "online:$albumId",
            isOnline = true,
            comicId = albumId,
            title = albumName.ifBlank { albumId },
            chapterId = chapterId,
            chapterTitle = chapterName,
            page = page.coerceAtLeast(0),
            pageCount = pageCount.coerceAtLeast(0),
            coverUrl = coverUrl,
            timestamp = System.currentTimeMillis()
        )
        _history.value = historyStore.record(entry)
    }

    fun removeHistory(key: String) {
        _history.value = historyStore.remove(key)
    }

    fun toggleFavorite(album: OnlineAlbum): Boolean {
        val current = _favorites.value
        val exists = current.any { it.albumId == album.id }
        val next = if (exists) {
            current.filterNot { it.albumId == album.id }
        } else {
            val item = FavoriteComic(
                albumId = album.id,
                name = album.name,
                author = album.author,
                coverUrl = album.coverUrl,
                lastChapterCount = album.chapters.size,
                latestChapterName = album.chapters.lastOrNull()?.name.orEmpty(),
                hasNewUpdate = false,
                addedAt = System.currentTimeMillis()
            )
            listOf(item) + current
        }
        _favorites.value = favoriteStore.save(next)
        return !exists
    }

    fun removeFavorite(albumId: String) {
        _favorites.value = favoriteStore.save(_favorites.value.filterNot { it.albumId == albumId })
    }

    fun syncFavoriteIfTracked(album: OnlineAlbum) {
        val current = _favorites.value
        val idx = current.indexOfFirst { it.albumId == album.id }
        if (idx < 0) return
        val old = current[idx]
        val updated = old.copy(
            name = album.name.ifBlank { old.name },
            author = album.author.ifBlank { old.author },
            coverUrl = album.coverUrl.ifBlank { old.coverUrl },
            lastChapterCount = maxOf(old.lastChapterCount, album.chapters.size),
            latestChapterName = album.chapters.lastOrNull()?.name?.ifBlank { old.latestChapterName }
                ?: old.latestChapterName,
            hasNewUpdate = false
        )
        if (updated != old) {
            val mutable = current.toMutableList()
            mutable[idx] = updated
            _favorites.value = favoriteStore.save(mutable)
        }
    }

    suspend fun checkAllFavoriteUpdates(): Int {
        if (_checkingFavorites.value) return 0
        val snapshot = _favorites.value
        if (snapshot.isEmpty()) return 0
        _checkingFavorites.value = true
        return try {
            var updatedCount = 0
            val resultList = withContext(Dispatchers.IO) {
                val gate = Semaphore(3)
                snapshot.map { fav ->
                    gate.withPermit {
                        runCatching {
                            val remote = api().album(fav.albumId)
                            val newCount = remote.chapters.size
                            val latestName = remote.chapters.lastOrNull()?.name.orEmpty()
                            val hasNew = newCount > fav.lastChapterCount ||
                                (latestName.isNotBlank() && fav.latestChapterName.isNotBlank() && latestName != fav.latestChapterName)
                            if (hasNew) updatedCount++
                            fav.copy(
                                lastChapterCount = maxOf(fav.lastChapterCount, newCount),
                                latestChapterName = latestName.ifBlank { fav.latestChapterName },
                                hasNewUpdate = fav.hasNewUpdate || hasNew
                            )
                        }.getOrDefault(fav)
                    }
                }
            }
            _favorites.value = favoriteStore.save(resultList)
            updatedCount
        } finally {
            _checkingFavorites.value = false
        }
    }

    fun clearHistory() {
        _history.value = historyStore.clearAll()
    }

    suspend fun deleteChapter(comic: Comic, chapter: ComicChapter): String? {
        return try {
            repository.deleteChapter(comic, chapter)
            progress.clear(chapter.id)
            PageCache.evictComic(chapter.id)
            _downloads.update { tasks -> tasks.filterNot { it.folderPath == chapter.location } }
            refresh(showLoading = false)
            null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            error.message ?: "删除章节失败，请重试"
        }
    }

    suspend fun deleteComic(comic: Comic): String? {
        return try {
            repository.delete(comic)
            val chapterIds = comic.chapters.map { it.id }
            progress.clear(comic.id, chapterIds)
            PageCache.evictComic(comic.id)
            chapterIds.forEach { PageCache.evictComic(it) }
            val deletedPaths = buildSet {
                add(comic.location)
                comic.chapters.forEach { add(it.location) }
            }
            _downloads.update { tasks -> tasks.filterNot { it.folderPath in deletedPaths } }
            _history.value = historyStore.remove("local:${comic.id}")
            _library.update { state -> state.copy(items = state.items.filterNot { it.comic.id == comic.id }) }
            null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            error.message ?: "删除失败，请重试"
        }
    }

    // ---------------- 设置 ----------------

    fun setDirection(direction: ReadingDirection) {
        settingsStore.direction = direction
        _settings.value = settingsStore.load()
    }

    fun setReadingMode(mode: ReadingMode) {
        settingsStore.readingMode = mode
        _settings.value = settingsStore.load()
    }

    fun setPageFitMode(fitMode: PageFitMode) {
        settingsStore.pageFitMode = fitMode
        _settings.value = settingsStore.load()
    }

    fun setKeepScreenOn(enabled: Boolean) {
        settingsStore.keepScreenOn = enabled
        _settings.value = settingsStore.load()
    }

    fun setShowHints(enabled: Boolean) {
        settingsStore.showHints = enabled
        _settings.value = settingsStore.load()
    }

    fun setAnimations(enabled: Boolean) {
        settingsStore.animations = enabled
        _settings.value = settingsStore.load()
    }

    fun setHaptics(enabled: Boolean) {
        settingsStore.haptics = enabled
        _settings.value = settingsStore.load()
    }

    fun setBetaUpdates(enabled: Boolean) {
        settingsStore.betaUpdates = enabled
        _settings.value = settingsStore.load()
    }

    fun setUseUpdateMirror(enabled: Boolean) {
        settingsStore.useUpdateMirror = enabled
        _settings.value = settingsStore.load()
    }

    fun setReaderBrightness(brightness: Float) {
        val clamped = if (brightness < 0f) -1f else brightness.coerceIn(0.08f, 1f)
        settingsStore.readerBrightness = clamped
        _settings.value = settingsStore.load()
    }

    fun setNightInvert(enabled: Boolean) {
        settingsStore.nightInvert = enabled
        _settings.value = settingsStore.load()
    }

    fun setWarmFilter(level: Float) {
        settingsStore.warmFilter = level.coerceIn(0f, 1f)
        _settings.value = settingsStore.load()
    }

    fun setAutoCropMargins(enabled: Boolean) {
        settingsStore.autoCropMargins = enabled
        _settings.value = settingsStore.load()
    }

    fun setAutoScrollSpeed(speed: Int) {
        settingsStore.autoScrollSpeed = speed.coerceIn(0, 3)
        _settings.value = settingsStore.load()
    }

    fun setWristFlip(enabled: Boolean) {
        settingsStore.wristFlip = enabled
        _settings.value = settingsStore.load()
    }

    fun setDisguiseWatch(enabled: Boolean) {
        settingsStore.disguiseWatch = enabled
        _settings.value = settingsStore.load()
    }

    fun setAccentTheme(theme: AccentTheme) {
        settingsStore.accentTheme = theme
        _settings.value = settingsStore.load()
    }

    fun setReaderBackground(background: ReaderBackground) {
        settingsStore.readerBackground = background
        _settings.value = settingsStore.load()
    }

    suspend fun testConnection(): Result<Long> = withContext(Dispatchers.IO) {
        runCatching { api().ping() }
    }

    fun setApiBase(value: String) {
        settingsStore.apiBase = value
        invalidateApi()
        _apiBase.value = settingsStore.apiBase
    }

    fun resetApiBase() {
        setApiBase(CopyMangaApi.DEFAULT_API_BASE)
    }

    // ---------------- 在线发现与搜索 ----------------

    fun updateQuery(value: String) {
        _online.update { it.copy(query = value) }
    }

    fun loadPopularIfIdle() {
        val state = _online.value
        if (state.searching || state.hasLoaded || state.query.isNotBlank()) return
        loadPopular(1)
    }

    fun loadPopular(page: Int = 1) {
        activeQuery = ""
        loadDiscoverPage(DiscoverMode.POPULAR, "", page)
    }

    fun search(keyword: String, reset: Boolean = true) {
        val value = keyword.trim()
        if (value.isEmpty()) {
            loadPopular(1)
            return
        }
        activeQuery = value
        val targetPage = if (reset) 1 else (_online.value.page + 1).coerceAtLeast(1)
        loadDiscoverPage(DiscoverMode.SEARCH, value, targetPage)
    }

    fun loadMore() {
        val state = _online.value
        if (state.searching || !state.hasMore) return
        val nextPage = state.page + 1
        if (state.mode == DiscoverMode.POPULAR) {
            loadDiscoverPage(DiscoverMode.POPULAR, "", nextPage)
        } else {
            loadDiscoverPage(DiscoverMode.SEARCH, activeQuery, nextPage)
        }
    }

    fun previousPage() {
        val state = _online.value
        if (state.searching || state.page <= 1) return
        val prevPage = state.page - 1
        if (state.mode == DiscoverMode.POPULAR) {
            loadDiscoverPage(DiscoverMode.POPULAR, "", prevPage)
        } else {
            loadDiscoverPage(DiscoverMode.SEARCH, activeQuery, prevPage)
        }
    }

    private fun loadDiscoverPage(mode: DiscoverMode, query: String, targetPage: Int) {
        discoverJob?.cancel()
        _online.update {
            it.copy(
                mode = mode,
                searching = true,
                error = null,
                page = targetPage
            )
        }
        discoverJob = viewModelScope.launch {
            val outcome = runCatching {
                withContext(Dispatchers.IO) {
                    if (mode == DiscoverMode.POPULAR) {
                        api().popular(targetPage, SEARCH_PAGE_SIZE)
                    } else {
                        api().search(query, targetPage, SEARCH_PAGE_SIZE)
                    }
                }
            }
            outcome.fold(
                onSuccess = { result ->
                    if (mode == DiscoverMode.SEARCH && activeQuery != query) return@fold
                    val offset = (targetPage - 1) * SEARCH_PAGE_SIZE
                    val hasNext = offset + result.items.size < result.total
                    _online.update {
                        it.copy(
                            mode = mode,
                            searching = false,
                            items = result.items,
                            total = result.total,
                            page = targetPage,
                            hasMore = hasNext,
                            hasLoaded = true,
                            error = null
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _online.update {
                        it.copy(
                            mode = mode,
                            searching = false,
                            hasLoaded = true,
                            error = error.message ?: "请求失败，请检查网络连接"
                        )
                    }
                }
            )
        }
    }

    fun openAlbum(albumId: String) {
        albumJob?.cancel()
        _online.update {
            it.copy(
                albumLoading = true,
                album = null,
                albumError = null,
                chaptersLoading = false
            )
        }
        albumJob = viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { api().album(albumId) } }.fold(
                onSuccess = { album ->
                    _online.update { it.copy(album = album, albumLoading = false) }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _online.update {
                        it.copy(
                            albumLoading = false,
                            albumError = error.message ?: "读取作品详情失败"
                        )
                    }
                }
            )
        }
    }

    fun switchGroup(groupPathWord: String) {
        val currentAlbum = _online.value.album ?: return
        if (currentAlbum.activeGroup == groupPathWord || _online.value.chaptersLoading) return
        albumJob?.cancel()
        _online.update { it.copy(chaptersLoading = true, albumError = null) }
        albumJob = viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { api().chapters(currentAlbum.id, groupPathWord) }
            }.fold(
                onSuccess = { chapters ->
                    _online.update { state ->
                        val latest = state.album ?: return@update state.copy(chaptersLoading = false)
                        state.copy(
                            album = latest.copy(activeGroup = groupPathWord, chapters = chapters),
                            chaptersLoading = false
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _online.update {
                        it.copy(
                            chaptersLoading = false,
                            albumError = error.message ?: "切换分组失败"
                        )
                    }
                }
            )
        }
    }

    fun closeAlbum() {
        albumJob?.cancel()
        albumJob = null
        _online.update {
            it.copy(
                albumLoading = false,
                album = null,
                albumError = null,
                chaptersLoading = false
            )
        }
    }

    suspend fun loadChapter(albumId: String, albumName: String, chapter: OnlineChapter): ComicSource? {
        return runCatching {
            withContext(Dispatchers.IO) {
                val cacheKey = "$albumId:${chapter.chapterId}"
                val detail = prefetchedChapters.remove(cacheKey) ?: api().chapter(albumId, chapter.chapterId)
                // 边看边下：如果这章正在缓存（或已缓存），阅读器直接复用下载目录
                val folder = downloader.chapterFolder(albumName, chapter)
                DownloadAwareComicSource(
                    api = api(),
                    albumId = albumId,
                    albumName = albumName,
                    chapterSort = chapter.sort,
                    detail = detail,
                    downloadFolder = folder.takeIf { it.isDirectory }
                )
            }
        }.getOrNull()
    }

    fun prefetchOnlineChapter(albumId: String, chapter: OnlineChapter) {
        val cacheKey = "$albumId:${chapter.chapterId}"
        if (prefetchedChapters.containsKey(cacheKey) || !prefetchingKeys.add(cacheKey)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (prefetchedChapters.size > 6) prefetchedChapters.clear()
                val detail = api().chapter(albumId, chapter.chapterId)
                if (detail.images.isNotEmpty()) {
                    prefetchedChapters[cacheKey] = detail
                }
            } catch (_: Throwable) {
                // Silent prefetch failure is harmless.
            } finally {
                prefetchingKeys.remove(cacheKey)
            }
        }
    }

    // ---------------- 下载 ----------------

    fun downloadedChapterIds(albumId: String): Set<String> {
        val result = HashSet<String>()
        val prefix = "chapter:$albumId:"
        for (entry in _library.value.items) {
            if (entry.comic.albumId == albumId) {
                for (ch in entry.comic.chapters) {
                    if (ch.id.startsWith(prefix)) {
                        result += ch.id.removePrefix(prefix)
                    }
                }
            }
        }
        for (task in _downloads.value) {
            if (task.albumId == albumId && task.state == DownloadState.DONE) {
                result += task.chapterId
            }
        }
        return result
    }

    fun enqueueDownloads(
        albumId: String,
        albumName: String,
        chapters: List<OnlineChapter>,
        coverUrl: String? = null
    ): Int {
        var added = 0
        for (chapter in chapters) {
            if (enqueueDownload(albumId, albumName, chapter, coverUrl)) {
                added++
            }
        }
        return added
    }

    fun enqueueDownload(
        albumId: String,
        albumName: String,
        chapter: OnlineChapter,
        coverUrl: String? = null
    ): Boolean {
        val key = "copy:$albumId:${chapter.chapterId}"
        if (_downloads.value.any { it.key == key && it.state != DownloadState.FAILED }) {
            return false
        }

        val task = DownloadTask(
            key = key,
            albumId = albumId,
            albumName = albumName,
            chapterId = chapter.chapterId,
            chapterName = chapter.name,
            sort = chapter.sort
        )
        _downloads.update { list -> list.filterNot { it.key == key } + task }
        runCatching { downloader.chapterFolder(albumName, chapter).mkdirs() }

        val job = viewModelScope.launch {
            try {
                downloadGate.withPermit {
                    updateTask(key) { it.copy(state = DownloadState.RUNNING) }
                    runCatching {
                        downloader.download(albumId, albumName, chapter, api(), coverUrl) { done, total ->
                            updateTask(key) {
                                it.copy(donePages = done, totalPages = total, state = DownloadState.RUNNING)
                            }
                        }
                    }.fold(
                        onSuccess = { folder ->
                            updateTask(key) {
                                it.copy(
                                    state = DownloadState.DONE,
                                    folderPath = folder.absolutePath,
                                    message = null
                                )
                            }
                            refresh(showLoading = false)
                        },
                        onFailure = { error ->
                            if (error is CancellationException) throw error
                            updateTask(key) {
                                it.copy(
                                    state = DownloadState.FAILED,
                                    message = error.message ?: "下载失败"
                                )
                            }
                        }
                    )
                }
            } finally {
                downloadJobs.remove(key)
            }
        }
        downloadJobs[key] = job
        return true
    }

    fun cancelDownload(key: String) {
        downloadJobs.remove(key)?.cancel()
        _downloads.update { list -> list.filterNot { it.key == key } }
    }

    fun cancelAllDownloads() {
        val activeKeys = _downloads.value
            .filter { it.state == DownloadState.QUEUED || it.state == DownloadState.RUNNING }
            .map { it.key }
        for (key in activeKeys) {
            downloadJobs.remove(key)?.cancel()
        }
        _downloads.update { list -> list.filterNot { it.key in activeKeys } }
    }

    fun retryDownload(task: DownloadTask) {
        downloadJobs.remove(task.key)?.cancel()
        _downloads.update { list -> list.filterNot { it.key == task.key } }
        enqueueDownload(
            albumId = task.albumId,
            albumName = task.albumName,
            chapter = OnlineChapter(chapterId = task.chapterId, name = task.chapterName, sort = task.sort),
            coverUrl = _online.value.album?.takeIf { it.id == task.albumId }?.coverUrl
        )
    }

    fun retryAlbumDownloads(albumId: String) {
        val failed = _downloads.value.filter { it.albumId == albumId && it.state == DownloadState.FAILED }
        failed.forEach { retryDownload(it) }
    }

    fun cancelAlbumDownloads(albumId: String) {
        val keys = _downloads.value
            .filter { it.albumId == albumId && (it.state == DownloadState.QUEUED || it.state == DownloadState.RUNNING) }
            .map { it.key }
        keys.forEach { cancelDownload(it) }
    }

    fun removeAlbumDownloads(albumId: String) {
        val keys = _downloads.value.filter { it.albumId == albumId }.map { it.key }
        keys.forEach { downloadJobs.remove(it)?.cancel() }
        _downloads.update { list -> list.filterNot { it.albumId == albumId } }
    }

    fun removeDownload(key: String) {
        downloadJobs.remove(key)?.cancel()
        _downloads.update { list -> list.filterNot { it.key == key } }
    }

    private fun updateTask(key: String, transform: (DownloadTask) -> DownloadTask) {
        _downloads.update { list ->
            list.map { if (it.key == key) transform(it) else it }
        }
    }

    // ---------------- 远程图片（封面等） ----------------

    private val imageCache = object : LruCache<String, Bitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            value.allocationByteCount / 1024
    }
    private val imageLocks = ConcurrentHashMap<String, Any>()

    suspend fun loadRemoteImage(url: String, maxWidth: Int = 320): Bitmap? {
        if (url.isBlank()) return null
        val key = "$url@$maxWidth"
        imageCache.get(key)?.takeUnless { it.isRecycled }?.let { return it }
        return withContext(Dispatchers.IO) {
            val lock = imageLocks.computeIfAbsent(key) { Any() }
            try {
                synchronized(lock) {
                    imageCache.get(key)?.takeUnless { it.isRecycled }?.let { return@withContext it }
                    runCatching {
                        val bytes = api().fetchImage(url)
                        PageCache.decodeSampled(bytes, maxWidth, Bitmap.Config.RGB_565)
                            ?.also { imageCache.put(key, it) }
                    }.getOrNull()
                }
            } finally {
                imageLocks.remove(key, lock)
            }
        }
    }
}
