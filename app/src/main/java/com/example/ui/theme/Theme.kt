package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

@Immutable
data class SnapwispGlassPalette(
    val isDark: Boolean,
    val backgroundTop: Color,
    val backgroundMid: Color,
    val backgroundBottom: Color,
    val orbIndigo: Color,
    val orbLavender: Color,
    val orbCyan: Color,
    val cardFillStart: Color,
    val cardFillEnd: Color,
    val cardBorderStart: Color,
    val cardBorderMid: Color,
    val cardBorderEnd: Color,
    val modalFillStart: Color,
    val modalFillEnd: Color,
    val pillNavFill: Color,
    val pillNavBorder: Color,
    val highlightChipStart: Color,
    val highlightChipEnd: Color,
    val statusGood: Color,
    val statusWarn: Color,
    val statusDanger: Color,
    val overlayScrim: Color
)

private val DarkGlassPalette = SnapwispGlassPalette(
    isDark = true,
    backgroundTop = Color(0xFF070917),
    backgroundMid = Color(0xFF0E1230),
    backgroundBottom = Color(0xFF151238),
    orbIndigo = Color(0x556366F1),
    orbLavender = Color(0x44A78BFA),
    orbCyan = Color(0x2838BDF8),
    cardFillStart = Color(0x30293066),
    cardFillEnd = Color(0x1C141838),
    cardBorderStart = Color(0x66DDD6FE),
    cardBorderMid = Color(0x1FFFFFFF),
    cardBorderEnd = Color(0x4D6366F1),
    modalFillStart = Color(0xF5121638),
    modalFillEnd = Color(0xF00B0E24),
    pillNavFill = Color(0xE8131736),
    pillNavBorder = Color(0x55C4B5FD),
    highlightChipStart = Color(0xFF6366F1),
    highlightChipEnd = Color(0xFF8B5CF6),
    statusGood = EmeraldGlass,
    statusWarn = AmberGlass,
    statusDanger = CoralGlass,
    overlayScrim = Color(0x8804050F)
)

private val LightGlassPalette = SnapwispGlassPalette(
    isDark = false,
    backgroundTop = Color(0xFFEEF1FF),
    backgroundMid = Color(0xFFE6E4FF),
    backgroundBottom = Color(0xFFF6F7FF),
    orbIndigo = Color(0x386366F1),
    orbLavender = Color(0x38C084FC),
    orbCyan = Color(0x2838BDF8),
    cardFillStart = Color(0xD8FFFFFF),
    cardFillEnd = Color(0x99EEF2FF),
    cardBorderStart = Color(0xFFFFFFFF),
    cardBorderMid = Color(0x66A5B4FC),
    cardBorderEnd = Color(0x99818CF8),
    modalFillStart = Color(0xF7FFFFFF),
    modalFillEnd = Color(0xF2EEF2FF),
    pillNavFill = Color(0xF2FFFFFF),
    pillNavBorder = Color(0x88818CF8),
    highlightChipStart = Color(0xFF4F46E5),
    highlightChipEnd = Color(0xFF7C3AED),
    statusGood = Color(0xFF059669),
    statusWarn = Color(0xFFD97706),
    statusDanger = Color(0xFFE11D48),
    overlayScrim = Color(0x5510132C)
)

val LocalSnapwispGlass = staticCompositionLocalOf { DarkGlassPalette }

private val DarkColorScheme = darkColorScheme(
    primary = IndigoBright,
    onPrimary = Color(0xFF0E1028),
    primaryContainer = Color(0xFF282D68),
    onPrimaryContainer = LavenderGlow,
    secondary = SoftLavender,
    onSecondary = Color(0xFF1D133B),
    secondaryContainer = Color(0xFF2D2558),
    onSecondaryContainer = LavenderGlow,
    tertiary = PrismCyan,
    onTertiary = Color(0xFF07232C),
    background = MidnightCanvas,
    onBackground = TextPrimaryDark,
    surface = MidnightSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = MidnightElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = Color(0x44C4B5FD),
    error = CoralGlass,
    onError = Color(0xFF2B0610)
)

private val LightColorScheme = lightColorScheme(
    primary = IndigoLightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = LavenderLightAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF2E1065),
    tertiary = Color(0xFF0284C7),
    onTertiary = Color.White,
    background = MistCanvas,
    onBackground = TextPrimaryLight,
    surface = MistSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = MistElevated,
    onSurfaceVariant = TextSecondaryLight,
    outline = Color(0x554F46E5),
    error = Color(0xFFE11D48),
    onError = Color.White
)

private val SnapwispShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun SnapwispTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val glassPalette = if (isDark) DarkGlassPalette else LightGlassPalette

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalSnapwispGlass provides glassPalette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SnapwispTypography,
            shapes = SnapwispShapes
        ) {
            CompositionLocalProvider(
                LocalContentColor provides colorScheme.onBackground,
                content = content
            )
        }
    }
}
