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
import com.example.model.AccentPalette
import com.example.model.FontChoice
import com.example.model.ThemeMode

private val LauncherShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun VeilLauncherTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentPalette: AccentPalette = AccentPalette.ELECTRIC_CYAN,
    fontChoice: FontChoice = FontChoice.PLUS_JAKARTA_SANS,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val primary = Color(accentPalette.primaryHex)
    val secondary = Color(accentPalette.secondaryHex)
    val tertiary = Color(accentPalette.tertiaryHex)

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF06101D),
            primaryContainer = primary.copy(alpha = 0.22f),
            onPrimaryContainer = primary,
            secondary = secondary,
            onSecondary = Color(0xFF06101D),
            secondaryContainer = ObsidianSurfaceVariant,
            onSecondaryContainer = Color(0xFFE2E8F0),
            tertiary = tertiary,
            background = ObsidianBg,
            onBackground = Color(0xFFF8FAFC),
            surface = ObsidianSurface,
            onSurface = Color(0xFFF1F5F9),
            surfaceVariant = ObsidianSurfaceVariant,
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = ObsidianOutline,
            error = DangerRed
        )
    } else {
        lightColorScheme(
            primary = Color(accentPalette.secondaryHex),
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.18f),
            onPrimaryContainer = Color(0xFF0F172A),
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = AlabasterSurfaceVariant,
            onSecondaryContainer = Color(0xFF1E293B),
            tertiary = tertiary,
            background = AlabasterBg,
            onBackground = Color(0xFF0F172A),
            surface = AlabasterSurface,
            onSurface = Color(0xFF0F172A),
            surfaceVariant = AlabasterSurfaceVariant,
            onSurfaceVariant = Color(0xFF475569),
            outline = AlabasterOutline,
            error = DangerRed
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildLauncherTypography(fontChoice),
        shapes = LauncherShapes,
        content = content
    )
}
