package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.printer.AppUiStyle

val LocalAppUiStyle = staticCompositionLocalOf { AppUiStyle.SUMS_LABS }

private val SumsLabsColorScheme = darkColorScheme(
    primary = SumsElectricCyan,
    onPrimary = SumsObsidian,
    primaryContainer = SumsIndigoContainer,
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = EmeraldConnected,
    onSecondary = SumsObsidian,
    secondaryContainer = EmeraldContainerDark,
    onSecondaryContainer = EmeraldContainerLight,
    tertiary = SumsIndigo,
    onTertiary = Color.White,
    background = SumsObsidian,
    onBackground = Slate100,
    surface = SumsNodeSurface,
    onSurface = Slate100,
    surfaceVariant = SumsCardSurface,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = SumsEdgeBorder,
    error = RoseError,
    errorContainer = RoseContainerDark
)

private val ExpressLightColorScheme = lightColorScheme(
    primary = ExpressOrange,
    onPrimary = Color.White,
    primaryContainer = ExpressOrangeContainerLight,
    onPrimaryContainer = Color(0xFF5A1B04),
    secondary = EmeraldConnected,
    onSecondary = Color.White,
    secondaryContainer = EmeraldContainerLight,
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = AmberWarning,
    onTertiary = NavySlate950,
    background = Slate50,
    onBackground = NavySlate900,
    surface = Color.White,
    onSurface = NavySlate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate500,
    outline = Slate200,
    error = RoseError,
    errorContainer = RoseContainerLight
)

private val ExpressDarkColorScheme = darkColorScheme(
    primary = ExpressOrangeBright,
    onPrimary = Color(0xFF280900),
    primaryContainer = ExpressOrangeContainerDark,
    onPrimaryContainer = ExpressOrangeContainerLight,
    secondary = EmeraldConnected,
    onSecondary = NavySlate950,
    secondaryContainer = EmeraldContainerDark,
    onSecondaryContainer = EmeraldContainerLight,
    tertiary = AmberWarning,
    onTertiary = NavySlate950,
    background = NavySlate950,
    onBackground = Slate100,
    surface = ExpressSurfaceDark,
    onSurface = Slate100,
    surfaceVariant = ExpressCardDark,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Slate700,
    error = RoseError,
    errorContainer = RoseContainerDark
)

private val GlassLightColorScheme = lightColorScheme(
    primary = CyanPrimary,
    onPrimary = Color.White,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = NavySlate900,
    secondary = EmeraldConnected,
    onSecondary = Color.White,
    secondaryContainer = EmeraldContainerLight,
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = AmberWarning,
    onTertiary = NavySlate950,
    background = GlassBgLight,
    onBackground = NavySlate900,
    surface = Color.White,
    onSurface = NavySlate900,
    surfaceVariant = GlassCardLight,
    onSurfaceVariant = Slate500,
    outline = Color(0xFFBFDBFE),
    error = RoseError,
    errorContainer = RoseContainerLight
)

private val GlassDarkColorScheme = darkColorScheme(
    primary = CyanBright,
    onPrimary = NavySlate950,
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = EmeraldConnected,
    onSecondary = NavySlate950,
    secondaryContainer = EmeraldContainerDark,
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = AmberWarning,
    onTertiary = NavySlate950,
    background = NavySlate950,
    onBackground = Slate100,
    surface = NavySlate900,
    onSurface = Slate100,
    surfaceVariant = NavySlate800,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Slate700,
    error = RoseError,
    errorContainer = RoseContainerDark
)

private val MonoLightColorScheme = lightColorScheme(
    primary = MonoInk,
    onPrimary = Color.White,
    primaryContainer = MonoPaperAlt,
    onPrimaryContainer = MonoInk,
    secondary = EmeraldConnected,
    onSecondary = Color.White,
    secondaryContainer = EmeraldContainerLight,
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = AmberWarning,
    onTertiary = MonoInk,
    background = MonoPaper,
    onBackground = MonoInk,
    surface = Color.White,
    onSurface = MonoInk,
    surfaceVariant = MonoPaperAlt,
    onSurfaceVariant = MonoInkMuted,
    outline = MonoBorder,
    error = RoseError,
    errorContainer = RoseContainerLight
)

private val MonoDarkColorScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = MonoInk,
    primaryContainer = Color(0xFF27272A),
    onPrimaryContainer = Color.White,
    secondary = EmeraldConnected,
    onSecondary = MonoInk,
    secondaryContainer = EmeraldContainerDark,
    onSecondaryContainer = EmeraldContainerLight,
    tertiary = AmberWarning,
    onTertiary = MonoInk,
    background = Color(0xFF0A0A0B),
    onBackground = Color(0xFFFAFAFA),
    surface = Color(0xFF141416),
    onSurface = Color(0xFFFAFAFA),
    surfaceVariant = Color(0xFF1E1E22),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF3F3F46),
    error = RoseError,
    errorContainer = RoseContainerDark
)

fun colorSchemeForStyle(style: AppUiStyle, darkTheme: Boolean) = when (style) {
    AppUiStyle.SUMS_LABS -> SumsLabsColorScheme
    AppUiStyle.EXPRESS -> if (darkTheme) ExpressDarkColorScheme else ExpressLightColorScheme
    AppUiStyle.GLASS -> if (darkTheme) GlassDarkColorScheme else GlassLightColorScheme
    AppUiStyle.MONO -> if (darkTheme) MonoDarkColorScheme else MonoLightColorScheme
}

fun shapesForStyle(style: AppUiStyle) = when (style) {
    AppUiStyle.SUMS_LABS -> Shapes(
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(14.dp),
        large = RoundedCornerShape(20.dp)
    )
    AppUiStyle.EXPRESS -> Shapes(
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(22.dp)
    )
    AppUiStyle.GLASS -> Shapes(
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(26.dp)
    )
    AppUiStyle.MONO -> Shapes(
        small = RoundedCornerShape(6.dp),
        medium = RoundedCornerShape(10.dp),
        large = RoundedCornerShape(14.dp)
    )
}

@Composable
fun InNhanUsbTheme(
    uiStyle: AppUiStyle = AppUiStyle.SUMS_LABS,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = colorSchemeForStyle(uiStyle, darkTheme)
    val shapes = shapesForStyle(uiStyle)

    CompositionLocalProvider(LocalAppUiStyle provides uiStyle) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = shapes,
            content = content
        )
    }
}
