package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.PlatformAccent
import com.example.ui.theme.PlatformDivider
import com.example.ui.theme.PlatformSurface
import kotlin.math.roundToInt

/**
 * Plain, flat, draggable AI button visible on secondary screens.
 * Matches the minimalist Platform screen button: no gradients, glows, or neon borders.
 * Remembers its normalized position (xFraction, yFraction) across launches via DataStore.
 */
@Composable
fun FloatingAiRobot(
    savedXFraction: Float,
    savedYFraction: Float,
    onPositionChanged: (Float, Float) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val safeInsets = WindowInsets.safeDrawing.asPaddingValues()

    val bubbleSizeDp = 50.dp
    val bubbleSizePx = with(density) { bubbleSizeDp.toPx() }
    val marginPx = with(density) { 16.dp.toPx() }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val topSafePx = with(density) { safeInsets.calculateTopPadding().toPx() }
        val bottomSafePx = with(density) { safeInsets.calculateBottomPadding().toPx() }
        val maxXPx = (constraints.maxWidth - bubbleSizePx - marginPx).coerceAtLeast(marginPx)
        val minYPx = topSafePx + marginPx
        val maxYPx = (constraints.maxHeight - bubbleSizePx - bottomSafePx - marginPx)
            .coerceAtLeast(minYPx)

        var offsetX by remember {
            mutableFloatStateOf((savedXFraction * maxXPx).coerceIn(marginPx, maxXPx))
        }
        var offsetY by remember {
            mutableFloatStateOf((savedYFraction * maxYPx).coerceIn(minYPx, maxYPx))
        }

        LaunchedEffect(savedXFraction, savedYFraction, maxXPx, maxYPx) {
            offsetX = (savedXFraction * maxXPx).coerceIn(marginPx, maxXPx)
            offsetY = (savedYFraction * maxYPx).coerceIn(minYPx, maxYPx)
        }

        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
            shape = CircleShape,
            color = PlatformSurface,
            border = BorderStroke(1.dp, PlatformDivider),
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .size(bubbleSizeDp)
                .pointerInput(maxXPx, minYPx, maxYPx) {
                    detectDragGestures(
                        onDragStart = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDragEnd = {
                            val nx = (offsetX / maxXPx.coerceAtLeast(1f)).coerceIn(0.05f, 0.95f)
                            val ny = (offsetY / maxYPx.coerceAtLeast(1f)).coerceIn(0.10f, 0.90f)
                            onPositionChanged(nx, ny)
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceIn(marginPx, maxXPx)
                        offsetY = (offsetY + dragAmount.y).coerceIn(minYPx, maxYPx)
                    }
                }
                .semantics { contentDescription = "Open AI assistant chat" }
                .testTag("floating_ai_robot")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.ai_fab_label),
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = PlatformAccent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 0.5.sp
                    )
                )
            }
        }
    }
}
