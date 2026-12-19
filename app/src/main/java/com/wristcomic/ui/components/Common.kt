package com.wristcomic.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyColumnDefaults
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun AppText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = WristType.Body,
    color: Color = WristColors.Text,
    maxLines: Int = Int.MAX_VALUE,
    textAlign: TextAlign = TextAlign.Start
) {
    Text(
        text = text,
        modifier = modifier,
        style = style.copy(color = color, textAlign = textAlign),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun AppIcon(
    image: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Image(
        painter = rememberVectorPainter(image),
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier
    )
}

@Composable
fun WatchTime(
    modifier: Modifier = Modifier,
    color: Color = WristColors.TextSecondary
) {
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            val millisToNextMinute = ((60 - now.second).coerceIn(1, 60) * 1000L) -
                (now.nano / 1_000_000L).coerceIn(0L, 999L)
            delay(millisToNextMinute.coerceAtLeast(1_000L))
        }
    }
    AppText(
        text = now.format(TIME_FORMAT),
        modifier = modifier,
        style = WristType.Caption,
        color = color,
        maxLines = 1
    )
}

private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/**
 * HyperOS 3 Watch page scaffold:
 * - Pure pitch-black OLED background (no artificial glows or borders)
 * - Centered top system time with smooth black fade
 * - Neutral white/gray curved arc scrollbar hugging the circular rim
 * - Rotary crown scrolling enabled on all lists
 */
@OptIn(ExperimentalWearFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
fun WearPageScaffold(
    modifier: Modifier = Modifier,
    listState: ScalingLazyListState = rememberScalingLazyListState(initialCenterItemIndex = 0),
    showClock: Boolean = true,
    requestRotaryFocus: Boolean = true,
    bottomPadding: Dp = 48.dp,
    itemSpacing: Dp = 8.dp,
    bottomOverlay: (@Composable BoxScope.() -> Unit)? = null,
    content: ScalingLazyListScope.() -> Unit
) {
    val isRound = LocalConfiguration.current.isScreenRound
    val sidePad = if (isRound) 16.dp else 10.dp
    val topPad = if (showClock) 30.dp else 18.dp
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val topFade = remember {
        Brush.verticalGradient(listOf(Color.Black, Color(0xD9000000), Color.Transparent))
    }
    val bottomFade = remember {
        Brush.verticalGradient(listOf(Color.Transparent, Color(0xD9000000), Color.Black))
    }

    LaunchedEffect(requestRotaryFocus) {
        if (requestRotaryFocus) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val scrollFraction by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val visible = info.visibleItemsInfo
            if (total <= 1 || visible.isEmpty() || total <= visible.size) {
                -1f
            } else {
                val first = visible.first().index
                val maxFirst = (total - visible.size).coerceAtLeast(1)
                (first.toFloat() / maxFirst.toFloat()).coerceIn(0f, 1f)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WristColors.Background)
    ) {
        ScalingLazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .onRotaryScrollEvent { event ->
                    scope.launch { listState.scrollBy(event.verticalScrollPixels) }
                    true
                }
                .focusRequester(focusRequester)
                .focusable(),
            autoCentering = null,
            scalingParams = ScalingLazyColumnDefaults.scalingParams(
                edgeScale = 0.76f,
                edgeAlpha = 0.55f,
                minElementHeight = 0.2f,
                maxElementHeight = 0.7f
            ),
            contentPadding = PaddingValues(
                start = sidePad,
                end = sidePad,
                top = topPad,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(itemSpacing),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content
        )

        if (showClock) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .align(Alignment.TopCenter)
                    .background(topFade),
                contentAlignment = Alignment.TopCenter
            ) {
                WatchTime(
                    modifier = Modifier.padding(top = 5.dp),
                    color = WristColors.TextSecondary
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (bottomOverlay != null) 60.dp else 22.dp)
                .align(Alignment.BottomCenter)
                .background(bottomFade)
        )

        // Neutral HyperOS curved arc scrollbar on round watch faces
        if (isRound && scrollFraction >= 0f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val inset = 4.dp.toPx()
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val trackSweep = 44f
                val trackStart = -trackSweep / 2f
                val thumbSweep = 15f
                val thumbStart = trackStart + (trackSweep - thumbSweep) * scrollFraction
                val strokeWidth = 2.4.dp.toPx()

                drawArc(
                    color = Color.White.copy(alpha = 0.16f),
                    startAngle = trackStart,
                    sweepAngle = trackSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    color = Color.White.copy(alpha = 0.68f),
                    startAngle = thumbStart,
                    sweepAngle = thumbSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }

        if (bottomOverlay != null) {
            bottomOverlay()
        }
    }
}

/** Borderless HyperOS 3 squircle card. */
@Composable
fun WristCard(
    modifier: Modifier = Modifier,
    radius: Dp = 24.dp,
    containerColor: Color = WristColors.Surface,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(radius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerColor)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun StatusBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = WristColors.AccentTint,
    contentColor: Color = WristColors.AccentSoft
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(
            text = text,
            style = WristType.Overline,
            color = contentColor,
            maxLines = 1
        )
    }
}

/** Flat, solid HyperOS 3 stadium capsule button. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    tinted: Boolean = false,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    animate: Boolean = true,
    danger: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (animate && pressed && enabled) 0.96f else 1f,
        animationSpec = tween(durationMillis = 80),
        label = "press"
    )
    val shape = RoundedCornerShape(50)
    val bgColor = when {
        danger && selected -> WristColors.Coral
        danger -> WristColors.CoralTint
        selected -> WristColors.Accent
        tinted -> WristColors.AccentTint
        else -> WristColors.SurfaceHigh
    }
    val contentColor = when {
        danger && selected -> Color.White
        danger -> WristColors.Coral
        selected -> WristColors.OnAccent
        tinted -> WristColors.AccentSoft
        else -> WristColors.Text
    }
    Row(
        modifier = modifier
            .heightIn(min = 42.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(bgColor)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            AppIcon(icon, contentColor, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        AppText(
            text = text,
            style = WristType.Label,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    tint: Color = WristColors.Text,
    containerColor: Color = WristColors.SurfaceHigh,
    badgeDot: Boolean = false
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        AppIcon(icon, tint, Modifier.size(size * 0.48f))
        if (badgeDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 7.dp, end = 7.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(WristColors.Accent)
            )
        }
    }
}

@Composable
fun CircleDockAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    badgeDot: Boolean = false
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(if (primary) WristColors.Accent else WristColors.SurfaceHigh),
            contentAlignment = Alignment.Center
        ) {
            AppIcon(
                image = icon,
                tint = if (primary) WristColors.OnAccent else WristColors.Text,
                modifier = Modifier.size(20.dp)
            )
            if (badgeDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 7.dp, end = 7.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(WristColors.Mint)
                )
            }
        }
        AppText(
            text = label,
            style = WristType.Overline,
            color = if (primary) WristColors.AccentSoft else WristColors.TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
fun ProgressTrack(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 3.dp,
    color: Color = WristColors.Accent
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(CircleShape)
            .background(WristColors.Outline)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
fun LoadingSpinner(
    modifier: Modifier = Modifier,
    color: Color = WristColors.Accent,
    size: Dp = 24.dp
) {
    val transition = rememberInfiniteTransition(label = "spinner")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900, easing = LinearEasing)),
        label = "angle"
    )

    Canvas(modifier = modifier.size(size)) {
        drawArc(
            color = color,
            startAngle = angle,
            sweepAngle = 270f,
            useCenter = false,
            style = Stroke(
                width = 2.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        )
    }
}

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String = "",
    onBack: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (onBack != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RoundIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    onClick = onBack,
                    size = 34.dp
                )
                AppText(
                    text = title,
                    style = WristType.Title,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                )
                Spacer(Modifier.size(34.dp))
            }
        } else {
            AppText(
                text = title,
                style = WristType.Hero,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            AppText(
                text = subtitle,
                style = WristType.Caption,
                color = WristColors.TextMuted,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
fun SectionHeading(
    title: String,
    trailing: String = "",
    onTrailingClick: (() -> Unit)? = null,
    trailingHighlight: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        AppText(title, style = WristType.Caption, color = WristColors.TextMuted)
        if (trailing.isNotBlank()) {
            if (onTrailingClick != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (trailingHighlight) WristColors.Accent else WristColors.SurfaceHigh)
                        .clickable(onClick = onTrailingClick)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    AppText(
                        text = trailing,
                        style = WristType.Overline,
                        color = if (trailingHighlight) WristColors.OnAccent else WristColors.Text
                    )
                }
            } else {
                AppText(trailing, style = WristType.Caption, color = WristColors.TextMuted)
            }
        }
    }
}
