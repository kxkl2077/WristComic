package com.wristcomic.ui.transfer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.data.remote.AppUpdater
import com.wristcomic.data.remote.TransferRecord
import com.wristcomic.data.remote.WifiTransferServer
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.PillButton
import com.wristcomic.ui.components.ScreenHeader
import com.wristcomic.ui.components.SectionHeading
import com.wristcomic.ui.components.StatusBadge
import com.wristcomic.ui.components.WearPageScaffold
import com.wristcomic.ui.components.WristCard
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun WifiTransferScreen(
    comicsDir: File,
    onFileReceived: () -> Unit,
    onBack: () -> Unit
) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    var serverUrl by remember { mutableStateOf("") }
    var serverError by remember { mutableStateOf<String?>(null) }
    val records = remember { mutableStateListOf<TransferRecord>() }

    DisposableEffect(view) {
        view.keepScreenOn = true
        val server = WifiTransferServer(
            comicsDir = comicsDir,
            onFileReceived = { rec ->
                scope.launch {
                    records.add(0, rec)
                    onFileReceived()
                }
            }
        )
        server.start().fold(
            onSuccess = { url ->
                serverUrl = url
                serverError = null
            },
            onFailure = { err ->
                serverError = err.message ?: "启动服务失败"
            }
        )
        onDispose {
            view.keepScreenOn = false
            server.stop()
        }
    }

    WearPageScaffold(listState = listState, itemSpacing = 8.dp) {
        item { ScreenHeader(title = "Wi-Fi 传漫", onBack = onBack) }

        item {
            WristCard(radius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppText("局域网地址", style = WristType.Label)
                    StatusBadge(
                        text = if (serverError == null) "运行中" else "失败",
                        containerColor = if (serverError == null) WristColors.MintTint else WristColors.CoralTint,
                        contentColor = if (serverError == null) WristColors.Mint else WristColors.Coral
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (serverError != null) {
                    AppText(serverError.orEmpty(), style = WristType.Caption, color = WristColors.Coral)
                } else {
                    AppText(
                        text = serverUrl,
                        style = WristType.Mono.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = WristColors.AccentSoft,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    AppText(
                        text = "确保手机/电脑与手表在同一 Wi-Fi 下，用浏览器打开上方地址即可传 CBZ、ZIP 或图片。",
                        style = WristType.Caption,
                        color = WristColors.TextMuted
                    )
                }
            }
        }

        if (records.isNotEmpty()) {
            item { SectionHeading(title = "本次已接收", trailing = "${records.size} 个") }
            items(records.size, key = { "${records[it].fileName}#${records[it].timestamp}" }) { idx ->
                val rec = records[idx]
                WristCard(radius = 18.dp, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        AppText(rec.fileName, style = WristType.Label, maxLines = 1)
                        AppText(
                            text = AppUpdater.formatSize(rec.sizeBytes).ifBlank { "已完成" },
                            style = WristType.Overline,
                            color = WristColors.Mint
                        )
                    }
                }
            }
        }

        item {
            PillButton(
                text = "停止传漫并返回",
                onClick = onBack,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
