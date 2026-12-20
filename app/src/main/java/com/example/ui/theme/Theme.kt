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
    val subtleBorder: Color,
    val sectionBand: Color,
    val peachSoft: Color,
    val emeraldSoft: Color,
    val infoBlue: Color,
    val infoBlueSoft: Color,
    val alertRedSoft: Color,
    val headerOrangeDeep: Color,
    val cashBalanced: Color,
    val cashBalancedSoft: Color,
    val cashShort: Color,
    val cashShortSoft: Color,
    val frostedBorder: Color,
    val isDark: Boolean
)

private val LightSemanticColors = ShiftPulseSemanticColors(
    basePay = FoodiEmerald,
    tipGold = FoodiAmberTip,
    questCyan = FoodiInfoBlue,
    livePulse = FoodiBlazeOrange,
    cardElevated = FoodiLightMutedTile,
    subtleBorder = FoodiLightBorder,
    sectionBand = FoodiLightSectionBand,
    peachSoft = FoodiPeachContainer,
    emeraldSoft = FoodiEmeraldSoft,
    infoBlue = FoodiInfoBlue,
    infoBlueSoft = FoodiInfoBlueSoft,
    alertRedSoft = FoodiAlertRedSoft,
    headerOrangeDeep = FoodiBurntOrange,
    cashBalanced = CashBalancedGreenLight,
    cashBalancedSoft = CashBalancedGreenSoft,
    cashShort = CashShortCoralRed,
    cashShortSoft = CashShortRedSoft,
    frostedBorder = FoodiLightBorder,
    isDark = false
)

private val DarkSemanticColors = ShiftPulseSemanticColors(
    basePay = FoodiEmeraldDark,
    tipGold = FoodiAmberTipDark,
    questCyan = FoodiInfoBlueDark,
    livePulse = FoodiOrangeDarkAccent,
    cardElevated = FoodiDarkMutedTile,
    subtleBorder = FoodiDarkBorder,
    sectionBand = FoodiDarkSectionBand,
    peachSoft = FoodiPeachDarkContainer,
    emeraldSoft = FoodiEmeraldDarkSoft,
    infoBlue = FoodiInfoBlueDark,
    infoBlueSoft = FoodiInfoBlueDarkSoft,
    alertRedSoft = FoodiAlertRedDarkSoft,
    headerOrangeDeep = Color(0xFF9A2D00),
    cashBalanced = CashBalancedNeonGreen,
    cashBalancedSoft = CashBalancedGreenSoft,
    cashShort = CashShortCoralRed,
    cashShortSoft = CashShortRedSoft,
    frostedBorder = FrostedGlassDarkBorder,
    isDark = true
)

val LocalShiftPulseColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = FoodiBlazeOrange,
    onPrimary = Color.White,
    primaryContainer = FoodiPeachContainer,
    onPrimaryContainer = FoodiBlazeOrange,
    secondary = FoodiEmerald,
    onSecondary = Color.White,
    secondaryContainer = FoodiEmeraldSoft,
    onSecondaryContainer = FoodiEmerald,
    tertiary = FoodiInfoBlue,
    onTertiary = Color.White,
    tertiaryContainer = FoodiInfoBlueSoft,
    onTertiaryContainer = FoodiInfoBlue,
    background = FoodiLightBg,
    onBackground = FoodiTextPrimaryLight,
    surface = FoodiLightSurface,
    onSurface = FoodiTextPrimaryLight,
    surfaceVariant = FoodiLightMutedTile,
    onSurfaceVariant = FoodiTextSecondaryLight,
    outline = FoodiLightBorder,
    error = FoodiAlertRed,
    onError = Color.White,
    errorContainer = FoodiAlertRedSoft,
    onErrorContainer = FoodiAlertRed
)

private val DarkColorScheme = darkColorScheme(
    primary = FoodiOrangeDarkAccent,
    onPrimary = Color.White,
    primaryContainer = FoodiPeachDarkContainer,
    onPrimaryContainer = Color(0xFFFFB68D),
    secondary = FoodiEmeraldDark,
    onSecondary = Color(0xFF002110),
    secondaryContainer = FoodiEmeraldDarkSoft,
    onSecondaryContainer = Color(0xFF86EFAC),
    tertiary = FoodiInfoBlueDark,
    onTertiary = Color(0xFF002446),
    tertiaryContainer = FoodiInfoBlueDarkSoft,
    onTertiaryContainer = Color(0xFFBFDBFE),
    background = FoodiDarkBg,
    onBackground = FoodiTextPrimaryDark,
    surface = FoodiDarkSurface,
    onSurface = FoodiTextPrimaryDark,
    surfaceVariant = FoodiDarkMutedTile,
    onSurfaceVariant = FoodiTextSecondaryDark,
    outline = FoodiDarkBorder,
    error = FoodiAlertRedDark,
    onError = Color(0xFF3F0010),
    errorContainer = FoodiAlertRedDarkSoft,
    onErrorContainer = Color(0xFFFFD6DC)
)

private val ShiftPulseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun ShiftPulseTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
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
