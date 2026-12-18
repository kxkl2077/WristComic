package com.wristcomic.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.BuildConfig
import com.wristcomic.data.AccentTheme
import com.wristcomic.data.PageFitMode
import com.wristcomic.data.ReaderBackground
import com.wristcomic.data.ReaderSettings
import com.wristcomic.data.ReadingDirection
import com.wristcomic.data.ReadingMode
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

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun SettingsScreen(
    settings: ReaderSettings,
    storagePath: String,
    comicCount: Int,
    apiBase: String,
    onBack: () -> Unit,
    onOpenAbout: () -> Unit,
    onReadingModeChange: (ReadingMode) -> Unit,
    onPageFitModeChange: (PageFitMode) -> Unit,
    onDirectionChange: (ReadingDirection) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onShowHintsChange: (Boolean) -> Unit,
    onAnimationsChange: (Boolean) -> Unit,
    onAccentThemeChange: (AccentTheme) -> Unit,
    onReaderBackgroundChange: (ReaderBackground) -> Unit,
    onApiBaseChange: (String) -> Unit,
    onResetApiBase: () -> Unit,
    onTestConnection: suspend () -> Result<Long>,
    onClearAllProgress: () -> Unit
) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    var clearArmed by remember { mutableStateOf(false) }
    var connectionExpanded by remember { mutableStateOf(false) }
    var storageExpanded by remember { mutableStateOf(false) }
    var apiField by remember(apiBase) { mutableStateOf(apiBase) }
    var testingConnection by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(clearArmed) {
        if (clearArmed) {
            delay(3_000L)
            clearArmed = false
        }
    }

    WearPageScaffold(listState = listState, itemSpacing = 7.dp) {
        item { ScreenHeader(title = "设置", subtitle = "阅读与源设置", onBack = onBack) }
        item { SectionHeading(title = "外观与主题") }
        item {
            WristCard(radius = 20.dp, contentPadding = PaddingValues(11.dp)) {
                AppText("强调色", style = WristType.Label)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    AccentTheme.entries.forEach { preset ->
                        PillButton(
                            text = preset.label,
                            selected = settings.accentTheme == preset,
                            onClick = { onAccentThemeChange(preset) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                AppText("阅读背景", style = WristType.Label)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ReaderBackground.entries.forEach { bg ->
                        PillButton(
                            text = bg.label,
                            selected = settings.readerBackground == bg,
                            onClick = { onReaderBackgroundChange(bg) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item { SectionHeading(title = "阅读习惯") }
        item {
            ToggleRow(
                title = "长条连读模式",
                subtitle = if (settings.readingMode == ReadingMode.CONTINUOUS) "上下连续滚动，支持缩放" else "当前为单页翻页模式",
                checked = settings.readingMode == ReadingMode.CONTINUOUS,
                onCheckedChange = { onReadingModeChange(if (it) ReadingMode.CONTINUOUS else ReadingMode.PAGED) }
            )
        }
        item {
            ToggleRow(
                title = "单页撑满宽度",
                subtitle = if (settings.pageFitMode == PageFitMode.FIT_WIDTH) "单页时文字更大，可上下滑动" else "当前单页适应整屏显示",
                checked = settings.pageFitMode == PageFitMode.FIT_WIDTH,
                onCheckedChange = { onPageFitModeChange(if (it) PageFitMode.FIT_WIDTH else PageFitMode.FIT_SCREEN) }
            )
        }
        item {
            ToggleRow(
                title = "从右向左翻页",
                subtitle = if (settings.direction == ReadingDirection.RTL) "日漫阅读顺序" else "当前从左向右",
                checked = settings.direction == ReadingDirection.RTL,
                onCheckedChange = { onDirectionChange(if (it) ReadingDirection.RTL else ReadingDirection.LTR) }
            )
        }
        item { ToggleRow("屏幕常亮", "阅读时保持亮屏", settings.keepScreenOn, onKeepScreenOnChange) }
        item { ToggleRow("手势提示", "显示阅读操作提示", settings.showHints, onShowHintsChange) }
        item {
            ToggleRow(
                title = "界面过渡动画",
                subtitle = "页面切换与按钮按压动效",
                checked = settings.animations,
                onCheckedChange = onAnimationsChange
            )
        }

        item { SectionHeading(title = "在线漫画源") }
        item {
            ExpandRow(
                title = "拷贝漫画",
                subtitle = apiBase.removePrefix("https://").removePrefix("http://"),
                expanded = connectionExpanded
            ) { connectionExpanded = !connectionExpanded }
        }
        if (connectionExpanded) {
            item {
                WristCard(radius = 20.dp, contentPadding = PaddingValues(12.dp)) {
                    AppText("接口地址", style = WristType.Label)
                    Spacer(Modifier.height(4.dp))
                    AppText(
                        "默认直连拷贝漫画（copy4000.com），可按需填写镜像或代理地址。",
                        style = WristType.Caption,
                        color = WristColors.TextMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    TextBox(apiField, { apiField = it }, CopyMangaApi.DEFAULT_API_BASE)
                }
            }
            item {
                PillButton(
                    text = "保存接口地址",
                    selected = true,
                    modifier = Modifier.fillMaxWidth(),
                    animate = settings.animations,
                    onClick = {
                        onApiBaseChange(apiField)
                        testResult = null
                    }
                )
            }
            item {
                PillButton(
                    text = if (testingConnection) "正在测试…" else "测试连接",
                    tinted = true,
                    enabled = !testingConnection,
                    modifier = Modifier.fillMaxWidth(),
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
            testResult?.let { (ok, msg) ->
                item {
                    AppText(
                        text = msg,
                        style = WristType.Caption,
                        color = if (ok) WristColors.Mint else WristColors.Coral,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)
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

        item {
            ExpandRow("本地存储", "$comicCount 本漫画", storageExpanded) { storageExpanded = !storageExpanded }
        }
        if (storageExpanded) {
            item {
                WristCard(radius = 20.dp, contentPadding = PaddingValues(12.dp)) {
                    AppText("漫画目录", style = WristType.Label)
                    Spacer(Modifier.height(4.dp))
                    AppText(storagePath, style = WristType.Mono.copy(fontSize = 11.sp), color = WristColors.TextMuted, maxLines = 4)
                }
            }
        }

        item { SectionHeading(title = "阅读记录") }
        item {
            WristCard(radius = 20.dp, contentPadding = PaddingValues(12.dp)) {
                AppText("清除全部进度", style = WristType.Label)
                Spacer(Modifier.height(3.dp))
                AppText("仅清除阅读记录，漫画文件会保留。", style = WristType.Caption, color = WristColors.TextMuted)
                Spacer(Modifier.height(8.dp))
                PillButton(
                    text = if (clearArmed) "再次点按确认" else "清除阅读进度",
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
        item { SectionHeading(title = "关于") }
        item {
            PillButton(
                text = "关于腕上漫画 · v${BuildConfig.VERSION_NAME}",
                onClick = onOpenAbout,
                tinted = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ExpandRow(title: String, subtitle: String, expanded: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WristColors.Surface)
            .border(0.75.dp, WristColors.CardBorder, shape)
            .clickable(onClick = onClick)
            .heightIn(min = 54.dp)
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            AppText(title, style = WristType.Label)
            AppText(subtitle, style = WristType.Overline, color = WristColors.TextMuted, maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        AppText(if (expanded) "收起" else "展开", style = WristType.Caption, color = WristColors.Accent)
    }
}

@Composable
private fun TextBox(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    val shape = RoundedCornerShape(14.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = WristType.Mono.copy(color = WristColors.Text, fontSize = 11.5.sp),
        cursorBrush = SolidColor(WristColors.Accent),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(WristColors.Background)
            .border(0.75.dp, WristColors.Outline, shape)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) AppText(placeholder, style = WristType.Caption, color = WristColors.TextMuted, maxLines = 1)
                inner()
            }
        }
    )
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WristColors.Surface)
            .border(0.75.dp, WristColors.CardBorder, shape)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .semantics { stateDescription = if (checked) "已开启" else "已关闭" }
            .heightIn(min = 58.dp)
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            AppText(title, style = WristType.Label, maxLines = 2)
            AppText(subtitle, style = WristType.Overline, color = WristColors.TextMuted, maxLines = 2)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = WristColors.Ink,
                checkedTrackColor = WristColors.Accent,
                uncheckedThumbColor = WristColors.TextMuted,
                uncheckedTrackColor = WristColors.SurfaceHigh,
                uncheckedBorderColor = WristColors.Outline
            )
        )
    }
}
