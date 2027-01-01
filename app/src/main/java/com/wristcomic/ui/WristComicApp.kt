package com.wristcomic.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.MainViewModel
import com.wristcomic.data.Comic
import com.wristcomic.data.ComicKind
import com.wristcomic.data.ComicSource
import com.wristcomic.data.remote.DownloadState
import com.wristcomic.data.remote.OnlineChapter
import com.wristcomic.ui.about.AboutScreen
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.LoadingSpinner
import com.wristcomic.ui.components.PillButton
import com.wristcomic.ui.components.SwipeBackArea
import com.wristcomic.ui.detail.AlbumScreen
import com.wristcomic.ui.discover.DiscoverScreen
import com.wristcomic.ui.download.DownloadsScreen
import com.wristcomic.ui.favorites.FavoritesScreen
import com.wristcomic.ui.help.HelpScreen
import com.wristcomic.ui.history.HistoryScreen
import com.wristcomic.ui.library.LibraryScreen
import com.wristcomic.ui.opds.OpdsScreen
import com.wristcomic.ui.reader.ChapterItem
import com.wristcomic.ui.reader.ChapterNavigation
import com.wristcomic.ui.reader.ReaderScreen
import com.wristcomic.ui.settings.SettingsScreen
import com.wristcomic.ui.transfer.WifiTransferScreen
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristComicTheme
import com.wristcomic.ui.theme.WristType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val ROUTE_LIBRARY = "library"
private const val ROUTE_DISCOVER = "discover"
private const val ROUTE_ALBUM = "album"
private const val ROUTE_DOWNLOADS = "downloads"
private const val ROUTE_READER = "reader"
private const val ROUTE_ONLINE_READER = "online"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_HELP = "help"
private const val ROUTE_ABOUT = "about"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_FAVORITES = "favorites"
private const val ROUTE_WIFI_TRANSFER = "wifi_transfer"
private const val ROUTE_OPDS = "opds"

@Composable
fun WristComicApp(
    mainViewModel: MainViewModel = viewModel(),
    resumeLatestToken: Int = 0
) {
    val library by mainViewModel.library.collectAsStateWithLifecycle()
    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val apiBase by mainViewModel.apiBase.collectAsStateWithLifecycle()
    val online by mainViewModel.online.collectAsStateWithLifecycle()
    val downloads by mainViewModel.downloads.collectAsStateWithLifecycle()
    val history by mainViewModel.history.collectAsStateWithLifecycle()
    val favorites by mainViewModel.favorites.collectAsStateWithLifecycle()
    val checkingFavorites by mainViewModel.checkingFavorites.collectAsStateWithLifecycle()
    val readingStats by mainViewModel.readingStats.collectAsStateWithLifecycle()
    val storageSummary by mainViewModel.storageSummary.collectAsStateWithLifecycle()
    val opdsConfig by mainViewModel.opdsConfig.collectAsStateWithLifecycle()

    var route by rememberSaveable { mutableStateOf(ROUTE_LIBRARY) }
    var navForward by remember { mutableStateOf(true) }
    var appEntered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appEntered = true }
    var readerId by rememberSaveable { mutableStateOf<String?>(null) }
    val libraryListState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val discoverListState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val historyListState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val favoritesListState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    var aboutAutoCheckUpdate by remember { mutableStateOf(false) }
    // Every navigation pushes the page it left, so back always retraces the real path.
    val backStack = remember { mutableStateListOf<String>() }

    var onlineSource by remember { mutableStateOf<ComicSource?>(null) }
    var onlineAlbumId by remember { mutableStateOf("") }
    var onlineAlbumName by remember { mutableStateOf("") }
    var onlineAlbumCover by remember { mutableStateOf("") }
    var onlineChapters by remember { mutableStateOf<List<OnlineChapter>>(emptyList()) }
    var onlineChapterIndex by remember { mutableIntStateOf(-1) }
    var onlineChapterId by remember { mutableStateOf("") }
    var onlineChapterName by remember { mutableStateOf("") }
    var onlineTitle by remember { mutableStateOf("") }
    var onlineError by remember { mutableStateOf<String?>(null) }
    var onlineLoading by remember { mutableStateOf(false) }
    var onlineLoadJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    fun open(routeName: String) {
        if (routeName == route) return
        navForward = true
        backStack.add(route)
        route = routeName
    }

    fun openOnlineChapter(
        albumId: String,
        albumName: String,
        coverUrl: String,
        chapters: List<OnlineChapter>,
        index: Int,
        pushRoute: Boolean
    ) {
        val chapter = chapters.getOrNull(index) ?: return
        onlineLoadJob?.cancel()
        onlineSource?.close()
        onlineSource = null
        onlineAlbumId = albumId
        onlineAlbumName = albumName
        onlineAlbumCover = coverUrl
        onlineChapters = chapters
        onlineChapterIndex = index
        onlineChapterId = chapter.chapterId
        onlineChapterName = chapter.name
        onlineTitle = "$albumName · ${chapter.name}"
        onlineError = null
        onlineLoading = true
        if (pushRoute) open(ROUTE_ONLINE_READER)
        onlineLoadJob = scope.launch {
            val source = mainViewModel.loadChapter(albumId, albumName, chapter)
            onlineLoading = false
            if (source == null || source.pageCount == 0) {
                source?.close()
                onlineError = "章节加载失败，请检查接口地址或网络"
            } else {
                onlineSource = source
                mainViewModel.saveOnlineAlbumChapter(albumId, chapter.chapterId)
                mainViewModel.recordOnlineHistory(
                    albumId = albumId,
                    albumName = albumName,
                    coverUrl = coverUrl,
                    chapterId = chapter.chapterId,
                    chapterName = chapter.name,
                    page = mainViewModel.lastPage("online:${chapter.chapterId}"),
                    pageCount = source.pageCount
                )
            }
        }
    }

    fun navigateBack() {
        val target = if (backStack.isNotEmpty()) backStack.removeAt(backStack.lastIndex) else ROUTE_LIBRARY
        navForward = false
        when (route) {
            ROUTE_READER -> readerId?.let { mainViewModel.refreshProgress(it) }
            ROUTE_ONLINE_READER -> {
                onlineLoadJob?.cancel()
                onlineLoadJob = null
                onlineLoading = false
                onlineSource?.close()
                onlineSource = null
            }
            ROUTE_ALBUM -> mainViewModel.closeAlbum()
            else -> Unit
        }
        route = target
    }

    BackHandler(enabled = backStack.isNotEmpty() || route != ROUTE_LIBRARY) { navigateBack() }

    DisposableEffect(Unit) {
        onDispose { onlineSource?.close() }
    }

    val readerActive = route == ROUTE_READER || route == ROUTE_ONLINE_READER
    LaunchedEffect(readerActive) {
        if (!readerActive) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            mainViewModel.recordReadingMinutes(1)
        }
    }

    var handledResumeToken by remember { mutableIntStateOf(0) }
    LaunchedEffect(resumeLatestToken, library.isLoading) {
        if (resumeLatestToken <= handledResumeToken || library.isLoading) return@LaunchedEffect
        handledResumeToken = resumeLatestToken
        val latest = history.firstOrNull()
        when {
            latest != null && !latest.isOnline -> {
                val comic = mainViewModel.comic(latest.comicId)
                if (comic != null) {
                    readerId = comic.id
                    open(ROUTE_READER)
                }
            }
            latest != null && latest.isOnline -> {
                mainViewModel.openAlbum(latest.comicId)
                open(ROUTE_ALBUM)
            }
            else -> {
                library.items.firstOrNull()?.let { first ->
                    readerId = first.comic.id
                    open(ROUTE_READER)
                }
            }
        }
    }
    val launchAlpha by animateFloatAsState(
        targetValue = if (appEntered || !settings.animations) 1f else 0f,
        animationSpec = tween(durationMillis = if (settings.animations) 260 else 0, easing = FastOutSlowInEasing),
        label = "launchAlpha"
    )
    val launchScale by animateFloatAsState(
        targetValue = if (appEntered || !settings.animations) 1f else 0.92f,
        animationSpec = tween(durationMillis = if (settings.animations) 320 else 0, easing = FastOutSlowInEasing),
        label = "launchScale"
    )

    WristComicTheme(accentTheme = settings.accentTheme) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WristColors.Background)
                .graphicsLayer {
                    alpha = launchAlpha
                    scaleX = launchScale
                    scaleY = launchScale
                }
        ) {
        SwipeBackArea(
            enabled = !readerActive && route != ROUTE_LIBRARY,
            onBack = { navigateBack() }
        ) {
        AnimatedContent(
            targetState = route,
            transitionSpec = {
                if (!settings.animations) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else if (navForward) {
                    (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                        slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 5 } +
                        scaleIn(tween(280, easing = FastOutSlowInEasing), initialScale = 0.94f)) togetherWith
                        (fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                            slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 8 } +
                            scaleOut(tween(240, easing = FastOutSlowInEasing), targetScale = 0.94f))
                } else {
                    (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                        slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 8 } +
                        scaleIn(tween(260, easing = FastOutSlowInEasing), initialScale = 0.94f)) togetherWith
                        (fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                            slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 4 } +
                            scaleOut(tween(260, easing = FastOutSlowInEasing), targetScale = 0.92f))
                }
            },
            label = "route"
        ) { currentRoute ->
            when (currentRoute) {
                ROUTE_DISCOVER -> {
                    DiscoverScreen(
                        state = online,
                        listState = discoverListState,
                        onInit = mainViewModel::loadPopularIfIdle,
                        onQueryChange = mainViewModel::updateQuery,
                        onSearch = { keyword -> mainViewModel.search(keyword, reset = true) },
                        onShowPopular = { mainViewModel.loadPopular(1) },
                        onLoadMore = mainViewModel::loadMore,
                        onPreviousPage = mainViewModel::previousPage,
                        onOpenItem = { item ->
                            mainViewModel.openAlbum(item.id)
                            open(ROUTE_ALBUM)
                        },
                        onOpenOpds = { open(ROUTE_OPDS) },
                        onOpenSettings = { open(ROUTE_SETTINGS) },
                        onBack = { navigateBack() },
                        loadCover = { url, width -> mainViewModel.loadRemoteImage(url, width) }
                    )
                }

                ROUTE_ALBUM -> {
                    val album = online.album
                    val albumId = album?.id
                    LaunchedEffect(albumId, album?.chapters?.size) {
                        if (album != null && album.chapters.isNotEmpty()) {
                            mainViewModel.syncFavoriteIfTracked(album)
                        }
                    }
                    val isFav = remember(albumId, favorites) {
                        albumId != null && favorites.any { it.albumId == albumId }
                    }
                    val downloadedIds = remember(albumId, library.items, downloads) {
                        if (albumId != null) mainViewModel.downloadedChapterIds(albumId) else emptySet()
                    }
                    val lastReadChapterId = remember(albumId, online.album?.chapters) {
                        if (albumId != null) mainViewModel.lastOnlineChapterId(albumId) else null
                    }
                    AlbumScreen(
                        state = online,
                        downloads = downloads,
                        downloadedIds = downloadedIds,
                        lastReadChapterId = lastReadChapterId,
                        isFavorite = isFav,
                        onToggleFavorite = {
                            online.album?.let { mainViewModel.toggleFavorite(it) }
                        },
                        onBack = { navigateBack() },
                        onSelectGroup = mainViewModel::switchGroup,
                        onReadChapter = { chapter ->
                            val album = online.album
                            if (album != null) {
                                val chapters = album.chapters
                                val idx = chapters.indexOfFirst { it.chapterId == chapter.chapterId }
                                    .let { if (it >= 0) it else 0 }
                                val list = if (chapters.isEmpty()) listOf(chapter) else chapters
                                openOnlineChapter(
                                    albumId = album.id,
                                    albumName = album.name,
                                    coverUrl = album.coverUrl,
                                    chapters = list,
                                    index = idx,
                                    pushRoute = true
                                )
                            }
                        },
                        onDownloadChapters = { chapters ->
                            val album = online.album
                            if (album != null) {
                                mainViewModel.enqueueDownloads(album.id, album.name, chapters, album.coverUrl)
                            } else {
                                0
                            }
                        },
                        onOpenDownloads = { open(ROUTE_DOWNLOADS) },
                        loadCover = { url, width -> mainViewModel.loadRemoteImage(url, width) }
                    )
                }

                ROUTE_DOWNLOADS -> {
                    DownloadsScreen(
                        tasks = downloads,
                        onBack = { navigateBack() },
                        onRetryAlbum = mainViewModel::retryAlbumDownloads,
                        onCancelAlbum = mainViewModel::cancelAlbumDownloads,
                        onCancelAll = mainViewModel::cancelAllDownloads,
                        onRemoveAlbum = mainViewModel::removeAlbumDownloads
                    )
                }

                ROUTE_ONLINE_READER -> {
                    val source = onlineSource
                    if (onlineLoading) {
                        LoadingScreen(message = "正在加载 ${onlineChapterName.ifBlank { "章节" }}…")
                    } else if (source == null) {
                        ReaderUnavailable(
                            message = onlineError ?: "章节打不开",
                            onRetry = if (onlineChapterIndex in onlineChapters.indices) {
                                {
                                    openOnlineChapter(
                                        albumId = onlineAlbumId,
                                        albumName = onlineAlbumName,
                                        coverUrl = onlineAlbumCover,
                                        chapters = onlineChapters,
                                        index = onlineChapterIndex,
                                        pushRoute = false
                                    )
                                }
                            } else {
                                null
                            },
                            onBack = { navigateBack() }
                        )
                    } else {
                        val prevChapter = onlineChapters.getOrNull(onlineChapterIndex - 1)
                        val nextChapter = onlineChapters.getOrNull(onlineChapterIndex + 1)
                        val chapterItems = remember(onlineChapters) {
                            onlineChapters.map { ch ->
                                ChapterItem(id = ch.chapterId, title = ch.name, pageCount = ch.pageCount)
                            }
                        }
                        val nav = ChapterNavigation(
                            comicTitle = onlineAlbumName,
                            chapterTitle = onlineChapterName.ifBlank { onlineTitle },
                            chapters = chapterItems,
                            currentIndex = onlineChapterIndex,
                            hasPrev = prevChapter != null,
                            hasNext = nextChapter != null,
                            prevTitle = prevChapter?.name,
                            nextTitle = nextChapter?.name,
                            onPrev = if (prevChapter != null) {
                                {
                                    openOnlineChapter(
                                        albumId = onlineAlbumId,
                                        albumName = onlineAlbumName,
                                        coverUrl = onlineAlbumCover,
                                        chapters = onlineChapters,
                                        index = onlineChapterIndex - 1,
                                        pushRoute = false
                                    )
                                }
                            } else {
                                null
                            },
                            onNext = if (nextChapter != null) {
                                {
                                    openOnlineChapter(
                                        albumId = onlineAlbumId,
                                        albumName = onlineAlbumName,
                                        coverUrl = onlineAlbumCover,
                                        chapters = onlineChapters,
                                        index = onlineChapterIndex + 1,
                                        pushRoute = false
                                    )
                                }
                            } else {
                                null
                            },
                            onSelectChapter = if (onlineChapters.size > 1) {
                                { targetIdx ->
                                    if (targetIdx in onlineChapters.indices && targetIdx != onlineChapterIndex) {
                                        openOnlineChapter(
                                            albumId = onlineAlbumId,
                                            albumName = onlineAlbumName,
                                            coverUrl = onlineAlbumCover,
                                            chapters = onlineChapters,
                                            index = targetIdx,
                                            pushRoute = false
                                        )
                                    }
                                }
                            } else {
                                null
                            },
                            onPrefetchNext = nextChapter?.let { ch ->
                                { mainViewModel.prefetchOnlineChapter(onlineAlbumId, ch) }
                            }
                        )
                        key("online:$onlineChapterId") {
                            ReaderScreen(
                                comic = Comic(
                                    id = "online:$onlineChapterId",
                                    title = onlineTitle,
                                    kind = ComicKind.ONLINE,
                                    location = "online",
                                    pageCount = source.pageCount
                                ),
                                source = source,
                                initialPage = mainViewModel.lastPage("online:$onlineChapterId"),
                                settings = settings,
                                chapterNav = nav,
                                onReadingModeChange = mainViewModel::setReadingMode,
                                onDirectionChange = mainViewModel::setDirection,
                                onPageFitModeChange = mainViewModel::setPageFitMode,
                                onReaderBackgroundChange = mainViewModel::setReaderBackground,
                                onReaderBrightnessChange = mainViewModel::setReaderBrightness,
                                onNightInvertChange = mainViewModel::setNightInvert,
                                onWarmFilterChange = mainViewModel::setWarmFilter,
                                onAutoCropChange = mainViewModel::setAutoCropMargins,
                                onAutoScrollSpeedChange = mainViewModel::setAutoScrollSpeed,
                                onWristFlipChange = mainViewModel::setWristFlip,
                                onPageChanged = { page ->
                                    mainViewModel.savePage("online:$onlineChapterId", page, source.pageCount)
                                    mainViewModel.recordOnlineHistory(
                                        albumId = onlineAlbumId,
                                        albumName = onlineAlbumName,
                                        coverUrl = onlineAlbumCover,
                                        chapterId = onlineChapterId,
                                        chapterName = onlineChapterName,
                                        page = page,
                                        pageCount = source.pageCount
                                    )
                                },
                                onBack = { navigateBack() }
                            )
                        }
                    }
                }

                ROUTE_READER -> {
                    val comic = readerId?.let { mainViewModel.comic(it) }

                    if (comic == null) {
                        if (library.isLoading) {
                            LoadingScreen(message = "正在打开漫画…")
                        } else {
                            ReaderUnavailable(message = "漫画打不开", onBack = { navigateBack() })
                        }
                    } else {
                        val hasChapters = comic.chapters.isNotEmpty()
                        var activeChapterIndex by rememberSaveable(comic.id) {
                            mutableIntStateOf(mainViewModel.lastChapterIndex(comic))
                        }
                        val safeIndex = if (hasChapters) {
                            activeChapterIndex.coerceIn(0, comic.chapters.lastIndex)
                        } else {
                            -1
                        }
                        val activeChapter = if (hasChapters) comic.chapters[safeIndex] else null
                        val activeSourceKey = activeChapter?.id ?: comic.id

                        var localLoading by remember(activeSourceKey) { mutableStateOf(true) }
                        var localSource by remember(activeSourceKey) { mutableStateOf<ComicSource?>(null) }

                        LaunchedEffect(activeSourceKey) {
                            localLoading = true
                            if (activeChapter != null) {
                                mainViewModel.saveCurrentChapter(comic.id, activeChapter.id)
                            }
                            val opened = withContext(Dispatchers.IO) {
                                runCatching {
                                    if (activeChapter != null) {
                                        mainViewModel.openChapterSource(activeChapter)
                                    } else {
                                        mainViewModel.openSource(comic)
                                    }
                                }.getOrNull()
                            }
                            localSource = opened
                            localLoading = false
                            if (opened != null && opened.pageCount > 0) {
                                mainViewModel.recordLocalHistory(
                                    comic = comic,
                                    chapter = activeChapter,
                                    page = mainViewModel.lastPage(activeSourceKey),
                                    pageCount = opened.pageCount
                                )
                            }
                        }

                        DisposableEffect(activeSourceKey) {
                            onDispose { localSource?.close() }
                        }

                        val source = localSource
                        if (localLoading) {
                            val label = activeChapter?.title?.let { "正在打开 $it…" } ?: "正在打开漫画…"
                            LoadingScreen(message = label)
                        } else if (source == null || source.pageCount == 0) {
                            ReaderUnavailable(message = "漫画打不开", onBack = { navigateBack() })
                        } else {
                            val localChapterNav = if (activeChapter != null) {
                                val prevCh = comic.chapters.getOrNull(safeIndex - 1)
                                val nextCh = comic.chapters.getOrNull(safeIndex + 1)
                                val chapterItems = remember(comic.chapters) {
                                    comic.chapters.map { ch ->
                                        ChapterItem(id = ch.id, title = ch.title, pageCount = ch.pageCount)
                                    }
                                }
                                ChapterNavigation(
                                    comicTitle = comic.title,
                                    chapterTitle = activeChapter.title,
                                    chapters = chapterItems,
                                    currentIndex = safeIndex,
                                    hasPrev = prevCh != null,
                                    hasNext = nextCh != null,
                                    prevTitle = prevCh?.title,
                                    nextTitle = nextCh?.title,
                                    onPrev = if (prevCh != null) {
                                        { activeChapterIndex = safeIndex - 1 }
                                    } else {
                                        null
                                    },
                                    onNext = if (nextCh != null) {
                                        { activeChapterIndex = safeIndex + 1 }
                                    } else {
                                        null
                                    },
                                    onSelectChapter = if (comic.chapters.size > 1) {
                                        { targetIdx ->
                                            if (targetIdx in comic.chapters.indices && targetIdx != safeIndex) {
                                                activeChapterIndex = targetIdx
                                            }
                                        }
                                    } else {
                                        null
                                    }
                                )
                            } else {
                                null
                            }
                            val displayComic = if (activeChapter != null) {
                                Comic(
                                    id = activeChapter.id,
                                    title = "${comic.title} · ${activeChapter.title}",
                                    kind = activeChapter.kind,
                                    location = activeChapter.location,
                                    pageCount = source.pageCount
                                )
                            } else {
                                comic
                            }
                            key(activeSourceKey) {
                                ReaderScreen(
                                    comic = displayComic,
                                    source = source,
                                    initialPage = mainViewModel.lastPage(activeSourceKey),
                                    settings = settings,
                                    chapterNav = localChapterNav,
                                    onReadingModeChange = mainViewModel::setReadingMode,
                                    onDirectionChange = mainViewModel::setDirection,
                                    onPageFitModeChange = mainViewModel::setPageFitMode,
                                    onReaderBackgroundChange = mainViewModel::setReaderBackground,
                                    onReaderBrightnessChange = mainViewModel::setReaderBrightness,
                                    onNightInvertChange = mainViewModel::setNightInvert,
                                    onWarmFilterChange = mainViewModel::setWarmFilter,
                                    onAutoCropChange = mainViewModel::setAutoCropMargins,
                                    onAutoScrollSpeedChange = mainViewModel::setAutoScrollSpeed,
                                    onWristFlipChange = mainViewModel::setWristFlip,
                                    onPageChanged = { page ->
                                        mainViewModel.savePage(activeSourceKey, page, source.pageCount)
                                        mainViewModel.recordLocalHistory(
                                            comic = comic,
                                            chapter = activeChapter,
                                            page = page,
                                            pageCount = source.pageCount
                                        )
                                    },
                                    onBack = { navigateBack() }
                                )
                            }
                        }
                    }
                }

                ROUTE_SETTINGS -> {
                    SettingsScreen(
                        settings = settings,
                        storagePath = library.storagePath,
                        storageSummary = storageSummary,
                        comicCount = library.items.size,
                        apiBase = apiBase,
                        onBack = { navigateBack() },
                        onOpenAbout = {
                            aboutAutoCheckUpdate = false
                            open(ROUTE_ABOUT)
                        },
                        onOpenHelp = { open(ROUTE_HELP) },
                        onOpenWifiTransfer = { open(ROUTE_WIFI_TRANSFER) },
                        onOpenOpds = { open(ROUTE_OPDS) },
                        onCheckUpdate = {
                            aboutAutoCheckUpdate = true
                            open(ROUTE_ABOUT)
                        },
                        onReadingModeChange = mainViewModel::setReadingMode,
                        onPageFitModeChange = mainViewModel::setPageFitMode,
                        onDirectionChange = mainViewModel::setDirection,
                        onKeepScreenOnChange = mainViewModel::setKeepScreenOn,
                        onShowHintsChange = mainViewModel::setShowHints,
                        onAnimationsChange = mainViewModel::setAnimations,
                        onHapticsChange = mainViewModel::setHaptics,
                        onBetaUpdatesChange = mainViewModel::setBetaUpdates,
                        onUseUpdateMirrorChange = mainViewModel::setUseUpdateMirror,
                        onAccentThemeChange = mainViewModel::setAccentTheme,
                        onReaderBackgroundChange = mainViewModel::setReaderBackground,
                        onApiBaseChange = mainViewModel::setApiBase,
                        onResetApiBase = mainViewModel::resetApiBase,
                        onTestConnection = { mainViewModel.testConnection() },
                        onRefreshStorage = { mainViewModel.refreshStorageSummary() },
                        onClearTempCache = { mainViewModel.clearTempCache() },
                        onCleanupReadChapters = { mainViewModel.cleanupReadChapters() },
                        onClearAllProgress = mainViewModel::clearAllProgress
                    )
                }

                ROUTE_HELP -> {
                    HelpScreen(storagePath = library.storagePath, onBack = { navigateBack() })
                }

                ROUTE_ABOUT -> {
                    AboutScreen(
                        autoCheckUpdate = aboutAutoCheckUpdate,
                        betaUpdates = settings.betaUpdates,
                        useUpdateMirror = settings.useUpdateMirror,
                        readingStats = readingStats,
                        onBetaUpdatesChange = mainViewModel::setBetaUpdates,
                        onBack = {
                            aboutAutoCheckUpdate = false
                            navigateBack()
                        }
                    )
                }

                ROUTE_WIFI_TRANSFER -> {
                    WifiTransferScreen(
                        comicsDir = mainViewModel.comicsDir,
                        onFileReceived = { mainViewModel.refresh() },
                        onBack = { navigateBack() }
                    )
                }

                ROUTE_OPDS -> {
                    OpdsScreen(
                        initialConfig = opdsConfig,
                        comicsDir = mainViewModel.comicsDir,
                        onSaveConfig = mainViewModel::saveOpdsConfig,
                        onComicImported = { mainViewModel.refresh() },
                        onBack = { navigateBack() }
                    )
                }

                ROUTE_FAVORITES -> {
                    FavoritesScreen(
                        items = favorites,
                        checking = checkingFavorites,
                        listState = favoritesListState,
                        onOpenAlbum = { albumId ->
                            mainViewModel.openAlbum(albumId)
                            open(ROUTE_ALBUM)
                        },
                        onRemove = mainViewModel::removeFavorite,
                        onCheckUpdates = { mainViewModel.checkAllFavoriteUpdates() },
                        onBack = { navigateBack() },
                        loadCover = { url, width -> mainViewModel.loadRemoteImage(url, width) }
                    )
                }

                ROUTE_HISTORY -> {
                    val localCoverMap = remember(library.items) {
                        library.items.associate { it.comic.id to it.cover }
                    }
                    HistoryScreen(
                        items = history,
                        listState = historyListState,
                        localCovers = localCoverMap,
                        onOpenEntry = { entry ->
                            if (entry.isOnline) {
                                mainViewModel.openAlbum(entry.comicId)
                                open(ROUTE_ALBUM)
                            } else {
                                val targetComic = mainViewModel.comic(entry.comicId)
                                if (targetComic != null) {
                                    mainViewModel.markOpened(targetComic.id)
                                    readerId = targetComic.id
                                    open(ROUTE_READER)
                                }
                            }
                        },
                        onRemoveEntry = mainViewModel::removeHistory,
                        onClearAll = mainViewModel::clearHistory,
                        onBack = { navigateBack() },
                        loadRemoteCover = { url, width -> mainViewModel.loadRemoteImage(url, width) }
                    )
                }

                else -> {
                    val activeDownloadCount = downloads.count {
                        it.state == DownloadState.QUEUED || it.state == DownloadState.RUNNING
                    }
                    val favUpdatesCount = favorites.count { it.hasNewUpdate }
                    LibraryScreen(
                        state = library,
                        listState = libraryListState,
                        activeDownloadCount = activeDownloadCount,
                        favoriteUpdatesCount = favUpdatesCount,
                        onOpenComic = { comic ->
                            mainViewModel.markOpened(comic.id)
                            readerId = comic.id
                            open(ROUTE_READER)
                        },
                        onRefresh = { mainViewModel.refresh() },
                        onOpenDiscover = { open(ROUTE_DISCOVER) },
                        onOpenFavorites = { open(ROUTE_FAVORITES) },
                        onOpenHistory = { open(ROUTE_HISTORY) },
                        onOpenDownloads = { open(ROUTE_DOWNLOADS) },
                        onOpenSettings = { open(ROUTE_SETTINGS) },
                        onOpenHelp = { open(ROUTE_HELP) },
                        onOpenAbout = {
                            aboutAutoCheckUpdate = false
                            open(ROUTE_ABOUT)
                        },
                        onDeleteComic = { comic -> mainViewModel.deleteComic(comic) },
                        onDeleteChapter = { comic, chapter -> mainViewModel.deleteChapter(comic, chapter) }
                    )
                }
            }
        }
        }
        }
    }
}

@Composable
private fun LoadingScreen(message: String) {
    Box(
        modifier = Modifier.fillMaxSize().background(WristColors.Background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LoadingSpinner()
            AppText(text = message, style = WristType.Caption, color = WristColors.TextMuted)
        }
    }
}

@Composable
private fun ReaderUnavailable(
    message: String,
    onRetry: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(WristColors.Background).padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppText(text = "打不开", style = WristType.Title, color = WristColors.Text)
            AppText(text = message, style = WristType.Caption, color = WristColors.TextMuted)
            Spacer(Modifier.height(2.dp))
            if (onRetry != null) {
                PillButton(text = "重试", onClick = onRetry, selected = true)
            }
            PillButton(text = "返回", onClick = onBack)
        }
    }
}
