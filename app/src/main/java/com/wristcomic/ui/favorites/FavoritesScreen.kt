package com.wristcomic.ui.favorites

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
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.data.FavoriteComic
import com.wristcomic.ui.components.AppIcon
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.LoadingSpinner
import com.wristcomic.ui.components.PillButton
import com.wristcomic.ui.components.ScreenHeader
import com.wristcomic.ui.components.StatusBadge
import com.wristcomic.ui.components.WearPageScaffold
import com.wristcomic.ui.components.WristCard
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun FavoritesScreen(
    items: List<FavoriteComic>,
    checking: Boolean,
    listState: ScalingLazyListState = rememberScalingLazyListState(initialCenterItemIndex = 0),
    onOpenAlbum: (String) -> Unit,
    onRemove: (String) -> Unit,
    onCheckUpdates: suspend () -> Int,
    onBack: () -> Unit,
    loadCover: suspend (String, Int) -> Bitmap?
) {
    val scope = rememberCoroutineScope()
    var checkNotice by remember { mutableStateOf<String?>(null) }

    WearPageScaffold(listState = listState, itemSpacing = 8.dp) {
        item {
            ScreenHeader(
                title = "追更收藏",
                subtitle = if (items.isEmpty()) "在线漫画追更列表" else "共 ${items.size} 部",
                onBack = onBack
            )
        }

        if (items.isNotEmpty()) {
            item {
                PillButton(
                    text = if (checking) "正在检查更新…" else "一键检查更新",
                    selected = true,
                    enabled = !checking,
                    icon = Icons.Default.Refresh,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        checkNotice = null
                        scope.launch {
                            val updated = onCheckUpdates()
                            checkNotice = if (updated > 0) "发现 $updated 部漫画有新章节！" else "全部已是最新章节"
                        }
                    }
                )
            }
        }

        if (checking) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LoadingSpinner(size = 16.dp)
                    Spacer(Modifier.width(8.dp))
                    AppText("正在同步最新章节…", style = WristType.Caption, color = WristColors.TextMuted)
                }
            }
        }

        checkNotice?.let { msg ->
            item {
                AppText(
                    text = msg,
                    style = WristType.Caption,
                    color = WristColors.Mint,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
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
                        AppText("暂无收藏漫画", style = WristType.Title)
                        AppText(
                            "在「发现」点开任意漫画详情后点击「收藏」，即可在这里一键追更。",
                            style = WristType.Caption,
                            color = WristColors.TextMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        items(items.size, key = { items[it].albumId }) { index ->
            val fav = items[index]
            FavoriteRow(
                item = fav,
                onClick = { onOpenAlbum(fav.albumId) },
                onRemove = { onRemove(fav.albumId) },
                loadCover = loadCover
            )
        }
    }
}

@Composable
private fun FavoriteRow(
    item: FavoriteComic,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    loadCover: suspend (String, Int) -> Bitmap?
) {
    var cover by remember(item.albumId, item.coverUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.albumId, item.coverUrl) {
        if (item.coverUrl.isNotBlank()) cover = loadCover(item.coverUrl, 160)
    }
    val coverShape = SmoothRoundedCornerShape(10.dp)

    WristCard(
        radius = 20.dp,
        onClick = onClick,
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
                val img = remember(cover) { cover?.asImageBitmap() }
                if (img != null) {
                    Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    AppText(item.name.take(1).ifBlank { "漫" }, style = WristType.Title, color = WristColors.TextMuted)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    AppText(
                        text = item.name,
                        style = WristType.Label,
                        maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.hasNewUpdate) {
                        StatusBadge(
                            text = "新更",
                            containerColor = WristColors.Coral,
                            contentColor = androidx.compose.ui.graphics.Color.White
                        )
                    }
                }
                val sub = buildString {
                    if (item.latestChapterName.isNotBlank()) {
                        append("最新：${item.latestChapterName}")
                    } else if (item.lastChapterCount > 0) {
                        append("共 ${item.lastChapterCount} 话")
                    } else if (item.author.isNotBlank()) {
                        append(item.author)
                    }
                }.ifBlank { "点击查看详情" }
                AppText(sub, style = WristType.Overline, color = WristColors.TextSecondary, maxLines = 1)
            }
            Spacer(Modifier.width(6.dp))
            MiuixIconButton(
                onClick = onRemove,
                backgroundColor = MiuixTheme.colorScheme.secondaryContainer,
                cornerRadius = 14.dp,
                minHeight = 28.dp,
                minWidth = 28.dp
            ) {
                AppIcon(Icons.Default.Close, WristColors.TextMuted, Modifier.size(14.dp))
            }
        }
    }
}
