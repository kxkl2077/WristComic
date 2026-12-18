package com.wristcomic.ui.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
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

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun DownloadsScreen(
    tasks: List<DownloadTask>,
    onBack: () -> Unit,
    onRetry: (DownloadTask) -> Unit,
    onCancel: (String) -> Unit,
    onCancelAll: () -> Unit,
    onRemove: (String) -> Unit
) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val active = tasks.filter { it.state != DownloadState.DONE }
    val runningOrQueued = active.filter { it.state == DownloadState.QUEUED || it.state == DownloadState.RUNNING }
    val completed = tasks.filter { it.state == DownloadState.DONE }

    WearPageScaffold(listState = listState, itemSpacing = 7.dp) {
        item {
            ScreenHeader(
                title = "离线下载",
                subtitle = if (tasks.isEmpty()) "支持在作品详情里多选批量缓存" else "${completed.size} 已完成 · ${active.size} 进行中",
                onBack = onBack
            )
        }
        if (runningOrQueued.size >= 2) {
            item {
                PillButton(
                    text = "全部取消 (${runningOrQueued.size})",
                    onClick = onCancelAll,
                    danger = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (tasks.isEmpty()) {
            item {
                WristCard(radius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                    AppText("把喜欢的漫画带走", style = WristType.Label)
                    Spacer(Modifier.height(4.dp))
                    AppText(
                        "在作品详情点「缓存」可勾选多话一次下载，完成后会自动合并到书架的同一本漫画里。",
                        style = WristType.Caption,
                        color = WristColors.TextMuted
                    )
                }
            }
        }
        if (active.isNotEmpty()) {
            item { SectionHeading(title = "进行中", trailing = "${active.size}") }
            active.forEach { task ->
                item(key = task.key) {
                    TaskCard(
                        task = task,
                        onRetry = { onRetry(task) },
                        onCancel = { onCancel(task.key) },
                        onRemove = { onRemove(task.key) }
                    )
                }
            }
        }
        if (completed.isNotEmpty()) {
            item { SectionHeading(title = "已保存", trailing = "${completed.size}") }
            completed.forEach { task ->
                item(key = task.key) {
                    TaskCard(
                        task = task,
                        onRetry = { onRetry(task) },
                        onCancel = { onCancel(task.key) },
                        onRemove = { onRemove(task.key) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskCard(
    task: DownloadTask,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit
) {
    WristCard(radius = 20.dp, contentPadding = PaddingValues(11.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AppText(task.albumName, style = WristType.Overline, color = WristColors.TextMuted, maxLines = 1, modifier = Modifier.weight(1f))
            when (task.state) {
                DownloadState.QUEUED -> StatusBadge("排队中")
                DownloadState.RUNNING -> StatusBadge("下载中")
                DownloadState.DONE -> StatusBadge("已保存", containerColor = WristColors.MintTint, contentColor = WristColors.Mint)
                DownloadState.FAILED -> StatusBadge("失败", containerColor = WristColors.CoralTint, contentColor = WristColors.Coral)
            }
        }
        Spacer(Modifier.height(4.dp))
        AppText(task.chapterName, style = WristType.Label, maxLines = 2)
        if (task.state == DownloadState.RUNNING && task.totalPages > 0) {
            Spacer(Modifier.height(6.dp))
            ProgressTrack(task.progress, Modifier.fillMaxWidth(), height = 3.dp)
            Spacer(Modifier.height(3.dp))
            AppText("${task.donePages} / ${task.totalPages} 页", style = WristType.Overline, color = WristColors.TextMuted)
        }
        if (task.state == DownloadState.FAILED) {
            task.message?.let {
                Spacer(Modifier.height(4.dp))
                AppText(it, style = WristType.Caption, color = WristColors.Coral, maxLines = 3)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            when (task.state) {
                DownloadState.QUEUED, DownloadState.RUNNING -> {
                    PillButton("取消", onCancel, danger = true, modifier = Modifier.fillMaxWidth())
                }
                DownloadState.FAILED -> {
                    PillButton("重试", onRetry, selected = true, modifier = Modifier.weight(1f))
                    PillButton("移除", onRemove, modifier = Modifier.weight(1f))
                }
                DownloadState.DONE -> {
                    PillButton("移除", onRemove, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
