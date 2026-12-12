package com.wristcomic.ui.detail

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.OnlineUiState
import com.wristcomic.data.remote.DownloadState
import com.wristcomic.data.remote.DownloadTask
import com.wristcomic.data.remote.OnlineChapter
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.LoadingSpinner
import com.wristcomic.ui.components.PillButton
import com.wristcomic.ui.components.ProgressTrack
import com.wristcomic.ui.components.ScreenHeader
import com.wristcomic.ui.components.SectionHeading
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun AlbumScreen(
    state: OnlineUiState,
    downloads: List<DownloadTask>,
    onBack: () -> Unit,
    onSelectGroup: (String) -> Unit,
    onReadChapter: (OnlineChapter) -> Unit,
    onDownloadChapter: (OnlineChapter) -> Unit,
    onOpenDownloads: () -> Unit,
    loadCover: suspend (String, Int) -> Bitmap?
) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val album = state.album
    var reverseOrder by remember(album?.id, album?.activeGroup) { mutableStateOf(false) }
    val downloadMap = remember(downloads) { downloads.associateBy { it.key } }
    val visibleChapters = remember(album?.chapters, reverseOrder) {
        val chapters = album?.chapters.orEmpty()
        if (reverseOrder) chapters.asReversed() else chapters
    }

    ScalingLazyColumn(
        state = listState,
        autoCentering = null,
        modifier = Modifier.fillMaxSize().background(WristColors.Background),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 36.dp, bottom = 46.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenHeader(title = "作品详情", onBack = onBack) }
        if (state.albumLoading) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LoadingSpinner(size = 26.dp)
                    AppText("正在加载作品", style = WristType.Caption, color = WristColors.TextMuted)
                }
            }
        }
        state.albumError?.let { message ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = WristColors.Surface)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppText("加载失败", style = WristType.Label, color = WristColors.Amber)
                        AppText(message, style = WristType.Body, color = WristColors.TextMuted, maxLines = 4)
                    }
                }
            }
        }
        if (album != null) {
            item { CoverBox(album.coverUrl, loadCover) }
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppText(album.name, style = WristType.Title, maxLines = 3, textAlign = TextAlign.Center)
                    val metaLine = listOfNotNull(
                        album.author.takeIf { it.isNotBlank() },
                        album.status.takeIf { it.isNotBlank() },
                        "${album.chapters.size} 话"
                    ).joinToString(" · ")
                    AppText(
                        metaLine,
                        style = WristType.Caption,
                        color = WristColors.TextMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
            if (album.tags.isNotEmpty()) {
                item {
                    AppText(
                        album.tags.take(4).joinToString(" · "),
                        style = WristType.Caption,
                        color = WristColors.TextMuted,
                        maxLines = 2,
                        textAlign = TextAlign.Center
                    )
                }
            }
            if (album.brief.isNotBlank()) {
                item {
                    AppText(
                        album.brief,
                        style = WristType.Caption,
                        color = WristColors.TextMuted,
                        maxLines = 4
                    )
                }
            }
            album.chapters.firstOrNull()?.let { first ->
                item {
                    PillButton("开始阅读", { onReadChapter(first) }, selected = true, modifier = Modifier.fillMaxWidth())
                }
            }
            item { PillButton("查看下载任务", onOpenDownloads, modifier = Modifier.fillMaxWidth()) }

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
                SectionHeading(title = "章节", trailing = "${album.chapters.size} 话")
            }
            if (album.chapters.size > 1) {
                item {
                    PillButton(
                        text = if (reverseOrder) "当前：倒序（最新在前）" else "当前：正序（从头开始）",
                        onClick = { reverseOrder = !reverseOrder },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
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
                    ChapterRow(
                        chapter = chapter,
                        task = downloadMap["copy:${album.id}:${chapter.chapterId}"],
                        onRead = { onReadChapter(chapter) },
                        onDownload = { onDownloadChapter(chapter) }
                    )
                }
            }
        }
        item { Spacer(Modifier.height(4.dp)) }
    }
}

@Composable
private fun CoverBox(url: String, loadCover: suspend (String, Int) -> Bitmap?) {
    var bitmap by remember(url) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(url) { bitmap = loadCover(url, 260) }
    Box(
        modifier = Modifier.size(width = 92.dp, height = 122.dp)
            .clip(RoundedCornerShape(16.dp)).background(WristColors.Surface),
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
        } else AppText("封面", style = WristType.Caption, color = WristColors.TextMuted)
    }
}

@Composable
private fun ChapterRow(
    chapter: OnlineChapter,
    task: DownloadTask?,
    onRead: () -> Unit,
    onDownload: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = WristColors.Surface)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val title = if (chapter.pageCount > 0) "${chapter.name} · ${chapter.pageCount}P" else chapter.name
            AppText(title, style = WristType.Label, maxLines = 2)
            when (task?.state) {
                DownloadState.DONE -> AppText("已离线保存", style = WristType.Caption, color = WristColors.TextMuted)
                DownloadState.QUEUED -> AppText("等待下载", style = WristType.Caption, color = WristColors.TextMuted)
                DownloadState.RUNNING -> {
                    AppText("下载中 · ${task.donePages}/${task.totalPages} 页", style = WristType.Caption, color = WristColors.Amber)
                    if (task.totalPages > 0) ProgressTrack(task.progress, Modifier.fillMaxWidth(), height = 4.dp)
                }
                DownloadState.FAILED -> AppText("下载失败，可重试", style = WristType.Caption, color = WristColors.Amber)
                null -> Unit
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("阅读", onRead, selected = true, animate = false, modifier = Modifier.weight(1f))
                if (task?.state != DownloadState.DONE && task?.state != DownloadState.RUNNING) {
                    PillButton(
                        text = if (task?.state == DownloadState.FAILED) "重试" else "缓存",
                        onClick = onDownload,
                        animate = false,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
