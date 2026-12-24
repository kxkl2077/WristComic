package com.wristcomic.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Interactive WearOS left-edge swipe-to-go-back with smooth rubber-band translation & scale feedback.
 */
@Composable
fun SwipeBackArea(
    enabled: Boolean,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    val back by rememberUpdatedState(onBack)
    val active by rememberUpdatedState(enabled)
    var rawDragPx by remember { mutableFloatStateOf(0f) }
    val animatedOffset by animateFloatAsState(
        targetValue = if (active) rawDragPx else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "swipeBackOffset"
    )

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var tracking = false
                var travel = 0f
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        tracking = active && offset.x <= size.width * 0.28f
                        travel = 0f
                        rawDragPx = 0f
                    },
                    onDragEnd = {
                        val trigger = tracking && travel >= size.width * 0.20f
                        tracking = false
                        travel = 0f
                        rawDragPx = 0f
                        if (trigger) back()
                    },
                    onDragCancel = {
                        tracking = false
                        travel = 0f
                        rawDragPx = 0f
                    },
                    onHorizontalDrag = { change, amount ->
                        if (tracking) {
                            travel = (travel + amount).coerceAtLeast(0f)
                            rawDragPx = (travel * 0.42f).coerceIn(0f, size.width * 0.28f)
                            change.consume()
                        }
                    }
                )
            }
            .graphicsLayer {
                if (animatedOffset > 0.5f && size.width > 0f) {
                    val progress = (animatedOffset / (size.width * 0.28f)).coerceIn(0f, 1f)
                    translationX = animatedOffset
                    val s = 1f - progress * 0.05f
                    scaleX = s
                    scaleY = s
                }
            }
    ) {
        content()
    }
}
