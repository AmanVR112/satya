package com.amanvr112.satya.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val light = lightColorScheme(
    primary = Color(0xFF006B45), onPrimary = Color.White,
    primaryContainer = Color(0xFFE6F6EE), onPrimaryContainer = Color(0xFF006B45),
    background = Color(0xFFF7F8F5), surface = Color.White,
    onBackground = Color(0xFF10263D), onSurface = Color(0xFF10263D),
    onSurfaceVariant = Color(0xFF536579), outlineVariant = Color(0xFFE2E8EC)
)
private val dark = darkColorScheme(
    primary = Color(0xFF45D6A0), onPrimary = Color(0xFF071923),
    primaryContainer = Color(0xFF16313B), onPrimaryContainer = Color(0xFF45D6A0),
    background = Color(0xFF071923), surface = Color(0xFF102630),
    onBackground = Color(0xFFF3F6F8), onSurface = Color(0xFFF3F6F8),
    onSurfaceVariant = Color(0xFFB8C7CE), outlineVariant = Color(0xFF29434D)
)

@Composable
fun SatyaTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) dark else light, typography = Typography, content = content)
}
