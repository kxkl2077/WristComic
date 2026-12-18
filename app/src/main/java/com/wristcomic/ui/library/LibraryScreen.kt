package com.wristcomic.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.LibraryUiState
import com.wristcomic.data.Comic
import com.wristcomic.data.ComicChapter
import com.wristcomic.data.ComicEntry
import com.wristcomic.data.ComicKind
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

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    activeDownloadCount: Int = 0,
    onOpenComic: (Comic) -> Unit,
    onRefresh: () -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenAbout: () -> Unit,
    onDeleteComic: suspend (Comic) -> String?,
    onDeleteChapter: suspend (Comic, ComicChapter) -> String?
) {
    var managing by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ComicEntry?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    BackHandler(enabled = managing || pendingDelete != null) {
        if (!deleting) {
            if (pendingDelete != null) pendingDelete = null else managing = false
        }
    }

    val selectedEntry = pendingDelete
    if (selectedEntry != null) {
        val selected = selectedEntry.comic
        val lastChapter = remember(selected, selectedEntry.lastChapterId) {
            selected.chapters.firstOrNull { it.id == selectedEntry.lastChapterId }
                ?: selected.chapters.firstOrNull()
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(WristColors.Background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppText(
                text = if (deleting) "正在删除…" else "删除这本漫画？",
                style = WristType.Title,
                textAlign = TextAlign.Center
            )
            AppText(
                text = selected.title,
                style = WristType.Label,
                color = WristColors.AccentSoft,
                maxLines = 2,
                textAlign = TextAlign.Center
            )
            val detailText = when {
                selected.kind == ComicKind.DEMO -> "从书架移除示例，刷新后也会保持移除。"
                selected.isMultiChapter -> "共 ${selected.chapterCount} 个本地章节，可仅删当前话或整本删除。"
                else -> "将删除本地文件及阅读进度，删除后需重新导入或下载。"
            }
            AppText(
                text = detailText,
                style = WristType.Caption,
                color = WristColors.TextMuted,
                textAlign = TextAlign.Center
            )
            deleteError?.let {
                AppText(it, style = WristType.Caption, color = WristColors.Coral, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(2.dp))
            if (deleting) {
                LoadingSpinner()
            } else {
                if (selected.isMultiChapter && lastChapter != null) {
                    PillButton(
                        text = "仅删「${lastChapter.title.take(6)}」",
                        onClick = {
                            deleting = true
                            deleteError = null
                            scope.launch {
                                try {
                                    val error = onDeleteChapter(selected, lastChapter)
                                    if (error == null) pendingDelete = null else deleteError = error
                                } finally {
                                    deleting = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        tinted = true
                    )
                }
                PillButton(
                    text = if (selected.isMultiChapter) "删除整本 (${selected.chapterCount} 话)" else "确认删除",
                    onClick = {
                        deleting = true
                        deleteError = null
                        scope.launch {
                            try {
                                val error = onDeleteComic(selected)
                                if (error == null) pendingDelete = null else deleteError = error
                            } finally {
                                deleting = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    selected = true,
                    danger = true
                )
                PillButton("取消", { pendingDelete = null }, Modifier.fillMaxWidth())
            }
        }
        return
    }

    val featured = state.items.firstOrNull { it.hasStarted }
    val gridRows = remember(state.items) { state.items.chunked(2) }
    val heroScrim = remember {
        Brush.verticalGradient(
            0.0f to Color(0x38000000),
            0.45f to Color(0xA80A0D16),
            1.0f to Color(0xF50B0F1A)
        )
    }
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)

    WearPageScaffold(listState = listState, itemSpacing = 8.dp) {
        item { ScreenHeader("书架") }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PillButton(
                    text = "发现",
                    onClick = onOpenDiscover,
                    modifier = Modifier.weight(1.1f),
                    selected = true,
                    icon = Icons.Default.Search
                )
                PillButton(
                    text = if (activeDownloadCount > 0) "下载($activeDownloadCount)" else "下载",
                    onClick = onOpenDownloads,
                    modifier = Modifier.weight(0.9f),
                    tinted = activeDownloadCount > 0,
                    icon = Icons.AutoMirrored.Filled.List
                )
            }
        }

        if (featured != null && !managing) {
            item(key = "spotlight:${featured.comic.id}") {
                SpotlightComicCard(
                    entry = featured,
                    scrim = heroScrim,
                    onClick = { onOpenComic(featured.comic) }
                )
            }
        }

        item {
            SectionHeading(
                title = if (managing) "点选封面删除" else "全部漫画 · ${state.items.size}",
                trailing = if (state.items.isNotEmpty()) (if (managing) "完成" else "管理") else "",
                onTrailingClick = if (state.items.isNotEmpty()) ({ managing = !managing }) else null,
                trailingHighlight = managing
            )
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
                    Spacer(Modifier.height(8.dp))
                    PillButton("重试", onRefresh, Modifier.fillMaxWidth())
                }
            }
        }

        items(gridRows.size, key = { "row:" + gridRows[it].joinToString("|") { e -> e.comic.id } }) { rowIndex ->
            val rowItems = gridRows[rowIndex]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (entry in rowItems) {
                    CoverPosterTile(
                        entry = entry,
                        managing = managing,
                        onDelete = {
                            deleteError = null
                            pendingDelete = entry
                        },
                        onClick = { onOpenComic(entry.comic) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        if (!state.isLoading && state.items.isEmpty()) {
            item {
                WristCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AppText("书架还是空的", style = WristType.Title)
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
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircleDockAction(Icons.Default.Settings, "设置", onOpenSettings)
                CircleDockAction(Icons.Default.Info, "关于", onOpenAbout)
                CircleDockAction(Icons.Default.Refresh, "刷新", onRefresh)
            }
        }

        item {
            PillButton("导入与手势帮助", onOpenHelp, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun SpotlightComicCard(
    entry: ComicEntry,
    scrim: Brush,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(116.dp)
            .clip(shape)
            .background(WristColors.Surface)
            .border(0.75.dp, WristColors.CardBorder, shape)
            .clickable(onClick = onClick)
    ) {
        val cover = remember(entry.cover) { entry.cover?.asImageBitmap() }
        if (cover != null) {
            Image(
                bitmap = cover,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        Box(Modifier.fillMaxSize().background(scrim))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusBadge(
                text = "继续阅读",
                containerColor = Color(0xCC111829),
                contentColor = WristColors.AccentSoft
            )
            if (entry.comic.chapters.isNotEmpty()) {
                StatusBadge(
                    text = "${entry.comic.chapterCount} 话",
                    containerColor = Color(0xB80E121C),
                    contentColor = WristColors.Text
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 11.dp, vertical = 9.dp)
        ) {
            AppText(entry.comic.title, style = WristType.Title, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val sub = if (!entry.lastChapterTitle.isNullOrBlank()) {
                    "${entry.lastChapterTitle} · ${entry.lastPage + 1}/${entry.lastChapterPageCount}"
                } else {
                    "第 ${entry.lastPage + 1} / ${entry.lastChapterPageCount} 页"
                }
                AppText(
                    text = sub,
                    modifier = Modifier.weight(1f),
                    style = WristType.Overline,
                    color = WristColors.TextSecondary,
                    maxLines = 1
                )
                AppIcon(Icons.AutoMirrored.Filled.ArrowForward, WristColors.Accent, Modifier.size(13.dp))
            }
            Spacer(Modifier.height(5.dp))
            ProgressTrack(entry.progress, Modifier.fillMaxWidth(), height = 2.5.dp)
        }
    }
}

@Composable
private fun CoverPosterTile(
    entry: ComicEntry,
    managing: Boolean,
    onDelete: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coverShape = RoundedCornerShape(16.dp)
    val tileScrim = remember {
        Brush.verticalGradient(
            0.55f to Color.Transparent,
            1.0f to Color(0xE6080B12)
        )
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = if (managing) onDelete else onClick),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .clip(coverShape)
                .background(WristColors.Surface)
                .border(
                    width = if (managing) 1.dp else 0.75.dp,
                    color = if (managing) WristColors.Coral.copy(alpha = 0.65f) else WristColors.CardBorder,
                    shape = coverShape
                ),
            contentAlignment = Alignment.Center
        ) {
            val cover = remember(entry.cover) { entry.cover?.asImageBitmap() }
            if (cover != null) {
                Image(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                AppText(entry.comic.title.take(1), style = WristType.Hero, color = WristColors.Accent)
            }
            Box(Modifier.fillMaxSize().background(tileScrim))

            if (managing) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(WristColors.Coral),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(Icons.Default.Delete, WristColors.Ink, Modifier.size(14.dp))
                }
            } else if (entry.comic.chapters.isNotEmpty()) {
                StatusBadge(
                    text = "${entry.comic.chapterCount}话",
                    containerColor = Color(0xCC0D1320),
                    contentColor = WristColors.AccentSoft,
                    modifier = Modifier.align(Alignment.TopEnd).padding(5.dp)
                )
            }

            if (entry.hasStarted) {
                ProgressTrack(
                    progress = entry.progress,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    height = 2.5.dp
                )
            }
        }

        AppText(
            text = entry.comic.title,
            style = WristType.Caption,
            color = WristColors.Text,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        val sub = when {
            entry.hasStarted && !entry.lastChapterTitle.isNullOrBlank() ->
                "${entry.lastChapterTitle} · ${entry.lastPage + 1}/${entry.lastChapterPageCount}"
            entry.hasStarted ->
                "${entry.lastPage + 1}/${entry.lastChapterPageCount} 页"
            entry.comic.chapters.isNotEmpty() ->
                "共 ${entry.comic.chapterCount} 话"
            else ->
                "${entry.comic.pageCount} 页"
        }
        AppText(
            text = sub,
            style = WristType.Overline,
            color = WristColors.TextMuted,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}
