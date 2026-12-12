package com.wristcomic.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import com.wristcomic.ui.theme.WristColors
import com.wristcomic.ui.theme.WristType
import kotlinx.coroutines.delay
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
    color: Color = WristColors.TextMuted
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
        style = WristType.Overline,
        color = color,
        maxLines = 1
    )
}

private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    animate: Boolean = true
) {
    val content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        if (icon != null) {
            AppIcon(icon, if (selected) WristColors.Ink else WristColors.Text, Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
        }
        Text(text, style = WristType.Label, maxLines = 1)
    }
    if (!animate) {
        val staticModifier = modifier.heightIn(min = 40.dp)
        if (selected) {
            Button(
                onClick = onClick,
                enabled = enabled,
                modifier = staticModifier,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                content = content
            )
        } else {
            FilledTonalButton(
                onClick = onClick,
                enabled = enabled,
                modifier = staticModifier,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                content = content
            )
        }
        return
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = tween(durationMillis = 80),
        label = "press"
    )
    val animatedModifier = modifier
        .heightIn(min = 40.dp)
        .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
    if (selected) {
        Button(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interaction,
            modifier = animatedModifier,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            content = content
        )
    } else {
        FilledTonalButton(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interaction,
            modifier = animatedModifier,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            content = content
        )
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    FilledTonalIconButton(onClick = onClick, modifier = modifier.size(size)
        .semantics { this.contentDescription = contentDescription }) {
        AppIcon(icon, WristColors.Text, Modifier.size(size * 0.5f))
    }
}
@Composable
fun ProgressTrack(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 4.dp,
    color: Color = WristColors.Amber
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
    color: Color = WristColors.Amber,
    size: Dp = 26.dp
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
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        )
    }
}
@Composable
fun ScreenHeader(title: String, subtitle: String = "", onBack: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (onBack != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "返回", onBack, size = 40.dp)
                AppText(title, style = WristType.Title, maxLines = 1)
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                AppText(title, style = WristType.Hero)
                WatchTime()
            }
        }
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            AppText(subtitle, style = WristType.Caption, color = WristColors.TextMuted,
                textAlign = TextAlign.Center, maxLines = 2)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun SectionHeading(title: String, trailing: String = "") {
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween) {
        AppText(title, style = WristType.Label, color = WristColors.TextMuted)
        if (trailing.isNotBlank()) AppText(trailing, style = WristType.Caption, color = WristColors.TextMuted)
    }
}
