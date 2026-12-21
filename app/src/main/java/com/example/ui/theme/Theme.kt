package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FlashbookLightColorScheme = lightColorScheme(
    primary = SlateNavy,
    onPrimary = PureWhite,
    primaryContainer = SlateNavyContainer,
    onPrimaryContainer = OnSlateNavyContainer,
    secondary = SaffronAmber,
    onSecondary = PureWhite,
    secondaryContainer = SaffronAmberContainer,
    onSecondaryContainer = OnSaffronAmberContainer,
    tertiary = EmeraldTeal,
    onTertiary = PureWhite,
    tertiaryContainer = EmeraldTealContainer,
    onTertiaryContainer = OnEmeraldTealContainer,
    background = WarmIvory,
    onBackground = InkPrimary,
    surface = PureWhite,
    onSurface = InkPrimary,
    surfaceVariant = IvoryVariant,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = Color(0xFFFCF9F5),
    surfaceContainer = IvoryVariant,
    surfaceContainerHigh = Color(0xFFEBE4D9),
    outline = WarmOutlineStrong,
    outlineVariant = WarmOutline,
    error = StatusCrimson,
    onError = PureWhite,
    errorContainer = StatusCrimsonContainer,
    onErrorContainer = Color(0xFF55110A),
)

private val FlashbookDarkColorScheme = darkColorScheme(
    primary = Color(0xFF9FB3C8),
    onPrimary = Color(0xFF0A1D30),
    primaryContainer = SlateNavyLight,
    onPrimaryContainer = Color(0xFFE6EEF6),
    secondary = Color(0xFFF39C4A),
    onSecondary = Color(0xFF3E1C00),
    secondaryContainer = Color(0xFF5C2D05),
    onSecondaryContainer = Color(0xFFFFE4C9),
    tertiary = EmeraldTealLight,
    onTertiary = Color(0xFF042F2C),
    tertiaryContainer = Color(0xFF0D4E48),
    onTertiaryContainer = Color(0xFFCCF2EC),
    background = NightCanvas,
    onBackground = NightInk,
    surface = NightSurface,
    onSurface = NightInk,
    surfaceVariant = NightSurfaceHigh,
    onSurfaceVariant = NightInkMuted,
    surfaceContainerLowest = NightCanvas,
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightSurfaceHigh,
    surfaceContainerHigh = Color(0xFF233B52),
    outline = Color(0xFF435D77),
    outlineVariant = NightOutline,
    error = Color(0xFFF97066),
    onError = Color(0xFF4A0A06),
    errorContainer = Color(0xFF5B1B16),
    onErrorContainer = Color(0xFFFEE4E2),
)

val FlashbookShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FlashbookTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) FlashbookDarkColorScheme else FlashbookLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FlashbookTypography,
        shapes = FlashbookShapes,
        content = content,
    )
}
