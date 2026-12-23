package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class StudioThemeMode(val label: String, val subtitle: String) {
    OBSIDIAN_CYAN("Obsidian Cyan", "Deep obsidian IDE with electric cyan"),
    GRAPHITE_VIOLET("Graphite Violet", "Warm graphite with luminous violet"),
    DAYLIGHT_STUDIO("Daylight Studio", "Clean high-contrast light workspace")
}

@Immutable
data class StudioExtendedColors(
    val border: Color,
    val borderSubtle: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val codeBackground: Color,
    val terminalBackground: Color,
    val mutedText: Color,
    val isDark: Boolean
)

val LocalStudioColors = staticCompositionLocalOf {
    StudioExtendedColors(
        border = ObsidianBorder,
        borderSubtle = ObsidianBorderSubtle,
        success = StatusSuccess,
        successContainer = StatusSuccessContainer,
        warning = StatusWarning,
        warningContainer = StatusWarningContainer,
        codeBackground = Color(0xFF0B0F19),
        terminalBackground = Color(0xFF05070C),
        mutedText = TextMutedDark,
        isDark = true
    )
}

private val ObsidianColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnElectricCyan,
    primaryContainer = ElectricCyanContainer,
    onPrimaryContainer = Color(0xFFA5F3FC),
    secondary = LuminousViolet,
    onSecondary = OnLuminousViolet,
    secondaryContainer = LuminousVioletContainer,
    onSecondaryContainer = Color(0xFFDDD6FE),
    tertiary = StatusSuccess,
    onTertiary = Color(0xFF042117),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = Color(0xFF05070C),
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = Color(0xFF253048),
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderSubtle,
    error = StatusError,
    onError = Color(0xFF2B0A0D),
    errorContainer = StatusErrorContainer,
    onErrorContainer = Color(0xFFFECACA)
)

private val GraphiteColorScheme = darkColorScheme(
    primary = GraphitePrimary,
    onPrimary = Color(0xFF1A1033),
    primaryContainer = Color(0xFF2B1F4D),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = GraphiteSecondary,
    onSecondary = Color(0xFF062033),
    secondaryContainer = Color(0xFF0C2E4A),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = StatusSuccess,
    onTertiary = Color(0xFF042117),
    background = GraphiteBg,
    onBackground = TextPrimaryDark,
    surface = GraphiteSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = GraphiteSurfaceHigh,
    onSurfaceVariant = Color(0xFFB1A8C9),
    surfaceContainerLowest = Color(0xFF08060D),
    surfaceContainerLow = GraphiteSurface,
    surfaceContainer = GraphiteSurfaceHigh,
    surfaceContainerHigh = Color(0xFF262038),
    surfaceContainerHighest = Color(0xFF312A48),
    outline = GraphiteBorder,
    outlineVariant = Color(0xFF201A30),
    error = StatusError,
    onError = Color(0xFF2B0A0D),
    errorContainer = StatusErrorContainer,
    onErrorContainer = Color(0xFFFECACA)
)

private val DaylightColorScheme = lightColorScheme(
    primary = DaylightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = DaylightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    background = DaylightBg,
    onBackground = TextPrimaryLight,
    surface = DaylightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = DaylightSurfaceHigh,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = DaylightSurfaceHigh,
    surfaceContainerHigh = Color(0xFFE2E8F0),
    surfaceContainerHighest = Color(0xFFCBD5E1),
    outline = DaylightBorder,
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val MayaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun MayaStudioTheme(
    themeMode: StudioThemeMode = StudioThemeMode.OBSIDIAN_CYAN,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        StudioThemeMode.OBSIDIAN_CYAN -> ObsidianColorScheme
        StudioThemeMode.GRAPHITE_VIOLET -> GraphiteColorScheme
        StudioThemeMode.DAYLIGHT_STUDIO -> DaylightColorScheme
    }
    val extendedColors = when (themeMode) {
        StudioThemeMode.OBSIDIAN_CYAN -> StudioExtendedColors(
            border = ObsidianBorder,
            borderSubtle = ObsidianBorderSubtle,
            success = StatusSuccess,
            successContainer = StatusSuccessContainer,
            warning = StatusWarning,
            warningContainer = StatusWarningContainer,
            codeBackground = Color(0xFF0A0E18),
            terminalBackground = Color(0xFF05070C),
            mutedText = TextMutedDark,
            isDark = true
        )
        StudioThemeMode.GRAPHITE_VIOLET -> StudioExtendedColors(
            border = GraphiteBorder,
            borderSubtle = Color(0xFF211B33),
            success = StatusSuccess,
            successContainer = StatusSuccessContainer,
            warning = StatusWarning,
            warningContainer = StatusWarningContainer,
            codeBackground = Color(0xFF0F0C18),
            terminalBackground = Color(0xFF08060D),
            mutedText = Color(0xFF837A9B),
            isDark = true
        )
        StudioThemeMode.DAYLIGHT_STUDIO -> StudioExtendedColors(
            border = DaylightBorder,
            borderSubtle = Color(0xFFE2E8F0),
            success = Color(0xFF059669),
            successContainer = Color(0xFFD1FAE5),
            warning = Color(0xFFD97706),
            warningContainer = Color(0xFFFEF3C7),
            codeBackground = Color(0xFF0F172A),
            terminalBackground = Color(0xFF0B1120),
            mutedText = Color(0xFF64748B),
            isDark = false
        )
    }

    CompositionLocalProvider(LocalStudioColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = MayaShapes,
            content = content
        )
    }
}
