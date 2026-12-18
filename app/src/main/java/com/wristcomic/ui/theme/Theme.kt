package com.wristcomic.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.wristcomic.data.AccentTheme

/**
 * Nordic Night OLED palette crafted for circular Wear OS screens:
 * true black rim, subtle top-lit midnight glass surfaces, configurable calm accent.
 */
object WristColors {
    val Background = Color(0xFF000000)
    var AmbientGlow by mutableStateOf(Color(0xFF10192D))
        private set
    val Surface = Color(0xFF121620)
    val SurfaceHigh = Color(0xFF1C2231)
    val CardBorder = Color(0x20DCE8FF)
    val CardBorderSubtle = Color(0x12DCE8FF)
    val Outline = Color(0xFF2B3447)

    // Switchable calm accent
    var Accent by mutableStateOf(Color(0xFF82B1FF))
        private set
    var AccentDeep by mutableStateOf(Color(0xFF4F86F7))
        private set
    var AccentTint by mutableStateOf(Color(0xFF16243F))
        private set
    var AccentSoft by mutableStateOf(Color(0xFFBCD4FF))
        private set

    // Semantic tints
    val Mint = Color(0xFF5EEAD4)
    val MintTint = Color(0xFF0F2A28)
    val Coral = Color(0xFFFB7185)
    val CoralTint = Color(0xFF2D141C)

    // Reader surface presets
    val ReaderOled = Color(0xFF000000)
    val ReaderSoftGray = Color(0xFF1B1E24)

    // Typography & overlays
    val Text = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFFA6B4C8)
    val TextMuted = Color(0xFF6B7A90)
    val Scrim = Color(0xF204060A)
    val HudSurface = Color(0xE810141F)
    val Ink = Color(0xFF070D1A)

    fun applyAccent(theme: AccentTheme) {
        when (theme) {
            AccentTheme.GLACIER -> {
                AmbientGlow = Color(0xFF10192D)
                Accent = Color(0xFF82B1FF)
                AccentDeep = Color(0xFF4F86F7)
                AccentTint = Color(0xFF16243F)
                AccentSoft = Color(0xFFBCD4FF)
            }
            AccentTheme.MINT -> {
                AmbientGlow = Color(0xFF0D2020)
                Accent = Color(0xFF5EEAD4)
                AccentDeep = Color(0xFF2DD4BF)
                AccentTint = Color(0xFF102A28)
                AccentSoft = Color(0xFFA7F3E8)
            }
            AccentTheme.WARM_WHITE -> {
                AmbientGlow = Color(0xFF1C1A17)
                Accent = Color(0xFFE7DFD3)
                AccentDeep = Color(0xFFCBBFAD)
                AccentTint = Color(0xFF252320)
                AccentSoft = Color(0xFFF5EFE6)
            }
        }
    }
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
        fontSize = 11.5.sp,
        lineHeight = 15.sp
    )
    val Caption = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 10.sp,
        lineHeight = 14.sp
    )
    val Overline = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 9.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.25.sp
    )
    val Mono = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 9.5.sp,
        lineHeight = 14.sp
    )
}

@Composable
fun WristComicTheme(
    accentTheme: AccentTheme = AccentTheme.GLACIER,
    content: @Composable () -> Unit
) {
    WristColors.applyAccent(accentTheme)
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
