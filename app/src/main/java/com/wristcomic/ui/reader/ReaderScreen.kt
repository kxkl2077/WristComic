package com.wristcomic.ui.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Slider as MiuixSlider
import top.yukonga.miuix.kmp.basic.SmallTitle as MiuixSmallTitle
import top.yukonga.miuix.kmp.basic.Surface as MiuixSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyColumnDefaults
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.data.CachedPage
import com.wristcomic.data.Comic
import com.wristcomic.data.ComicSource
import com.wristcomic.data.PageCache
import com.wristcomic.data.PageFitMode
import com.wristcomic.data.ReaderBackground
import com.wristcomic.data.ReaderSettings
import com.wristcomic.data.ReadingDirection
import com.wristcomic.data.ReadingMode
import com.wristcomic.ui.components.AppIcon
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.LoadingSpinner
import com.wristcomic.ui.components.PillButton
import com.wristcomic.ui.components.StatusBadge
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class ChapterItem(
    val id: String,
    val title: String,
    val pageCount: Int = 0
)

data class ChapterNavigation(
    val comicTitle: String = "",
    val chapterTitle: String = "",
    val chapters: List<ChapterItem> = emptyList(),
    val currentIndex: Int = -1,
    val hasPrev: Boolean = false,
    val hasNext: Boolean = false,
    val prevTitle: String? = null,
    val nextTitle: String? = null,
    val onPrev: (() -> Unit)? = null,
    val onNext: (() -> Unit)? = null,
    val onSelectChapter: ((Int) -> Unit)? = null,
    val onPrefetchNext: (() -> Unit)? = null
) {
    val canPickChapter: Boolean
        get() = chapters.size > 1 && onSelectChapter != null
}

/** Non-state ratio tracker so decoding a page never triggers recomposition of sibling list items. */
private class RatioTracker {
    private val map = ConcurrentHashMap<Int, Float>()
    @Volatile
    var fallback: Float = 0.70f

    fun ratioFor(page: Int): Float = map[page] ?: fallback

    fun record(page: Int, ratio: Float) {
        val safe = ratio.coerceIn(0.35f, 1.8f)
        map[page] = safe
        fallback = (fallback * 0.7f + safe * 0.3f).coerceIn(0.35f, 1.8f)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ReaderScreen(
    comic: Comic,
    source: ComicSource,
    initialPage: Int,
    settings: ReaderSettings,
    chapterNav: ChapterNavigation? = null,
    onReadingModeChange: (ReadingMode) -> Unit,
    onDirectionChange: (ReadingDirection) -> Unit,
    onPageFitModeChange: (PageFitMode) -> Unit,
    onReaderBackgroundChange: (ReaderBackground) -> Unit = {},
    onReaderBrightnessChange: (Float) -> Unit = {},
    onNightInvertChange: (Boolean) -> Unit = {},
    onWarmFilterChange: (Float) -> Unit = {},
    onAutoCropChange: (Boolean) -> Unit = {},
    onAutoScrollSpeedChange: (Int) -> Unit = {},
    onWristFlipChange: (Boolean) -> Unit = {},
    onPageChanged: (Int) -> Unit,
    onBack: () -> Unit
) {
    val canvasColor = if (settings.readerBackground == ReaderBackground.SOFT_GRAY) {
        WristColors.ReaderSoftGray
    } else {
        WristColors.ReaderOled
    }
    val pageCount = source.pageCount
    if (pageCount <= 0) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(canvasColor),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppText("这本漫画没有可读的页面", style = WristType.Body, color = WristColors.TextMuted)
                PillButton(text = "返回", onClick = onBack, animate = false)
            }
        }
        return
    }

    val continuous = settings.readingMode == ReadingMode.CONTINUOUS
    val isRtl = settings.direction == ReadingDirection.RTL
    val fitWidth = settings.pageFitMode == PageFitMode.FIT_WIDTH
    val cropMargins = settings.autoCropMargins
    val imageColorFilter = remember(settings.nightInvert) {
        if (settings.nightInvert) {
            // Soft OLED inversion: pure white paper -> pure OLED black, ink -> comfortable 86% light gray
            ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        -0.86f, 0f, 0f, 0f, 220f,
                        0f, -0.86f, 0f, 0f, 220f,
                        0f, 0f, -0.86f, 0f, 220f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        } else {
            null
        }
    }

    var page by rememberSaveable(comic.id) {
        mutableStateOf(initialPage.coerceIn(0, pageCount - 1))
    }
    var chromeVisible by remember(comic.id) { mutableStateOf(false) }
    var optionsOpen by remember(comic.id) { mutableStateOf(false) }
    var chaptersOpen by remember(comic.id) { mutableStateOf(false) }
    var disguiseActive by remember { mutableStateOf(false) }
    var autoScrollPaused by remember(comic.id) { mutableStateOf(false) }
    var scrubPreviewPage by remember { mutableStateOf<Int?>(null) }
    var chromeInteractionTick by remember { mutableIntStateOf(0) }
    var toastMessage by remember(comic.id) {
        mutableStateOf<String?>(
            if (settings.showHints) {
                val label = chapterNav?.chapterTitle?.takeIf { it.isNotBlank() } ?: comic.title
                "$label · ${initialPage.coerceIn(0, pageCount - 1) + 1}/$pageCount"
            } else {
                null
            }
        )
    }
    var toastTick by remember(comic.id) { mutableIntStateOf(0) }

    val continuousListState = rememberLazyListState(initialFirstVisibleItemIndex = page)
    var continuousScale by remember(comic.id) { mutableFloatStateOf(1f) }
    var continuousPanX by remember(comic.id) { mutableFloatStateOf(0f) }

    var pagedImage by remember(comic.id) { mutableStateOf<CachedPage?>(null) }
    var pagedLeftNeighbor by remember(comic.id) { mutableStateOf<CachedPage?>(null) }
    var pagedRightNeighbor by remember(comic.id) { mutableStateOf<CachedPage?>(null) }
    var pagedLoading by remember(comic.id) { mutableStateOf(true) }
    var pagedRetryToken by remember(comic.id) { mutableIntStateOf(0) }
    var pagedScale by remember(comic.id) { mutableFloatStateOf(1f) }
    var pagedOffset by remember(comic.id) { mutableStateOf(Offset.Zero) }
    var horizontalDragOffset by remember(comic.id) { mutableFloatStateOf(0f) }

    val view = LocalView.current
    val activityWindow = remember(view) { view.context.findActivity()?.window }
    val latestHaptics by rememberUpdatedState(settings.haptics)
    fun hapticTick() {
        if (latestHaptics) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    // Apply independent reader window brightness and restore system default on exit.
    DisposableEffect(activityWindow) {
        val prevBrightness = activityWindow?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        onDispose {
            activityWindow?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = prevBrightness
                win.attributes = lp
            }
        }
    }
    LaunchedEffect(activityWindow, settings.readerBrightness) {
        activityWindow?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = if (settings.readerBrightness < 0f) {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            } else {
                settings.readerBrightness.coerceIn(0.08f, 1f)
            }
            win.attributes = lp
        }
    }

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var rotaryAccumulator by remember { mutableFloatStateOf(0f) }
    val ratioTracker = remember(comic.id) { RatioTracker() }

    // Derived boolean so zoom animations don't recompose ReaderScreen on every frame.
    val isZoomed by remember(comic.id, continuous) {
        derivedStateOf { (if (continuous) continuousScale else pagedScale) > 1.05f }
    }

    val scope = rememberCoroutineScope()
    var transformJob by remember { mutableStateOf<Job?>(null) }
    var scrollJob by remember { mutableStateOf<Job?>(null) }
    var swipeAnimJob by remember { mutableStateOf<Job?>(null) }
    var programmaticScrolling by remember { mutableStateOf(false) }

    val latestOnPageChanged by rememberUpdatedState(onPageChanged)
    val latestChapterNav by rememberUpdatedState(chapterNav)
    val latestPage by rememberUpdatedState(page)
    val latestIsRtl by rememberUpdatedState(isRtl)
    val latestChromeVisible by rememberUpdatedState(chromeVisible)
    val latestOptionsOpen by rememberUpdatedState(optionsOpen)
    val latestChaptersOpen by rememberUpdatedState(chaptersOpen)

    fun showToast(message: String) {
        toastMessage = message
        toastTick += 1
    }

    fun bumpChromeTimer() {
        chromeInteractionTick += 1
    }

    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    // Persist final page on exit even if user leaves mid-fling before debounce settles.
    DisposableEffect(comic.id) {
        onDispose { latestOnPageChanged(latestPage) }
    }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(optionsOpen, chaptersOpen) {
        if (!optionsOpen && !chaptersOpen) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    LaunchedEffect(toastTick, toastMessage) {
        if (toastMessage != null) {
            delay(1_800L)
            toastMessage = null
        }
    }

    LaunchedEffect(chromeVisible, optionsOpen, chaptersOpen, scrubPreviewPage, chromeInteractionTick) {
        if (chromeVisible && !optionsOpen && !chaptersOpen && scrubPreviewPage == null) {
            delay(5_000L)
            chromeVisible = false
        }
    }

    // Debounce SharedPreferences writes during rapid flinging
    LaunchedEffect(page) {
        delay(200L)
        latestOnPageChanged(page)
    }

    BackHandler(enabled = disguiseActive || optionsOpen || chaptersOpen) {
        when {
            disguiseActive -> disguiseActive = false
            chaptersOpen -> chaptersOpen = false
            else -> optionsOpen = false
        }
    }

    LaunchedEffect(comic.id, continuous, pageCount) {
        if (continuous) {
            continuousScale = 1f
            continuousPanX = 0f
            programmaticScrolling = true
            try {
                continuousListState.scrollToItem(page.coerceIn(0, pageCount - 1))
            } finally {
                programmaticScrolling = false
            }
            snapshotFlow {
                if (programmaticScrolling) return@snapshotFlow null
                val layout = continuousListState.layoutInfo
                val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
                layout.visibleItemsInfo
                    .filter { it.index in 0 until pageCount }
                    .minByOrNull { abs(it.offset + it.size / 2 - center) }
                    ?.index
            }
                .filterNotNull()
                .distinctUntilChanged()
                .collect { visiblePage ->
                    if (visiblePage != page) page = visiblePage
                }
        }
    }

    fun scrollContinuousTo(target: Int, animated: Boolean) {
        scrollJob?.cancel()
        scrollJob = scope.launch {
            programmaticScrolling = true
            try {
                if (animated && settings.animations) {
                    continuousListState.animateScrollToItem(target)
                } else {
                    continuousListState.scrollToItem(target)
                }
            } finally {
                programmaticScrolling = false
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasColor)
            .onSizeChanged { containerSize = it }
            .focusRequester(focusRequester)
            .focusable()
            .onRotaryScrollEvent { event ->
                if (optionsOpen || chaptersOpen) return@onRotaryScrollEvent false
                if (continuous) {
                    scope.launch {
                        continuousListState.scrollBy(event.verticalScrollPixels * 1.35f)
                    }
                    true
                } else {
                    val current = pagedImage
                    val cw = containerSize.width.toFloat()
                    val ch = containerSize.height.toFloat()
                    val baseSize = computePagedBaseSize(current, cw, ch, fitWidth)
                    val maxY = ((baseSize.height * pagedScale) - ch).coerceAtLeast(0f) / 2f
                    if (maxY > 4f) {
                        val delta = event.verticalScrollPixels * 1.35f
                        val newY = (pagedOffset.y - delta).coerceIn(-maxY, maxY)
                        val atBottom = pagedOffset.y <= -maxY + 2f && delta > 0f
                        val atTop = pagedOffset.y >= maxY - 2f && delta < 0f
                        if (atBottom || atTop) {
                            rotaryAccumulator += event.verticalScrollPixels
                            val threshold = 115f
                            if (rotaryAccumulator >= threshold) {
                                rotaryAccumulator = 0f
                                if (page < pageCount - 1) page += 1
                            } else if (rotaryAccumulator <= -threshold) {
                                rotaryAccumulator = 0f
                                if (page > 0) page -= 1
                            }
                        } else {
                            rotaryAccumulator = 0f
                            pagedOffset = pagedOffset.copy(y = newY)
                        }
                    } else {
                        rotaryAccumulator += event.verticalScrollPixels
                        val threshold = 96f
                        while (rotaryAccumulator >= threshold) {
                            rotaryAccumulator -= threshold
                            if (page < pageCount - 1) page += 1
                        }
                        while (rotaryAccumulator <= -threshold) {
                            rotaryAccumulator += threshold
                            if (page > 0) page -= 1
                        }
                    }
                    true
                }
            }
    ) {
        val viewportWidth = maxWidth
        val viewportHeight = maxHeight
        // ~1.55x screen width (595px on 384px watch -> inSampleSize=2 on 1500px pages -> 750px wide).
        // 4x faster decode & GPU texture upload while still ~2x supersampled for crisp zoom.
        val targetWidth = (constraints.maxWidth * 1.55f).roundToInt().coerceIn(540, 760)
        val density = LocalDensity.current

        val pagedBaseSize = remember(pagedImage, containerSize, fitWidth) {
            computePagedBaseSize(
                page = pagedImage,
                containerWidth = containerSize.width.toFloat(),
                containerHeight = containerSize.height.toFloat(),
                fitWidth = fitWidth
            )
        }

        fun clampContinuousPanX(rawX: Float, targetScale: Float): Float {
            val cw = containerSize.width.toFloat()
            val maxPan = ((cw * targetScale) - cw).coerceAtLeast(0f) / 2f
            return rawX.coerceIn(-maxPan, maxPan)
        }

        fun clampPagedOffset(raw: Offset, targetScale: Float, baseSize: Size = pagedBaseSize): Offset {
            val cw = containerSize.width.toFloat()
            val ch = containerSize.height.toFloat()
            val maxX = ((baseSize.width * targetScale) - cw).coerceAtLeast(0f) / 2f
            val maxY = ((baseSize.height * targetScale) - ch).coerceAtLeast(0f) / 2f
            return Offset(
                x = raw.x.coerceIn(-maxX, maxX),
                y = raw.y.coerceIn(-maxY, maxY)
            )
        }

        fun initialPagedOffsetFor(cached: CachedPage?): Offset {
            val cw = containerSize.width.toFloat()
            val ch = containerSize.height.toFloat()
            val base = computePagedBaseSize(cached, cw, ch, fitWidth)
            val maxY = (base.height - ch).coerceAtLeast(0f) / 2f
            return if (maxY > 1f) Offset(0f, maxY) else Offset.Zero
        }

        LaunchedEffect(page, fitWidth, pagedImage) {
            if (!continuous) {
                pagedScale = 1f
                pagedOffset = initialPagedOffsetFor(pagedImage)
            }
        }

        fun animateContinuousTransform(targetScale: Float, targetPanX: Float, verticalScrollDelta: Float = 0f) {
            transformJob?.cancel()
            transformJob = scope.launch {
                val startScale = continuousScale
                val startPanX = continuousPanX
                val clampedPan = clampContinuousPanX(targetPanX, targetScale)
                if (settings.animations) {
                    launch {
                        if (abs(verticalScrollDelta) > 2f) {
                            continuousListState.animateScrollBy(
                                value = verticalScrollDelta,
                                animationSpec = tween(180, easing = FastOutSlowInEasing)
                            )
                        }
                    }
                    animate(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = tween(180, easing = FastOutSlowInEasing)
                    ) { fraction, _ ->
                        continuousScale = startScale + (targetScale - startScale) * fraction
                        continuousPanX = startPanX + (clampedPan - startPanX) * fraction
                    }
                } else {
                    continuousScale = targetScale
                    continuousPanX = clampedPan
                    if (abs(verticalScrollDelta) > 2f) {
                        continuousListState.scrollBy(verticalScrollDelta)
                    }
                }
            }
        }

        fun animatePagedTransform(targetScale: Float, targetOffset: Offset) {
            transformJob?.cancel()
            transformJob = scope.launch {
                val startScale = pagedScale
                val startOffset = pagedOffset
                val clamped = clampPagedOffset(targetOffset, targetScale)
                if (settings.animations) {
                    animate(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = tween(180, easing = FastOutSlowInEasing)
                    ) { fraction, _ ->
                        pagedScale = startScale + (targetScale - startScale) * fraction
                        pagedOffset = Offset(
                            startOffset.x + (clamped.x - startOffset.x) * fraction,
                            startOffset.y + (clamped.y - startOffset.y) * fraction
                        )
                    }
                } else {
                    pagedScale = targetScale
                    pagedOffset = clamped
                }
            }
        }

        fun currentScaleValue(): Float = if (continuous) continuousScale else pagedScale

        fun setZoomPreset(target: Float) {
            hapticTick()
            if (continuous) {
                val clamped = target.coerceIn(1f, 4f)
                animateContinuousTransform(clamped, if (clamped <= 1.02f) 0f else continuousPanX)
            } else {
                val clamped = target.coerceIn(1f, 5f)
                val targetOff = if (clamped <= 1.02f) initialPagedOffsetFor(pagedImage) else pagedOffset
                animatePagedTransform(clamped, targetOff)
            }
            showToast(if (target <= 1.02f) "已还原 1×" else "缩放 ${formatScale(target)}")
        }

        fun cycleZoomPreset() {
            val s = currentScaleValue()
            val next = when {
                s < 1.4f -> 1.8f
                s < 2.3f -> 2.6f
                else -> 1f
            }
            setZoomPreset(next)
        }

        fun goToPage(target: Int) {
            val safe = target.coerceIn(0, pageCount - 1)
            val jump = abs(safe - page)
            if (safe != page) {
                hapticTick()
                page = safe
            }
            if (continuous) {
                scrollContinuousTo(safe, animated = jump <= 2)
            }
        }

        fun goNext() {
            if (page < pageCount - 1) {
                goToPage(page + 1)
            } else if (latestChapterNav?.hasNext == true) {
                latestChapterNav?.onNext?.invoke()
            } else {
                showToast("已是最后一页")
            }
        }

        fun goPrevious() {
            if (page > 0) {
                goToPage(page - 1)
            } else if (latestChapterNav?.hasPrev == true) {
                latestChapterNav?.onPrev?.invoke()
            } else {
                showToast("已是第一页")
            }
        }

        fun returnSwipeToCenter() {
            swipeAnimJob?.cancel()
            swipeAnimJob = scope.launch {
                if (settings.animations) {
                    animate(
                        initialValue = horizontalDragOffset,
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing)
                    ) { value, _ -> horizontalDragOffset = value }
                } else {
                    horizontalDragOffset = 0f
                }
            }
        }

        fun settlePagedSwipe(targetPage: Int, fingerDirection: Float, width: Float) {
            chromeVisible = false
            swipeAnimJob?.cancel()
            swipeAnimJob = scope.launch {
                val preloaded = PageCache.getCachedPage(comic.id, targetPage, targetWidth, cropMargins)
                    ?: withContext(Dispatchers.IO) {
                        PageCache.loadPage(source, comic.id, targetPage, targetWidth, cropMargins)
                    }
                if (fingerDirection > 0f && pagedLeftNeighbor == null && preloaded != null) {
                    pagedLeftNeighbor = preloaded
                } else if (fingerDirection < 0f && pagedRightNeighbor == null && preloaded != null) {
                    pagedRightNeighbor = preloaded
                }
                if (settings.animations) {
                    animate(
                        initialValue = horizontalDragOffset,
                        targetValue = fingerDirection * width,
                        animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
                    ) { value, _ -> horizontalDragOffset = value }
                }
                if (preloaded != null) {
                    pagedImage = preloaded
                    pagedLoading = false
                }
                pagedScale = 1f
                pagedOffset = initialPagedOffsetFor(preloaded)
                horizontalDragOffset = 0f
                hapticTick()
                page = targetPage
            }
        }

        // Prefetch next chapter silently when approaching the end of the current chapter
        var prefetchedForComic by remember(comic.id) { mutableStateOf(false) }
        LaunchedEffect(page, pageCount, comic.id) {
            if (!prefetchedForComic && pageCount > 0 && page >= (pageCount - 2).coerceAtLeast(0)) {
                prefetchedForComic = true
                latestChapterNav?.onPrefetchNext?.invoke()
            }
        }

        // Continuous auto-scroll loop (hands-free reading)
        LaunchedEffect(
            continuous,
            settings.autoScrollSpeed,
            autoScrollPaused,
            chromeVisible,
            optionsOpen,
            chaptersOpen,
            disguiseActive,
            comic.id
        ) {
            if (!continuous || settings.autoScrollSpeed <= 0 || autoScrollPaused ||
                chromeVisible || optionsOpen || chaptersOpen || disguiseActive
            ) {
                return@LaunchedEffect
            }
            val dpPerSec = when (settings.autoScrollSpeed) {
                1 -> 34f
                2 -> 64f
                else -> 108f
            }
            val pxPerSec = with(density) { dpPerSec.dp.toPx() }
            var lastNanos = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = now
                val moved = continuousListState.scrollBy(pxPerSec * dt)
                if (abs(moved) < 0.05f && !continuousListState.canScrollForward) {
                    autoScrollPaused = true
                    break
                }
            }
        }

        // Single-hand wrist-flick page turn via gyroscope sensor (with 900ms cooldown)
        DisposableEffect(settings.wristFlip, continuous, disguiseActive, optionsOpen, chaptersOpen) {
            if (!settings.wristFlip || disguiseActive || optionsOpen || chaptersOpen) {
                return@DisposableEffect onDispose {}
            }
            val sm = view.context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val gyro = sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
            if (sm == null || gyro == null) {
                return@DisposableEffect onDispose {}
            }
            var lastTriggerAt = 0L
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val now = System.currentTimeMillis()
                    if (now - lastTriggerAt < 900L) return
                    val gy = event.values[1]
                    val gz = event.values[2]
                    if (abs(gy) > 4.2f || abs(gz) > 4.8f) {
                        lastTriggerAt = now
                        hapticTick()
                        if (continuous) {
                            scope.launch {
                                val step = with(density) { (viewportHeight * 0.65f).toPx() }
                                continuousListState.animateScrollBy(step, tween(220, easing = FastOutSlowInEasing))
                            }
                        } else {
                            goNext()
                        }
                    }
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sm.registerListener(listener, gyro, SensorManager.SENSOR_DELAY_UI)
            onDispose { sm.unregisterListener(listener) }
        }

        // Load current paged image and immediate left/right neighbors so horizontal swiping is 100% seamless
        LaunchedEffect(page, targetWidth, continuous, pagedRetryToken, comic.id, isRtl, cropMargins) {
            if (!continuous) {
                val cached = PageCache.getCachedPage(comic.id, page, targetWidth, cropMargins)
                if (cached != null) {
                    pagedImage = cached
                    pagedLoading = false
                } else {
                    pagedLoading = true
                    val loaded = withContext(Dispatchers.IO) {
                        PageCache.loadPage(source, comic.id, page, targetWidth, cropMargins)
                    }
                    pagedImage = loaded
                    pagedLoading = false
                }

                val leftIdx = if (isRtl) page + 1 else page - 1
                val rightIdx = if (isRtl) page - 1 else page + 1
                pagedLeftNeighbor = if (leftIdx in 0 until pageCount) {
                    PageCache.getCachedPage(comic.id, leftIdx, targetWidth, cropMargins)
                        ?: withContext(Dispatchers.IO) {
                            PageCache.loadPage(source, comic.id, leftIdx, targetWidth, cropMargins)
                        }
                } else {
                    null
                }
                pagedRightNeighbor = if (rightIdx in 0 until pageCount) {
                    PageCache.getCachedPage(comic.id, rightIdx, targetWidth, cropMargins)
                        ?: withContext(Dispatchers.IO) {
                            PageCache.loadPage(source, comic.id, rightIdx, targetWidth, cropMargins)
                        }
                } else {
                    null
                }
            }

            // Wait briefly so rapid scrolling doesn't decode skipped intermediate pages
            delay(180L)
            val neighbors = listOf(page + 1, page + 2)
                .filter { it in 0 until pageCount }
            withContext(Dispatchers.IO) {
                neighbors.forEach { neighbour ->
                    if (PageCache.getCachedPage(comic.id, neighbour, targetWidth, cropMargins) == null) {
                        PageCache.loadPage(source, comic.id, neighbour, targetWidth, cropMargins)
                    }
                }
            }
        }

        // ---------------- Canvas ----------------
        if (continuous) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(comic.id) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            val touchSlop = viewConfiguration.touchSlop
                            var totalDx = 0f
                            var totalDy = 0f
                            var passedSlop = false
                            var multiTouchActive = false

                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break

                                if (pressed.size >= 2) {
                                    multiTouchActive = true
                                    transformJob?.cancel()
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    val oldScale = continuousScale
                                    val newScale = (oldScale * zoom).coerceIn(1f, 4f)
                                    val ratio = newScale / oldScale
                                    val centerX = size.width / 2f
                                    val centroidX = centroid.x - centerX
                                    val rawPanX = centroidX - (centroidX - continuousPanX) * ratio + pan.x
                                    continuousScale = newScale
                                    continuousPanX = clampContinuousPanX(rawPanX, newScale)
                                    if (abs(pan.y) > 0.5f) {
                                        scope.launch {
                                            continuousListState.scrollBy(-pan.y / newScale)
                                        }
                                    }
                                    pressed.forEach { it.consume() }
                                } else if (!multiTouchActive && continuousScale > 1.02f) {
                                    val change = pressed[0]
                                    val delta = change.positionChange()
                                    totalDx += delta.x
                                    totalDy += delta.y
                                    if (!passedSlop && (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop)) {
                                        passedSlop = true
                                    }
                                    if (passedSlop && abs(delta.x) > 0.2f) {
                                        continuousPanX = clampContinuousPanX(
                                            continuousPanX + delta.x,
                                            continuousScale
                                        )
                                        if (abs(delta.x) > abs(delta.y) * 1.4f) {
                                            change.consume()
                                        }
                                    }
                                }
                            }
                        }
                    }
            ) {
                LazyColumn(
                    state = continuousListState,
                    contentPadding = PaddingValues(
                        top = viewportHeight * 0.14f,
                        bottom = viewportHeight * 0.22f
                    ),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = continuousScale
                            scaleY = continuousScale
                            translationX = continuousPanX
                        }
                        .pointerInput(comic.id, pageCount) {
                            detectTapGestures(
                                onDoubleTap = { tap ->
                                    if (continuousScale > 1.05f) {
                                        animateContinuousTransform(1f, 0f)
                                    } else {
                                        val target = 2.2f
                                        val centerX = size.width / 2f
                                        val centerY = size.height / 2f
                                        val targetPanX = (centerX - tap.x) * (target - 1f)
                                        val verticalShift = (tap.y - centerY) * (target - 1f) / target
                                        animateContinuousTransform(target, targetPanX, verticalShift)
                                    }
                                },
                                onTap = { tap ->
                                    if (latestChaptersOpen) {
                                        chaptersOpen = false
                                        return@detectTapGestures
                                    }
                                    if (latestOptionsOpen) {
                                        optionsOpen = false
                                        return@detectTapGestures
                                    }
                                    if (latestChromeVisible) {
                                        chromeVisible = false
                                        return@detectTapGestures
                                    }
                                    if (continuousScale > 1.05f) {
                                        chromeVisible = true
                                        bumpChromeTimer()
                                        return@detectTapGestures
                                    }
                                    val topZone = size.height * 0.26f
                                    val bottomZone = size.height * 0.74f
                                    when {
                                        tap.y < topZone -> {
                                            scope.launch {
                                                val step = -size.height * 0.68f
                                                if (settings.animations) {
                                                    continuousListState.animateScrollBy(
                                                        step,
                                                        tween(180, easing = FastOutSlowInEasing)
                                                    )
                                                } else {
                                                    continuousListState.scrollBy(step)
                                                }
                                            }
                                        }
                                        tap.y > bottomZone -> {
                                            scope.launch {
                                                val step = size.height * 0.68f
                                                if (settings.animations) {
                                                    continuousListState.animateScrollBy(
                                                        step,
                                                        tween(180, easing = FastOutSlowInEasing)
                                                    )
                                                } else {
                                                    continuousListState.scrollBy(step)
                                                }
                                            }
                                        }
                                        else -> {
                                            chromeVisible = true
                                            bumpChromeTimer()
                                        }
                                    }
                                }
                            )
                        }
                ) {
                    items(count = pageCount, key = { it }) { pageIndex ->
                        ContinuousPage(
                            source = source,
                            comicId = comic.id,
                            page = pageIndex,
                            targetWidth = targetWidth,
                            cropMargins = cropMargins,
                            colorFilter = imageColorFilter,
                            ratioTracker = ratioTracker
                        )
                    }
                    item(key = "chapter_footer") {
                        ChapterEndFooter(
                            pageCount = pageCount,
                            chapterNav = chapterNav,
                            onBack = onBack
                        )
                    }
                }
            }
        } else {
            // ---------------- Paged Mode ----------------
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(comic.id, pageCount, fitWidth) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            val touchSlop = viewConfiguration.touchSlop
                            var totalDx = 0f
                            var totalDy = 0f
                            var passedSlop = false
                            var wasMultiTouch = false
                            var isSwipingPage = false
                            var horizontalSwipe = 0f
                            var edgeOverscroll = 0f

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break

                                val cw = size.width.toFloat()
                                val ch = size.height.toFloat()
                                val currentBase = computePagedBaseSize(pagedImage, cw, ch, fitWidth)

                                if (pressed.size >= 2) {
                                    wasMultiTouch = true
                                    isSwipingPage = false
                                    horizontalSwipe = 0f
                                    horizontalDragOffset = 0f
                                    transformJob?.cancel()

                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    val oldScale = pagedScale
                                    val newScale = (oldScale * zoom).coerceIn(1f, 5f)
                                    val ratio = newScale / oldScale
                                    val center = Offset(cw / 2f, ch / 2f)
                                    val centroidFromCenter = centroid - center
                                    val raw = Offset(
                                        x = centroidFromCenter.x -
                                            (centroidFromCenter.x - pagedOffset.x) * ratio + pan.x,
                                        y = centroidFromCenter.y -
                                            (centroidFromCenter.y - pagedOffset.y) * ratio + pan.y
                                    )
                                    pagedScale = newScale
                                    pagedOffset = clampPagedOffset(raw, newScale, currentBase)
                                    pressed.forEach { it.consume() }
                                } else if (!wasMultiTouch) {
                                    val change = pressed[0]
                                    val delta = change.positionChange()
                                    totalDx += delta.x
                                    totalDy += delta.y
                                    if (!passedSlop && (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop)) {
                                        passedSlop = true
                                    }

                                    if (passedSlop) {
                                        val maxX = ((currentBase.width * pagedScale) - cw).coerceAtLeast(0f) / 2f
                                        val maxY = ((currentBase.height * pagedScale) - ch).coerceAtLeast(0f) / 2f
                                        val canPanX = maxX > 2f
                                        val canPanY = maxY > 2f

                                        if (!isSwipingPage) {
                                            val mostlyHorizontal = abs(totalDx) > abs(totalDy) * 1.15f
                                            if (!canPanX && mostlyHorizontal) {
                                                isSwipingPage = true
                                                swipeAnimJob?.cancel()
                                            } else if (canPanX || canPanY) {
                                                val atLeftEdge = pagedOffset.x >= maxX - 1f && delta.x > 0f
                                                val atRightEdge = pagedOffset.x <= -maxX + 1f && delta.x < 0f
                                                if ((atLeftEdge || atRightEdge) && abs(delta.x) > abs(delta.y) * 1.35f) {
                                                    edgeOverscroll += delta.x
                                                    if (abs(edgeOverscroll) > cw * 0.14f) {
                                                        isSwipingPage = true
                                                        horizontalSwipe = edgeOverscroll * 0.5f
                                                        swipeAnimJob?.cancel()
                                                    }
                                                } else {
                                                    edgeOverscroll = 0f
                                                }
                                                if (!isSwipingPage) {
                                                    pagedOffset = clampPagedOffset(
                                                        Offset(pagedOffset.x + delta.x, pagedOffset.y + delta.y),
                                                        pagedScale,
                                                        currentBase
                                                    )
                                                }
                                            }
                                        }

                                        if (isSwipingPage) {
                                            horizontalSwipe += delta.x
                                            horizontalDragOffset = horizontalSwipe.coerceIn(-cw, cw)
                                        }
                                        change.consume()
                                    }
                                }
                            }

                            if (isSwipingPage) {
                                val cw = size.width.toFloat()
                                val threshold = cw * 0.16f
                                if (abs(horizontalSwipe) >= threshold) {
                                    val movedRight = horizontalSwipe > 0f
                                    val goingNext = if (latestIsRtl) movedRight else !movedRight
                                    val current = latestPage
                                    if (goingNext) {
                                        if (current < pageCount - 1) {
                                            settlePagedSwipe(
                                                targetPage = current + 1,
                                                fingerDirection = if (movedRight) 1f else -1f,
                                                width = cw
                                            )
                                        } else {
                                            returnSwipeToCenter()
                                            if (latestChapterNav?.hasNext == true) {
                                                showToast("点底部「下一话」继续")
                                            } else {
                                                showToast("已是最后一页")
                                            }
                                        }
                                    } else {
                                        if (current > 0) {
                                            settlePagedSwipe(
                                                targetPage = current - 1,
                                                fingerDirection = if (movedRight) 1f else -1f,
                                                width = cw
                                            )
                                        } else {
                                            returnSwipeToCenter()
                                            if (latestChapterNav?.hasPrev == true) {
                                                showToast("点工具栏可切回上一话")
                                            } else {
                                                showToast("已是第一页")
                                            }
                                        }
                                    }
                                } else {
                                    returnSwipeToCenter()
                                }
                            } else if (horizontalDragOffset != 0f) {
                                returnSwipeToCenter()
                            }
                        }
                    }
                    .pointerInput(comic.id, pageCount, fitWidth) {
                        detectTapGestures(
                            onDoubleTap = { tap ->
                                if (pagedScale > 1.05f) {
                                    animatePagedTransform(1f, initialPagedOffsetFor(pagedImage))
                                } else {
                                    val targetScale = 2.4f
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val targetOffset = clampPagedOffset(
                                        (tap - center) * (1f - targetScale) + pagedOffset * targetScale,
                                        targetScale
                                    )
                                    animatePagedTransform(targetScale, targetOffset)
                                }
                            },
                            onTap = { tap ->
                                if (latestChaptersOpen) {
                                    chaptersOpen = false
                                    return@detectTapGestures
                                }
                                if (latestOptionsOpen) {
                                    optionsOpen = false
                                    return@detectTapGestures
                                }
                                if (latestChromeVisible) {
                                    chromeVisible = false
                                    return@detectTapGestures
                                }
                                if (pagedScale > 1.05f) {
                                    chromeVisible = true
                                    bumpChromeTimer()
                                    return@detectTapGestures
                                }
                                val width = size.width.toFloat()
                                val edge = width * 0.28f
                                when {
                                    tap.x < edge -> if (latestIsRtl) goNext() else goPrevious()
                                    tap.x > width - edge -> if (latestIsRtl) goPrevious() else goNext()
                                    else -> {
                                        chromeVisible = true
                                        bumpChromeTimer()
                                    }
                                }
                            }
                        )
                    }
            ) {
                val pageSpanPx = if (containerSize.width > 0) {
                    containerSize.width.toFloat()
                } else {
                    with(density) { viewportWidth.toPx() }
                }

                // Seamless left neighbor attached flush to the left edge during rightward drag
                val leftPage = pagedLeftNeighbor
                if (horizontalDragOffset > 0.5f && leftPage != null) {
                    val leftBase = computePagedBaseSize(
                        leftPage,
                        pageSpanPx,
                        with(density) { viewportHeight.toPx() },
                        fitWidth
                    )
                    val leftInitOff = initialPagedOffsetFor(leftPage)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationX = horizontalDragOffset - pageSpanPx
                                translationY = leftInitOff.y
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val mod = if (leftBase.width > 0f && leftBase.height > 0f) {
                            with(density) {
                                Modifier.requiredSize(leftBase.width.toDp(), leftBase.height.toDp())
                            }
                        } else {
                            Modifier.fillMaxSize()
                        }
                        Image(
                            bitmap = leftPage.imageBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            filterQuality = FilterQuality.Low,
                            colorFilter = imageColorFilter,
                            modifier = mod
                        )
                    }
                }

                // Seamless right neighbor attached flush to the right edge during leftward drag
                val rightPage = pagedRightNeighbor
                if (horizontalDragOffset < -0.5f && rightPage != null) {
                    val rightBase = computePagedBaseSize(
                        rightPage,
                        pageSpanPx,
                        with(density) { viewportHeight.toPx() },
                        fitWidth
                    )
                    val rightInitOff = initialPagedOffsetFor(rightPage)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationX = horizontalDragOffset + pageSpanPx
                                translationY = rightInitOff.y
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val mod = if (rightBase.width > 0f && rightBase.height > 0f) {
                            with(density) {
                                Modifier.requiredSize(rightBase.width.toDp(), rightBase.height.toDp())
                            }
                        } else {
                            Modifier.fillMaxSize()
                        }
                        Image(
                            bitmap = rightPage.imageBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            filterQuality = FilterQuality.Low,
                            colorFilter = imageColorFilter,
                            modifier = mod
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = pagedScale
                            scaleY = pagedScale
                            translationX = pagedOffset.x + horizontalDragOffset
                            translationY = pagedOffset.y
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val current = pagedImage
                    if (current != null) {
                        val imageMod = if (pagedBaseSize.width > 0f && pagedBaseSize.height > 0f) {
                            with(density) {
                                Modifier.requiredSize(pagedBaseSize.width.toDp(), pagedBaseSize.height.toDp())
                            }
                        } else {
                            Modifier.fillMaxSize()
                        }
                        Image(
                            bitmap = current.imageBitmap,
                            contentDescription = "第 ${page + 1} 页",
                            contentScale = ContentScale.FillBounds,
                            filterQuality = FilterQuality.Low,
                            colorFilter = imageColorFilter,
                            modifier = imageMod
                        )
                    }
                }

                if (pagedLoading) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(10.dp)
                    ) {
                        LoadingSpinner(size = 24.dp)
                    }
                } else if (pagedImage == null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(18.dp))
                            .background(WristColors.Scrim)
                            .clickable { pagedRetryToken += 1 }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppText("第 ${page + 1} 页加载失败", style = WristType.Label, color = WristColors.Text)
                        AppText("轻点重试", style = WristType.Caption, color = WristColors.Accent)
                    }
                }

                if (!chromeVisible && !optionsOpen && !chaptersOpen && page == pageCount - 1 && chapterNav?.hasNext == true) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = viewportHeight * 0.13f)
                            .clip(RoundedCornerShape(50))
                            .background(WristColors.Accent)
                            .clickable { chapterNav.onNext?.invoke() }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        AppText("下一话 →", style = WristType.Label, color = WristColors.OnAccent, maxLines = 1)
                    }
                }
            }
        }

        // ---------------- Warm Eye-Care Tint Overlay ----------------
        if (settings.warmFilter > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFFF9800).copy(alpha = (settings.warmFilter * 0.28f).coerceIn(0f, 0.30f)))
            )
        }

        // ---------------- Minimal Immersive Indicators ----------------
        if (!chromeVisible && !optionsOpen && !chaptersOpen && !disguiseActive) {
            if (continuous && settings.autoScrollSpeed > 0) {
                MiuixSurface(
                    onClick = {
                        hapticTick()
                        autoScrollPaused = !autoScrollPaused
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = viewportHeight * 0.055f),
                    shape = SmoothRoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.62f)
                ) {
                    AppText(
                        text = if (autoScrollPaused) "滚屏已暂停 · 点继续" else "自动滚屏中 · 点暂停",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        style = WristType.Overline,
                        color = if (autoScrollPaused) WristColors.TextSecondary else WristColors.AccentSoft,
                        maxLines = 1
                    )
                }
            } else if (isZoomed) {
                ZoomResetBadge(
                    scaleProvider = ::currentScaleValue,
                    onReset = { setZoomPreset(1f) },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = viewportHeight * 0.06f)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = viewportHeight * 0.03f)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.58f))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                val indicatorText = chapterNav?.chapterTitle?.takeIf { it.isNotBlank() && chapterNav.canPickChapter }
                    ?.let { "${it.take(8)} · ${page + 1}/$pageCount" }
                    ?: "${page + 1}/$pageCount"
                AppText(
                    text = indicatorText,
                    style = WristType.Overline,
                    color = WristColors.Text.copy(alpha = 0.82f),
                    maxLines = 1
                )
            }
        }

        // ---------------- Transient Toast Pill ----------------
        val animMs = if (settings.animations) 200 else 0
        val enterAnim = fadeIn(animationSpec = tween(animMs, easing = FastOutSlowInEasing))
        val exitAnim = fadeOut(animationSpec = tween(animMs, easing = FastOutSlowInEasing))
        val topHudEnter = fadeIn(tween(animMs, easing = FastOutSlowInEasing)) +
            slideInVertically(tween(animMs, easing = FastOutSlowInEasing)) { -it / 2 }
        val topHudExit = fadeOut(tween(animMs, easing = FastOutSlowInEasing)) +
            slideOutVertically(tween(animMs, easing = FastOutSlowInEasing)) { -it / 2 }
        val bottomHudEnter = fadeIn(tween(animMs, easing = FastOutSlowInEasing)) +
            slideInVertically(tween(animMs, easing = FastOutSlowInEasing)) { it / 2 }
        val bottomHudExit = fadeOut(tween(animMs, easing = FastOutSlowInEasing)) +
            slideOutVertically(tween(animMs, easing = FastOutSlowInEasing)) { it / 2 }
        val sheetEnter = fadeIn(tween(animMs, easing = FastOutSlowInEasing)) +
            scaleIn(tween(animMs, easing = FastOutSlowInEasing), initialScale = 0.94f)
        val sheetExit = fadeOut(tween(animMs, easing = FastOutSlowInEasing)) +
            scaleOut(tween(animMs, easing = FastOutSlowInEasing), targetScale = 0.94f)

        AnimatedVisibility(
            visible = toastMessage != null && !optionsOpen && !chaptersOpen,
            enter = enterAnim,
            exit = exitAnim,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
        ) {
            MiuixSurface(
                shape = SmoothRoundedCornerShape(16.dp),
                color = WristColors.HudSurface
            ) {
                AppText(
                    text = toastMessage.orEmpty(),
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                    style = WristType.Caption,
                    color = WristColors.Text,
                    maxLines = 1
                )
            }
        }

        // ---------------- Top HUD Bar ----------------
        AnimatedVisibility(
            visible = chromeVisible && !optionsOpen && !chaptersOpen,
            enter = topHudEnter,
            exit = topHudExit,
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier.padding(top = viewportHeight * 0.045f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val topLabel = chapterNav?.chapterTitle?.takeIf { it.isNotBlank() } ?: comic.title
                MiuixSurface(
                    modifier = Modifier.width(viewportWidth * 0.56f),
                    shape = SmoothRoundedCornerShape(14.dp),
                    color = WristColors.HudSurface
                ) {
                    AppText(
                        text = topLabel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        style = WristType.Overline,
                        color = WristColors.Text.copy(alpha = 0.9f),
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }

                Row(
                    modifier = Modifier.width(viewportWidth * 0.74f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiuixIconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(36.dp)
                            .semantics { contentDescription = "返回" },
                        backgroundColor = WristColors.HudSurface,
                        cornerRadius = 18.dp,
                        minHeight = 36.dp,
                        minWidth = 36.dp
                    ) {
                        AppIcon(
                            image = Icons.AutoMirrored.Filled.ArrowBack,
                            tint = WristColors.Text,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    ZoomCycleButton(
                        scaleProvider = ::currentScaleValue,
                        onClick = {
                            bumpChromeTimer()
                            cycleZoomPreset()
                        }
                    )

                    MiuixButton(
                        onClick = {
                            bumpChromeTimer()
                            optionsOpen = true
                        },
                        modifier = Modifier
                            .size(width = 50.dp, height = 36.dp)
                            .semantics { contentDescription = "阅读选项" },
                        cornerRadius = 18.dp,
                        minWidth = 50.dp,
                        minHeight = 36.dp,
                        insideMargin = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        colors = MiuixButtonDefaults.buttonColors(
                            color = WristColors.HudSurface
                        )
                    ) {
                        AppText(
                            text = "选项",
                            style = WristType.Caption,
                            color = WristColors.AccentSoft,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // ---------------- Bottom HUD Card (Single Chapter Picker Entry) ----------------
        AnimatedVisibility(
            visible = chromeVisible && !optionsOpen && !chaptersOpen,
            enter = bottomHudEnter,
            exit = bottomHudExit,
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val displayPage = scrubPreviewPage ?: page
            val hasChapterBar = chapterNav != null && (chapterNav.canPickChapter || chapterNav.hasPrev || chapterNav.hasNext)
            MiuixCard(
                modifier = Modifier
                    .padding(bottom = viewportHeight * 0.085f)
                    .width(viewportWidth * 0.76f),
                cornerRadius = 22.dp,
                color = WristColors.HudSurface,
                insideMargin = PaddingValues(horizontal = 7.dp, vertical = 7.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MiuixIconButton(
                            onClick = {
                                bumpChromeTimer()
                                goPrevious()
                            },
                            modifier = Modifier
                                .size(28.dp)
                                .semantics { contentDescription = "上一页" },
                            backgroundColor = MiuixTheme.colorScheme.secondaryContainer,
                            cornerRadius = 14.dp,
                            minHeight = 28.dp,
                            minWidth = 28.dp
                        ) {
                            AppIcon(
                                image = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                tint = WristColors.Text,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        AppText(
                            text = if (scrubPreviewPage != null) {
                                "跳至 ${displayPage + 1} / $pageCount"
                            } else {
                                "${displayPage + 1} / $pageCount"
                            },
                            style = WristType.Caption,
                            color = if (scrubPreviewPage != null) WristColors.Accent else WristColors.Text,
                            maxLines = 1
                        )

                        MiuixIconButton(
                            onClick = {
                                bumpChromeTimer()
                                goNext()
                            },
                            modifier = Modifier
                                .size(28.dp)
                                .semantics { contentDescription = "下一页" },
                            backgroundColor = MiuixTheme.colorScheme.secondaryContainer,
                            cornerRadius = 14.dp,
                            minHeight = 28.dp,
                            minWidth = 28.dp
                        ) {
                            AppIcon(
                                image = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                tint = WristColors.Text,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    PageScrubber(
                        page = displayPage,
                        pageCount = pageCount,
                        onPreview = { target ->
                            if (scrubPreviewPage != target) hapticTick()
                            scrubPreviewPage = target
                            bumpChromeTimer()
                        },
                        onCommit = { target ->
                            scrubPreviewPage = null
                            bumpChromeTimer()
                            goToPage(target)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (hasChapterBar) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompactHudChip(
                                label = "上话",
                                enabled = chapterNav.hasPrev,
                                highlight = false,
                                onClick = {
                                    hapticTick()
                                    chromeVisible = false
                                    chapterNav.onPrev?.invoke()
                                },
                                modifier = Modifier.weight(0.85f)
                            )
                            if (chapterNav.canPickChapter) {
                                val idxLabel = if (chapterNav.currentIndex >= 0) {
                                    "选话 ${chapterNav.currentIndex + 1}/${chapterNav.chapters.size}"
                                } else {
                                    "选话"
                                }
                                CompactHudChip(
                                    label = idxLabel,
                                    enabled = true,
                                    highlight = true,
                                    onClick = {
                                        hapticTick()
                                        bumpChromeTimer()
                                        chaptersOpen = true
                                    },
                                    modifier = Modifier.weight(1.55f)
                                )
                            }
                            CompactHudChip(
                                label = "下话",
                                enabled = chapterNav.hasNext,
                                highlight = false,
                                onClick = {
                                    hapticTick()
                                    chromeVisible = false
                                    chapterNav.onNext?.invoke()
                                },
                                modifier = Modifier.weight(0.85f)
                            )
                        }
                    }
                }
            }
        }

        // ---------------- Quick Reader Options Sheet ----------------
        AnimatedVisibility(
            visible = optionsOpen,
            enter = sheetEnter,
            exit = sheetExit,
            modifier = Modifier.fillMaxSize()
        ) {
            ReaderOptionsOverlay(
                settings = settings,
                activeScale = currentScaleValue(),
                onReadingModeChange = { mode ->
                    onReadingModeChange(mode)
                    showToast(if (mode == ReadingMode.CONTINUOUS) "已切换为长条连读" else "已切换为单页翻页")
                },
                onPageFitModeChange = { mode ->
                    onPageFitModeChange(mode)
                    showToast(if (mode == PageFitMode.FIT_WIDTH) "单页：撑满宽度" else "单页：适应整页")
                },
                onDirectionChange = { dir ->
                    onDirectionChange(dir)
                    showToast(if (dir == ReadingDirection.RTL) "翻页方向：右→左" else "翻页方向：左→右")
                },
                onSelectZoom = { zoom ->
                    setZoomPreset(zoom)
                },
                onReaderBackgroundChange = { bg ->
                    hapticTick()
                    onReaderBackgroundChange(bg)
                    showToast("背景：${bg.label}")
                },
                onReaderBrightnessChange = { level ->
                    onReaderBrightnessChange(level)
                },
                onNightInvertChange = { enabled ->
                    hapticTick()
                    onNightInvertChange(enabled)
                    showToast(if (enabled) "已开启 OLED 夜间反色" else "已关闭夜间反色")
                },
                onWarmFilterChange = { level ->
                    onWarmFilterChange(level)
                },
                onAutoCropChange = { enabled ->
                    hapticTick()
                    onAutoCropChange(enabled)
                    showToast(if (enabled) "已开启智能切白边" else "已关闭智能切白边")
                },
                onAutoScrollSpeedChange = { speed ->
                    hapticTick()
                    autoScrollPaused = false
                    onAutoScrollSpeedChange(speed)
                    val label = when (speed) {
                        1 -> "自动滚屏：慢速"
                        2 -> "自动滚屏：中速"
                        3 -> "自动滚屏：快速"
                        else -> "已关闭自动滚屏"
                    }
                    showToast(label)
                },
                onWristFlipChange = { enabled ->
                    hapticTick()
                    onWristFlipChange(enabled)
                    showToast(if (enabled) "已开启甩腕翻页" else "已关闭甩腕翻页")
                },
                onTriggerDisguise = {
                    hapticTick()
                    optionsOpen = false
                    chromeVisible = false
                    disguiseActive = true
                },
                onClose = {
                    optionsOpen = false
                    chromeVisible = false
                }
            )
        }

        // ---------------- In-Reader Chapter Picker Overlay ----------------
        AnimatedVisibility(
            visible = chaptersOpen && chapterNav?.canPickChapter == true,
            enter = sheetEnter,
            exit = sheetExit,
            modifier = Modifier.fillMaxSize()
        ) {
            chapterNav?.let { nav ->
                ChapterPickerOverlay(
                    comicTitle = nav.comicTitle.ifBlank { comic.title },
                    chapters = nav.chapters,
                    currentIndex = nav.currentIndex,
                    onSelect = { index ->
                        chaptersOpen = false
                        chromeVisible = false
                        nav.onSelectChapter?.invoke(index)
                    },
                    onClose = {
                        chaptersOpen = false
                    }
                )
            }
        }

        // ---------------- Disguise Watch Face Overlay (Double-Tap to Restore) ----------------
        AnimatedVisibility(
            visible = disguiseActive,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(160)),
            modifier = Modifier.fillMaxSize()
        ) {
            DisguiseWatchOverlay(
                onRestore = {
                    hapticTick()
                    disguiseActive = false
                }
            )
        }
    }
}

@Composable
private fun DisguiseWatchOverlay(
    onRestore: () -> Unit
) {
    val view = LocalView.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val batteryPct = remember {
        runCatching {
            val bm = view.context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100)
        }.getOrNull()
    }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1_000L)
        }
    }
    val timeText = remember(now) { now.format(DateTimeFormatter.ofPattern("HH:mm")) }
    val secText = remember(now) { now.format(DateTimeFormatter.ofPattern("ss")) }
    val dateText = remember(now) { now.format(DateTimeFormatter.ofPattern("MM月dd日 EEE")) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onRestore() })
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outer = min(cx, cy) - 6.dp.toPx()
            for (i in 0 until 60) {
                val angle = (i * 6.0 - 90.0) * PI / 180.0
                val isHour = i % 5 == 0
                val len = if (isHour) 8.dp.toPx() else 3.5.dp.toPx()
                val start = outer - len
                drawLine(
                    color = if (isHour) Color.White.copy(alpha = 0.52f) else Color.White.copy(alpha = 0.16f),
                    start = Offset(cx + (start * cos(angle)).toFloat(), cy + (start * sin(angle)).toFloat()),
                    end = Offset(cx + (outer * cos(angle)).toFloat(), cy + (outer * sin(angle)).toFloat()),
                    strokeWidth = if (isHour) 1.8.dp.toPx() else 1.dp.toPx()
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AppText(
                text = dateText,
                style = WristType.Caption,
                color = Color.White.copy(alpha = 0.58f),
                maxLines = 1
            )
            Row(verticalAlignment = Alignment.Bottom) {
                AppText(
                    text = timeText,
                    style = WristType.Hero.copy(fontSize = 40.sp, lineHeight = 44.sp),
                    color = Color.White,
                    maxLines = 1
                )
                Spacer(Modifier.width(3.dp))
                AppText(
                    text = secText,
                    style = WristType.Caption,
                    color = WristColors.AccentSoft,
                    modifier = Modifier.padding(bottom = 6.dp),
                    maxLines = 1
                )
            }
            if (batteryPct != null) {
                AppText(
                    text = "电量 $batteryPct%",
                    style = WristType.Overline,
                    color = Color.White.copy(alpha = 0.42f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ZoomResetBadge(
    scaleProvider: () -> Float,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentScale = scaleProvider()
    MiuixSurface(
        onClick = onReset,
        modifier = modifier
            .semantics { contentDescription = "当前缩放 ${formatScale(currentScale)}，点击还原" },
        shape = SmoothRoundedCornerShape(14.dp),
        color = Color.Black.copy(alpha = 0.66f)
    ) {
        AppText(
            text = "${formatScale(currentScale)} · 还原",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            style = WristType.Overline,
            color = WristColors.Accent,
            maxLines = 1
        )
    }
}

@Composable
private fun ZoomCycleButton(
    scaleProvider: () -> Float,
    onClick: () -> Unit
) {
    val currentScale = scaleProvider()
    val zoomed = currentScale > 1.05f
    MiuixButton(
        onClick = onClick,
        modifier = Modifier
            .size(width = 48.dp, height = 36.dp)
            .semantics { contentDescription = "切换缩放倍率" },
        cornerRadius = 18.dp,
        minWidth = 48.dp,
        minHeight = 36.dp,
        insideMargin = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
        colors = MiuixButtonDefaults.buttonColors(
            color = if (zoomed) MiuixTheme.colorScheme.primary else WristColors.HudSurface
        )
    ) {
        AppText(
            text = formatScale(currentScale),
            style = WristType.Caption,
            color = if (zoomed) MiuixTheme.colorScheme.onPrimary else WristColors.Text,
            maxLines = 1
        )
    }
}

private fun computePagedBaseSize(
    page: CachedPage?,
    containerWidth: Float,
    containerHeight: Float,
    fitWidth: Boolean
): Size {
    if (page == null || page.width <= 0 || page.height <= 0 || containerWidth <= 0f || containerHeight <= 0f) {
        return Size.Zero
    }
    val bw = page.width.toFloat()
    val bh = page.height.toFloat()
    val factor = if (fitWidth) {
        containerWidth / bw
    } else {
        min(containerWidth / bw, containerHeight / bh)
    }
    return Size(bw * factor, bh * factor)
}

private fun formatScale(scale: Float): String {
    val rounded = (scale * 10f).roundToInt() / 10f
    return if (abs(rounded - rounded.roundToInt()) < 0.05f) {
        "${rounded.roundToInt()}×"
    } else {
        "${rounded}×"
    }
}

@Composable
private fun ContinuousPage(
    source: ComicSource,
    comicId: String,
    page: Int,
    targetWidth: Int,
    cropMargins: Boolean,
    colorFilter: ColorFilter?,
    ratioTracker: RatioTracker
) {
    var retryToken by remember(source, comicId, page) { mutableIntStateOf(0) }
    var cached by remember(source, comicId, page, targetWidth, cropMargins) {
        mutableStateOf(PageCache.getCachedPage(comicId, page, targetWidth, cropMargins))
    }
    var loading by remember(source, comicId, page, targetWidth, cropMargins) { mutableStateOf(cached == null) }
    val placeholderRatio = remember(comicId, page) { ratioTracker.ratioFor(page) }

    LaunchedEffect(source, comicId, page, targetWidth, cropMargins, retryToken) {
        val hit = PageCache.getCachedPage(comicId, page, targetWidth, cropMargins)
        if (hit != null) {
            cached = hit
            loading = false
            ratioTracker.record(page, hit.aspectRatio)
            return@LaunchedEffect
        }
        loading = true
        val loaded = withContext(Dispatchers.IO) {
            PageCache.loadPage(source, comicId, page, targetWidth, cropMargins)
        }
        cached = loaded
        if (loaded != null) {
            ratioTracker.record(page, loaded.aspectRatio)
        }
        loading = false
    }

    val current = cached
    if (current != null) {
        Image(
            bitmap = current.imageBitmap,
            contentDescription = "第 ${page + 1} 页",
            contentScale = ContentScale.FillWidth,
            filterQuality = FilterQuality.Low,
            colorFilter = colorFilter,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp)
                .aspectRatio(current.aspectRatio.coerceIn(0.12f, 4f))
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp)
                .aspectRatio(placeholderRatio.coerceIn(0.35f, 1.8f))
                .background(WristColors.Surface)
                .let { mod ->
                    if (!loading) mod.clickable { retryToken += 1 } else mod
                },
            contentAlignment = Alignment.Center
        ) {
            if (loading) {
                // Static indicator avoids spawning multiple 60fps Canvas spinners while scrolling
                AppText("第 ${page + 1} 页 · 加载中", style = WristType.Overline, color = WristColors.TextMuted)
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AppText("第 ${page + 1} 页加载失败", style = WristType.Caption, color = WristColors.TextMuted)
                    AppText("轻点重试", style = WristType.Caption, color = WristColors.Accent)
                }
            }
        }
    }
}

@Composable
private fun ChapterEndFooter(
    pageCount: Int,
    chapterNav: ChapterNavigation?,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppText(
            text = if (chapterNav != null) "本话已读完 · 共 $pageCount 页" else "已读完 · 共 $pageCount 页",
            style = WristType.Caption,
            color = WristColors.TextMuted,
            textAlign = TextAlign.Center
        )
        if (chapterNav?.hasNext == true) {
            val nextLabel = chapterNav.nextTitle?.takeIf { it.isNotBlank() }?.let { "下一话 · $it" } ?: "下一话"
            PillButton(
                text = nextLabel,
                onClick = { chapterNav.onNext?.invoke() },
                selected = true,
                animate = false,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (chapterNav?.hasPrev == true) {
                PillButton(
                    text = "上一话",
                    onClick = { chapterNav.onPrev?.invoke() },
                    animate = false,
                    modifier = Modifier.weight(1f)
                )
            }
            PillButton(
                text = "返回",
                onClick = onBack,
                animate = false,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ReaderOptionsOverlay(
    settings: ReaderSettings,
    activeScale: Float,
    onReadingModeChange: (ReadingMode) -> Unit,
    onPageFitModeChange: (PageFitMode) -> Unit,
    onDirectionChange: (ReadingDirection) -> Unit,
    onSelectZoom: (Float) -> Unit,
    onReaderBackgroundChange: (ReaderBackground) -> Unit,
    onReaderBrightnessChange: (Float) -> Unit,
    onNightInvertChange: (Boolean) -> Unit,
    onWarmFilterChange: (Float) -> Unit,
    onAutoCropChange: (Boolean) -> Unit,
    onAutoScrollSpeedChange: (Int) -> Unit,
    onWristFlipChange: (Boolean) -> Unit,
    onTriggerDisguise: () -> Unit,
    onClose: () -> Unit
) {
    val scrollState = rememberScrollState()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WristColors.Scrim)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppText("阅读选项", style = WristType.Title, color = WristColors.Text)
                CompactOptionChip(
                    label = "完成",
                    selected = true,
                    onClick = onClose,
                    modifier = Modifier.width(50.dp)
                )
            }

            // Card 1: Reading layout & zoom
            MiuixCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                insideMargin = PaddingValues(11.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    OptionGroupLabel("模式与缩放")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompactOptionChip(
                            label = "长条连读",
                            selected = settings.readingMode == ReadingMode.CONTINUOUS,
                            onClick = { onReadingModeChange(ReadingMode.CONTINUOUS) },
                            modifier = Modifier.weight(1f)
                        )
                        CompactOptionChip(
                            label = "单页翻页",
                            selected = settings.readingMode == ReadingMode.PAGED,
                            onClick = { onReadingModeChange(ReadingMode.PAGED) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (settings.readingMode == ReadingMode.PAGED) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CompactOptionChip(
                                label = "撑满宽度",
                                selected = settings.pageFitMode == PageFitMode.FIT_WIDTH,
                                onClick = { onPageFitModeChange(PageFitMode.FIT_WIDTH) },
                                modifier = Modifier.weight(1f)
                            )
                            CompactOptionChip(
                                label = "适应整页",
                                selected = settings.pageFitMode == PageFitMode.FIT_SCREEN,
                                onClick = { onPageFitModeChange(PageFitMode.FIT_SCREEN) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CompactOptionChip(
                                label = "左→右",
                                selected = settings.direction == ReadingDirection.LTR,
                                onClick = { onDirectionChange(ReadingDirection.LTR) },
                                modifier = Modifier.weight(1f)
                            )
                            CompactOptionChip(
                                label = "日漫右→左",
                                selected = settings.direction == ReadingDirection.RTL,
                                onClick = { onDirectionChange(ReadingDirection.RTL) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompactOptionChip(
                            label = "1×",
                            selected = activeScale < 1.4f,
                            onClick = { onSelectZoom(1f) },
                            modifier = Modifier.weight(1f)
                        )
                        CompactOptionChip(
                            label = "1.8×",
                            selected = activeScale in 1.4f..2.2f,
                            onClick = { onSelectZoom(1.8f) },
                            modifier = Modifier.weight(1f)
                        )
                        CompactOptionChip(
                            label = "2.6×",
                            selected = activeScale > 2.2f,
                            onClick = { onSelectZoom(2.6f) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Card 2: Display, brightness & eye care
            MiuixCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                insideMargin = PaddingValues(11.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    OptionGroupLabel("显示与护眼")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompactOptionChip(
                            label = ReaderBackground.OLED_BLACK.label,
                            selected = settings.readerBackground == ReaderBackground.OLED_BLACK,
                            onClick = { onReaderBackgroundChange(ReaderBackground.OLED_BLACK) },
                            modifier = Modifier.weight(1f)
                        )
                        CompactOptionChip(
                            label = ReaderBackground.SOFT_GRAY.label,
                            selected = settings.readerBackground == ReaderBackground.SOFT_GRAY,
                            onClick = { onReaderBackgroundChange(ReaderBackground.SOFT_GRAY) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompactOptionChip(
                            label = "反色夜览",
                            selected = settings.nightInvert,
                            onClick = { onNightInvertChange(!settings.nightInvert) },
                            modifier = Modifier.weight(1f)
                        )
                        CompactOptionChip(
                            label = "自动切边",
                            selected = settings.autoCropMargins,
                            onClick = { onAutoCropChange(!settings.autoCropMargins) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val isSystemBrightness = settings.readerBrightness < 0f
                    val sliderBrightness = if (isSystemBrightness) 0.55f else settings.readerBrightness.coerceIn(0.08f, 1f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AppText(
                            text = if (isSystemBrightness) "亮度 · 系统" else "亮度 ${(sliderBrightness * 100).roundToInt()}%",
                            style = WristType.Caption,
                            color = WristColors.TextSecondary,
                            maxLines = 1
                        )
                        CompactOptionChip(
                            label = "系统",
                            selected = isSystemBrightness,
                            onClick = { onReaderBrightnessChange(-1f) },
                            modifier = Modifier.width(46.dp)
                        )
                    }
                    MiuixSlider(
                        progress = sliderBrightness,
                        onProgressChange = { value ->
                            onReaderBrightnessChange(value.coerceIn(0.08f, 1f))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AppText(
                            text = if (settings.warmFilter <= 0.02f) "暖光 · 关" else "暖光 ${(settings.warmFilter * 100).roundToInt()}%",
                            style = WristType.Caption,
                            color = WristColors.TextSecondary,
                            maxLines = 1
                        )
                        if (settings.warmFilter > 0.02f) {
                            CompactOptionChip(
                                label = "关闭",
                                selected = false,
                                onClick = { onWarmFilterChange(0f) },
                                modifier = Modifier.width(46.dp)
                            )
                        }
                    }
                    MiuixSlider(
                        progress = settings.warmFilter.coerceIn(0f, 1f),
                        onProgressChange = { value -> onWarmFilterChange(if (value < 0.03f) 0f else value) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Card 3: Watch quick features
            MiuixCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                insideMargin = PaddingValues(11.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    OptionGroupLabel("腕上快捷")
                    if (settings.readingMode == ReadingMode.CONTINUOUS) {
                        AppText("自动滚屏", style = WristType.Overline, color = WristColors.TextMuted)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            listOf(0 to "关", 1 to "慢", 2 to "中", 3 to "快").forEach { (spd, lbl) ->
                                CompactOptionChip(
                                    label = lbl,
                                    selected = settings.autoScrollSpeed == spd,
                                    onClick = { onAutoScrollSpeedChange(spd) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompactOptionChip(
                            label = "翻腕翻页",
                            selected = settings.wristFlip,
                            onClick = { onWristFlipChange(!settings.wristFlip) },
                            modifier = Modifier.weight(1f)
                        )
                        CompactOptionChip(
                            label = "伪装表盘",
                            selected = false,
                            onClick = onTriggerDisguise,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            PillButton(
                text = "继续阅读",
                selected = true,
                animate = false,
                onClick = onClose,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun CompactHudChip(
    label: String,
    enabled: Boolean,
    highlight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        !enabled -> MiuixTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
        highlight -> MiuixTheme.colorScheme.primary
        else -> MiuixTheme.colorScheme.secondaryContainer
    }
    MiuixButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(30.dp),
        cornerRadius = 15.dp,
        minWidth = 28.dp,
        minHeight = 30.dp,
        insideMargin = PaddingValues(horizontal = 3.dp, vertical = 2.dp),
        colors = MiuixButtonDefaults.buttonColors(
            color = bgColor,
            disabledColor = bgColor
        )
    ) {
        AppText(
            text = label,
            style = WristType.Overline.copy(fontSize = 9.5.sp, lineHeight = 12.sp),
            color = when {
                !enabled -> WristColors.TextMuted.copy(alpha = 0.45f)
                highlight -> MiuixTheme.colorScheme.onPrimary
                else -> WristColors.Text
            },
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalWearFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
private fun ChapterPickerOverlay(
    comicTitle: String,
    chapters: List<ChapterItem>,
    currentIndex: Int,
    onSelect: (Int) -> Unit,
    onClose: () -> Unit
) {
    var reversed by remember { mutableStateOf(false) }
    val indexed = remember(chapters, reversed) {
        val list = chapters.mapIndexed { idx, item -> idx to item }
        if (reversed) list.asReversed() else list
    }
    val initialVisible = remember(indexed, currentIndex) {
        indexed.indexOfFirst { it.first == currentIndex }.coerceAtLeast(0)
    }
    val listState = rememberScalingLazyListState(initialCenterItemIndex = initialVisible)
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(reversed, currentIndex) {
        val target = indexed.indexOfFirst { it.first == currentIndex }.coerceAtLeast(0)
        listState.scrollToItem(target)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WristColors.Scrim)
    ) {
        ScalingLazyColumn(
            state = listState,
            autoCentering = null,
            scalingParams = ScalingLazyColumnDefaults.scalingParams(
                edgeScale = 0.76f,
                edgeAlpha = 0.55f,
                minElementHeight = 0.2f,
                maxElementHeight = 0.7f
            ),
            modifier = Modifier
                .fillMaxSize()
                .onRotaryScrollEvent { event ->
                    scope.launch { listState.scrollBy(event.verticalScrollPixels) }
                    true
                }
                .focusRequester(focusRequester)
                .focusable(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 44.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item(key = "header") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppText("选话", style = WristType.Title, color = WristColors.Text)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            if (chapters.size > 3) {
                                CompactOptionChip(
                                    label = if (reversed) "倒序" else "正序",
                                    selected = false,
                                    onClick = { reversed = !reversed },
                                    modifier = Modifier.width(42.dp)
                                )
                            }
                            CompactOptionChip(
                                label = "关闭",
                                selected = true,
                                onClick = onClose,
                                modifier = Modifier.width(42.dp)
                            )
                        }
                    }
                    AppText(
                        text = "$comicTitle · 共 ${chapters.size} 话",
                        style = WristType.Overline,
                        color = WristColors.TextMuted,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            items(indexed.size, key = { indexed[it].second.id + "#" + indexed[it].first }) { pos ->
                val (originalIdx, item) = indexed[pos]
                val active = originalIdx == currentIndex
                MiuixSurface(
                    onClick = { onSelect(originalIdx) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = SmoothRoundedCornerShape(18.dp),
                    color = if (active) WristColors.AccentTint else MiuixTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            AppText(
                                text = item.title,
                                style = WristType.Label,
                                color = if (active) WristColors.AccentSoft else WristColors.Text,
                                maxLines = 2
                            )
                            if (item.pageCount > 0) {
                                AppText(
                                    text = "${item.pageCount} 页",
                                    style = WristType.Overline,
                                    color = WristColors.TextMuted,
                                    maxLines = 1
                                )
                            }
                        }
                        if (active) {
                            Spacer(Modifier.width(6.dp))
                            StatusBadge("当前")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionGroupLabel(text: String) {
    MiuixSmallTitle(
        text = text,
        textColor = MiuixTheme.colorScheme.onBackgroundVariant,
        insideMargin = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun CompactOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val bgColor = when {
        !enabled -> MiuixTheme.colorScheme.surface.copy(alpha = 0.45f)
        selected -> MiuixTheme.colorScheme.primary
        else -> MiuixTheme.colorScheme.secondaryContainer
    }
    MiuixButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(34.dp),
        cornerRadius = 17.dp,
        minWidth = 36.dp,
        minHeight = 34.dp,
        insideMargin = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
        colors = MiuixButtonDefaults.buttonColors(
            color = bgColor,
            disabledColor = bgColor
        )
    ) {
        AppText(
            text = label,
            style = WristType.Caption.copy(fontSize = 10.5.sp),
            color = when {
                !enabled -> WristColors.TextMuted.copy(alpha = 0.45f)
                selected -> MiuixTheme.colorScheme.onPrimary
                else -> WristColors.Text
            },
            maxLines = 1
        )
    }
}

@Composable
private fun PageScrubber(
    page: Int,
    pageCount: Int,
    onPreview: (Int) -> Unit,
    onCommit: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var widthPx by remember { mutableIntStateOf(0) }
    var lastDraggedTarget by remember { mutableIntStateOf(page) }
    val latestOnPreview by rememberUpdatedState(onPreview)
    val latestOnCommit by rememberUpdatedState(onCommit)
    val fraction = if (pageCount <= 1) 0f else page.toFloat() / (pageCount - 1).toFloat()

    fun pageForX(x: Float): Int {
        if (pageCount <= 1 || widthPx <= 0) return 0
        return ((x / widthPx) * (pageCount - 1))
            .roundToInt()
            .coerceIn(0, pageCount - 1)
    }

    Box(
        modifier = modifier
            .height(28.dp)
            .semantics {
                contentDescription = "阅读进度，第 ${page + 1} 页，共 $pageCount 页"
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = page.toFloat(),
                    range = 0f..(pageCount - 1).coerceAtLeast(0).toFloat(),
                    steps = (pageCount - 2).coerceAtLeast(0)
                )
                setProgress { target ->
                    latestOnCommit(target.roundToInt().coerceIn(0, pageCount - 1))
                    true
                }
            }
            .onSizeChanged { widthPx = it.width }
            .pointerInput(pageCount, widthPx) {
                detectTapGestures { tap -> latestOnCommit(pageForX(tap.x)) }
            }
            .pointerInput(pageCount, widthPx) {
                detectHorizontalDragGestures(
                    onDragStart = { start ->
                        lastDraggedTarget = pageForX(start.x)
                        latestOnPreview(lastDraggedTarget)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        lastDraggedTarget = pageForX(change.position.x)
                        latestOnPreview(lastDraggedTarget)
                    },
                    onDragEnd = {
                        latestOnCommit(lastDraggedTarget)
                    },
                    onDragCancel = {
                        latestOnCommit(page)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 0f) return@Canvas
            val centerY = size.height / 2f
            val trackHeight = 4.dp.toPx()
            val radius = trackHeight / 2f
            val thumbRadius = 6.dp.toPx()
            val thumbX = (size.width * fraction)
                .coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius))

            drawRoundRect(
                color = WristColors.Outline,
                topLeft = Offset(0f, centerY - radius),
                size = Size(size.width, trackHeight),
                cornerRadius = CornerRadius(radius, radius)
            )

            if (fraction > 0f) {
                drawRoundRect(
                    color = WristColors.Accent,
                    topLeft = Offset(0f, centerY - radius),
                    size = Size((size.width * fraction).coerceAtMost(size.width), trackHeight),
                    cornerRadius = CornerRadius(radius, radius)
                )
            }

            drawCircle(
                color = WristColors.Text,
                radius = thumbRadius,
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = WristColors.Accent,
                radius = thumbRadius - 2.dp.toPx(),
                center = Offset(thumbX, centerY)
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
