package de.sudokufriends.android.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7EA9FF),
    onPrimary = Color(0xFF08204B),
    primaryContainer = Color(0xFF21417C),
    onPrimaryContainer = Color(0xFFD8E5FF),
    secondary = Color(0xFF65D9B8),
    onSecondary = Color(0xFF053B2E),
    secondaryContainer = Color(0xFF145447),
    onSecondaryContainer = Color(0xFFC1F5E6),
    tertiary = Color(0xFFFFC078),
    onTertiary = Color(0xFF4A2A00),
    background = Color(0xFF0C1324),
    onBackground = Color(0xFFE7EDFA),
    surface = Color(0xFF141E35),
    onSurface = Color(0xFFE7EDFA),
    surfaceVariant = Color(0xFF1E2A44),
    onSurfaceVariant = Color(0xFFB3C0D9),
    outline = Color(0xFF40506E),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF3B0000),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2D62C8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8E5FF),
    onPrimaryContainer = Color(0xFF0B357A),
    secondary = Color(0xFF12826B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC2F1E4),
    onSecondaryContainer = Color(0xFF04372C),
    tertiary = Color(0xFFB66200),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF4F7FD),
    onBackground = Color(0xFF151B2B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF151B2B),
    surfaceVariant = Color(0xFFE7ECF7),
    onSurfaceVariant = Color(0xFF4A5670),
    outline = Color(0xFFA8B4CC),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
)

private val AppTypography = Typography()

@Composable
fun SudokuTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
