package com.wristcomic.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme as m3DarkColorScheme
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
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDarkColorScheme

/**
 * Miuix-powered HyperOS 3 Wearable visual tokens:
 * pure OLED black canvas, borderless neutral graphite cards (#1C1C1E / #2C2C2E),
 * flat high-contrast Xiaomi System Blue (#0D84FF), and legible watch-scale typography.
 */
object WristColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF1C1C1E)
    val SurfaceHigh = Color(0xFF2C2C2E)
    val Divider = Color(0xFF2C2C2E)
    val Outline = Color(0xFF3A3A3C)

    // Switchable flat HyperOS accent (default: HyperOS System Blue)
    var Accent by mutableStateOf(Color(0xFF0D84FF))
        private set
    var OnAccent by mutableStateOf(Color(0xFFFFFFFF))
        private set
    var AccentTint by mutableStateOf(Color(0xFF142942))
        private set
    var AccentSoft by mutableStateOf(Color(0xFF4DA3FF))
        private set

    // Standard HyperOS semantic colors
    val Mint = Color(0xFF30D158)
    val MintTint = Color(0xFF122B1A)
    val Coral = Color(0xFFFF453A)
    val CoralTint = Color(0xFF331514)

    // Reader canvas presets
    val ReaderOled = Color(0xFF000000)
    val ReaderSoftGray = Color(0xFF1C1C1E)

    // Crisp neutral typography hierarchy
    val Text = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB0B0B5)
    val TextMuted = Color(0xFF8E8E93)
    val Scrim = Color(0xEB000000)
    val HudSurface = Color(0xEB1C1C1E)
    val Ink = Color(0xFF000000)

    fun applyAccent(theme: AccentTheme) {
        when (theme) {
            AccentTheme.GLACIER -> {
                Accent = Color(0xFF0D84FF)
                OnAccent = Color(0xFFFFFFFF)
                AccentTint = Color(0xFF142942)
                AccentSoft = Color(0xFF4DA3FF)
            }
            AccentTheme.MINT -> {
                Accent = Color(0xFF30D158)
                OnAccent = Color(0xFF000000)
                AccentTint = Color(0xFF122B1A)
                AccentSoft = Color(0xFF5CE07D)
            }
            AccentTheme.WARM_WHITE -> {
                Accent = Color(0xFFFFFFFF)
                OnAccent = Color(0xFF000000)
                AccentTint = Color(0xFF2C2C2E)
                AccentSoft = Color(0xFFE5E5EA)
            }
        }
    }
}

object WristType {
    val Hero = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 23.sp,
        letterSpacing = (-0.2).sp
    )
    val Title = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 19.sp
    )
    val Body = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.sp,
        lineHeight = 18.sp
    )
    val Label = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 17.sp
    )
    val Caption = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 11.5.sp,
        lineHeight = 15.sp
    )
    val Overline = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp
    )
    val Mono = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 10.5.sp,
        lineHeight = 15.sp
    )
}

@Composable
fun WristComicTheme(
    accentTheme: AccentTheme = AccentTheme.GLACIER,
    content: @Composable () -> Unit
) {
    WristColors.applyAccent(accentTheme)
    val miuixColors = miuixDarkColorScheme(
        primary = WristColors.Accent,
        onPrimary = WristColors.OnAccent,
        primaryVariant = WristColors.AccentSoft,
        background = WristColors.Background,
        surface = WristColors.Surface,
        surfaceContainer = WristColors.Surface,
        surfaceContainerHigh = WristColors.SurfaceHigh,
        secondaryContainer = WristColors.SurfaceHigh,
        onSecondaryContainer = WristColors.Text,
        onBackground = WristColors.Text,
        onBackgroundVariant = WristColors.TextMuted,
        onSurface = WristColors.Text,
        onSurfaceVariantSummary = WristColors.TextMuted,
        dividerLine = WristColors.Divider
    )

    MiuixTheme(colors = miuixColors) {
        MaterialTheme(
            colorScheme = m3DarkColorScheme(
                primary = WristColors.Accent,
                onPrimary = WristColors.OnAccent,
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
}
