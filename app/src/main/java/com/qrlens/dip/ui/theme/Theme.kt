package com.qrlens.dip.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.qrlens.dip.settings.AccentColorOption
import com.qrlens.dip.settings.AppFontStyleOption
import com.qrlens.dip.settings.TextScaleOption
import com.qrlens.dip.settings.ThemeModeOption

val QRLensShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private fun buildDarkColorScheme(
    accent: AccentColorOption,
    highContrast: Boolean
): ColorScheme {
    val primaryColor = Color(accent.primaryArgb)
    val onPrimaryColor = Color(accent.onPrimaryArgb)
    val bg = if (highContrast) Color.Black else CharcoalBlack
    val card = if (highContrast) Color(0xFF101010) else GraphiteDark
    val elevated = if (highContrast) Color(0xFF1D1D1D) else SurfaceGrayDark
    val border = if (highContrast) Color(0xFFB5B5B5) else SurfaceGrayDark
    val secondaryInk = if (highContrast) Color(0xFFE6E6E6) else SoftGray

    return darkColorScheme(
        primary = primaryColor,
        onPrimary = onPrimaryColor,
        primaryContainer = elevated,
        onPrimaryContainer = primaryColor,
        secondary = PureWhite,
        onSecondary = CharcoalBlack,
        secondaryContainer = card,
        onSecondaryContainer = PureWhite,
        tertiary = primaryColor,
        onTertiary = onPrimaryColor,
        background = bg,
        onBackground = PureWhite,
        surface = bg,
        onSurface = PureWhite,
        surfaceVariant = elevated,
        onSurfaceVariant = secondaryInk,
        surfaceContainerLowest = bg,
        surfaceContainerLow = card,
        surfaceContainer = card,
        surfaceContainerHigh = elevated,
        surfaceContainerHighest = MutedCharcoal,
        outline = border,
        outlineVariant = card,
        error = DangerInk,
        onError = CharcoalBlack,
        errorContainer = DangerDarkBg,
        onErrorContainer = DangerInk
    )
}

private fun buildLightColorScheme(
    accent: AccentColorOption,
    highContrast: Boolean
): ColorScheme {
    val primaryColor = Color(accent.lightPrimaryArgb)
    val onPrimaryColor = if (accent == AccentColorOption.ELECTRIC_YELLOW || accent == AccentColorOption.AMBER_GOLD) {
        CharcoalBlack
    } else {
        PureWhite
    }
    val bg = PureWhite
    val card = if (highContrast) Color(0xFFECECEC) else LightGraphite
    val elevated = if (highContrast) Color(0xFFE0E0E0) else LightSurface
    val border = if (highContrast) Color(0xFF2B2B2B) else LightOutline
    val secondaryInk = if (highContrast) Color(0xFF1E1E1E) else LightSecondaryText
    val onBg = if (highContrast) Color.Black else CharcoalBlack

    return lightColorScheme(
        primary = primaryColor,
        onPrimary = onPrimaryColor,
        primaryContainer = CharcoalBlack,
        onPrimaryContainer = Color(accent.primaryArgb),
        secondary = onBg,
        onSecondary = PureWhite,
        secondaryContainer = card,
        onSecondaryContainer = onBg,
        tertiary = primaryColor,
        onTertiary = onPrimaryColor,
        background = bg,
        onBackground = onBg,
        surface = bg,
        onSurface = onBg,
        surfaceVariant = elevated,
        onSurfaceVariant = secondaryInk,
        surfaceContainerLowest = bg,
        surfaceContainerLow = card,
        surfaceContainer = card,
        surfaceContainerHigh = elevated,
        surfaceContainerHighest = LightOutline,
        outline = border,
        outlineVariant = elevated,
        error = DangerLightInk,
        onError = PureWhite,
        errorContainer = DangerLightBg,
        onErrorContainer = DangerLightInk
    )
}

@Composable
fun isEffectiveDarkTheme(themeMode: ThemeModeOption): Boolean = when (themeMode) {
    ThemeModeOption.DARK -> true
    ThemeModeOption.LIGHT -> false
    ThemeModeOption.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun QRLensTheme(
    themeMode: ThemeModeOption = ThemeModeOption.DARK,
    textScale: TextScaleOption = TextScaleOption.DEFAULT,
    accentColor: AccentColorOption = AccentColorOption.ELECTRIC_YELLOW,
    fontStyle: AppFontStyleOption = AppFontStyleOption.SYSTEM_SANS,
    highContrastMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = isEffectiveDarkTheme(themeMode)
    val colorScheme = if (isDark) {
        buildDarkColorScheme(accentColor, highContrastMode)
    } else {
        buildLightColorScheme(accentColor, highContrastMode)
    }
    val typography = typographyFor(fontStyle)
    val baseDensity = LocalDensity.current
    val scaledDensity = Density(
        density = baseDensity.density,
        fontScale = baseDensity.fontScale * textScale.multiplier
    )

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = QRLensShapes,
            content = content
        )
    }
}
