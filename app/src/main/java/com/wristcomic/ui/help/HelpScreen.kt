package com.wristcomic.ui.help

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.ScreenHeader
import com.wristcomic.ui.components.SectionHeading
import com.wristcomic.ui.components.WearPageScaffold
import com.wristcomic.ui.components.WristCard
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun HelpScreen(storagePath: String, onBack: () -> Unit) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    var importExpanded by remember { mutableStateOf(false) }
    var privacyExpanded by remember { mutableStateOf(false) }
    val target = storagePath.ifBlank { "/storage/emulated/0/Android/data/com.wristcomic/files/Comics" }
    val command = "adb push 漫画目录 \"$target/\""

    WearPageScaffold(listState = listState, itemSpacing = 7.dp) {
        item { ScreenHeader(title = "使用帮助", subtitle = "抬腕，翻开下一页", onBack = onBack) }
        item {
            HelpCard {
                AppText("多章节与批量缓存", style = WristType.Label)
                AppText(
                    "同一漫画的章节自动合并为书架上的一本书。作品详情点「缓存」可多选批量下载，阅读时点画面中央即可「选话」切换章节。",
                    style = WristType.Caption,
                    color = WristColors.TextMuted
                )
            }
        }
        item { SectionHeading(title = "阅读手势") }
        item { GestureCard("长条连读：点上 / 下方", "向上 / 向下滚屏；拖动或转表冠顺滑浏览") }
        item { GestureCard("单页翻页：左 / 右滑或点边缘", "切换上一页 / 下一页；支持撑满宽度上下看") }
        item { GestureCard("双击或双指捏合", "连读与单页均支持放大，放大后可拖动查看") }
        item { GestureCard("点画面中间", "呼出工具栏：选话切章、缩放、阅读选项与进度条") }
        item { SectionHeading(title = "本地导入") }
        item {
            HelpDisclosure("从电脑导入", "支持多章节文件夹与 CBZ", importExpanded) { importExpanded = !importExpanded }
        }
        if (importExpanded) {
            item { HelpCard { StepLine("01", "手表开启开发者选项，再打开 ADB 或无线调试。") } }
            item { HelpCard { StepLine("02", "电脑连接手表后，执行下方命令推送漫画。") } }
            item {
                HelpCard {
                    AppText(command, style = WristType.Mono.copy(fontSize = 11.sp, lineHeight = 16.sp), color = WristColors.AccentSoft)
                }
            }
            item {
                HelpCard {
                    AppText("多章节目录结构", style = WristType.Label)
                    AppText("Comics/作品名/第1话/*.jpg\nComics/作品名/第2话/*.jpg", style = WristType.Mono.copy(fontSize = 10.5.sp), color = WristColors.TextSecondary)
                    AppText("也支持在作品目录内放多个 CBZ/ZIP 章节包。", style = WristType.Overline, color = WristColors.TextMuted)
                }
            }
            item { HelpCard { StepLine("03", "回到书架，点底部刷新按钮即可识别。") } }
        }
        item {
            HelpDisclosure("数据与隐私", "存储位置和卸载说明", privacyExpanded) { privacyExpanded = !privacyExpanded }
        }
        if (privacyExpanded) {
            item {
                HelpCard {
                    AppText("保存在手表上", style = WristType.Label)
                    AppText("本地漫画与阅读进度保存在手表。在线搜索和取图连接设置中的服务。", style = WristType.Caption, color = WristColors.TextMuted)
                    AppText("卸载应用会删除 Comics 目录，请先备份漫画。", style = WristType.Caption, color = WristColors.Coral)
                }
            }
        }
    }
}

@Composable
private fun HelpCard(content: @Composable () -> Unit) {
    WristCard(radius = 20.dp, contentPadding = PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { content() }
    }
}

@Composable
private fun GestureCard(gesture: String, action: String) {
    HelpCard {
        AppText(gesture, style = WristType.Label)
        AppText(action, style = WristType.Caption, color = WristColors.TextMuted)
    }
}

@Composable
private fun StepLine(number: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        AppText(number, style = WristType.Label, color = WristColors.Accent)
        AppText(text, modifier = Modifier.weight(1f), style = WristType.Caption)
    }
}

@Composable
private fun HelpDisclosure(title: String, subtitle: String, expanded: Boolean, onClick: () -> Unit) {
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
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            AppText(title, style = WristType.Label)
            AppText(subtitle, style = WristType.Overline, color = WristColors.TextMuted)
        }
        AppText(if (expanded) "收起" else "展开", style = WristType.Caption, color = WristColors.Accent)
    }
}
