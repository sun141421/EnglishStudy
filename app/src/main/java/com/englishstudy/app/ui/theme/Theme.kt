package com.englishstudy.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF4F6DF5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE2FF),
    onPrimaryContainer = Color(0xFF16216B),
    secondary = Color(0xFF2EB67D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC8F0DE),
    onSecondaryContainer = Color(0xFF0B3D2A),
    tertiary = Color(0xFFF59E0B),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE8BF),
    onTertiaryContainer = Color(0xFF4A2E00),
    error = Color(0xFFE5484D),
    background = Color(0xFFF7F8FC),
    onBackground = Color(0xFF1A1C22),
    surface = Color.White,
    onSurface = Color(0xFF1A1C22),
    surfaceVariant = Color(0xFFEDEFF7),
    onSurfaceVariant = Color(0xFF44474F)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFAEB8FF),
    onPrimary = Color(0xFF1B2580),
    secondary = Color(0xFF7EDCB5),
    onSecondary = Color(0xFF00402A),
    tertiary = Color(0xFFFFC54D),
    onTertiary = Color(0xFF4A2E00)
)

@Composable
fun EnglishStudyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
