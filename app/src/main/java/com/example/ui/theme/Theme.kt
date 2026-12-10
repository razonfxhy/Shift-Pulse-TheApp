package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.data.ThemeMode

@Immutable
data class ShiftPulseSemanticColors(
    val basePay: Color,
    val tipGold: Color,
    val questCyan: Color,
    val livePulse: Color,
    val cardElevated: Color,
    val subtleBorder: Color
)

private val DarkSemanticColors = ShiftPulseSemanticColors(
    basePay = BengalEmerald,
    tipGold = AmberGold,
    questCyan = SkyCyan,
    livePulse = FoodiCrimson,
    cardElevated = SlateSurfaceElevated,
    subtleBorder = SlateOutline
)

private val LightSemanticColors = ShiftPulseSemanticColors(
    basePay = BengalEmeraldLight,
    tipGold = AmberPrimaryLight,
    questCyan = CyanPrimaryLight,
    livePulse = FoodiRedLight,
    cardElevated = LightSurfaceElevated,
    subtleBorder = LightOutline
)

val LocalShiftPulseColors = staticCompositionLocalOf { DarkSemanticColors }

private val DarkColorScheme = darkColorScheme(
    primary = FoodiCrimson,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = FoodiCrimsonDark,
    onPrimaryContainer = FoodiCrimsonSoft,
    secondary = AmberGold,
    onSecondary = Color(0xFF2D1B00),
    secondaryContainer = AmberGoldDark,
    onSecondaryContainer = Color(0xFFFFE4A8),
    tertiary = SkyCyan,
    onTertiary = Color(0xFF002436),
    tertiaryContainer = SkyCyanDark,
    onTertiaryContainer = Color(0xFFBAE6FD),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = SlateOutline,
    error = CoralError,
    onError = Color(0xFF3F0010),
    errorContainer = CoralErrorDark,
    onErrorContainer = Color(0xFFFFD6DC)
)

private val LightColorScheme = lightColorScheme(
    primary = FoodiRedLight,
    onPrimary = Color.White,
    primaryContainer = FoodiRedContainerLight,
    onPrimaryContainer = Color(0xFF6B0F26),
    secondary = AmberPrimaryLight,
    onSecondary = Color.White,
    secondaryContainer = AmberContainerLight,
    onSecondaryContainer = Color(0xFF451A03),
    tertiary = CyanPrimaryLight,
    onTertiary = Color.White,
    tertiaryContainer = CyanContainerLight,
    onTertiaryContainer = Color(0xFF075985),
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightOutline,
    error = CoralErrorLight,
    onError = Color.White
)

private val ShiftPulseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ShiftPulseTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalShiftPulseColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ShiftPulseTypography,
            shapes = ShiftPulseShapes,
            content = content
        )
    }
}
