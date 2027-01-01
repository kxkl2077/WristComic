package com.wristcomic.ui.opds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.data.remote.AppUpdater
import com.wristcomic.data.remote.OpdsClient
import com.wristcomic.data.remote.OpdsConfig
import com.wristcomic.data.remote.OpdsEntry
import com.wristcomic.data.remote.OpdsFeed
import com.wristcomic.ui.components.AppIcon
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.LoadingSpinner
import com.wristcomic.ui.components.PillButton
import com.wristcomic.ui.components.ProgressTrack
import com.wristcomic.ui.components.ScreenHeader
import com.wristcomic.ui.components.StatusBadge
import com.wristcomic.ui.components.WearPageScaffold
import com.wristcomic.ui.components.WristCard
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun OpdsScreen(
    initialConfig: OpdsConfig,
    comicsDir: File,
    onSaveConfig: (OpdsConfig) -> Unit,
    onComicImported: () -> Unit,
    onBack: () -> Unit
) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val scope = rememberCoroutineScope()

    var urlField by remember(initialConfig.serverUrl) { mutableStateOf(initialConfig.serverUrl) }
    var userField by remember(initialConfig.username) { mutableStateOf(initialConfig.username) }
    var passField by remember(initialConfig.password) { mutableStateOf(initialConfig.password) }
    var configExpanded by remember { mutableStateOf(initialConfig.serverUrl.isBlank()) }

    val urlStack = remember { mutableStateListOf<String>() }
    var feed by remember { mutableStateOf<OpdsFeed?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var downloadingTitle by remember { mutableStateOf<String?>(null) }
    var dlDone by remember { mutableLongStateOf(0L) }
    var dlTotal by remember { mutableLongStateOf(0L) }
    var notice by remember { mutableStateOf<String?>(null) }

    fun loadUrl(target: String?, pushCurrent: Boolean = false) {
        val cfg = OpdsConfig(urlField.trim(), userField.trim(), passField)
        onSaveConfig(cfg)
        loading = true
        error = null
        notice = null
        scope.launch {
            val res = OpdsClient.fetchFeed(cfg, target)
            loading = false
            res.fold(
                onSuccess = { loaded ->
                    if (pushCurrent && target != null) {
                        urlStack.add(target)
                    } else if (!pushCurrent && urlStack.isEmpty() && cfg.serverUrl.isNotBlank()) {
                        urlStack.add(cfg.serverUrl)
                    }
                    feed = loaded
                    configExpanded = false
                },
                onFailure = { err ->
                    error = err.message ?: "连接 OPDS 失败"
                }
            )
        }
    }

    LaunchedEffect(Unit) {
        if (initialConfig.serverUrl.isNotBlank() && feed == null) {
            loadUrl(initialConfig.serverUrl, pushCurrent = false)
        }
    }

    WearPageScaffold(listState = listState, itemSpacing = 8.dp) {
        item {
            ScreenHeader(
                title = feed?.title?.take(10) ?: "自建书库",
                subtitle = "Komga / Kavita / OPDS",
                onBack = {
                    if (urlStack.size > 1) {
                        urlStack.removeAt(urlStack.lastIndex)
                        loadUrl(urlStack.lastOrNull(), pushCurrent = false)
                    } else {
                        onBack()
                    }
                }
            )
        }

        item {
            PillButton(
                text = if (configExpanded) "收起服务器配置" else "配置 OPDS 服务器",
                onClick = { configExpanded = !configExpanded },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (configExpanded) {
            item {
                WristCard(radius = 22.dp, contentPadding = PaddingValues(13.dp)) {
                    AppText("OPDS 目录地址", style = WristType.Label)
                    Spacer(Modifier.height(6.dp))
                    MiuixTextField(
                        value = urlField,
                        onValueChange = { urlField = it },
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = MiuixTheme.colorScheme.background,
                        cornerRadius = 14.dp,
                        label = "http://IP:25600/opds/v1.2/catalog",
                        singleLine = true,
                        textStyle = WristType.Mono.copy(color = WristColors.Text, fontSize = 11.sp)
                    )
                    Spacer(Modifier.height(8.dp))
                    MiuixTextField(
                        value = userField,
                        onValueChange = { userField = it },
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = MiuixTheme.colorScheme.background,
                        cornerRadius = 14.dp,
                        label = "用户名（可选）",
                        singleLine = true,
                        textStyle = WristType.Body.copy(color = WristColors.Text)
                    )
                    Spacer(Modifier.height(8.dp))
                    MiuixTextField(
                        value = passField,
                        onValueChange = { passField = it },
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = MiuixTheme.colorScheme.background,
                        cornerRadius = 14.dp,
                        label = "密码（可选）",
                        singleLine = true,
                        textStyle = WristType.Body.copy(color = WristColors.Text)
                    )
                    Spacer(Modifier.height(10.dp))
                    PillButton(
                        text = "连接书库",
                        selected = true,
                        onClick = {
                            urlStack.clear()
                            loadUrl(urlField.trim(), pushCurrent = false)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        downloadingTitle?.let { title ->
            item {
                WristCard(radius = 20.dp, contentPadding = PaddingValues(12.dp)) {
                    AppText("正在下载：$title", style = WristType.Caption, color = WristColors.AccentSoft, maxLines = 1)
                    Spacer(Modifier.height(6.dp))
                    val p = if (dlTotal > 0L) (dlDone.toFloat() / dlTotal.toFloat()).coerceIn(0f, 1f) else 0f
                    ProgressTrack(p, Modifier.fillMaxWidth(), height = 3.5.dp)
                    Spacer(Modifier.height(4.dp))
                    AppText(
                        text = AppUpdater.formatSize(dlDone).ifBlank { "准备中…" },
                        style = WristType.Overline,
                        color = WristColors.TextMuted
                    )
                }
            }
        }

        notice?.let { msg ->
            item {
                AppText(
                    text = msg,
                    style = WristType.Caption,
                    color = WristColors.Mint,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)
                )
            }
        }

        error?.let { msg ->
            item {
                WristCard {
                    AppText(msg, style = WristType.Caption, color = WristColors.Coral, maxLines = 3)
                }
            }
        }

        if (loading) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LoadingSpinner(size = 18.dp)
                    Spacer(Modifier.width(8.dp))
                    AppText("正在加载目录…", style = WristType.Caption, color = WristColors.TextMuted)
                }
            }
        }

        val entries = feed?.entries.orEmpty()
        items(entries.size, key = { entries[it].id }) { idx ->
            val entry = entries[idx]
            OpdsEntryRow(
                entry = entry,
                busy = downloadingTitle != null,
                onClick = {
                    if (entry.isDownloadable) {
                        val cfg = OpdsConfig(urlField.trim(), userField.trim(), passField)
                        downloadingTitle = entry.title
                        dlDone = 0L
                        dlTotal = 0L
                        notice = null
                        error = null
                        scope.launch {
                            val res = OpdsClient.downloadEntry(cfg, entry, comicsDir) { d, t ->
                                dlDone = d
                                dlTotal = t
                            }
                            downloadingTitle = null
                            res.fold(
                                onSuccess = {
                                    onComicImported()
                                    notice = "已导入「${entry.title}」到书架！"
                                },
                                onFailure = { err ->
                                    error = err.message ?: "下载失败"
                                }
                            )
                        }
                    } else if (!entry.navUrl.isNullOrBlank()) {
                        loadUrl(entry.navUrl, pushCurrent = true)
                    }
                }
            )
        }
    }
}

@Composable
private fun OpdsEntryRow(
    entry: OpdsEntry,
    busy: Boolean,
    onClick: () -> Unit
) {
    WristCard(
        radius = 18.dp,
        onClick = if (busy) null else onClick,
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AppText(entry.title, style = WristType.Label, maxLines = 2)
                if (entry.subtitle.isNotBlank()) {
                    AppText(entry.subtitle, style = WristType.Overline, color = WristColors.TextMuted, maxLines = 1)
                }
            }
            Spacer(Modifier.width(8.dp))
            if (entry.isDownloadable) {
                StatusBadge("下载")
            } else {
                AppIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, WristColors.TextMuted, Modifier.size(16.dp))
            }
        }
    }
}
