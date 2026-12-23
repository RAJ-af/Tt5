package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.CutCornerShape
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
    val opticalHot: Color,
    val opticalGold: Color,
    val opticalCrimson: Color,
    val subtleBorder: Color,
    val glassSurface: Color,
    val glassTintTop: Color,
    val glassTintBottom: Color,
    val visorBg: Color,
    val isDark: Boolean,
)

private val DarkSemantic = ItachiSemanticColors(
    verified = EmeraldVerified,
    verifiedContainer = EmeraldTintDark,
    warning = AmberWarning,
    warningContainer = AmberTintDark,
    opticalAccent = CyanAccent,
    opticalHot = CyanHotIce,
    opticalGold = FocusGold,
    opticalCrimson = CrimsonOptical,
    subtleBorder = GraphiteOutlineSubtle,
    glassSurface = GraphiteGlass,
    glassTintTop = Color(0xCC062244),
    glassTintBottom = Color(0xCC020B17),
    visorBg = ObsidianBg,
    isDark = true,
)

private val LightSemantic = ItachiSemanticColors(
    verified = LightEmerald,
    verifiedContainer = LightEmeraldTint,
    warning = LightAmber,
    warningContainer = LightAmberTint,
    opticalAccent = LightCyanPrimary,
    opticalHot = Color(0xFF0284C7),
    opticalGold = Color(0xFFD97706),
    opticalCrimson = CrimsonOptical,
    subtleBorder = LightOutlineSubtle,
    glassSurface = Color(0xF0FFFFFF),
    glassTintTop = Color(0xF5F4F9FF),
    glassTintBottom = Color(0xF0E6EFF9),
    visorBg = LightIceBg,
    isDark = false,
)

val LocalItachiColors = staticCompositionLocalOf { DarkSemantic }

private val DarkColors = darkColorScheme(
    primary = CyanAccent,
    onPrimary = ObsidianBg,
    primaryContainer = CyanTintDark,
    onPrimaryContainer = CyanHotIce,
    secondary = CyanHotIce,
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
    surfaceContainerLow = Color(0xFF040C18),
    surfaceContainer = Color(0xFF061326),
    surfaceContainerHigh = Color(0xFF091A33),
    surfaceContainerHighest = Color(0xFF0E2340),
)

private val LightColors = lightColorScheme(
    primary = LightCyanPrimary,
    onPrimary = Color.White,
    primaryContainer = LightCyanTint,
    onPrimaryContainer = Color(0xFF063A69),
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
    surfaceContainer = Color(0xFFE5EEF7),
    surfaceContainerHigh = LightSoftSurface,
    surfaceContainerHighest = Color(0xFFD8E4F0),
)

// Exact chamfered cut-corner geometry matching ps_glass in techgptoffical/ITACHI
private val ItachiShapes = Shapes(
    extraSmall = CutCornerShape(4.dp),
    small = CutCornerShape(8.dp),
    medium = CutCornerShape(11.dp),
    large = CutCornerShape(14.dp),
    extraLarge = CutCornerShape(18.dp),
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
