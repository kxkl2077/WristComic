package com.wristcomic.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Black OLED canvas, graphite surfaces and a single warm action color. */
object WristColors {
    val Background = Color(0xFF050505)
    val Surface = Color(0xFF18181C)
    val SurfaceHigh = Color(0xFF27272D)
    val Outline = Color(0xFF34343C)
    val Amber = Color(0xFFFF9159)
    val Sky = Color(0xFFA7BFFF)
    val Coral = Color(0xFFFF817E)
    val Mint = Color(0xFFA8D8B9)
    val Text = Color(0xFFF5F5F7)
    val TextMuted = Color(0xFF92929C)
    val Scrim = Color(0xE6050505)
    val Paper = Color(0xFFF0E9DE)
    val Ink = Color(0xFF191919)
}

object WristType {
    val Hero = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 24.sp, lineHeight = 29.sp, letterSpacing = (-0.8).sp)
    val Title = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = (-0.3).sp)
    val Body = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 17.sp)
    val Label = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp, lineHeight = 16.sp)
    val Caption = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 10.sp, lineHeight = 14.sp)
    val Overline = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium,
        fontSize = 9.sp, lineHeight = 13.sp, letterSpacing = 0.5.sp)
    val Mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 9.sp, lineHeight = 13.sp)
}

@Composable
fun WristComicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = WristColors.Amber, onPrimary = WristColors.Ink,
            primaryContainer = Color(0xFF58331F), onPrimaryContainer = Color(0xFFFFDBCA),
            secondary = WristColors.Sky, onSecondary = WristColors.Ink,
            secondaryContainer = WristColors.SurfaceHigh, onSecondaryContainer = WristColors.Text,
            background = WristColors.Background, onBackground = WristColors.Text,
            surface = WristColors.Surface, onSurface = WristColors.Text,
            surfaceVariant = WristColors.SurfaceHigh, onSurfaceVariant = WristColors.TextMuted,
            outline = WristColors.Outline, error = WristColors.Coral
        ),
        typography = Typography(
            headlineSmall = WristType.Hero, titleMedium = WristType.Title,
            bodyMedium = WristType.Body, bodySmall = WristType.Caption,
            labelLarge = WristType.Label, labelSmall = WristType.Overline
        ),
        content = content
    )
}
