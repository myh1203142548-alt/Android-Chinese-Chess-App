package com.xiangqi.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object XiangqiColors {
    val RosewoodDark = Color(0xFF2B1911)
    val RosewoodMid = Color(0xFF3E2419)
    val RosewoodLight = Color(0xFF563426)
    val BoardWood = Color(0xFFE9C893)
    val BoardWoodDark = Color(0xFFD8AF72)
    val BoardFrame = Color(0xFF6B3D24)
    val BoardLine = Color(0xFF472B1A)
    val Parchment = Color(0xFFF7EAD2)
    val ParchmentWarm = Color(0xFFEDD6B3)
    val VermilionRed = Color(0xFFB91C1C)
    val CrimsonBright = Color(0xFFDC2626)
    val LacquerInk = Color(0xFF1A1A1A)
    val AntiqueGold = Color(0xFFD97706)
    val GoldBright = Color(0xFFF59E0B)
    val JadeHint = Color(0xFF15803D)
    val MutedCream = Color(0xFFD9C3A5)
}

private val XiangqiColorScheme = darkColorScheme(
    primary = XiangqiColors.AntiqueGold,
    onPrimary = Color.White,
    secondary = XiangqiColors.VermilionRed,
    onSecondary = Color.White,
    background = XiangqiColors.RosewoodDark,
    onBackground = XiangqiColors.Parchment,
    surface = XiangqiColors.RosewoodMid,
    onSurface = XiangqiColors.Parchment,
    surfaceVariant = XiangqiColors.RosewoodLight,
    onSurfaceVariant = XiangqiColors.MutedCream
)

@Composable
fun XiangqiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = XiangqiColorScheme,
        content = content
    )
}
