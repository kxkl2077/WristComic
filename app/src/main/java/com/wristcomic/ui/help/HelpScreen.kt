package com.wristcomic.ui.help

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.ScreenHeader
import com.wristcomic.ui.components.SectionHeading
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun HelpScreen(storagePath: String, onBack: () -> Unit) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    var importExpanded by remember { mutableStateOf(false) }
    var privacyExpanded by remember { mutableStateOf(false) }
    val target = storagePath.ifBlank { "/storage/emulated/0/Android/data/com.wristcomic/files/Comics" }
    val command = "adb push 漫画.cbz \"$target/\""

    ScalingLazyColumn(
        state = listState,
        autoCentering = null,
        modifier = Modifier.fillMaxSize().background(WristColors.Background),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 36.dp, bottom = 46.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenHeader(title = "使用帮助", subtitle = "抬腕，翻开下一页", onBack = onBack) }
        item {
            HelpCard {
                AppText("从第一本开始", style = WristType.Label)
                AppText(
                    "书架已备好 8 页《星尘快递员》。先打开它，试试翻页与缩放。",
                    style = WristType.Body, color = WristColors.TextMuted
                )
            }
        }
        item { SectionHeading(title = "阅读手势") }
        item { GestureCard("长条连读：点上 / 下方", "向上 / 向下滚屏；拖动或转表冠顺滑浏览") }
        item { GestureCard("单页翻页：左 / 右滑或点边缘", "切换上一页 / 下一页；支持撑满宽度上下看") }
        item { GestureCard("双击或双指捏合", "连读与单页均支持放大，放大后可拖动查看") }
        item { GestureCard("点画面中间", "呼出工具栏：一键缩放、切模式、切换上下话") }
        item { GestureCard("拖动底部进度条", "实时预览页码，松手后直接跳转") }
        item { SectionHeading(title = "添加漫画") }
        item {
            HelpCard {
                AppText("在线与离线", style = WristType.Label)
                AppText("在线搜索后可以直接阅读，或在章节页点「缓存」留到离线看。", style = WristType.Body, color = WristColors.TextMuted)
            }
        }
        item {
            HelpDisclosure("从电脑导入", "连接手表，传入漫画", importExpanded) { importExpanded = !importExpanded }
        }
        if (importExpanded) {
            item {
                HelpCard { StepLine("01", "手表开启开发者选项，再打开 ADB 或无线调试。") }
            }
            item { HelpCard { StepLine("02", "电脑安装 adb 并连接手表，执行下方命令。") } }
            item {
                HelpCard {
                    AppText(command, style = WristType.Mono.copy(fontSize = 12.sp, lineHeight = 17.sp), color = WristColors.Amber)
                }
            }
            item { AppText("把「漫画.cbz」换成文件名，也可一次传入多本。", style = WristType.Caption, color = WristColors.TextMuted) }
            item { HelpCard { StepLine("03", "回到书架，点底部「刷新」。") } }
            item {
                HelpCard {
                    AppText("支持的文件", style = WristType.Label)
                    AppText("CBZ / ZIP，或装有 JPG、PNG、WebP 的图片文件夹。", style = WristType.Body)
                    AppText("图片按文件名自然排序，page2 排在 page10 前。文件夹放在 Comics 内。", style = WristType.Caption, color = WristColors.TextMuted)
                    AppText("暂不支持 CBR、RAR 与 PDF。", style = WristType.Caption, color = WristColors.TextMuted)
                }
            }
        }
        item {
            HelpDisclosure("数据与隐私", "存储位置和卸载说明", privacyExpanded) { privacyExpanded = !privacyExpanded }
        }
        if (privacyExpanded) {
            item {
                HelpCard {
                    AppText("保存在手表上", style = WristType.Label)
                    AppText("本地漫画与阅读进度保存在手表。在线搜索和取图连接设置中的服务。", style = WristType.Body, color = WristColors.TextMuted)
                    AppText("卸载应用会删除 Comics 目录，请先备份漫画。", style = WristType.Body, color = WristColors.Amber)
                }
            }
        }
    }
}

@Composable
private fun HelpCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = WristColors.Surface)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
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
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        AppText(number, style = WristType.Label, color = WristColors.Amber)
        AppText(text, modifier = Modifier.weight(1f), style = WristType.Body)
    }
}

@Composable
private fun HelpDisclosure(title: String, subtitle: String, expanded: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(WristColors.Surface).clickable(onClick = onClick)
            .heightIn(min = 64.dp).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AppText(title, style = WristType.Label)
            AppText(subtitle, style = WristType.Caption, color = WristColors.TextMuted)
        }
        AppText(if (expanded) "收起" else "展开", style = WristType.Caption, color = WristColors.Amber)
    }
}
