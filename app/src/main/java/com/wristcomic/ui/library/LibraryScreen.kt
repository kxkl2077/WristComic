package com.wristcomic.ui.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Delete
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.LibraryUiState
import com.wristcomic.data.Comic
import com.wristcomic.data.ComicEntry
import com.wristcomic.ui.components.*
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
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
        Column(Modifier.fillMaxSize().background(WristColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 30.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppText(if (deleting) "正在删除…" else "删除这本漫画？", style = WristType.Title)
            AppText(selected.title, style = WristType.Label, maxLines = 3)
            AppText(if (selected.kind == com.wristcomic.data.ComicKind.DEMO)
                "从书架移除示例，刷新后也会保持移除。"
                else "将删除此漫画的本地文件和阅读进度，删除后需重新导入或下载。",
                style = WristType.Caption, color = WristColors.TextMuted)
            deleteError?.let { AppText(it, style = WristType.Caption, color = WristColors.Coral) }
            if (deleting) LoadingSpinner() else {
                PillButton("确认删除", {
                    deleting = true
                    deleteError = null
                    scope.launch {
                        try {
                            val error = onDeleteComic(selected)
                            if (error == null) pendingDelete = null else deleteError = error
                        } finally { deleting = false }
                    }
                }, Modifier.fillMaxWidth(), selected = true)
                PillButton("取消", { pendingDelete = null }, Modifier.fillMaxWidth())
            }
        }
        return
    }
    val featured = state.items.firstOrNull { it.hasStarted } ?: state.items.firstOrNull()
    // Allocating a brush every frame shows up as jank on low-end GPUs.
    val heroFade = remember { Brush.verticalGradient(listOf(Color.Transparent, WristColors.Surface)) }
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    Box(Modifier.fillMaxSize().background(WristColors.Background)) {
        ScalingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            autoCentering = null,
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 46.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { ScreenHeader("书架", "把故事带在腕上") }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("找漫画", onOpenDiscover, Modifier.weight(1f), selected = true, icon = Icons.Default.Search)
                    RoundIconButton(Icons.Default.Settings, "设置", onOpenSettings)
                }
            }
            if (featured != null && !managing) {
                item {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .background(WristColors.Surface).clickable { onOpenComic(featured.comic) }) {
                        Box(Modifier.fillMaxWidth().height(102.dp)) {
                            val heroCover = remember(featured.cover) { featured.cover?.asImageBitmap() }
                            if (heroCover != null) {
                                Image(heroCover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                            Box(Modifier.fillMaxSize().background(heroFade))
                            AppText(if (featured.hasStarted) "继续上次的故事" else "今天，从这里开始",
                                Modifier.align(Alignment.BottomStart).padding(12.dp),
                                style = WristType.Caption, color = WristColors.Amber)
                        }
                        Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 14.dp)) {
                            AppText(featured.comic.title, style = WristType.Title, maxLines = 2)
                            Spacer(Modifier.height(7.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppText(if (featured.hasStarted) "第 ${featured.lastPage + 1} 页 / ${featured.comic.pageCount}"
                                    else "${featured.comic.pageCount} 页 · 开始阅读", Modifier.weight(1f),
                                    style = WristType.Caption, color = WristColors.TextMuted)
                                AppIcon(Icons.AutoMirrored.Filled.ArrowForward, WristColors.Amber, Modifier.size(18.dp))
                            }
                            if (featured.hasStarted) {
                                Spacer(Modifier.height(9.dp))
                                ProgressTrack(featured.progress, Modifier.fillMaxWidth(), height = 3.dp)
                            }
                        }
                    }
                }
            }
            item {
                PillButton(if (managing) "完成管理" else "管理漫画", { managing = !managing },
                    Modifier.fillMaxWidth(), selected = managing)
            }
            item { SectionHeading(if (managing) "点击垃圾桶删除" else "我的漫画", "${state.items.size} 本") }
            if (state.isLoading && state.items.isEmpty()) {
                item { LoadingSpinner(Modifier.padding(20.dp)) }
            }
            state.error?.let { message ->
                item {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(WristColors.Surface).padding(12.dp)) {
                        AppText("书架更新失败", style = WristType.Label, color = WristColors.Coral)
                        AppText(message, style = WristType.Caption, color = WristColors.TextMuted, maxLines = 3)
                        Spacer(Modifier.height(8.dp))
                        PillButton("重试", onRefresh)
                    }
                }
            }
            items(state.items.size, key = { state.items[it].comic.id }) { index ->
                val entry = state.items[index]
                LibraryRow(entry, managing, onDelete = {
                    deleteError = null
                    pendingDelete = entry.comic
                }, onClick = { onOpenComic(entry.comic) })
            }
            if (!state.isLoading && state.items.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        AppText("还没有故事", style = WristType.Title)
                        Spacer(Modifier.height(5.dp))
                        AppText("在线找一本，或导入自己的漫画。", style = WristType.Caption, color = WristColors.TextMuted)
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("离线下载", onOpenDownloads, Modifier.weight(1f))
                    PillButton("导入", onOpenHelp, Modifier.weight(1f))
                }
            }
            item { PillButton("刷新书架", onRefresh, Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun LibraryRow(entry: ComicEntry, managing: Boolean, onDelete: () -> Unit, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(WristColors.Surface)
        .clickable(onClick = if (managing) onDelete else onClick).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!managing) Box(Modifier.size(42.dp, 56.dp).clip(RoundedCornerShape(10.dp)).background(WristColors.SurfaceHigh),
            contentAlignment = Alignment.Center) {
            val cover = remember(entry.cover) { entry.cover?.asImageBitmap() }
            if (cover != null) Image(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else AppText(entry.comic.title.take(1), style = WristType.Title, color = WristColors.Amber)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            AppText(entry.comic.title, style = WristType.Label, maxLines = 2)
            Spacer(Modifier.height(5.dp))
            AppText(if (entry.hasStarted) "读到第 ${entry.lastPage + 1} 页" else "${entry.comic.pageCount} 页 · 未读",
                style = WristType.Caption, color = WristColors.TextMuted)
            if (entry.hasStarted) {
                Spacer(Modifier.height(6.dp))
                ProgressTrack(entry.progress, Modifier.fillMaxWidth(), height = 2.dp)
            }
        }
        if (managing) {
            Spacer(Modifier.width(6.dp))
            RoundIconButton(Icons.Default.Delete, "删除${entry.comic.title}", onDelete)
        }
    }
}
