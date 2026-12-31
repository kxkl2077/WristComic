package com.wristcomic.ui.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.data.remote.DownloadState
import com.wristcomic.data.remote.DownloadTask
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.PillButton
import com.wristcomic.ui.components.ProgressTrack
import com.wristcomic.ui.components.ScreenHeader
import com.wristcomic.ui.components.SectionHeading
import com.wristcomic.ui.components.StatusBadge
import com.wristcomic.ui.components.WearPageScaffold
import com.wristcomic.ui.components.WristCard
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType

private data class AlbumDownloadGroup(
    val albumId: String,
    val albumName: String,
    val tasks: List<DownloadTask>
) {
    val totalCount: Int get() = tasks.size
    val doneCount: Int get() = tasks.count { it.state == DownloadState.DONE }
    val failedCount: Int get() = tasks.count { it.state == DownloadState.FAILED }
    val runningTasks: List<DownloadTask> get() = tasks.filter { it.state == DownloadState.RUNNING }
    val queuedTasks: List<DownloadTask> get() = tasks.filter { it.state == DownloadState.QUEUED }
    val isActive: Boolean get() = runningTasks.isNotEmpty() || queuedTasks.isNotEmpty()
    val isAllDone: Boolean get() = totalCount > 0 && doneCount == totalCount

    val overallProgress: Float
        get() {
            if (totalCount <= 0) return 0f
            val sum = tasks.sumOf { task ->
                when (task.state) {
                    DownloadState.DONE -> 1.0
                    DownloadState.RUNNING -> task.progress.toDouble().coerceIn(0.0, 1.0)
                    else -> 0.0
                }
            }
            return (sum / totalCount.toDouble()).toFloat().coerceIn(0f, 1f)
        }
}

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun DownloadsScreen(
    tasks: List<DownloadTask>,
    onBack: () -> Unit,
    onRetryAlbum: (String) -> Unit,
    onCancelAlbum: (String) -> Unit,
    onCancelAll: () -> Unit,
    onRemoveAlbum: (String) -> Unit
) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val groups = remember(tasks) {
        tasks.groupBy { it.albumId }
            .map { (albumId, list) ->
                AlbumDownloadGroup(
                    albumId = albumId,
                    albumName = list.firstOrNull()?.albumName.orEmpty().ifBlank { "未命名漫画" },
                    tasks = list.sortedBy { it.sort }
                )
            }
    }
    val activeGroups = remember(groups) { groups.filter { !it.isAllDone } }
    val completedGroups = remember(groups) { groups.filter { it.isAllDone } }
    val totalActiveChapters = remember(tasks) {
        tasks.count { it.state == DownloadState.QUEUED || it.state == DownloadState.RUNNING }
    }

    WearPageScaffold(listState = listState, itemSpacing = 8.dp) {
        item {
            ScreenHeader(
                title = "离线下载",
                subtitle = if (groups.isEmpty()) {
                    "作品详情可批量缓存"
                } else {
                    "${completedGroups.size} 本完成 · ${activeGroups.size} 本进行中"
                },
                onBack = onBack
            )
        }
        if (totalActiveChapters >= 2 && activeGroups.size >= 2) {
            item {
                PillButton(
                    text = "全部取消 ($totalActiveChapters 话)",
                    onClick = onCancelAll,
                    danger = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (groups.isEmpty()) {
            item {
                WristCard(radius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                    AppText("暂无下载任务", style = WristType.Label)
                    Spacer(Modifier.height(4.dp))
                    AppText(
                        "在作品详情点「缓存」可勾选多话一次下载，完成后会自动合并到书架的同一本漫画里。",
                        style = WristType.Caption,
                        color = WristColors.TextMuted
                    )
                }
            }
        }
        if (activeGroups.isNotEmpty()) {
            item { SectionHeading(title = "进行中", trailing = "${activeGroups.size} 本") }
            activeGroups.forEach { group ->
                item(key = "active:${group.albumId}") {
                    AlbumDownloadCard(
                        group = group,
                        onRetry = { onRetryAlbum(group.albumId) },
                        onCancel = { onCancelAlbum(group.albumId) },
                        onRemove = { onRemoveAlbum(group.albumId) }
                    )
                }
            }
        }
        if (completedGroups.isNotEmpty()) {
            item { SectionHeading(title = "已保存", trailing = "${completedGroups.size} 本") }
            completedGroups.forEach { group ->
                item(key = "done:${group.albumId}") {
                    AlbumDownloadCard(
                        group = group,
                        onRetry = { onRetryAlbum(group.albumId) },
                        onCancel = { onCancelAlbum(group.albumId) },
                        onRemove = { onRemoveAlbum(group.albumId) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumDownloadCard(
    group: AlbumDownloadGroup,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit
) {
    val activeTask = group.runningTasks.firstOrNull() ?: group.queuedTasks.firstOrNull()
    val firstFailed = group.tasks.firstOrNull { it.state == DownloadState.FAILED }

    WristCard(radius = 22.dp, contentPadding = PaddingValues(13.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AppText(
                text = group.albumName,
                style = WristType.Label,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            when {
                group.runningTasks.isNotEmpty() -> StatusBadge("下载中")
                group.queuedTasks.isNotEmpty() -> StatusBadge("排队中")
                group.failedCount > 0 -> StatusBadge(
                    text = "失败 ${group.failedCount}",
                    containerColor = WristColors.CoralTint,
                    contentColor = WristColors.Coral
                )
                else -> StatusBadge(
                    text = "已完成",
                    containerColor = WristColors.MintTint,
                    contentColor = WristColors.Mint
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        val detailLine = when {
            group.runningTasks.isNotEmpty() -> {
                val cur = group.runningTasks.first()
                if (cur.totalPages > 0) {
                    "正在下载：${cur.chapterName} · ${cur.donePages}/${cur.totalPages} 页"
                } else {
                    "正在下载：${cur.chapterName}…"
                }
            }
            group.queuedTasks.isNotEmpty() -> {
                "等待下载：${activeTask?.chapterName.orEmpty()}"
            }
            group.failedCount > 0 -> {
                "有 ${group.failedCount} 话失败（如 ${firstFailed?.chapterName.orEmpty()}）"
            }
            else -> {
                "共 ${group.totalCount} 话已全部保存至书架"
            }
        }
        AppText(
            text = detailLine,
            style = WristType.Caption,
            color = if (group.failedCount > 0 && !group.isActive) WristColors.Coral else WristColors.TextSecondary,
            maxLines = 2
        )

        Spacer(Modifier.height(8.dp))
        ProgressTrack(
            progress = group.overallProgress,
            modifier = Modifier.fillMaxWidth(),
            height = 4.dp,
            color = when {
                group.isAllDone -> WristColors.Mint
                group.failedCount > 0 && !group.isActive -> WristColors.Coral
                else -> WristColors.Accent
            }
        )
        Spacer(Modifier.height(5.dp))
        val pct = (group.overallProgress * 100f).toInt()
        AppText(
            text = "已完成 ${group.doneCount} / ${group.totalCount} 话 · $pct%",
            style = WristType.Overline,
            color = WristColors.TextMuted,
            maxLines = 1
        )

        if (!group.isActive && group.failedCount > 0 && !firstFailed?.message.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            AppText(
                text = firstFailed?.message.orEmpty(),
                style = WristType.Overline,
                color = WristColors.Coral,
                maxLines = 2
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when {
                group.isActive -> {
                    PillButton("取消下载", onCancel, danger = true, modifier = Modifier.fillMaxWidth())
                }
                group.failedCount > 0 -> {
                    PillButton("重试失败", onRetry, selected = true, modifier = Modifier.weight(1.1f))
                    PillButton("移除", onRemove, modifier = Modifier.weight(0.9f))
                }
                else -> {
                    PillButton("移除记录", onRemove, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
