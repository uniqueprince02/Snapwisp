package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Full-bleed smooth aurora gradient backdrop that gives liquid glass cards real depth.
 */
@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    animateOrbs: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalSnapwispGlass.current
    val transition = rememberInfiniteTransition(label = "liquid_aurora")
    val drift = if (animateOrbs) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(14000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "aurora_drift"
        ).value
    } else {
        0.35f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(glass.backgroundTop, glass.backgroundMid, glass.backgroundBottom)
                )
            )
            .drawBehind {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbIndigo, Color.Transparent),
                        center = Offset(w * (0.18f + 0.14f * drift), h * (0.14f + 0.05f * drift)),
                        radius = w * 0.78f
                    ),
                    center = Offset(w * (0.18f + 0.14f * drift), h * (0.14f + 0.05f * drift)),
                    radius = w * 0.78f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbLavender, Color.Transparent),
                        center = Offset(w * (0.86f - 0.12f * drift), h * (0.36f + 0.08f * drift)),
                        radius = w * 0.68f
                    ),
                    center = Offset(w * (0.86f - 0.12f * drift), h * (0.36f + 0.08f * drift)),
                    radius = w * 0.68f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbCyan, Color.Transparent),
                        center = Offset(w * (0.28f + 0.18f * drift), h * 0.82f),
                        radius = w * 0.62f
                    ),
                    center = Offset(w * (0.28f + 0.18f * drift), h * 0.82f),
                    radius = w * 0.62f
                )
            },
        content = content
    )
}

/**
 * Translucent liquid glass surface modifier with diagonal frosted sheen and specular rim border.
 */
@Composable
fun Modifier.liquidGlassSurface(
    shape: Shape = RoundedCornerShape(26.dp),
    borderWidth: Dp = 1.dp,
    highlightAccent: Boolean = false,
    elevatedModal: Boolean = false
): Modifier {
    val glass = LocalSnapwispGlass.current
    val fillBrush = when {
        elevatedModal -> Brush.linearGradient(
            colors = listOf(glass.modalFillStart, glass.modalFillEnd)
        )
        highlightAccent -> Brush.linearGradient(
            colors = listOf(
                glass.highlightChipStart.copy(alpha = 0.35f),
                glass.cardFillStart,
                glass.highlightChipEnd.copy(alpha = 0.22f)
            )
        )
        else -> Brush.linearGradient(
            colors = listOf(glass.cardFillStart, glass.cardFillEnd)
        )
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(glass.cardBorderStart, glass.cardBorderMid, glass.cardBorderEnd)
    )

    return this
        .clip(shape)
        .background(fillBrush, shape)
        .border(borderWidth, borderBrush, shape)
}

/**
 * Pill-shaped translucent glass action chip.
 */
@Composable
fun LiquidGlassChip(
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    testTag: String? = null
) {
    val glass = LocalSnapwispGlass.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(50)
    val bgBrush = if (selected) {
        Brush.linearGradient(listOf(glass.highlightChipStart, glass.highlightChipEnd))
    } else {
        Brush.linearGradient(listOf(glass.cardFillStart, glass.cardFillEnd))
    }
    val borderColor by animateColorAsState(
        targetValue = if (selected) glass.cardBorderStart else glass.cardBorderEnd.copy(alpha = 0.45f),
        label = "chip_border"
    )
    val contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(bgBrush, shape)
            .border(1.dp, borderColor, shape)
            .clickable(role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

data class PillNavDestination(
    val route: String,
    val label: String,
    val iconSelected: ImageVector,
    val iconUnselected: ImageVector,
    val testTag: String
)

/**
 * Floating pill-shaped bottom navigation bar respecting navigation bar insets.
 */
@Composable
fun LiquidGlassPillNavBar(
    destinations: List<PillNavDestination>,
    currentRoute: String?,
    onSelect: (PillNavDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalSnapwispGlass.current
    val haptic = LocalHapticFeedback.current
    val pillShape = RoundedCornerShape(50)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .shadow(
                    elevation = 18.dp,
                    shape = pillShape,
                    ambientColor = glass.highlightChipStart.copy(alpha = 0.35f),
                    spotColor = glass.highlightChipEnd.copy(alpha = 0.35f)
                )
                .clip(pillShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            glass.pillNavFill,
                            glass.pillNavFill.copy(alpha = 0.92f)
                        )
                    ),
                    pillShape
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(glass.cardBorderStart, glass.pillNavBorder, glass.cardBorderEnd)
                    ),
                    shape = pillShape
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            destinations.forEach { dest ->
                val selected = currentRoute == dest.route
                val activeBrush = Brush.linearGradient(
                    listOf(
                        glass.highlightChipStart.copy(alpha = 0.88f),
                        glass.highlightChipEnd.copy(alpha = 0.88f)
                    )
                )
                val iconTint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .testTag(dest.testTag)
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .clip(CircleShape)
                        .then(
                            if (selected) Modifier.background(activeBrush, CircleShape)
                            else Modifier
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(dest)
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (selected) dest.iconSelected else dest.iconUnselected,
                        contentDescription = dest.label,
                        tint = iconTint,
                        modifier = Modifier.size(21.dp)
                    )
                    if (selected) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
