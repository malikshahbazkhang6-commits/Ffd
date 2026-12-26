package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalLucidPalette = staticCompositionLocalOf { LiquidCyanPalette }

private val AudioFlowShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

object LucidTheme {
    val palette: LucidPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalLucidPalette.current
}

@Composable
fun AudioFlowTheme(
    themeId: LucidThemeId = LucidThemeId.LIQUID_CYAN,
    content: @Composable () -> Unit,
) {
    val palette = paletteFor(themeId)
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accentPrimary,
            onPrimary = Color(0xFF04101D),
            secondary = palette.accentSecondary,
            onSecondary = Color(0xFF0B0418),
            tertiary = palette.accentTertiary,
            background = palette.backgroundDeep,
            onBackground = palette.textPrimary,
            surface = palette.backgroundMid,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.glassFillTop,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.glassBorderMid,
            error = palette.statusAlert,
        )
    } else {
        lightColorScheme(
            primary = palette.accentPrimary,
            onPrimary = Color.White,
            secondary = palette.accentSecondary,
            onSecondary = Color.White,
            tertiary = palette.accentTertiary,
            background = palette.backgroundDeep,
            onBackground = palette.textPrimary,
            surface = palette.backgroundMid,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.glassFillTop,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.glassBorderMid,
            error = palette.statusAlert,
        )
    }

    CompositionLocalProvider(LocalLucidPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AudioFlowTypography,
            shapes = AudioFlowShapes,
            content = content,
        )
    }
}
