package com.wristcomic.ui.download

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.data.remote.DownloadState
import com.wristcomic.data.remote.DownloadTask
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.PillButton
import com.wristcomic.ui.components.ProgressTrack
import com.wristcomic.ui.components.ScreenHeader
import com.wristcomic.ui.components.SectionHeading
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun DownloadsScreen(
    tasks: List<DownloadTask>,
    onBack: () -> Unit,
    onRetry: (DownloadTask) -> Unit,
    onRemove: (String) -> Unit
) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val active = tasks.filter { it.state != DownloadState.DONE }
    val completed = tasks.filter { it.state == DownloadState.DONE }
    ScalingLazyColumn(
        state = listState,
        autoCentering = null,
        modifier = Modifier.fillMaxSize().background(WristColors.Background),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 36.dp, bottom = 46.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = "下载", subtitle = if (tasks.isEmpty()) "离线阅读，随时翻开" else "${completed.size} 已完成 · ${active.size} 个待完成",
                onBack = onBack
            )
        }
        if (tasks.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = WristColors.Surface)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppText("把喜欢的漫画带走", style = WristType.Label)
                        AppText("在作品章节中点「缓存」，完成后即可离线阅读。", style = WristType.Body, color = WristColors.TextMuted)
                    }
                }
            }
        }
        if (active.isNotEmpty()) {
            item { SectionHeading(title = "进行中", trailing = "${active.size}") }
            active.forEach { task ->
                item(key = task.key) { TaskCard(task, { onRetry(task) }, { onRemove(task.key) }) }
            }
        }
        if (completed.isNotEmpty()) {
            item { SectionHeading(title = "已保存", trailing = "${completed.size}") }
            completed.forEach { task ->
                item(key = task.key) { TaskCard(task, { onRetry(task) }, { onRemove(task.key) }) }
            }
        }
    }
}

@Composable
private fun TaskCard(task: DownloadTask, onRetry: () -> Unit, onRemove: () -> Unit) {
    val label = when (task.state) {
        DownloadState.QUEUED -> "等待下载"
        DownloadState.RUNNING -> "正在下载"
        DownloadState.DONE -> "已离线保存"
        DownloadState.FAILED -> "下载失败"
    }
    Card(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = WristColors.Surface)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppText(
                label, style = WristType.Caption,
                color = if (task.state == DownloadState.RUNNING || task.state == DownloadState.FAILED) WristColors.Amber else WristColors.TextMuted
            )
            AppText(task.chapterName, style = WristType.Label, maxLines = 2)
            AppText(task.albumName, style = WristType.Caption, color = WristColors.TextMuted, maxLines = 1)
            if (task.state == DownloadState.RUNNING && task.totalPages > 0) {
                ProgressTrack(task.progress, Modifier.fillMaxWidth(), height = 4.dp)
                AppText("${task.donePages} / ${task.totalPages} 页", style = WristType.Caption, color = WristColors.TextMuted)
            }
            if (task.state == DownloadState.FAILED) {
                task.message?.let { AppText(it, style = WristType.Caption, color = WristColors.TextMuted, maxLines = 3) }
            }
            if (task.state != DownloadState.RUNNING) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (task.state == DownloadState.FAILED) {
                        PillButton("重试", onRetry, selected = true, modifier = Modifier.weight(1f))
                    }
                    PillButton("移除", onRemove, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
