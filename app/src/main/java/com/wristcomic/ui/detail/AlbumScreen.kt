package com.wristcomic.ui.detail

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.OnlineUiState
import com.wristcomic.data.remote.DownloadState
import com.wristcomic.data.remote.DownloadTask
import com.wristcomic.data.remote.OnlineChapter
import com.wristcomic.ui.components.AppIcon
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.LoadingSpinner
import com.wristcomic.ui.components.PillButton
import com.wristcomic.ui.components.ScreenHeader
import com.wristcomic.ui.components.SectionHeading
import com.wristcomic.ui.components.StatusBadge
import com.wristcomic.ui.components.WearPageScaffold
import com.wristcomic.ui.components.WristCard
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType
import top.yukonga.miuix.kmp.basic.Checkbox as MiuixCheckbox
import top.yukonga.miuix.kmp.basic.Surface as MiuixSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun AlbumScreen(
    state: OnlineUiState,
    downloads: List<DownloadTask>,
    downloadedIds: Set<String>,
    lastReadChapterId: String? = null,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    onBack: () -> Unit,
    onSelectGroup: (String) -> Unit,
    onReadChapter: (OnlineChapter) -> Unit,
    onDownloadChapters: (List<OnlineChapter>) -> Int,
    onOpenDownloads: () -> Unit,
    loadCover: suspend (String, Int) -> Bitmap?
) {
    val album = state.album
    var reverseOrder by remember(album?.id, album?.activeGroup) { mutableStateOf(false) }
    var briefExpanded by remember(album?.id) { mutableStateOf(false) }
    var batchMode by remember(album?.id, album?.activeGroup) { mutableStateOf(false) }
    var selectedIds by remember(album?.id, album?.activeGroup) { mutableStateOf<Set<String>>(emptySet()) }
    var activeSegment by remember(album?.id, album?.activeGroup) { mutableStateOf(0) }
    var queuedNotice by remember(album?.id) { mutableStateOf<String?>(null) }

    val downloadMap = remember(downloads) { downloads.associateBy { it.key } }
    val allChapters = album?.chapters.orEmpty()
    val resumeChapter = remember(allChapters, lastReadChapterId) {
        if (lastReadChapterId.isNullOrBlank()) null
        else allChapters.firstOrNull { it.chapterId == lastReadChapterId }
    }
    val visibleChapters = remember(allChapters, reverseOrder) {
        if (reverseOrder) allChapters.asReversed() else allChapters
    }

    BackHandler(enabled = batchMode) {
        batchMode = false
    }

    // ---------------- Batch Chapter Selection View ----------------
    if (batchMode && album != null) {
        val batchListState = rememberScalingLazyListState(initialCenterItemIndex = 0)
        val segmentSize = 30
        val useSegments = allChapters.size > segmentSize
        val segmentCount = if (useSegments) (allChapters.size + segmentSize - 1) / segmentSize else 1
        val safeSegment = activeSegment.coerceIn(0, (segmentCount - 1).coerceAtLeast(0))

        val isSelectable: (OnlineChapter) -> Boolean = { ch ->
            val task = downloadMap["copy:${album.id}:${ch.chapterId}"]
            val alreadyCached = ch.chapterId in downloadedIds || task?.state == DownloadState.DONE
            val busy = task?.state == DownloadState.QUEUED || task?.state == DownloadState.RUNNING
            !alreadyCached && !busy
        }

        val selectableIds = remember(allChapters, downloadedIds, downloadMap) {
            allChapters.filter(isSelectable).map { it.chapterId }.toSet()
        }
        val segmentChapters = remember(allChapters, safeSegment, useSegments, reverseOrder) {
            val base = if (useSegments) {
                val start = safeSegment * segmentSize
                val end = (start + segmentSize).coerceAtMost(allChapters.size)
                allChapters.subList(start, end)
            } else {
                allChapters
            }
            if (reverseOrder) base.asReversed() else base
        }
        val segmentSelectableIds = remember(segmentChapters, downloadedIds, downloadMap) {
            segmentChapters.filter(isSelectable).map { it.chapterId }.toSet()
        }
        val allSegmentSelected = segmentSelectableIds.isNotEmpty() && selectedIds.containsAll(segmentSelectableIds)
        val resumeIndex = remember(allChapters, lastReadChapterId) {
            if (lastReadChapterId.isNullOrBlank()) -1
            else allChapters.indexOfFirst { it.chapterId == lastReadChapterId }
        }

        WearPageScaffold(
            listState = batchListState,
            bottomPadding = 74.dp,
            itemSpacing = 7.dp,
            bottomOverlay = {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 30.dp, vertical = 12.dp)
                ) {
                    PillButton(
                        text = if (selectedIds.isEmpty()) "请点选章节" else "下载已选 (${selectedIds.size} 话)",
                        onClick = {
                            val chosen = allChapters.filter { it.chapterId in selectedIds }
                            if (chosen.isNotEmpty()) {
                                val count = onDownloadChapters(chosen)
                                queuedNotice = if (count > 0) "已加入 $count 话到下载队列" else "所选章节已在队列中"
                                selectedIds = emptySet()
                                batchMode = false
                            }
                        },
                        selected = true,
                        enabled = selectedIds.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        ) {
            item {
                ScreenHeader(
                    title = "选择缓存章节",
                    subtitle = "已选 ${selectedIds.size} / ${selectableIds.size} 可缓存",
                    onBack = { batchMode = false }
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PillButton(
                        text = if (allSegmentSelected) {
                            if (useSegments) "取消本段" else "取消全选"
                        } else {
                            if (useSegments) "全选本段" else "全选未缓"
                        },
                        onClick = {
                            selectedIds = if (allSegmentSelected) {
                                selectedIds - segmentSelectableIds
                            } else {
                                selectedIds + segmentSelectableIds
                            }
                        },
                        tinted = !allSegmentSelected,
                        enabled = segmentSelectableIds.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    )
                    PillButton(
                        text = if (reverseOrder) "倒序" else "正序",
                        onClick = { reverseOrder = !reverseOrder },
                        modifier = Modifier.weight(0.65f)
                    )
                }
            }

            if (resumeIndex >= 0) {
                item {
                    val fromResumeIds = allChapters
                        .subList(resumeIndex, allChapters.size)
                        .filter(isSelectable)
                        .map { it.chapterId }
                        .toSet()
                    PillButton(
                        text = "从上次往后选 (${fromResumeIds.size} 话)",
                        onClick = { selectedIds = selectedIds + fromResumeIds },
                        enabled = fromResumeIds.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (useSegments) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val startNo = safeSegment * segmentSize + 1
                        val endNo = ((safeSegment + 1) * segmentSize).coerceAtMost(allChapters.size)
                        PillButton(
                            text = "上段",
                            onClick = { activeSegment = (safeSegment - 1).coerceAtLeast(0) },
                            enabled = safeSegment > 0,
                            modifier = Modifier.weight(0.8f)
                        )
                        StatusBadge(
                            text = "$startNo-$endNo",
                            containerColor = WristColors.SurfaceHigh,
                            contentColor = WristColors.Text
                        )
                        PillButton(
                            text = "下段",
                            onClick = { activeSegment = (safeSegment + 1).coerceAtMost(segmentCount - 1) },
                            enabled = safeSegment < segmentCount - 1,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                }
            }

            items(items = segmentChapters, key = { "pick:${it.chapterId}" }) { chapter ->
                val task = downloadMap["copy:${album.id}:${chapter.chapterId}"]
                val alreadyCached = chapter.chapterId in downloadedIds || task?.state == DownloadState.DONE
                val busy = task?.state == DownloadState.QUEUED || task?.state == DownloadState.RUNNING
                val isChecked = chapter.chapterId in selectedIds
                BatchChapterChip(
                    chapter = chapter,
                    checked = isChecked,
                    alreadyCached = alreadyCached,
                    busy = busy,
                    onToggle = {
                        if (!alreadyCached && !busy) {
                            selectedIds = if (isChecked) {
                                selectedIds - chapter.chapterId
                            } else {
                                selectedIds + chapter.chapterId
                            }
                        }
                    }
                )
            }
        }
        return
    }

    // ---------------- Main Album Detail View ----------------
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val albumActiveDownloads = remember(downloads, album?.id) {
        if (album == null) 0
        else downloads.count {
            it.albumId == album.id && (it.state == DownloadState.QUEUED || it.state == DownloadState.RUNNING)
        }
    }

    WearPageScaffold(listState = listState, itemSpacing = 6.dp) {
        item { ScreenHeader(title = "作品详情", onBack = onBack) }

        if (state.albumLoading) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LoadingSpinner(size = 24.dp)
                    AppText("正在加载…", style = WristType.Caption, color = WristColors.TextMuted)
                }
            }
        }

        state.albumError?.let { message ->
            item {
                WristCard {
                    AppText("加载失败", style = WristType.Label, color = WristColors.Coral)
                    Spacer(Modifier.height(4.dp))
                    AppText(message, style = WristType.Caption, color = WristColors.TextMuted, maxLines = 4)
                }
            }
        }

        if (album != null) {
            item(key = "hero:${album.id}") {
                WristCard(radius = 26.dp, contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CoverThumb(album.coverUrl, loadCover)
                        Spacer(Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AppText(album.name, style = WristType.Title, maxLines = 2)
                            if (album.author.isNotBlank()) {
                                AppText(
                                    album.author,
                                    style = WristType.Caption,
                                    color = WristColors.TextMuted,
                                    maxLines = 1
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusBadge("${album.chapters.size} 话")
                                if (album.status.isNotBlank()) {
                                    StatusBadge(
                                        text = album.status,
                                        containerColor = WristColors.SurfaceHigh,
                                        contentColor = WristColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val primaryTarget = resumeChapter ?: album.chapters.firstOrNull()
                    if (primaryTarget != null) {
                        val primaryLabel = if (resumeChapter != null) {
                            "续读 ${resumeChapter.name.take(8)}"
                        } else {
                            "开始阅读"
                        }
                        PillButton(
                            text = primaryLabel,
                            onClick = { onReadChapter(primaryTarget) },
                            selected = true,
                            icon = Icons.Default.PlayArrow,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PillButton(
                            text = "缓存",
                            onClick = {
                                selectedIds = emptySet()
                                batchMode = true
                            },
                            tinted = true,
                            icon = Icons.AutoMirrored.Filled.List,
                            enabled = album.chapters.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        )
                        PillButton(
                            text = if (isFavorite) "已收藏" else "收藏",
                            onClick = onToggleFavorite,
                            tinted = isFavorite,
                            icon = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (albumActiveDownloads > 0 || queuedNotice != null) {
                item {
                    val notice = if (albumActiveDownloads > 0) {
                        "后台缓存中 ($albumActiveDownloads) · 查看"
                    } else {
                        "${queuedNotice.orEmpty()} · 查看"
                    }
                    PillButton(
                        text = notice,
                        onClick = {
                            queuedNotice = null
                            onOpenDownloads()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (album.brief.isNotBlank()) {
                item {
                    WristCard(
                        radius = 22.dp,
                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp),
                        onClick = { briefExpanded = !briefExpanded }
                    ) {
                        AppText(
                            text = album.brief,
                            style = WristType.Caption,
                            color = WristColors.TextSecondary,
                            maxLines = if (briefExpanded) 12 else 2
                        )
                    }
                }
            }

            if (album.groups.size > 1) {
                item { SectionHeading(title = "分卷 / 分组", trailing = "${album.groups.size} 组") }
                album.groups.forEach { group ->
                    item(key = "group:${group.pathWord}") {
                        val active = group.pathWord == album.activeGroup
                        PillButton(
                            text = (if (active) "✓ " else "") + "${group.name} (${group.count})",
                            onClick = { onSelectGroup(group.pathWord) },
                            selected = active,
                            enabled = !state.chaptersLoading,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                SectionHeading(
                    title = "章节 · 共 ${album.chapters.size} 话",
                    trailing = if (album.chapters.size > 1) (if (reverseOrder) "倒序" else "正序") else "",
                    onTrailingClick = if (album.chapters.size > 1) ({ reverseOrder = !reverseOrder }) else null
                )
            }

            if (state.chaptersLoading) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        LoadingSpinner(size = 20.dp)
                    }
                }
            } else {
                items(items = visibleChapters, key = { it.chapterId }) { chapter ->
                    val task = downloadMap["copy:${album.id}:${chapter.chapterId}"]
                    val cached = chapter.chapterId in downloadedIds || task?.state == DownloadState.DONE
                    val isLastRead = chapter.chapterId == lastReadChapterId
                    ChapterChipRow(
                        chapter = chapter,
                        cached = cached,
                        isLastRead = isLastRead,
                        task = task,
                        onClick = { onReadChapter(chapter) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CoverThumb(url: String, loadCover: suspend (String, Int) -> Bitmap?) {
    var bitmap by remember(url) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(url) { bitmap = loadCover(url, 200) }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(width = 52.dp, height = 70.dp)
            .clip(shape)
            .background(WristColors.SurfaceHigh),
        contentAlignment = Alignment.Center
    ) {
        val current = remember(bitmap) { bitmap?.asImageBitmap() }
        if (current != null) {
            Image(
                bitmap = current,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AppText("漫", style = WristType.Title, color = WristColors.TextMuted)
        }
    }
}

@Composable
private fun ChapterChipRow(
    chapter: OnlineChapter,
    cached: Boolean,
    isLastRead: Boolean,
    task: DownloadTask?,
    onClick: () -> Unit
) {
    MiuixSurface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp),
        shape = SmoothRoundedCornerShape(16.dp),
        color = if (isLastRead) WristColors.AccentTint else MiuixTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AppText(
                text = chapter.name,
                style = WristType.Label,
                color = if (isLastRead) WristColors.AccentSoft else WristColors.Text,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            when {
                task?.state == DownloadState.RUNNING -> {
                    val pct = if (task.totalPages > 0) "${task.donePages}/${task.totalPages}" else "下载中"
                    StatusBadge(pct)
                }
                task?.state == DownloadState.QUEUED -> {
                    StatusBadge("排队")
                }
                cached -> {
                    StatusBadge("已缓", containerColor = WristColors.MintTint, contentColor = WristColors.Mint)
                }
                isLastRead -> {
                    StatusBadge("上次")
                }
                task?.state == DownloadState.FAILED -> {
                    StatusBadge("失败", containerColor = WristColors.CoralTint, contentColor = WristColors.Coral)
                }
                chapter.pageCount > 0 -> {
                    AppText("${chapter.pageCount}P", style = WristType.Overline, color = WristColors.TextMuted)
                }
                else -> {
                    AppIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, WristColors.TextMuted, Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun BatchChapterChip(
    chapter: OnlineChapter,
    checked: Boolean,
    alreadyCached: Boolean,
    busy: Boolean,
    onToggle: () -> Unit
) {
    val enabled = !alreadyCached && !busy
    MiuixSurface(
        onClick = onToggle,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .alpha(if (enabled) 1f else 0.55f),
        shape = SmoothRoundedCornerShape(16.dp),
        color = if (checked) WristColors.AccentTint else MiuixTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiuixCheckbox(
                checked = checked || alreadyCached,
                onCheckedChange = if (enabled) { _ -> onToggle() } else null,
                enabled = enabled
            )
            Spacer(Modifier.width(10.dp))
            AppText(
                text = chapter.name,
                style = WristType.Label,
                color = if (checked) WristColors.AccentSoft else WristColors.Text,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            when {
                alreadyCached -> StatusBadge("已缓", containerColor = WristColors.MintTint, contentColor = WristColors.Mint)
                busy -> StatusBadge("下载中")
                chapter.pageCount > 0 -> AppText("${chapter.pageCount}P", style = WristType.Overline, color = WristColors.TextMuted)
            }
        }
    }
}
