package com.wristcomic.ui.settings

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.BuildConfig
import com.wristcomic.StorageSummary
import com.wristcomic.data.AccentTheme
import com.wristcomic.data.PageFitMode
import com.wristcomic.data.ReaderBackground
import com.wristcomic.data.ReaderSettings
import com.wristcomic.data.ReadingDirection
import com.wristcomic.data.ReadingMode
import com.wristcomic.data.remote.AppUpdater
import com.wristcomic.data.remote.CopyMangaApi
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.PillButton
import com.wristcomic.ui.components.ScreenHeader
import com.wristcomic.ui.components.SectionHeading
import com.wristcomic.ui.components.WearPageScaffold
import com.wristcomic.ui.components.WristCard
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.extra.SuperArrow
import top.yukonga.miuix.kmp.extra.SuperSwitch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.HorizontalDivider

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun SettingsScreen(
    settings: ReaderSettings,
    storagePath: String,
    storageSummary: StorageSummary = StorageSummary(),
    comicCount: Int,
    apiBase: String,
    onBack: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenWifiTransfer: () -> Unit = {},
    onOpenOpds: () -> Unit = {},
    onCheckUpdate: () -> Unit,
    onReadingModeChange: (ReadingMode) -> Unit,
    onPageFitModeChange: (PageFitMode) -> Unit,
    onDirectionChange: (ReadingDirection) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onShowHintsChange: (Boolean) -> Unit,
    onAnimationsChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onBetaUpdatesChange: (Boolean) -> Unit,
    onUseUpdateMirrorChange: (Boolean) -> Unit = {},
    onAccentThemeChange: (AccentTheme) -> Unit,
    onReaderBackgroundChange: (ReaderBackground) -> Unit,
    onApiBaseChange: (String) -> Unit,
    onResetApiBase: () -> Unit,
    onTestConnection: suspend () -> Result<Long>,
    onRefreshStorage: () -> Unit = {},
    onClearTempCache: suspend () -> Long = { 0L },
    onCleanupReadChapters: suspend () -> Int = { 0 },
    onClearAllProgress: () -> Unit
) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    var clearArmed by remember { mutableStateOf(false) }
    var connectionExpanded by remember { mutableStateOf(false) }
    var storageExpanded by remember { mutableStateOf(false) }
    var storageNotice by remember { mutableStateOf<String?>(null) }
    var apiField by remember(apiBase) { mutableStateOf(apiBase) }
    var testingConnection by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(storageExpanded) {
        if (storageExpanded) onRefreshStorage()
    }

    LaunchedEffect(clearArmed) {
        if (clearArmed) {
            delay(3_000L)
            clearArmed = false
        }
    }

    WearPageScaffold(listState = listState, itemSpacing = 8.dp) {
        item { ScreenHeader(title = "设置", onBack = onBack) }

        item { SectionHeading(title = "外观") }
        item {
            WristCard(radius = 22.dp, contentPadding = PaddingValues(11.dp)) {
                AppText("强调色", style = WristType.Label)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    AccentTheme.entries.forEach { preset ->
                        CompactSettingChip(
                            text = preset.label,
                            selected = settings.accentTheme == preset,
                            onClick = { onAccentThemeChange(preset) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                AppText("阅读背景", style = WristType.Label)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReaderBackground.entries.forEach { bg ->
                        CompactSettingChip(
                            text = bg.label,
                            selected = settings.readerBackground == bg,
                            onClick = { onReaderBackgroundChange(bg) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item { SectionHeading(title = "阅读") }
        item {
            MiuixCard(cornerRadius = 22.dp) {
                MiuixToggleRow(
                    title = "长条连读",
                    summary = if (settings.readingMode == ReadingMode.CONTINUOUS) "上下连续滚动" else "当前单页翻页",
                    checked = settings.readingMode == ReadingMode.CONTINUOUS,
                    hapticsEnabled = settings.haptics,
                    onCheckedChange = { onReadingModeChange(if (it) ReadingMode.CONTINUOUS else ReadingMode.PAGED) }
                )
                SettingsDivider()
                MiuixToggleRow(
                    title = "单页撑满宽度",
                    summary = if (settings.pageFitMode == PageFitMode.FIT_WIDTH) "文字更大，可上下滑动" else "适应整屏显示",
                    checked = settings.pageFitMode == PageFitMode.FIT_WIDTH,
                    hapticsEnabled = settings.haptics,
                    onCheckedChange = { onPageFitModeChange(if (it) PageFitMode.FIT_WIDTH else PageFitMode.FIT_SCREEN) }
                )
                SettingsDivider()
                MiuixToggleRow(
                    title = "从右向左翻页",
                    summary = if (settings.direction == ReadingDirection.RTL) "日漫顺序" else "从左向右",
                    checked = settings.direction == ReadingDirection.RTL,
                    hapticsEnabled = settings.haptics,
                    onCheckedChange = { onDirectionChange(if (it) ReadingDirection.RTL else ReadingDirection.LTR) }
                )
                SettingsDivider()
                MiuixToggleRow("屏幕常亮", "阅读时保持亮屏", settings.keepScreenOn, settings.haptics, onKeepScreenOnChange)
                SettingsDivider()
                MiuixToggleRow("操作提示", "显示阅读手势提示", settings.showHints, settings.haptics, onShowHintsChange)
                SettingsDivider()
                MiuixToggleRow("过渡动画", "页面与按钮动效", settings.animations, settings.haptics, onAnimationsChange)
                SettingsDivider()
                MiuixToggleRow("触感反馈", "翻页与操作线性微震", settings.haptics, settings.haptics, onHapticsChange)
            }
        }

        item { SectionHeading(title = "在线源与存储") }
        item {
            MiuixCard(cornerRadius = 22.dp) {
                SuperArrow(
                    title = "拷贝漫画",
                    summary = apiBase.removePrefix("https://").removePrefix("http://"),
                    rightText = if (connectionExpanded) "收起" else "展开",
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    onClick = { connectionExpanded = !connectionExpanded }
                )
                SettingsDivider()
                SuperArrow(
                    title = "自建书库 (OPDS)",
                    summary = "连接 Komga / Kavita / NAS",
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    onClick = onOpenOpds
                )
                SettingsDivider()
                SuperArrow(
                    title = "Wi-Fi 无线传漫",
                    summary = "手机/电脑浏览器免 ADB 导入",
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    onClick = onOpenWifiTransfer
                )
                SettingsDivider()
                SuperArrow(
                    title = "本地存储",
                    summary = "$comicCount 本漫画",
                    rightText = if (storageExpanded) "收起" else "展开",
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    onClick = { storageExpanded = !storageExpanded }
                )
            }
        }
        if (connectionExpanded) {
            item {
                WristCard(radius = 22.dp, contentPadding = PaddingValues(13.dp)) {
                    AppText("接口地址", style = WristType.Label)
                    Spacer(Modifier.height(4.dp))
                    AppText(
                        "默认直连 api.copy5000.com，可按需填写镜像或代理地址。",
                        style = WristType.Caption,
                        color = WristColors.TextMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    TextBox(apiField, { apiField = it }, CopyMangaApi.DEFAULT_API_BASE)
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PillButton(
                        text = "保存地址",
                        selected = true,
                        modifier = Modifier.weight(1f),
                        animate = settings.animations,
                        onClick = {
                            onApiBaseChange(apiField)
                            testResult = null
                        }
                    )
                    PillButton(
                        text = if (testingConnection) "测试中…" else "测试连接",
                        tinted = true,
                        enabled = !testingConnection,
                        modifier = Modifier.weight(1f),
                        animate = settings.animations,
                        onClick = {
                            onApiBaseChange(apiField)
                            testingConnection = true
                            testResult = null
                            scope.launch {
                                val result = onTestConnection()
                                testResult = result.fold(
                                    onSuccess = { ms -> true to "连接正常 · ${ms}ms" },
                                    onFailure = { err -> false to (err.message ?: "连接失败") }
                                )
                                testingConnection = false
                            }
                        }
                    )
                }
            }
            testResult?.let { (ok, msg) ->
                item {
                    AppText(
                        text = msg,
                        style = WristType.Caption,
                        color = if (ok) WristColors.Mint else WristColors.Coral,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                    )
                }
            }
            item {
                PillButton(
                    text = "恢复默认地址",
                    modifier = Modifier.fillMaxWidth(),
                    animate = settings.animations,
                    onClick = {
                        apiField = CopyMangaApi.DEFAULT_API_BASE
                        onResetApiBase()
                        testResult = null
                    }
                )
            }
        }
        if (storageExpanded) {
            item {
                WristCard(radius = 22.dp, contentPadding = PaddingValues(13.dp)) {
                    val comicsSizeText = AppUpdater.formatSize(storageSummary.comicsBytes).ifBlank { "0 KB" }
                    val cacheSizeText = AppUpdater.formatSize(storageSummary.cacheBytes).ifBlank { "0 KB" }
                    AppText("空间占用", style = WristType.Label)
                    Spacer(Modifier.height(4.dp))
                    AppText(
                        text = "本地漫画 $comicsSizeText · 临时缓存 $cacheSizeText",
                        style = WristType.Caption,
                        color = WristColors.TextSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PillButton(
                            text = "清理缓存",
                            tinted = true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                scope.launch {
                                    val freed = onClearTempCache()
                                    val freedText = AppUpdater.formatSize(freed).ifBlank { "0 KB" }
                                    storageNotice = "已释放临时缓存 $freedText"
                                }
                            }
                        )
                        PillButton(
                            text = if (storageSummary.readChaptersCount > 0) {
                                "删已读(${storageSummary.readChaptersCount})"
                            } else {
                                "删已读章节"
                            },
                            enabled = storageSummary.readChaptersCount > 0,
                            danger = storageSummary.readChaptersCount > 0,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                scope.launch {
                                    val removed = onCleanupReadChapters()
                                    storageNotice = if (removed > 0) "已清理 $removed 个已读旧章节" else "没有可清理的已读旧章节"
                                }
                            }
                        )
                    }
                    storageNotice?.let { msg ->
                        Spacer(Modifier.height(6.dp))
                        AppText(msg, style = WristType.Overline, color = WristColors.Mint, maxLines = 2)
                    }
                    Spacer(Modifier.height(8.dp))
                    AppText("漫画目录", style = WristType.Overline, color = WristColors.TextMuted)
                    Spacer(Modifier.height(2.dp))
                    AppText(storagePath, style = WristType.Mono.copy(fontSize = 10.5.sp), color = WristColors.TextMuted, maxLines = 4)
                }
            }
        }

        item { SectionHeading(title = "数据") }
        item {
            WristCard(radius = 22.dp, contentPadding = PaddingValues(13.dp)) {
                AppText("清除阅读进度", style = WristType.Label)
                Spacer(Modifier.height(3.dp))
                AppText("仅清除进度记录，漫画文件会保留。", style = WristType.Caption, color = WristColors.TextMuted)
                Spacer(Modifier.height(10.dp))
                PillButton(
                    text = if (clearArmed) "再次点按确认" else "清除全部进度",
                    selected = clearArmed,
                    danger = clearArmed,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (clearArmed) {
                            clearArmed = false
                            onClearAllProgress()
                        } else clearArmed = true
                    }
                )
            }
        }

        item { SectionHeading(title = "更多") }
        item {
            MiuixCard(cornerRadius = 22.dp) {
                SuperArrow(
                    title = "使用帮助",
                    summary = "阅读手势与导入说明",
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    onClick = onOpenHelp
                )
                SettingsDivider()
                MiuixToggleRow(
                    title = "测试版更新",
                    summary = if (settings.betaUpdates) "接收 Alpha / Beta 抢先版" else "仅接收稳定正式版",
                    checked = settings.betaUpdates,
                    hapticsEnabled = settings.haptics,
                    onCheckedChange = onBetaUpdatesChange
                )
                SettingsDivider()
                MiuixToggleRow(
                    title = "更新镜像加速",
                    summary = "直连失败自动切换国内加速节点",
                    checked = settings.useUpdateMirror,
                    hapticsEnabled = settings.haptics,
                    onCheckedChange = onUseUpdateMirrorChange
                )
                SettingsDivider()
                SuperArrow(
                    title = "检查更新",
                    summary = if (settings.betaUpdates) "测试版通道 · 下载安装" else "正式版通道 · 下载安装",
                    rightText = "v${BuildConfig.VERSION_NAME}",
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    onClick = onCheckUpdate
                )
                SettingsDivider()
                SuperArrow(
                    title = "关于腕上漫画",
                    rightText = "v${BuildConfig.VERSION_NAME}",
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    onClick = onOpenAbout
                )
            }
        }
    }
}

@Composable
private fun CompactSettingChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.secondaryContainer
    val fgColor = if (selected) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSecondaryContainer
    MiuixButton(
        onClick = onClick,
        modifier = modifier,
        cornerRadius = 18.dp,
        minWidth = 32.dp,
        minHeight = 36.dp,
        colors = MiuixButtonDefaults.buttonColors(color = bgColor),
        insideMargin = PaddingValues(horizontal = 4.dp, vertical = 7.dp)
    ) {
        AppText(
            text = text,
            style = WristType.Caption.copy(fontSize = 11.sp),
            color = fgColor,
            maxLines = 1
        )
    }
}

@Composable
private fun MiuixToggleRow(
    title: String,
    summary: String,
    checked: Boolean,
    hapticsEnabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val view = LocalView.current
    SuperSwitch(
        title = title,
        summary = summary,
        checked = checked,
        onCheckedChange = { next ->
            if (hapticsEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
            onCheckedChange(next)
        },
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 11.dp)
    )
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        thickness = 0.5.dp,
        color = MiuixTheme.colorScheme.dividerLine
    )
}

@Composable
private fun TextBox(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    MiuixTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = MiuixTheme.colorScheme.background,
        cornerRadius = 16.dp,
        label = placeholder,
        singleLine = true,
        textStyle = WristType.Mono.copy(color = WristColors.Text, fontSize = 11.5.sp)
    )
}
