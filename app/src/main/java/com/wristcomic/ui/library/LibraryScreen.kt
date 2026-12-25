package com.wristcomic.ui.library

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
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
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    listState: ScalingLazyListState = rememberScalingLazyListState(initialCenterItemIndex = 0),
    activeDownloadCount: Int = 0,
    onOpenComic: (Comic) -> Unit,
    onRefresh: () -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenHistory: () -> Unit,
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
                .padding(horizontal = 22.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppText(
                text = if (deleting) "正在删除…" else "删除漫画",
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

        if (featured != null && !managing) {
            item(key = "continue:${featured.comic.id}") {
                ContinueReadingCard(
                    entry = featured,
                    onClick = { onOpenComic(featured.comic) }
                )
            }
        }

        item {
            SectionHeading(
                title = if (managing) "点选右侧删除" else "全部漫画 · ${state.items.size}",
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
                    Spacer(Modifier.height(10.dp))
                    PillButton("重试", onRefresh, Modifier.fillMaxWidth())
                }
            }
        }

        items(state.items.size, key = { state.items[it].comic.id }) { index ->
            val entry = state.items[index]
            HyperLibraryRow(
                entry = entry,
                managing = managing,
                onDelete = {
                    deleteError = null
                    pendingDelete = entry
                },
                onClick = { onOpenComic(entry.comic) }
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
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircleDockAction(
                    icon = Icons.AutoMirrored.Filled.List,
                    label = if (activeDownloadCount > 0) "下载($activeDownloadCount)" else "下载",
                    onClick = onOpenDownloads,
                    badgeDot = activeDownloadCount > 0
                )
                CircleDockAction(Icons.Default.Settings, "设置", onOpenSettings)
                CircleDockAction(Icons.Default.Info, "关于", onOpenAbout)
                CircleDockAction(Icons.Default.Refresh, "刷新", onRefresh)
            }
        }

        item {
            PillButton("使用帮助", onOpenHelp, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ContinueReadingCard(
    entry: ComicEntry,
    onClick: () -> Unit
) {
    val coverShape = SmoothRoundedCornerShape(12.dp)
    WristCard(
        radius = 20.dp,
        onClick = onClick,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
        Box(
            modifier = Modifier
                .size(46.dp, 62.dp)
                .clip(coverShape)
                .background(WristColors.SurfaceHigh),
            contentAlignment = Alignment.Center
        ) {
            val cover = remember(entry.cover) { entry.cover?.asImageBitmap() }
            if (cover != null) {
                Image(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                AppText(entry.comic.title.take(1), style = WristType.Title, color = WristColors.Accent)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppText("继续阅读", style = WristType.Overline, color = WristColors.AccentSoft)
                AppIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, WristColors.TextMuted, Modifier.size(16.dp))
            }
            AppText(entry.comic.title, style = WristType.Label, maxLines = 1)
            val sub = if (!entry.lastChapterTitle.isNullOrBlank()) {
                "${entry.lastChapterTitle} · ${entry.lastPage + 1}/${entry.lastChapterPageCount}"
            } else {
                "第 ${entry.lastPage + 1} / ${entry.lastChapterPageCount} 页"
            }
            AppText(sub, style = WristType.Overline, color = WristColors.TextMuted, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            ProgressTrack(entry.progress, Modifier.fillMaxWidth(), height = 3.dp)
        }
        }
    }
}

@Composable
private fun HyperLibraryRow(
    entry: ComicEntry,
    managing: Boolean,
    onDelete: () -> Unit,
    onClick: () -> Unit
) {
    val coverShape = SmoothRoundedCornerShape(11.dp)
    WristCard(
        radius = 20.dp,
        onClick = if (managing) onDelete else onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
        Box(
            modifier = Modifier
                .size(42.dp, 56.dp)
                .clip(coverShape)
                .background(WristColors.SurfaceHigh),
            contentAlignment = Alignment.Center
        ) {
            val cover = remember(entry.cover) { entry.cover?.asImageBitmap() }
            if (cover != null) {
                Image(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                AppText(entry.comic.title.take(1), style = WristType.Title, color = WristColors.TextMuted)
            }
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AppText(entry.comic.title, style = WristType.Label, maxLines = 2)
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
        if (managing) {
            Spacer(Modifier.width(8.dp))
            MiuixIconButton(
                onClick = onDelete,
                backgroundColor = WristColors.Coral,
                cornerRadius = 17.dp,
                minHeight = 34.dp,
                minWidth = 34.dp
            ) {
                AppIcon(Icons.Default.Delete, Color.White, Modifier.size(17.dp))
            }
        }
        }
    }
}
