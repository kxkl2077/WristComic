package com.wristcomic.ui.discover

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.DiscoverMode
import com.wristcomic.OnlineUiState
import com.wristcomic.data.remote.OnlineSearchItem
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.LoadingSpinner
import com.wristcomic.ui.components.PillButton
import com.wristcomic.ui.components.ScreenHeader
import com.wristcomic.ui.components.SearchField
import com.wristcomic.ui.components.SectionHeading
import com.wristcomic.ui.components.WearPageScaffold
import com.wristcomic.ui.components.WristCard
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun DiscoverScreen(
    state: OnlineUiState,
    listState: ScalingLazyListState = rememberScalingLazyListState(initialCenterItemIndex = 0),
    onInit: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onShowPopular: () -> Unit,
    onLoadMore: () -> Unit,
    onPreviousPage: () -> Unit,
    onOpenItem: (OnlineSearchItem) -> Unit,
    onOpenOpds: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    loadCover: suspend (String, Int) -> Bitmap?
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        onInit()
    }

    WearPageScaffold(
        modifier = Modifier.imePadding(),
        listState = listState,
        itemSpacing = 6.dp
    ) {
        item { ScreenHeader("发现", onBack = onBack) }
        item {
            SearchField(
                value = state.query,
                onValueChange = onQueryChange,
                placeholder = "搜索漫画名或作者",
                onSubmit = { if (!state.searching) onSearch(state.query) }
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PillButton(
                    text = if (state.searching && state.mode == DiscoverMode.SEARCH) "搜索中…" else "搜索",
                    onClick = {
                        keyboard?.hide()
                        if (!state.searching) onSearch(state.query)
                    },
                    modifier = Modifier.weight(1f),
                    selected = true,
                    icon = Icons.Default.Search
                )
                PillButton(
                    text = "热门",
                    onClick = {
                        keyboard?.hide()
                        if (!state.searching) onShowPopular()
                    },
                    modifier = Modifier.weight(0.7f),
                    tinted = state.mode == DiscoverMode.POPULAR && state.items.isNotEmpty()
                )
            }
        }
        state.error?.let { message ->
            item {
                WristCard {
                    AppText("暂时没连上", style = WristType.Title, color = WristColors.Coral)
                    Spacer(Modifier.height(4.dp))
                    AppText(message, style = WristType.Caption, color = WristColors.TextMuted, maxLines = 3)
                    Spacer(Modifier.height(10.dp))
                    PillButton(
                        text = "再试一次",
                        onClick = {
                            if (state.mode == DiscoverMode.POPULAR) onShowPopular()
                            else onSearch(state.query)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        if (state.searching) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LoadingSpinner(size = 18.dp)
                    Spacer(Modifier.width(8.dp))
                    AppText("正在加载…", style = WristType.Caption, color = WristColors.TextMuted)
                }
            }
        }
        if (state.items.isNotEmpty()) {
            item {
                val heading = if (state.mode == DiscoverMode.POPULAR) "热门漫画" else "搜索结果"
                SectionHeading(heading, "第 ${state.page} 页")
            }
        }
        items(state.items.size, key = { state.items[it].id }) { index ->
            val item = state.items[index]
            HyperDiscoverRow(item, loadCover) { onOpenItem(item) }
        }
        if (state.items.isNotEmpty() && !state.searching) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PillButton(
                        text = "上一页",
                        onClick = {
                            onPreviousPage()
                            scope.launch { listState.scrollToItem(3) }
                        },
                        modifier = Modifier.weight(1f),
                        enabled = state.page > 1
                    )
                    PillButton(
                        text = "下一页",
                        onClick = {
                            onLoadMore()
                            scope.launch { listState.scrollToItem(3) }
                        },
                        modifier = Modifier.weight(1f),
                        selected = true,
                        enabled = state.hasMore
                    )
                }
            }
        }
        if (!state.searching && state.hasLoaded && state.items.isEmpty() && state.error == null) {
            item {
                val emptyText = if (state.mode == DiscoverMode.SEARCH && state.query.isNotBlank()) {
                    "没有找到「${state.query.trim()}」"
                } else {
                    "暂无结果，点上方「热门」重试"
                }
                AppText(
                    text = emptyText,
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    style = WristType.Caption,
                    color = WristColors.TextMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PillButton("自建书库", onOpenOpds, Modifier.weight(1f), tinted = true)
                PillButton("连接设置", onOpenSettings, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HyperDiscoverRow(
    item: OnlineSearchItem,
    loadCover: suspend (String, Int) -> Bitmap?,
    onClick: () -> Unit
) {
    var cover by remember(item.id, item.coverUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.id, item.coverUrl) { cover = loadCover(item.coverUrl, 180) }
    val coverShape = SmoothRoundedCornerShape(11.dp)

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
                    .size(44.dp, 60.dp)
                    .clip(coverShape)
                    .background(WristColors.SurfaceHigh),
                contentAlignment = Alignment.Center
            ) {
                val image = remember(cover) { cover?.asImageBitmap() }
                if (image != null) {
                    Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    AppText(item.name.take(1).ifBlank { "漫" }, style = WristType.Title, color = WristColors.TextMuted)
                }
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AppText(item.name, style = WristType.Label, maxLines = 2)
                AppText(
                    text = item.author.ifBlank { "查看详情" },
                    style = WristType.Caption,
                    color = WristColors.TextMuted,
                    maxLines = 1
                )
            }
        }
    }
}
