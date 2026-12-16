package com.astradeck.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

val DeckShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun AstraTheme(
    theme: DeckTheme = DeckTheme.ASTRA,
    iconStyle: DeckIconStyle = DeckIconStyle.LINE,
    brand: DeckBrand = DeckBrand.NONE,
    paletteOverride: DeckPalette? = null,
    styleOverride: DeckStyle? = null,
    content: @Composable () -> Unit,
) {
    val palette = paletteOverride ?: theme.palette
    val style = styleOverride ?: theme.style
    val colorScheme = darkColorScheme(
        primary = palette.accent,
        onPrimary = palette.onAccent,
        primaryContainer = palette.accentDeep,
        onPrimaryContainer = palette.textPrimary,
        secondary = palette.secondary,
        onSecondary = palette.onAccent,
        secondaryContainer = palette.surface2,
        onSecondaryContainer = palette.textPrimary,
        tertiary = palette.success,
        onTertiary = palette.onAccent,
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.raised,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surface1,
        onSurfaceVariant = palette.textSecondary,
        surfaceTint = palette.accent,
        outline = palette.strokeStrong,
        outlineVariant = palette.strokeSubtle,
        error = palette.danger,
        onError = palette.onAccent,
    )

    CompositionLocalProvider(
        LocalDeckPalette provides palette,
        LocalDeckStyle provides style,
        LocalDeckIconStyle provides iconStyle,
        LocalDeckBrand provides brand,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DeckTypography,
            shapes = DeckShapes,
            content = content,
        )
    }
}
