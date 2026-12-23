package com.example.ui.theme

import android.app.Activity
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

@Immutable
data class ItachiSemanticColors(
    val verified: Color,
    val verifiedContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val opticalAccent: Color,
    val opticalCrimson: Color,
    val subtleBorder: Color,
    val glassSurface: Color,
    val isDark: Boolean,
)

private val DarkSemantic = ItachiSemanticColors(
    verified = EmeraldVerified,
    verifiedContainer = EmeraldTintDark,
    warning = AmberWarning,
    warningContainer = AmberTintDark,
    opticalAccent = CyanAccent,
    opticalCrimson = CrimsonOptical,
    subtleBorder = GraphiteOutlineSubtle,
    glassSurface = GraphiteGlass,
    isDark = true,
)

private val LightSemantic = ItachiSemanticColors(
    verified = LightEmerald,
    verifiedContainer = LightEmeraldTint,
    warning = LightAmber,
    warningContainer = LightAmberTint,
    opticalAccent = LightCyanPrimary,
    opticalCrimson = CrimsonOptical,
    subtleBorder = LightOutlineSubtle,
    glassSurface = Color(0xE6FFFFFF),
    isDark = false,
)

val LocalItachiColors = staticCompositionLocalOf { DarkSemantic }

private val DarkColors = darkColorScheme(
    primary = CyanAccent,
    onPrimary = ObsidianBg,
    primaryContainer = CyanTintDark,
    onPrimaryContainer = CyanAccent,
    secondary = IceWhite,
    onSecondary = ObsidianBg,
    secondaryContainer = GraphiteElevated,
    onSecondaryContainer = IceWhite,
    tertiary = EmeraldVerified,
    onTertiary = ObsidianBg,
    tertiaryContainer = EmeraldTintDark,
    onTertiaryContainer = EmeraldVerified,
    error = CrimsonError,
    onError = Color.White,
    errorContainer = CrimsonTintDark,
    onErrorContainer = Color(0xFFFCA5A5),
    background = ObsidianBg,
    onBackground = IceWhite,
    surface = GraphiteSurface,
    onSurface = IceWhite,
    surfaceVariant = GraphiteElevated,
    onSurfaceVariant = SteelMuted,
    outline = GraphiteOutline,
    outlineVariant = GraphiteOutlineSubtle,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = GraphiteSurface,
    surfaceContainer = Color(0xFF141A24),
    surfaceContainerHigh = GraphiteElevated,
    surfaceContainerHighest = Color(0xFF1F2937),
)

private val LightColors = lightColorScheme(
    primary = LightCyanPrimary,
    onPrimary = Color.White,
    primaryContainer = LightCyanTint,
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = LightGraphiteInk,
    onSecondary = Color.White,
    secondaryContainer = LightSoftSurface,
    onSecondaryContainer = LightGraphiteInk,
    tertiary = LightEmerald,
    onTertiary = Color.White,
    tertiaryContainer = LightEmeraldTint,
    onTertiaryContainer = Color(0xFF064E3B),
    error = LightCrimson,
    onError = Color.White,
    errorContainer = LightCrimsonTint,
    onErrorContainer = Color(0xFF7F1D1D),
    background = LightIceBg,
    onBackground = LightGraphiteInk,
    surface = LightCardSurface,
    onSurface = LightGraphiteInk,
    surfaceVariant = LightSoftSurface,
    onSurfaceVariant = LightSlateMuted,
    outline = LightOutline,
    outlineVariant = LightOutlineSubtle,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightIceBg,
    surfaceContainer = Color(0xFFEEF2F7),
    surfaceContainerHigh = LightSoftSurface,
    surfaceContainerHighest = Color(0xFFE2E8F0),
)

private val ItachiShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ItachiTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val semantic = if (darkTheme) DarkSemantic else LightSemantic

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

    CompositionLocalProvider(LocalItachiColors provides semantic) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ItachiTypography,
            shapes = ItachiShapes,
            content = content,
        )
    }
}

object ItachiTokens {
    val colors: ItachiSemanticColors
        @Composable get() = LocalItachiColors.current
}
