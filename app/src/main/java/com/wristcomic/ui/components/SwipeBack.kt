package com.wristcomic.ui.components

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/**
 * A horizontal swipe that starts near the left edge means "go back", matching the
 * system gesture on phones. Vertical list scrolling is untouched: the detector only
 * claims the gesture after horizontal slop is exceeded.
 */
@Composable
fun SwipeBackArea(
    enabled: Boolean,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    val back by rememberUpdatedState(onBack)
    val active by rememberUpdatedState(enabled)
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var tracking = false
                var travel = 0f
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        tracking = active && offset.x <= size.width * 0.30f
                        travel = 0f
                    },
                    onDragEnd = {
                        if (tracking && travel >= size.width * 0.18f) back()
                        tracking = false
                        travel = 0f
                    },
                    onDragCancel = {
                        tracking = false
                        travel = 0f
                    },
                    onHorizontalDrag = { change, amount ->
                        if (tracking) {
                            travel += amount
                            change.consume()
                        }
                    }
                )
            }
    ) {
        content()
    }
}
