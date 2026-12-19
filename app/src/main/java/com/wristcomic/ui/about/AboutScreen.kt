package com.wristcomic.ui.about

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.BuildConfig
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.ScreenHeader
import com.wristcomic.ui.components.StatusBadge
import com.wristcomic.ui.components.WearPageScaffold
import com.wristcomic.ui.components.WristCard
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)

    WearPageScaffold(listState = listState, itemSpacing = 8.dp) {
        item { ScreenHeader(title = "关于", onBack = onBack) }

        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(WristColors.Accent),
                    contentAlignment = Alignment.Center
                ) {
                    AppText("漫", style = WristType.Hero, color = WristColors.OnAccent)
                }
                AppText("腕上漫画 · WristComic", style = WristType.Title, textAlign = TextAlign.Center)
                StatusBadge("v${BuildConfig.VERSION_NAME}")
            }
        }

        item {
            WristCard(radius = 24.dp, contentPadding = PaddingValues(14.dp)) {
                InfoRow("开发者", "kxkl2077")
                InfoDivider()
                InfoRow("开源仓库", "kxkl2077/WristComic")
                InfoDivider()
                InfoRow("开源协议", "GPL-3.0")
                InfoDivider()
                InfoRow("适配平台", "Wear OS 3.0+")
            }
        }

        item {
            WristCard(radius = 24.dp, contentPadding = PaddingValues(14.dp)) {
                AppText("简介", style = WristType.Label)
                Spacer(Modifier.height(4.dp))
                AppText(
                    "专为 Wear OS 圆形手表打造的轻量漫画阅读器，支持多章节书架聚合、阅读器内选话切章、批量离线缓存与本地 CBZ/文件夹导入。",
                    style = WristType.Caption,
                    color = WristColors.TextMuted
                )
            }
        }

        item {
            AppText(
                text = "© 2026 kxkl2077",
                style = WristType.Overline,
                color = WristColors.TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppText(label, style = WristType.Caption, color = WristColors.TextMuted)
        AppText(value, style = WristType.Caption, color = WristColors.Text, maxLines = 1)
    }
}

@Composable
private fun InfoDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(WristColors.Divider)
    )
}
