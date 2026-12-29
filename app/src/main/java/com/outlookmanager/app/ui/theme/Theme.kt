package com.outlookmanager.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val OutlookBlue = Color(0xFF0F6CBD)
val TextPrimary = Color(0xFF1B1F23)
val TextSecondary = Color(0xFF5F6368)
val DividerColor = Color(0xFFE8EAED)
val RowDividerColor = Color(0xFFEDEFF1)
val InputBackground = Color(0xFFF8F9FA)

val GreenFg = Color(0xFF0B7A3E)
val GreenBg = Color(0xFFE6F4EA)
val GrayFg = Color(0xFF5F6368)
val GrayBg = Color(0xFFF1F3F4)
val AmberFg = Color(0xFF9A5B00)
val AmberBg = Color(0xFFFEF3D9)
val RedFg = Color(0xFFB3261E)
val RedBg = Color(0xFFFCE8E6)

private val LightColors = lightColorScheme(
    primary = OutlookBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5F0FA),
    onPrimaryContainer = Color(0xFF0B4F8A),
    secondary = OutlookBlue,
    onSecondary = Color.White,
    background = Color.White,
    onBackground = TextPrimary,
    surface = Color.White,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    outline = Color(0xFFDADCE0),
    surfaceVariant = GrayBg,
    error = RedFg
)

@Composable
fun OutlookManagerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightColors, content = content)
}