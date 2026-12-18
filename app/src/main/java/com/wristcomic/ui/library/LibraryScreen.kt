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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.LibraryUiState
import com.wristcomic.data.Comic
import com.wristcomic.data.ComicEntry
import com.wristcomic.data.ComicKind
import com.wristcomic.ui.components.AppIcon
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.CircleDockAction
import com.wristcomic.ui.components.LoadingSpinner
import com.wristcomic.ui.components.PillButton
import com.wristcomic.ui.components.ProgressTrack
import com.wristcomic.ui.components.RoundIconButton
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
    onDeleteComic: suspend (Comic) -> String?
) {
    var managing by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Comic?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    BackHandler(enabled = managing || pendingDelete != null) {
        if (!deleting) {
            if (pendingDelete != null) pendingDelete = null else managing = false
        }
    }

    val selected = pendingDelete
    if (selected != null) {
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
                selected.isMultiChapter -> "将删除全部 ${selected.chapterCount} 个本地章节及阅读进度。"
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
                PillButton(
                    text = "确认删除",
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
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)

    WearPageScaffold(listState = listState, itemSpacing = 7.dp) {
        item { ScreenHeader("书架") }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircleDockAction(
                    icon = Icons.Default.Search,
                    label = "发现",
                    onClick = onOpenDiscover,
                    primary = true
                )
                CircleDockAction(
                    icon = Icons.AutoMirrored.Filled.List,
                    label = if (activeDownloadCount > 0) "下载($activeDownloadCount)" else "下载",
                    onClick = onOpenDownloads,
                    badgeDot = activeDownloadCount > 0
                )
                CircleDockAction(
                    icon = Icons.Default.Settings,
                    label = "设置",
                    onClick = onOpenSettings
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
                title = if (managing) "点选删除漫画" else "本地书架 · ${state.items.size}",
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

        items(state.items.size, key = { state.items[it].comic.id }) { index ->
            val entry = state.items[index]
            LibraryRow(
                entry = entry,
                managing = managing,
                onDelete = {
                    deleteError = null
                    pendingDelete = entry.comic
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
                        AppText("书架空空如也", style = WristType.Title)
                        AppText(
                            "点上方「发现」找漫画，或导入本地文件。",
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
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PillButton("导入帮助", onOpenHelp, Modifier.weight(1f))
                RoundIconButton(Icons.Default.Refresh, "刷新书架", onRefresh)
            }
        }
    }
}

@Composable
private fun ContinueReadingCard(
    entry: ComicEntry,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val coverShape = RoundedCornerShape(11.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WristColors.AccentTint)
            .border(0.75.dp, WristColors.Accent.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp, 56.dp)
                .clip(coverShape)
                .background(WristColors.SurfaceHigh)
                .border(0.5.dp, WristColors.CardBorder, coverShape),
            contentAlignment = Alignment.Center
        ) {
            val cover = remember(entry.cover) { entry.cover?.asImageBitmap() }
            if (cover != null) {
                Image(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                AppText(entry.comic.title.take(1), style = WristType.Title, color = WristColors.Accent)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                AppText("继续阅读", style = WristType.Overline, color = WristColors.AccentSoft)
                AppIcon(Icons.AutoMirrored.Filled.ArrowForward, WristColors.Accent, Modifier.size(13.dp))
            }
            AppText(entry.comic.title, style = WristType.Label, maxLines = 1)
            val sub = if (!entry.lastChapterTitle.isNullOrBlank()) {
                "${entry.lastChapterTitle} · ${entry.lastPage + 1}/${entry.lastChapterPageCount}"
            } else {
                "第 ${entry.lastPage + 1} / ${entry.lastChapterPageCount} 页"
            }
            AppText(sub, style = WristType.Overline, color = WristColors.TextSecondary, maxLines = 1)
            Spacer(Modifier.height(1.dp))
            ProgressTrack(entry.progress, Modifier.fillMaxWidth(), height = 2.5.dp)
        }
    }
}

@Composable
private fun LibraryRow(
    entry: ComicEntry,
    managing: Boolean,
    onDelete: () -> Unit,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WristColors.Surface)
            .border(
                width = 0.75.dp,
                color = if (managing) WristColors.Coral.copy(alpha = 0.35f) else WristColors.CardBorder,
                shape = shape
            )
            .clickable(onClick = if (managing) onDelete else onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!managing) {
            val coverShape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .size(38.dp, 50.dp)
                    .clip(coverShape)
                    .background(WristColors.SurfaceHigh)
                    .border(0.5.dp, WristColors.CardBorder, coverShape),
                contentAlignment = Alignment.Center
            ) {
                val cover = remember(entry.cover) { entry.cover?.asImageBitmap() }
                if (cover != null) {
                    Image(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    AppText(entry.comic.title.take(1), style = WristType.Title, color = WristColors.Accent)
                }
            }
            Spacer(Modifier.width(9.dp))
        }
        Column(Modifier.weight(1f)) {
            AppText(entry.comic.title, style = WristType.Label, maxLines = 2)
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (entry.comic.chapters.isNotEmpty()) {
                    StatusBadge(text = "${entry.comic.chapterCount}话")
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
                Spacer(Modifier.height(5.dp))
                ProgressTrack(entry.progress, Modifier.fillMaxWidth(), height = 2.dp)
            }
        }
        if (managing) {
            Spacer(Modifier.width(6.dp))
            RoundIconButton(
                icon = Icons.Default.Delete,
                contentDescription = "删除${entry.comic.title}",
                onClick = onDelete,
                size = 32.dp,
                tint = WristColors.Coral,
                containerColor = WristColors.CoralTint,
                borderColor = WristColors.Coral.copy(alpha = 0.35f)
            )
        }
    }
}
