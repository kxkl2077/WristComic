package com.wristcomic.ui.about

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.BuildConfig
import com.wristcomic.R
import com.wristcomic.data.ReadingStats
import com.wristcomic.data.remote.AppUpdater
import com.wristcomic.data.remote.InstallLaunchResult
import com.wristcomic.data.remote.ReleaseUpdateInfo
import com.wristcomic.ui.components.AppIcon
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.LoadingSpinner
import com.wristcomic.ui.components.PillButton
import com.wristcomic.ui.components.ProgressTrack
import com.wristcomic.ui.components.StatusBadge
import com.wristcomic.ui.components.WearPageScaffold
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Surface as MiuixSurface
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.utils.HorizontalDivider
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

private val GlassCardColor = Color(0x7A11182B)
private val GlassCardBorder = BorderStroke(0.6.dp, Color(0x28FFFFFF))
private val GlassMuted = Color(0xB8C7D2EC)
private val GlassTitleGradient = listOf(
    Color(0xFF4F9BFF),
    Color(0xFF7087FF),
    Color(0xFF9C7AFF)
)
private val HeroIconGradient = listOf(
    Color(0xFF4789FF),
    Color(0xFF5F78FF),
    Color(0xFF7A68F5)
)

/**
 * HyperOS / KernelSU-style AGSL fluid mesh gradient shader (Android 13+ / Wear OS 4+).
 */
private const val HYPER_OS_MESH_AGSL = """
    uniform float2 iResolution;
    uniform float iPhase;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(iResolution, float2(1.0));
        float t = iPhase;

        // Pronounced domain-warped aurora waves (seamless 2*pi loop)
        float2 p = uv;
        p.x += 0.14 * sin(uv.y * 3.2 + t);
        p.y += 0.14 * cos(uv.x * 2.8 - t);

        // Orbiting HyperOS aurora glow centers with clear motion on circular watch faces
        float2 cBlue   = float2(0.50 + 0.34 * cos(t),        0.34 + 0.24 * sin(t));
        float2 cPurple = float2(0.52 + 0.34 * cos(t + 2.1),  0.46 + 0.28 * sin(t + 2.1));
        float2 cCyan   = float2(0.48 + 0.30 * sin(t + 4.2),  0.62 + 0.24 * cos(t + 4.2));
        float2 cIndigo = float2(0.50 + 0.26 * cos(-t + 1.0), 0.72 + 0.20 * sin(-t + 1.0));

        float wBlue   = exp(-dot(p - cBlue,   p - cBlue)   * 3.2);
        float wPurple = exp(-dot(p - cPurple, p - cPurple) * 3.4);
        float wCyan   = exp(-dot(p - cCyan,   p - cCyan)   * 4.0);
        float wIndigo = exp(-dot(p - cIndigo, p - cIndigo) * 2.8);

        half3 baseCol   = half3(0.03, 0.05, 0.14);
        half3 blueCol   = half3(0.14, 0.36, 0.88);
        half3 purpleCol = half3(0.52, 0.16, 0.66);
        half3 cyanCol   = half3(0.10, 0.56, 0.86);
        half3 indigoCol = half3(0.14, 0.20, 0.58);

        half3 col = baseCol;
        col = mix(col, blueCol,   clamp(wBlue   * 0.90, 0.0, 1.0));
        col = mix(col, purpleCol, clamp(wPurple * 0.85, 0.0, 1.0));
        col = mix(col, indigoCol, clamp(wIndigo * 0.75, 0.0, 1.0));
        col += cyanCol * half(wCyan * 0.38);

        // Soft circular bezel vignette
        float2 d = uv - float2(0.5, 0.5);
        float vig = 1.0 - dot(d, d) * 0.38;
        col *= half(clamp(vig, 0.72, 1.0));

        return half4(col, 1.0);
    }
"""

private sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val latestTag: String) : UpdateUiState
    data class Available(val info: ReleaseUpdateInfo) : UpdateUiState
    data class Downloading(val info: ReleaseUpdateInfo) : UpdateUiState
    data class ReadyToInstall(val info: ReleaseUpdateInfo, val file: File, val hint: String) : UpdateUiState
    data class Error(val message: String, val retryInfo: ReleaseUpdateInfo? = null) : UpdateUiState
}

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun AboutScreen(
    autoCheckUpdate: Boolean = false,
    betaUpdates: Boolean = false,
    useUpdateMirror: Boolean = true,
    readingStats: ReadingStats = ReadingStats(),
    onBetaUpdatesChange: (Boolean) -> Unit = {},
    onBack: () -> Unit
) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val deviceTitle = remember { formatDeviceTitle() }
    val androidVersion = remember { "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})" }

    var updateState by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(0L) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    fun triggerInstall(info: ReleaseUpdateInfo, file: File) {
        val hint = when (val res = AppUpdater.launchApkInstaller(context, file)) {
            InstallLaunchResult.Launched -> "已弹出安装界面，如未看到可再次点击安装"
            InstallLaunchResult.PermissionRequested -> "请先允许「安装未知应用」，返回后再点下方安装"
            is InstallLaunchResult.Failed -> res.message
        }
        updateState = UpdateUiState.ReadyToInstall(info, file, hint)
    }

    fun cancelAndReset() {
        val job = activeJob
        activeJob = null
        job?.cancel()
        downloadedBytes = 0L
        totalBytes = 0L
        updateState = UpdateUiState.Idle
    }

    fun startCheck(includeBeta: Boolean = betaUpdates) {
        activeJob?.cancel()
        updateState = UpdateUiState.Checking
        activeJob = scope.launch {
            val result = AppUpdater.checkLatestRelease(
                includePreRelease = includeBeta,
                useMirrorFallback = useUpdateMirror
            )
            if (activeJob == null) return@launch
            result.fold(
                onSuccess = { info ->
                    updateState = if (info.hasUpdate) {
                        UpdateUiState.Available(info)
                    } else {
                        UpdateUiState.UpToDate(info.tagName.ifBlank { "v${info.versionName}" })
                    }
                },
                onFailure = { err ->
                    if (err is CancellationException) return@fold
                    updateState = UpdateUiState.Error(err.message ?: "检查更新失败，请检查网络")
                }
            )
        }
    }

    fun startDownload(info: ReleaseUpdateInfo) {
        activeJob?.cancel()
        downloadedBytes = 0L
        totalBytes = info.apkSizeBytes
        updateState = UpdateUiState.Downloading(info)
        activeJob = scope.launch {
            val result = AppUpdater.downloadApk(
                context = context,
                info = info,
                useMirrorFallback = useUpdateMirror,
                onProgress = { done, total ->
                    if (activeJob != null) {
                        downloadedBytes = done
                        if (total > 0L) totalBytes = total
                    }
                }
            )
            if (activeJob == null) return@launch
            result.fold(
                onSuccess = { file ->
                    triggerInstall(info, file)
                },
                onFailure = { err ->
                    if (err is CancellationException) {
                        updateState = UpdateUiState.Idle
                    } else {
                        updateState = UpdateUiState.Error(
                            message = err.message ?: "下载失败，请稍后重试",
                            retryInfo = info
                        )
                    }
                }
            )
        }
    }

    LaunchedEffect(autoCheckUpdate) {
        if (autoCheckUpdate && updateState is UpdateUiState.Idle) {
            startCheck()
        }
    }

    DisposableEffect(Unit) {
        onDispose { activeJob?.cancel() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HyperAboutAnimatedBackground(modifier = Modifier.fillMaxSize())

        WearPageScaffold(
            listState = listState,
            itemSpacing = 10.dp,
            backgroundColor = Color.Transparent
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MiuixIconButton(
                        onClick = onBack,
                        backgroundColor = Color(0x5518223A),
                        cornerRadius = 17.dp,
                        minHeight = 34.dp,
                        minWidth = 34.dp
                    ) {
                        AppIcon(
                            image = Icons.AutoMirrored.Filled.ArrowBack,
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    AppText(
                        text = "关于",
                        style = WristType.Title,
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 1
                    )
                    Spacer(Modifier.size(34.dp))
                }
            }

            // HyperOS-style centered Hero emblem + gradient title + version
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(SmoothRoundedCornerShape(18.dp))
                            .background(Color(0xFF0D84FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_foreground),
                            contentDescription = "腕上漫画图标",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = 1.65f
                                    scaleY = 1.65f
                                }
                        )
                    }

                    MiuixText(
                        text = "WristComic",
                        style = WristType.Hero.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            brush = Brush.horizontalGradient(GlassTitleGradient),
                            textAlign = TextAlign.Center
                        ),
                        maxLines = 1
                    )

                    AppText(
                        text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = WristType.Caption,
                        color = GlassMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }

            // In-app update card (check -> download -> auto open APK installer)
            item {
                UpdateGlassCard(
                    state = updateState,
                    betaUpdates = betaUpdates,
                    downloadedBytes = downloadedBytes,
                    totalBytes = totalBytes,
                    onToggleChannel = { nextBeta ->
                        if (nextBeta != betaUpdates) {
                            onBetaUpdatesChange(nextBeta)
                            if (updateState !is UpdateUiState.Downloading) {
                                startCheck(includeBeta = nextBeta)
                            }
                        }
                    },
                    onCheck = { startCheck(includeBeta = betaUpdates) },
                    onDownload = ::startDownload,
                    onCancel = ::cancelAndReset,
                    onInstall = ::triggerInstall
                )
            }

            // HyperOS-style translucent reading stats card
            item {
                ReadingStatsGlassCard(stats = readingStats)
            }

            // HyperOS-style translucent glass device info card
            item {
                HyperGlassCard {
                    AppText(
                        text = deviceTitle,
                        style = WristType.Title.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(10.dp))
                    HyperSpecBlock(value = deviceTitle, label = "设备型号")
                    GlassDivider()
                    HyperSpecBlock(value = androidVersion, label = "Android 版本")
                    GlassDivider()
                    HyperSpecBlock(value = "Wear OS · Miuix", label = "系统适配")
                }
            }

            // Project & open-source info card
            item {
                HyperGlassCard {
                    HyperSpecBlock(value = "kxkl2077", label = "开发者")
                    GlassDivider()
                    HyperSpecBlock(value = "kxkl2077/WristComic", label = "开源仓库")
                    GlassDivider()
                    HyperSpecBlock(value = "GNU GPL-3.0", label = "开源协议")
                }
            }

            // Short introduction card
            item {
                HyperGlassCard {
                    AppText("腕上漫画", style = WristType.Label, color = Color.White)
                    Spacer(Modifier.height(4.dp))
                    AppText(
                        text = "专为 Wear OS 圆形手表打造的轻量漫画阅读器，支持多章节书架聚合、阅读器内选话切章、批量离线缓存与本地 CBZ/文件夹导入。",
                        style = WristType.Caption,
                        color = GlassMuted
                    )
                }
            }

            item {
                AppText(
                    text = "© 2027 kxkl2077",
                    style = WristType.Overline,
                    color = GlassMuted.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun UpdateGlassCard(
    state: UpdateUiState,
    betaUpdates: Boolean,
    downloadedBytes: Long,
    totalBytes: Long,
    onToggleChannel: (Boolean) -> Unit,
    onCheck: () -> Unit,
    onDownload: (ReleaseUpdateInfo) -> Unit,
    onCancel: () -> Unit,
    onInstall: (ReleaseUpdateInfo, File) -> Unit
) {
    HyperGlassCard(modifier = Modifier.animateContentSize()) {
        // Header row: title on left, sleek compact glass segmented toggle on right
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AppText("软件更新", style = WristType.Label, color = Color.White)
            GlassChannelSegment(
                betaSelected = betaUpdates,
                enabled = state !is UpdateUiState.Downloading,
                onSelect = onToggleChannel
            )
        }

        Spacer(Modifier.height(10.dp))

        when (state) {
            UpdateUiState.Idle -> {
                GlassActionPill(
                    text = "检查更新",
                    primary = true,
                    onClick = onCheck,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            UpdateUiState.Checking -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LoadingSpinner(size = 16.dp, color = Color(0xFF70A4FF))
                    Spacer(Modifier.size(8.dp))
                    AppText("正在检查…", style = WristType.Caption, color = GlassMuted)
                }
            }

            is UpdateUiState.UpToDate -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        AppText("已是最新版本", style = WristType.Caption, color = WristColors.Mint)
                        AppText(
                            text = "线上 ${state.latestTag}",
                            style = WristType.Overline,
                            color = GlassMuted,
                            maxLines = 1
                        )
                    }
                    MiuixIconButton(
                        onClick = onCheck,
                        backgroundColor = Color(0x28FFFFFF),
                        cornerRadius = 15.dp,
                        minHeight = 30.dp,
                        minWidth = 30.dp
                    ) {
                        AppIcon(Icons.Default.Refresh, Color.White, Modifier.size(15.dp))
                    }
                }
            }

            is UpdateUiState.Available -> {
                val sizeLabel = AppUpdater.formatSize(state.info.apkSizeBytes)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AppText(
                        text = buildString {
                            append(state.info.tagName)
                            if (sizeLabel.isNotBlank()) append(" · $sizeLabel")
                        },
                        style = WristType.Label,
                        color = Color(0xFF8AB4FF),
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    StatusBadge(
                        text = if (state.info.isPreRelease) "测试版" else "正式版",
                        containerColor = Color(0x304F9BFF),
                        contentColor = Color(0xFF9AC2FF)
                    )
                }
                if (state.info.releaseNotes.isNotBlank()) {
                    Spacer(Modifier.height(5.dp))
                    AppText(
                        text = state.info.releaseNotes,
                        style = WristType.Overline,
                        color = GlassMuted,
                        maxLines = 5
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GlassActionPill(
                        text = "取消",
                        primary = false,
                        onClick = onCancel,
                        modifier = Modifier.weight(0.72f)
                    )
                    GlassActionPill(
                        text = "下载更新",
                        primary = true,
                        onClick = { onDownload(state.info) },
                        modifier = Modifier.weight(1.28f)
                    )
                }
            }

            is UpdateUiState.Downloading -> {
                val progress = if (totalBytes > 0L) {
                    (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val pct = (progress * 100f).toInt()
                val doneLabel = AppUpdater.formatSize(downloadedBytes).ifBlank { "0 KB" }
                val totalLabel = AppUpdater.formatSize(totalBytes)
                AppText(
                    text = if (totalLabel.isNotBlank()) {
                        "${state.info.tagName} · $pct% ($doneLabel / $totalLabel)"
                    } else {
                        "${state.info.tagName} · $doneLabel"
                    },
                    style = WristType.Overline,
                    color = GlassMuted,
                    maxLines = 1
                )
                Spacer(Modifier.height(6.dp))
                ProgressTrack(progress = progress, modifier = Modifier.fillMaxWidth(), height = 3.5.dp)
                Spacer(Modifier.height(9.dp))
                GlassActionPill(
                    text = "取消下载",
                    danger = true,
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            is UpdateUiState.ReadyToInstall -> {
                AppText(
                    text = "${state.info.tagName} 已下载就绪",
                    style = WristType.Caption,
                    color = WristColors.Mint
                )
                Spacer(Modifier.height(3.dp))
                AppText(
                    text = state.hint,
                    style = WristType.Overline,
                    color = GlassMuted,
                    maxLines = 3
                )
                Spacer(Modifier.height(9.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GlassActionPill(
                        text = "取消",
                        primary = false,
                        onClick = onCancel,
                        modifier = Modifier.weight(0.72f)
                    )
                    GlassActionPill(
                        text = "立即安装",
                        primary = true,
                        onClick = { onInstall(state.info, state.file) },
                        modifier = Modifier.weight(1.28f)
                    )
                }
            }

            is UpdateUiState.Error -> {
                AppText(
                    text = state.message,
                    style = WristType.Overline,
                    color = WristColors.Coral,
                    maxLines = 3
                )
                Spacer(Modifier.height(9.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GlassActionPill(
                        text = "取消",
                        primary = false,
                        onClick = onCancel,
                        modifier = Modifier.weight(0.72f)
                    )
                    GlassActionPill(
                        text = if (state.retryInfo != null) "重试下载" else "重试",
                        primary = true,
                        onClick = {
                            val info = state.retryInfo
                            if (info != null) onDownload(info) else onCheck()
                        },
                        modifier = Modifier.weight(1.28f)
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassChannelSegment(
    betaSelected: Boolean,
    enabled: Boolean,
    onSelect: (Boolean) -> Unit
) {
    MiuixSurface(
        shape = SmoothRoundedCornerShape(12.dp),
        color = Color(0x28FFFFFF)
    ) {
        Row(
            modifier = Modifier.padding(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassSegmentItem(
                label = "正式",
                selected = !betaSelected,
                enabled = enabled,
                onClick = { onSelect(false) }
            )
            GlassSegmentItem(
                label = "测试",
                selected = betaSelected,
                enabled = enabled,
                onClick = { onSelect(true) }
            )
        }
    }
}

@Composable
private fun GlassSegmentItem(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(SmoothRoundedCornerShape(10.dp))
            .background(if (selected) Color(0xD94F8BFF) else Color.Transparent)
            .let { if (enabled) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(
            text = label,
            style = WristType.Overline.copy(
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) Color.White else GlassMuted,
            maxLines = 1
        )
    }
}

@Composable
private fun GlassActionPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    danger: Boolean = false
) {
    val bgColor = when {
        danger -> Color(0x40FF453A)
        primary -> Color(0xCC3B7BFF)
        else -> Color(0x26FFFFFF)
    }
    val fgColor = when {
        danger -> Color(0xFFFF7A73)
        else -> Color.White
    }
    MiuixButton(
        onClick = onClick,
        modifier = modifier.height(34.dp),
        cornerRadius = 17.dp,
        minWidth = 36.dp,
        minHeight = 34.dp,
        insideMargin = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
        colors = MiuixButtonDefaults.buttonColors(color = bgColor)
    ) {
        AppText(
            text = text,
            style = WristType.Caption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
            color = fgColor,
            maxLines = 1
        )
    }
}

@Composable
private fun ReadingStatsGlassCard(stats: ReadingStats) {
    HyperGlassCard {
        AppText("阅读统计", style = WristType.Label, color = Color.White)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatTile(value = "${stats.totalPagesRead}", label = "累计翻页", modifier = Modifier.weight(1f))
            StatTile(value = "${stats.todayPagesRead}", label = "今日已读", modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatTile(value = "${stats.completedChapters}", label = "读完章节", modifier = Modifier.weight(1f))
            StatTile(
                value = if (stats.totalReadMinutes >= 60) {
                    "${stats.totalReadMinutes / 60}h${stats.totalReadMinutes % 60}m"
                } else {
                    "${stats.totalReadMinutes}m"
                },
                label = "阅读时长",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    MiuixSurface(
        modifier = modifier,
        shape = SmoothRoundedCornerShape(14.dp),
        color = Color(0x1EFFFFFF)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            AppText(
                text = value,
                style = WristType.Title.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                color = Color(0xFF9AC2FF),
                maxLines = 1
            )
            AppText(
                text = label,
                style = WristType.Overline,
                color = GlassMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HyperGlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    MiuixSurface(
        modifier = modifier.fillMaxWidth(),
        shape = SmoothRoundedCornerShape(22.dp),
        color = GlassCardColor,
        border = GlassCardBorder
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 14.dp),
            content = content
        )
    }
}

@Composable
private fun HyperSpecBlock(
    value: String,
    label: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        AppText(
            text = value,
            style = WristType.Label.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
            color = Color.White,
            maxLines = 2
        )
        AppText(
            text = label,
            style = WristType.Overline,
            color = GlassMuted,
            maxLines = 1
        )
    }
}

@Composable
private fun GlassDivider() {
    HorizontalDivider(
        modifier = Modifier.fillMaxWidth(),
        thickness = 0.5.dp,
        color = Color(0x20FFFFFF)
    )
}

@Composable
private fun HyperAboutAnimatedBackground(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "hyperAurora")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "auroraPhase"
    )

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AgslHyperBackground(phase = phase, modifier = modifier)
    } else {
        FallbackHyperBackground(phase = phase, modifier = modifier)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslHyperBackground(
    phase: Float,
    modifier: Modifier = Modifier
) {
    val shader = remember { RuntimeShader(HYPER_OS_MESH_AGSL) }
    Box(
        modifier = modifier.drawBehind {
            shader.setFloatUniform("iResolution", size.width, size.height)
            shader.setFloatUniform("iPhase", phase)
            drawRect(brush = ShaderBrush(shader))
        }
    )
}

@Composable
private fun FallbackHyperBackground(
    phase: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val t = phase
        val w = size.width
        val h = size.height
        val radius = maxOf(w, h) * 0.78f

        drawRect(Color(0xFF070C1E))

        val blueCenter = Offset(
            x = w * (0.50f + 0.32f * cos(t)),
            y = h * (0.34f + 0.24f * sin(t))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xDD245CE0), Color.Transparent),
                center = blueCenter,
                radius = radius
            ),
            radius = radius,
            center = blueCenter
        )

        val purpleCenter = Offset(
            x = w * (0.52f + 0.32f * cos(t + 2.1f)),
            y = h * (0.46f + 0.26f * sin(t + 2.1f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xCC8529A8), Color.Transparent),
                center = purpleCenter,
                radius = radius * 0.92f
            ),
            radius = radius * 0.92f,
            center = purpleCenter
        )

        val cyanCenter = Offset(
            x = w * (0.48f + 0.28f * sin(t + 4.2f)),
            y = h * (0.64f + 0.22f * cos(t + 4.2f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x991A8FE0), Color.Transparent),
                center = cyanCenter,
                radius = radius * 0.82f
            ),
            radius = radius * 0.82f,
            center = cyanCenter
        )
    }
}

private fun formatDeviceTitle(): String {
    val brand = Build.MANUFACTURER.orEmpty().trim()
    val model = Build.MODEL.orEmpty().trim()
    return when {
        model.isBlank() -> brand.ifBlank { "Wear OS Watch" }
        brand.isBlank() -> model
        model.startsWith(brand, ignoreCase = true) -> model
        else -> "$brand $model"
    }
}
