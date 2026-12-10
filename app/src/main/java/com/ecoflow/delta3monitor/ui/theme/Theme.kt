package com.ecoflow.delta3monitor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object DeltaColors {
    val DeepPurpleBg = Color(0xFF140D24)
    val CardIndigo = Color(0xFF22173B)
    val CardIndigoElevated = Color(0xFF2B1E4A)
    val AccentGold = Color(0xFFFFD600)
    val AccentAmber = Color(0xFFFFC107)
    val TextWhite = Color(0xFFFFFFFF)
    val TextLavender = Color(0xFFD1C4E9)
    val SuccessGreen = Color(0xFF4ADE80)
    val AlertRed = Color(0xFFFF5252)
    val DividerPurple = Color(0xFF3A2B5E)
}

private val DarkScheme = darkColorScheme(
    primary = DeltaColors.AccentGold,
    onPrimary = DeltaColors.DeepPurpleBg,
    secondary = DeltaColors.AccentAmber,
    onSecondary = DeltaColors.DeepPurpleBg,
    background = DeltaColors.DeepPurpleBg,
    onBackground = DeltaColors.TextWhite,
    surface = DeltaColors.CardIndigo,
    onSurface = DeltaColors.TextWhite,
    surfaceVariant = DeltaColors.CardIndigoElevated,
    onSurfaceVariant = DeltaColors.TextLavender
)

@Composable
fun Delta3Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        content = content
    )
}
