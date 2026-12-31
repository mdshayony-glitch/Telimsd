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

data class AlapExtendedColors(
    val bubbleOut: Color,
    val bubbleIn: Color,
    val isDark: Boolean,
    val subtleDivider: Color,
    val pillBackground: Color,
)

val LocalAlapColors = staticCompositionLocalOf {
    AlapExtendedColors(
        bubbleOut = ChatBubbleOutLight,
        bubbleIn = ChatBubbleInLight,
        isDark = false,
        subtleDivider = EmeraldOutlineLight,
        pillBackground = EmeraldPrimaryContainerLight,
    )
}

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = EmeraldPrimaryContainerLight,
    onPrimaryContainer = EmeraldOnPrimaryContainerLight,
    secondary = EmeraldSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDFF7F0),
    onSecondaryContainer = EmeraldOnPrimaryContainerLight,
    tertiary = BadgeGold,
    onTertiary = GoldTextDark,
    background = EmeraldBackgroundLight,
    onBackground = EmeraldTextPrimaryLight,
    surface = EmeraldSurfaceLight,
    onSurface = EmeraldTextPrimaryLight,
    surfaceVariant = EmeraldSurfaceVariantLight,
    onSurfaceVariant = EmeraldTextSecondaryLight,
    outline = EmeraldOutlineLight,
    outlineVariant = Color(0xFFE3ECEA),
    error = StatusDanger,
    onError = Color.White,
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = Color(0xFF00211B),
    primaryContainer = EmeraldPrimaryContainerDark,
    onPrimaryContainer = EmeraldOnPrimaryContainerDark,
    secondary = EmeraldSecondaryDark,
    onSecondary = Color(0xFF00211B),
    secondaryContainer = Color(0xFF143832),
    onSecondaryContainer = EmeraldOnPrimaryContainerDark,
    tertiary = BadgeOwnerGold,
    onTertiary = GoldTextDark,
    background = EmeraldBackgroundDark,
    onBackground = EmeraldTextPrimaryDark,
    surface = EmeraldSurfaceDark,
    onSurface = EmeraldTextPrimaryDark,
    surfaceVariant = EmeraldSurfaceVariantDark,
    onSurfaceVariant = EmeraldTextSecondaryDark,
    outline = EmeraldOutlineDark,
    outlineVariant = Color(0xFF1D2A32),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF3E0000),
)

private val AlapShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AlapTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) {
        AlapExtendedColors(
            bubbleOut = ChatBubbleOutDark,
            bubbleIn = ChatBubbleInDark,
            isDark = true,
            subtleDivider = Color(0xFF1E2B33),
            pillBackground = Color(0xFF143832),
        )
    } else {
        AlapExtendedColors(
            bubbleOut = ChatBubbleOutLight,
            bubbleIn = ChatBubbleInLight,
            isDark = false,
            subtleDivider = Color(0xFFE7EFEC),
            pillBackground = EmeraldPrimaryContainerLight,
        )
    }

    CompositionLocalProvider(LocalAlapColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = alapTypography(fontScale),
            shapes = AlapShapes,
            content = content,
        )
    }
}
