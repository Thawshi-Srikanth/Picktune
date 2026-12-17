package com.thawshi.picktune.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object TunerColors {
    val Background = Color(0xFF15171A)
    val GridLine = Color(0xFF20242A)
    val CenterLine = Color(0xFF323842)
    val Surface = Color(0xFF1F2329)
    val SurfacePill = Color(0xFF2B2F36)
    val SurfaceVariant = Color(0xFF252930)
    val BorderSubtle = Color(0xFF343A44)
    val BrandOrange = Color(0xFFFFA726)
    val BrandGold = Color(0xFFFFB703)
    val InTuneGreen = Color(0xFF10D68A)
    val WarnAmber = Color(0xFFFFB703)
    val OffRed = Color(0xFFFF5A5F)
    val AccentSky = BrandOrange
    val TextPrimary = Color(0xFFF5F7FA)
    val TextSecondary = Color(0xFF8B929E)
}

private val StudioDarkColorScheme = darkColorScheme(
    primary = TunerColors.BrandOrange,
    onPrimary = Color(0xFF231404),
    secondary = TunerColors.InTuneGreen,
    onSecondary = Color(0xFF032116),
    background = TunerColors.Background,
    onBackground = TunerColors.TextPrimary,
    surface = TunerColors.Surface,
    onSurface = TunerColors.TextPrimary,
    surfaceVariant = TunerColors.SurfaceVariant,
    onSurfaceVariant = TunerColors.TextSecondary,
    error = TunerColors.OffRed,
    onError = Color.White,
    outline = TunerColors.BorderSubtle
)

@Composable
fun GuitarTunerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        content = content
    )
}
