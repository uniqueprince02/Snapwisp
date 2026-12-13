package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.SoftLavender

/**
 * Animated liquid-glass paper-shredder bars triggered when a screenshot deletion timer is chosen.
 */
@Composable
fun PaperShredderAnimation(
    active: Boolean,
    modifier: Modifier = Modifier,
    onAnimationFinished: () -> Unit = {}
) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(active) {
        if (active) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
            )
            onAnimationFinished()
        } else {
            progress.snapTo(0f)
        }
    }

    val p = progress.value
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
    ) {
        val barCount = 14
        val gap = 4.dp.toPx()
        val totalGap = gap * (barCount - 1)
        val barWidth = ((size.width - totalGap) / barCount).coerceAtLeast(3f)

        // Subtle horizontal shredder slot beam
        drawRoundRect(
            brush = Brush.horizontalGradient(
                listOf(
                    Color.Transparent,
                    SoftLavender.copy(alpha = 0.75f * (1f - p * 0.4f)),
                    ElectricIndigo.copy(alpha = 0.85f * (1f - p * 0.4f)),
                    Color.Transparent
                )
            ),
            topLeft = Offset(0f, 4.dp.toPx()),
            size = Size(size.width, 3.dp.toPx()),
            cornerRadius = CornerRadius(4f, 4f)
        )

        for (i in 0 until barCount) {
            val stagger = (i % 4) * 0.08f
            val localP = ((p - stagger) / (1f - stagger)).coerceIn(0f, 1f)
            val x = i * (barWidth + gap)
            val fallOffset = localP * (size.height * 0.55f)
            val barHeight = (size.height * 0.62f) * (1f - localP * 0.55f)
            val alpha = (1f - localP).coerceIn(0f, 1f)

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        SoftLavender.copy(alpha = 0.9f * alpha),
                        ElectricIndigo.copy(alpha = 0.65f * alpha)
                    )
                ),
                topLeft = Offset(x, 10.dp.toPx() + fallOffset),
                size = Size(barWidth, barHeight.coerceAtLeast(2f)),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
