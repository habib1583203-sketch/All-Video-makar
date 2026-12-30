package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.TextPrimary
import kotlin.math.roundToInt

/**
 * Floating draggable AI robot button visible on every screen.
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

    val bubbleSizeDp = 62.dp
    val bubbleSizePx = with(density) { bubbleSizeDp.toPx() }
    val marginPx = with(density) { 12.dp.toPx() }

    val pulseTransition = rememberInfiniteTransition(label = "robotGlow")
    val glowScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowScale"
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val topSafePx = with(density) { safeInsets.calculateTopPadding().toPx() }
        val bottomSafePx = with(density) { safeInsets.calculateBottomPadding().toPx() }
        val maxXPx = (constraints.maxWidth - bubbleSizePx - marginPx).coerceAtLeast(marginPx)
        val minYPx = topSafePx + marginPx
        val maxYPx = (constraints.maxHeight - bubbleSizePx - bottomSafePx - marginPx)
            .coerceAtLeast(minYPx)

        var offsetX by remember { mutableFloatStateOf(savedXFraction * maxXPx) }
        var offsetY by remember { mutableFloatStateOf(savedYFraction * maxYPx) }

        LaunchedEffect(savedXFraction, savedYFraction, maxXPx, maxYPx) {
            offsetX = (savedXFraction * maxXPx).coerceIn(marginPx, maxXPx)
            offsetY = (savedYFraction * maxYPx).coerceIn(minYPx, maxYPx)
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .size(bubbleSizeDp)
                .pointerInput(maxXPx, minYPx, maxYPx) {
                    detectDragGestures(
                        onDragStart = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDragEnd = {
                            val nx = ((offsetX) / maxXPx.coerceAtLeast(1f)).coerceIn(0.05f, 0.95f)
                            val ny = ((offsetY) / maxYPx.coerceAtLeast(1f)).coerceIn(0.10f, 0.90f)
                            onPositionChanged(nx, ny)
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceIn(marginPx, maxXPx)
                        offsetY = (offsetY + dragAmount.y).coerceIn(minYPx, maxYPx)
                    }
                }
                .testTag("floating_ai_robot")
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            contentAlignment = Alignment.Center
        ) {
            // Subtle breathing glow halo
            Box(
                modifier = Modifier
                    .size(bubbleSizeDp)
                    .scale(glowScale)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                PrimaryViolet.copy(alpha = 0.55f),
                                PrimaryBlue.copy(alpha = 0.25f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Main circular robot badge
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_ai_robot_avatar)
            } else {
                null
            }
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .shadow(elevation = 10.dp, shape = CircleShape)
                    .clip(CircleShape)
                    .border(
                        width = 2.dp,
                        brush = Brush.linearGradient(listOf(AccentCyan, PrimaryViolet, PrimaryBlue)),
                        shape = CircleShape
                    )
            ) {
                AsyncImage(
                    model = R.drawable.img_ai_robot_avatar,
                    contentDescription = "Open AI assistant chat",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Crisp "AI" label pill anchored at bottom
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 0.dp),
                shape = RoundedCornerShape(10.dp),
                color = PrimaryViolet,
                border = androidx.compose.foundation.BorderStroke(1.dp, AccentCyan.copy(alpha = 0.7f))
            ) {
                Text(
                    text = stringResource(R.string.ai_fab_label),
                    color = TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
    }
}
