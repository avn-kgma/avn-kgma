package com.kgma.avn.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AvnPurple = Color(0xFF6B3FA0)
private val AvnPurpleSecondary = Color(0xFF8B5CF6)
private val AvnBg = Color(0xFFF6F4FB)

private val AvnLightColorScheme = lightColorScheme(
    primary = AvnPurple,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF2E1065),
    secondary = AvnPurpleSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3E8FF),
    background = AvnBg,
    surface = Color.White
)

private val AvnDarkColorScheme = darkColorScheme(
    primary = Color(0xFFA78BFA),
    onPrimary = Color(0xFF1E1035),
    primaryContainer = Color(0xFF3B2866),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = Color(0xFF8B5CF6),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2E224A),
    background = Color(0xFF111018),
    surface = Color(0xFF1C1A27),
    onBackground = Color(0xFFF1F5F9),
    onSurface = Color(0xFFF1F5F9)
)

@Composable
fun AvnKgmaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) AvnDarkColorScheme else AvnLightColorScheme,
        content = content
    )
}
