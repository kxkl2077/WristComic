package com.wristcomic.ui.about

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.BuildConfig
import com.wristcomic.R
import com.wristcomic.ui.components.AppIcon
import com.wristcomic.ui.components.AppText
import com.wristcomic.ui.components.WearPageScaffold
import com.wristcomic.ui.theme.WristType
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Surface as MiuixSurface
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.utils.HorizontalDivider
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape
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

@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val deviceTitle = remember { formatDeviceTitle() }
    val androidVersion = remember { "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})" }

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
                    text = "© 2026 kxkl2077",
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
