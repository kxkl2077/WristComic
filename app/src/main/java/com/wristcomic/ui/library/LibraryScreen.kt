package com.wristcomic.ui.library

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.LibraryUiState
import com.wristcomic.data.Comic
import com.wristcomic.data.ComicChapter
import com.wristcomic.data.ComicEntry
import com.wristcomic.ui.components.AppIcon
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.CircleDockAction
import com.wristcomic.ui.components.LoadingSpinner
import com.wristcomic.ui.components.PillButton
import com.wristcomic.ui.components.ProgressTrack
import com.wristcomic.ui.components.ScreenHeader
import com.wristcomic.ui.components.SectionHeading
import com.wristcomic.ui.components.StatusBadge
import com.wristcomic.ui.components.WearPageScaffold
import com.wristcomic.ui.components.WristCard
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Surface as MiuixSurface
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    listState: ScalingLazyListState = rememberScalingLazyListState(initialCenterItemIndex = 0),
    activeDownloadCount: Int = 0,
    favoriteUpdatesCount: Int = 0,
    onOpenComic: (Comic) -> Unit,
    onRefresh: () -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenFavorites: () -> Unit = {},
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenAbout: () -> Unit,
    onDeleteComic: suspend (Comic) -> String?,
    onDeleteChapter: suspend (Comic, ComicChapter) -> String? = { _, _ -> null }
) {
    var deleteError by remember { mutableStateOf<String?>(null) }
    val featured = state.items.firstOrNull { it.hasStarted }
    val remainingItems = remember(state.items, featured) {
        if (featured == null) state.items
        else state.items.filterNot { it.comic.id == featured.comic.id }
    }

    WearPageScaffold(listState = listState, itemSpacing = 8.dp) {
        item { ScreenHeader("书架") }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PillButton(
                    text = "发现",
                    onClick = onOpenDiscover,
                    modifier = Modifier.weight(1.05f),
                    selected = true,
                    icon = Icons.Default.Search
                )
                PillButton(
                    text = "历史",
                    onClick = onOpenHistory,
                    modifier = Modifier.weight(0.95f),
                    icon = Icons.Default.DateRange
                )
            }
        }

        if (favoriteUpdatesCount > 0) {
            item {
                MiuixSurface(
                    onClick = onOpenFavorites,
                    modifier = Modifier.fillMaxWidth(),
                    shape = SmoothRoundedCornerShape(18.dp),
                    color = WristColors.CoralTint
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AppIcon(Icons.Default.Star, WristColors.Coral, Modifier.size(15.dp))
                            AppText(
                                text = "$favoriteUpdatesCount 部追更收藏有新章节",
                                style = WristType.Caption,
                                color = WristColors.Coral,
                                maxLines = 1
                            )
                        }
                        AppIcon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            WristColors.Coral,
                            Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        deleteError?.let { msg ->
            item {
                WristCard {
                    AppText(msg, style = WristType.Caption, color = WristColors.Coral, maxLines = 3)
                }
            }
        }

        if (featured != null) {
            item {
                SectionHeading(
                    title = "继续阅读",
                    trailing = "左滑删除"
                )
            }
            item(key = "continue:${featured.comic.id}") {
                SwipeToDeleteLibraryRow(
                    entry = featured,
                    highlightContinue = true,
                    onClick = { onOpenComic(featured.comic) },
                    onDelete = {
                        deleteError = null
                        val err = onDeleteComic(featured.comic)
                        if (err != null) deleteError = err
                        err == null
                    }
                )
            }
        }

        if (remainingItems.isNotEmpty() || (featured == null && state.items.isNotEmpty())) {
            item {
                SectionHeading(
                    title = if (featured != null) "其他漫画 · ${remainingItems.size}" else "全部漫画 · ${state.items.size}",
                    trailing = if (featured == null) "左滑删除" else ""
                )
            }
        }

        if (state.isLoading && state.items.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                    LoadingSpinner()
                }
            }
        }

        state.error?.let { message ->
            item {
                WristCard {
                    AppText("书架更新失败", style = WristType.Label, color = WristColors.Coral)
                    Spacer(Modifier.height(4.dp))
                    AppText(message, style = WristType.Caption, color = WristColors.TextMuted, maxLines = 3)
                    Spacer(Modifier.height(10.dp))
                    PillButton("重试", onRefresh, Modifier.fillMaxWidth())
                }
            }
        }

        items(remainingItems.size, key = { remainingItems[it].comic.id }) { index ->
            val entry = remainingItems[index]
            SwipeToDeleteLibraryRow(
                entry = entry,
                highlightContinue = false,
                onClick = { onOpenComic(entry.comic) },
                onDelete = {
                    deleteError = null
                    val err = onDeleteComic(entry.comic)
                    if (err != null) deleteError = err
                    err == null
                }
            )
        }

        if (!state.isLoading && state.items.isEmpty()) {
            item {
                WristCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AppText("书架为空", style = WristType.Title)
                        AppText(
                            "点上方「发现」找漫画，或通过 ADB 导入本地漫画。",
                            style = WristType.Caption,
                            color = WristColors.TextMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        item {
            WristCard(
                radius = 22.dp,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircleDockAction(
                        icon = Icons.Default.Star,
                        label = if (favoriteUpdatesCount > 0) "收藏·$favoriteUpdatesCount" else "收藏",
                        onClick = onOpenFavorites,
                        badgeDot = favoriteUpdatesCount > 0,
                        badgeColor = WristColors.Coral
                    )
                    CircleDockAction(
                        icon = Icons.AutoMirrored.Filled.List,
                        label = if (activeDownloadCount > 0) "下载·$activeDownloadCount" else "下载",
                        onClick = onOpenDownloads,
                        badgeDot = activeDownloadCount > 0,
                        badgeColor = WristColors.Mint
                    )
                    CircleDockAction(Icons.Default.Settings, "设置", onOpenSettings)
                    CircleDockAction(Icons.Default.Info, "关于", onOpenAbout)
                }
            }
        }

        item {
            PillButton(
                text = "刷新书架",
                icon = Icons.Default.Refresh,
                onClick = onRefresh,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Swipe right-to-left to progressively reveal the red delete layer until it fills the entire card,
 * triggering immediate full-comic deletion on release (or full swipe).
 */
@Composable
private fun SwipeToDeleteLibraryRow(
    entry: ComicEntry,
    highlightContinue: Boolean = false,
    onClick: () -> Unit,
    onDelete: suspend () -> Boolean
) {
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val density = LocalDensity.current
    val cardShape = SmoothRoundedCornerShape(20.dp)
    val coverShape = SmoothRoundedCornerShape(11.dp)

    var cardWidthPx by remember { mutableIntStateOf(0) }
    var dragOffsetPx by remember(entry.comic.id) { mutableFloatStateOf(0f) }
    var deleting by remember(entry.comic.id) { mutableStateOf(false) }
    var armedHapticFired by remember(entry.comic.id) { mutableStateOf(false) }

    val widthF = cardWidthPx.toFloat().coerceAtLeast(1f)
    val revealPx = (-dragOffsetPx).coerceIn(0f, widthF)
    val revealFraction = (revealPx / widthF).coerceIn(0f, 1f)
    val deleteThreshold = 0.62f
    val isArmed = revealFraction >= deleteThreshold

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { cardWidthPx = it.width }
            .clip(cardShape)
            .pointerInput(entry.comic.id, deleting) {
                if (deleting) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = {
                        armedHapticFired = false
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        val next = (dragOffsetPx + dragAmount).coerceIn(-widthF, 0f)
                        if (dragOffsetPx < 0f || dragAmount < 0f) {
                            change.consume()
                            dragOffsetPx = next
                            val frac = (-next / widthF).coerceIn(0f, 1f)
                            if (frac >= deleteThreshold && !armedHapticFired) {
                                armedHapticFired = true
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            } else if (frac < deleteThreshold - 0.06f && armedHapticFired) {
                                armedHapticFired = false
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            animate(
                                initialValue = dragOffsetPx,
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) { v, _ -> dragOffsetPx = v }
                        }
                    },
                    onDragEnd = {
                        val shouldDelete = (-dragOffsetPx / widthF) >= deleteThreshold
                        scope.launch {
                            if (shouldDelete) {
                                deleting = true
                                animate(
                                    initialValue = dragOffsetPx,
                                    targetValue = -widthF,
                                    animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
                                ) { v, _ -> dragOffsetPx = v }
                                val ok = onDelete()
                                if (!ok) {
                                    deleting = false
                                    animate(
                                        initialValue = dragOffsetPx,
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    ) { v, _ -> dragOffsetPx = v }
                                }
                            } else {
                                animate(
                                    initialValue = dragOffsetPx,
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) { v, _ -> dragOffsetPx = v }
                            }
                        }
                    }
                )
            }
    ) {
        // Single seamless solid coral background so the card's rounded right corners blend cleanly with zero seam
        if (revealPx > 1f || deleting) {
            val revealWidthDp = with(density) { revealPx.toDp() }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(WristColors.Coral)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(revealWidthDp.coerceAtLeast(36.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (deleting) {
                        LoadingSpinner(color = Color.White, size = 22.dp)
                    } else {
                        val iconScale = (0.75f + 0.45f * revealFraction).coerceIn(0.75f, 1.25f)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.graphicsLayer {
                                alpha = (revealFraction * 2.2f).coerceIn(0f, 1f)
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                        ) {
                            AppIcon(Icons.Default.Delete, Color.White, Modifier.size(22.dp))
                            if (revealFraction > 0.32f) {
                                AppText(
                                    text = if (isArmed) "松手删除" else "删除",
                                    style = WristType.Overline,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Foreground Miuix comic card sliding smoothly left
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = dragOffsetPx
                }
        ) {
            WristCard(
                radius = 20.dp,
                onClick = {
                    if (!deleting && dragOffsetPx > -4f) onClick()
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (highlightContinue) 46.dp else 42.dp, if (highlightContinue) 62.dp else 56.dp)
                            .clip(coverShape)
                            .background(WristColors.SurfaceHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        val cover = remember(entry.cover) { entry.cover?.asImageBitmap() }
                        if (cover != null) {
                            Image(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            AppText(
                                entry.comic.title.take(1),
                                style = WristType.Title,
                                color = if (highlightContinue) WristColors.Accent else WristColors.TextMuted
                            )
                        }
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            AppText(
                                text = entry.comic.title,
                                style = WristType.Label,
                                maxLines = if (highlightContinue) 1 else 2,
                                modifier = Modifier.weight(1f)
                            )
                            if (highlightContinue) {
                                Spacer(Modifier.width(4.dp))
                                AppIcon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    WristColors.AccentSoft,
                                    Modifier.size(16.dp)
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (entry.comic.chapters.isNotEmpty()) {
                                StatusBadge("${entry.comic.chapterCount}话")
                            }
                            val meta = when {
                                entry.hasStarted && !entry.lastChapterTitle.isNullOrBlank() ->
                                    "${entry.lastChapterTitle} · ${entry.lastPage + 1}/${entry.lastChapterPageCount}"
                                entry.hasStarted ->
                                    "${entry.lastPage + 1}/${entry.lastChapterPageCount} 页"
                                entry.comic.chapters.isNotEmpty() ->
                                    "未读"
                                else ->
                                    "${entry.comic.pageCount} 页"
                            }
                            AppText(meta, style = WristType.Overline, color = WristColors.TextMuted, maxLines = 1)
                        }
                        if (entry.hasStarted) {
                            ProgressTrack(entry.progress, Modifier.fillMaxWidth(), height = 2.5.dp)
                        }
                    }
                }
            }
        }
    }
}
