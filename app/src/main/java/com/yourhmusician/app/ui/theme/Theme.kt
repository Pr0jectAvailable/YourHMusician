package com.yourhmusician.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.yourhmusician.app.R

/**
 * Quiet Studio design tokens. The palette is intentionally light-only and flat.
 */
object YColors {
    val Bg = Color(0xFFF3EEE5)
    val Surface = Color(0xFFFCFAF5)
    val Surface2 = Color(0xFFF7F1E8)
    val Ink = Color(0xFF2A2420)
    val Ink2 = Color(0xFF544A41)
    val Muted = Color(0xFF817569)
    val Line = Color(0x1C2D2319)
    val LineStrong = Color(0x2E2D2319)
    val Clay = Color(0xFFAE6A4E)
    val ClayDark = Color(0xFF97563C)
    val ClaySoft = Color(0xFFF0E2D8)
    val Olive = Color(0xFF5B705D)
    val OliveDark = Color(0xFF405644)
    val OliveSoft = Color(0xFFE8EDE1)
    val Sage = Color(0xFFEEF1E8)
    val Sand = Color(0xFFEEE4D4)
    val Track = Color(0xFFE9E1D5)
    val TabBarBg = Color(0xFFFAF6EF)
    val Cream = Color(0xFFFFF6EB)
    val CreamSoft = Color(0xFFFFF8EF)
    val ChipSelectedText = Color(0xFFFFF5E8)
    val OnDarkMuted = Color(0xFFB8A99D)
    val Backdrop = Color(0x5C2A2420)
    val BackdropLandscape = Color(0x472A2420)

    // Performance colours are reserved for microphone-scored picking. Passing tokens in
    // listening/guided modes use neutral taupe so they are never mistaken for a judgement.
    val GradeGood = Color(0xFF477351)
    val GradeAlmost = Color(0xFFD4872E)
    val GradeBad = Color(0xFFB14A43)
    val NeutralPassed = Color(0xFFD3C7B8)
}

object YFonts {
    val Literata = FontFamily(
        Font(R.font.literata_regular, FontWeight.W400),
        Font(R.font.literata_medium, FontWeight.W500),
        Font(R.font.literata_semibold, FontWeight.W600),
    )

    val LiterataChord = FontFamily(
        Font(R.font.literata_chord, FontWeight.W500),
    )

    val Manrope = FontFamily(
        Font(R.font.manrope_medium, FontWeight.W500),
        Font(R.font.manrope_semibold, FontWeight.W600),
        Font(R.font.manrope_bold, FontWeight.W700),
        Font(R.font.manrope_extrabold, FontWeight.W800),
    )
}

private val QuietColorScheme = lightColorScheme(
    primary = YColors.ClayDark,
    onPrimary = YColors.CreamSoft,
    primaryContainer = YColors.ClaySoft,
    onPrimaryContainer = YColors.ClayDark,
    secondary = YColors.Olive,
    onSecondary = YColors.CreamSoft,
    secondaryContainer = YColors.OliveSoft,
    onSecondaryContainer = YColors.OliveDark,
    tertiary = YColors.Clay,
    background = YColors.Bg,
    onBackground = YColors.Ink,
    surface = YColors.Surface,
    onSurface = YColors.Ink,
    surfaceVariant = YColors.Surface2,
    onSurfaceVariant = YColors.Ink2,
    outline = YColors.LineStrong,
    outlineVariant = YColors.Line,
    error = YColors.ClayDark,
    onError = YColors.CreamSoft,
)

@Composable
fun YourHMusicianTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = QuietColorScheme,
        content = content,
    )
}
