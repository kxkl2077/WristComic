package com.wristcomic.ui.history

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.wristcomic.data.HistoryEntry
import com.wristcomic.ui.components.AppIcon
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
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun HistoryScreen(
    items: List<HistoryEntry>,
    listState: ScalingLazyListState = rememberScalingLazyListState(initialCenterItemIndex = 0),
    localCovers: Map<String, Bitmap?>,
    onOpenEntry: (HistoryEntry) -> Unit,
    onRemoveEntry: (String) -> Unit,
    onClearAll: () -> Unit,
    onBack: () -> Unit,
    loadRemoteCover: suspend (String, Int) -> Bitmap?
) {
    var managing by remember { mutableStateOf(false) }
    var clearArmed by remember { mutableStateOf(false) }

    BackHandler(enabled = managing) {
        managing = false
    }

    LaunchedEffect(clearArmed) {
        if (clearArmed) {
            delay(3_000L)
            clearArmed = false
        }
    }

    WearPageScaffold(listState = listState, itemSpacing = 8.dp) {
        item {
            ScreenHeader(
                title = "历史记录",
                subtitle = if (items.isEmpty()) "本地与在线阅读记录" else "最近 ${items.size} 条",
                onBack = onBack
            )
        }

        if (items.isNotEmpty()) {
            item {
                SectionHeading(
                    title = if (managing) "点选删除记录" else "最近阅读",
                    trailing = if (managing) "完成" else "管理",
                    onTrailingClick = { managing = !managing },
                    trailingHighlight = managing
                )
            }
        }

        if (items.isEmpty()) {
            item {
                WristCard(radius = 22.dp, contentPadding = PaddingValues(15.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AppText("暂无阅读历史", style = WristType.Title)
                        AppText(
                            "打开任意本地或在线漫画后，这里会自动记录你读到的章节与页码。",
                            style = WristType.Caption,
                            color = WristColors.TextMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        items(items.size, key = { items[it].key }) { index ->
            val entry = items[index]
            HistoryRow(
                entry = entry,
                localCover = if (!entry.isOnline) localCovers[entry.comicId] else null,
                managing = managing,
                onClick = { onOpenEntry(entry) },
                onDelete = { onRemoveEntry(entry.key) },
                loadRemoteCover = loadRemoteCover
            )
        }

        if (items.isNotEmpty()) {
            item {
                Spacer(Modifier.height(2.dp))
                PillButton(
                    text = if (clearArmed) "再次点按确认清空" else "清空全部历史",
                    selected = clearArmed,
                    danger = true,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (clearArmed) {
                            clearArmed = false
                            managing = false
                            onClearAll()
                        } else {
                            clearArmed = true
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    localCover: Bitmap?,
    managing: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    loadRemoteCover: suspend (String, Int) -> Bitmap?
) {
    var remoteBitmap by remember(entry.key, entry.coverUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(entry.key, entry.coverUrl) {
        if (entry.isOnline && entry.coverUrl.isNotBlank()) {
            remoteBitmap = loadRemoteCover(entry.coverUrl, 160)
        }
    }
    val coverBitmap = if (entry.isOnline) remoteBitmap else localCover
    val coverShape = SmoothRoundedCornerShape(10.dp)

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
                    .size(40.dp, 54.dp)
                    .clip(coverShape)
                    .background(WristColors.SurfaceHigh),
                contentAlignment = Alignment.Center
            ) {
                val img = remember(coverBitmap) { coverBitmap?.asImageBitmap() }
                if (img != null) {
                    Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    AppText(entry.title.take(1).ifBlank { "漫" }, style = WristType.Title, color = WristColors.TextMuted)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                AppText(entry.title, style = WristType.Label, maxLines = 1)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    StatusBadge(
                        text = if (entry.isOnline) "在线" else "本地",
                        containerColor = if (entry.isOnline) WristColors.AccentTint else WristColors.MintTint,
                        contentColor = if (entry.isOnline) WristColors.AccentSoft else WristColors.Mint
                    )
                    AppText(
                        text = formatRelativeTime(entry.timestamp),
                        style = WristType.Overline,
                        color = WristColors.TextMuted,
                        maxLines = 1
                    )
                }
                val progressText = buildString {
                    if (entry.chapterTitle.isNotBlank()) {
                        append(entry.chapterTitle)
                        if (entry.pageCount > 0) append(" · ")
                    }
                    if (entry.pageCount > 0) {
                        append("${entry.page + 1}/${entry.pageCount} 页")
                    }
                }.ifBlank { "点击继续阅读" }
                AppText(progressText, style = WristType.Overline, color = WristColors.TextSecondary, maxLines = 1)
                if (entry.pageCount > 0) {
                    ProgressTrack(entry.progress, Modifier.fillMaxWidth(), height = 2.5.dp)
                }
            }
            if (managing) {
                Spacer(Modifier.width(8.dp))
                MiuixIconButton(
                    onClick = onDelete,
                    backgroundColor = WristColors.Coral,
                    cornerRadius = 16.dp,
                    minHeight = 32.dp,
                    minWidth = 32.dp
                ) {
                    AppIcon(Icons.Default.Delete, Color.White, Modifier.size(16.dp))
                }
            }
        }
    }
}

private fun formatRelativeTime(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    val diff = (System.currentTimeMillis() - timestamp).coerceAtLeast(0L)
    val minutes = diff / 60_000L
    val hours = minutes / 60L
    val days = hours / 24L
    return when {
        minutes < 1L -> "刚刚"
        minutes < 60L -> "${minutes}分钟前"
        hours < 24L -> "${hours}小时前"
        days == 1L -> "昨天"
        days < 7L -> "${days}天前"
        else -> SimpleDateFormat("MM-dd", Locale.getDefault()).format(Date(timestamp))
    }
}
