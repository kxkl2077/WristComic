package com.wristcomic.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Glacier Midnight OLED palette tuned for round Wear OS screens:
 * pure black canvas, cool midnight slate cards, soft glacier blue accent.
 */
object WristColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF13161F)
    val SurfaceHigh = Color(0xFF1D2230)
    val CardBorder = Color(0x1BD6E4FF)
    val Outline = Color(0xFF2A3142)

    // Primary calm accent: Glacier Periwinkle Blue
    val Accent = Color(0xFF8AB4FF)
    val AccentDeep = Color(0xFF5D8BF4)
    val AccentTint = Color(0xFF192742)
    val AccentSoft = Color(0xFFB6D0FF)

    // Semantic tints
    val Mint = Color(0xFF6EE7B7)
    val MintTint = Color(0xFF112A23)
    val Coral = Color(0xFFFB7185)
    val CoralTint = Color(0xFF2E151D)

    // Typography & overlays
    val Text = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFFA3B1C6)
    val TextMuted = Color(0xFF6B788E)
    val Scrim = Color(0xF005070C)
    val HudSurface = Color(0xE611151F)
    val Ink = Color(0xFF0A101D)
}

object WristType {
    val Hero = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.2).sp
    )
    val Title = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.1).sp
    )
    val Body = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 17.sp
    )
    val Label = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
    val Caption = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 10.5.sp,
        lineHeight = 14.sp
    )
    val Overline = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 9.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.3.sp
    )
    val Mono = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 9.5.sp,
        lineHeight = 14.sp
    )
}

@Composable
fun WristComicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = WristColors.Accent,
            onPrimary = WristColors.Ink,
            primaryContainer = WristColors.AccentTint,
            onPrimaryContainer = WristColors.AccentSoft,
            secondary = WristColors.Mint,
            onSecondary = WristColors.Ink,
            secondaryContainer = WristColors.SurfaceHigh,
            onSecondaryContainer = WristColors.Text,
            background = WristColors.Background,
            onBackground = WristColors.Text,
            surface = WristColors.Surface,
            onSurface = WristColors.Text,
            surfaceVariant = WristColors.SurfaceHigh,
            onSurfaceVariant = WristColors.TextMuted,
            outline = WristColors.Outline,
            error = WristColors.Coral
        ),
        typography = Typography(
            headlineSmall = WristType.Hero,
            titleMedium = WristType.Title,
            bodyMedium = WristType.Body,
            bodySmall = WristType.Caption,
            labelLarge = WristType.Label,
            labelSmall = WristType.Overline
        ),
        content = content
    )
}
