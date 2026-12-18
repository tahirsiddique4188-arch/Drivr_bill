package com.drivebill.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ClayCanvas = Color(0xFFF3F6FC)
val ClaySurface = Color(0xFFFFFFFF)
val ClaySurfaceSoft = Color(0xFFF8FAFE)
val ClayInk = Color(0xFF1E293B)
val ClayMuted = Color(0xFF64748B)
val ClayBorderLight = Color(0xFFE2E8F0)

// Multi-Color 3D Clay Palette
val ClayCyanLight = Color(0xFF67D5FA)
val ClayCyanDark = Color(0xFF0EA5E9)

val ClayPeachLight = Color(0xFFFDBA74)
val ClayPeachDark = Color(0xFFF97316)

val ClayMintLight = Color(0xFF6EE7B7)
val ClayMintDark = Color(0xFF10B981)

val ClayLavenderLight = Color(0xFFD8B4FE)
val ClayLavenderDark = Color(0xFF8B5CF6)

val ClayIndigoLight = Color(0xFF818CF8)
val ClayIndigoDark = Color(0xFF4F46E5)

val ClayRoseLight = Color(0xFFFDA4AF)
val ClayRoseDark = Color(0xFFE11D48)

val ClayYellowLight = Color(0xFFFDE68A)
val ClayYellowDark = Color(0xFFF59E0B)

private val DriveBillClayScheme = lightColorScheme(
    primary = ClayCyanDark,
    secondary = ClayIndigoDark,
    tertiary = ClayMintDark,
    background = ClayCanvas,
    surface = ClaySurface,
    surfaceVariant = ClaySurfaceSoft,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = ClayInk,
    onSurface = ClayInk,
    onSurfaceVariant = ClayMuted,
    outline = ClayBorderLight,
    error = ClayRoseDark
)

@Composable
fun DriveBillClayTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DriveBillClayScheme,
        content = content
    )
}
