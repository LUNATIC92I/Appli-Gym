package com.alquran.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Palette : une bibliothèque islamique contemporaine. Vert émeraude, vert sombre, or discret, ivoire, encre. */
object Palette {
    val Emerald = Color(0xFF0F5B43); val DeepGreen = Color(0xFF0A2E23); val NightGreen = Color(0xFF0B1612)
    val Gold = Color(0xFFB9975B); val GoldInk = Color(0xFF7D5F24); val GoldNight = Color(0xFFD2B272)
    val Ivory = Color(0xFFF8F4E9); val Paper = Color(0xFFFFFDF7); val Ink = Color(0xFF16201C)
}

private val Light = lightColorScheme(
    primary = Palette.Emerald, onPrimary = Palette.Paper, primaryContainer = Color(0xFFDCE9DF), onPrimaryContainer = Palette.DeepGreen,
    secondary = Palette.GoldInk, onSecondary = Palette.Paper, secondaryContainer = Color(0xFFF0E6CF), onSecondaryContainer = Color(0xFF3F2F0E),
    tertiary = Palette.DeepGreen, onTertiary = Palette.Ivory, tertiaryContainer = Color(0xFFE4E9DD), onTertiaryContainer = Palette.DeepGreen,
    background = Palette.Ivory, onBackground = Palette.Ink, surface = Palette.Ivory, onSurface = Palette.Ink,
    surfaceVariant = Color(0xFFEDE7D8), onSurfaceVariant = Color(0xFF4C564F), outline = Color(0xFF857F6C), outlineVariant = Color(0xFFDDD4BF),
    surfaceContainerLowest = Palette.Paper, surfaceContainerLow = Palette.Paper, surfaceContainer = Color(0xFFF3EEE0), surfaceContainerHigh = Color(0xFFEFE9DA), surfaceContainerHighest = Color(0xFFE9E2D0),
    error = Color(0xFF9B2C22), onError = Color.White, errorContainer = Color(0xFFF6DDD8), onErrorContainer = Color(0xFF4A120C),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF8FCDB3), onPrimary = Color(0xFF06291D), primaryContainer = Color(0xFF17402F), onPrimaryContainer = Color(0xFFD5EDE0),
    secondary = Palette.GoldNight, onSecondary = Color(0xFF33260A), secondaryContainer = Color(0xFF3B311B), onSecondaryContainer = Color(0xFFF1E2BF),
    tertiary = Color(0xFFB9D3C3), onTertiary = Palette.DeepGreen, tertiaryContainer = Color(0xFF1C3128), onTertiaryContainer = Color(0xFFDCE9DF),
    background = Palette.NightGreen, onBackground = Color(0xFFEDE8DA), surface = Palette.NightGreen, onSurface = Color(0xFFEDE8DA),
    surfaceVariant = Color(0xFF1E2C26), onSurfaceVariant = Color(0xFFB4BEB5), outline = Color(0xFF7F8B82), outlineVariant = Color(0xFF2B3A33),
    surfaceContainerLowest = Color(0xFF101E18), surfaceContainerLow = Color(0xFF11201A), surfaceContainer = Color(0xFF15261F), surfaceContainerHigh = Color(0xFF1A2D25), surfaceContainerHighest = Color(0xFF21352C),
    error = Color(0xFFF0B4AA), onError = Color(0xFF4A120C), errorContainer = Color(0xFF5E2119), onErrorContainer = Color(0xFFF6DDD8),
)

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, w: FontWeight, style: FontStyle = FontStyle.Normal) = Font(res, w, style, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))

object Fonts {
    /** Police dédiée au texte coranique, conçue d'après l'édition du Caire. */
    val Quran = FontFamily(Font(R.font.amiri_quran))
    val Arabic = FontFamily(Font(R.font.amiri_regular), Font(R.font.amiri_bold, FontWeight.Bold))
    val Reading = FontFamily(variable(R.font.eb_garamond, FontWeight.Normal), variable(R.font.eb_garamond, FontWeight.Medium), variable(R.font.eb_garamond, FontWeight.SemiBold), variable(R.font.eb_garamond_italic, FontWeight.Normal, FontStyle.Italic))
    val Sans = FontFamily(variable(R.font.plex_sans, FontWeight.Normal), variable(R.font.plex_sans, FontWeight.Medium), variable(R.font.plex_sans, FontWeight.SemiBold))
    val SansArabic = FontFamily(Font(R.font.plex_arabic_regular), Font(R.font.plex_arabic_medium, FontWeight.Medium), Font(R.font.plex_arabic_semibold, FontWeight.SemiBold))
}

private fun typography(arabic: Boolean): Typography {
    val title = if (arabic) Fonts.Arabic else Fonts.Reading; val body = if (arabic) Fonts.SansArabic else Fonts.Sans
    val tw = if (arabic) FontWeight.Bold else FontWeight.Medium; val k = if (arabic) 1.25f else 1f
    fun t(size: Int, line: Int, f: FontFamily, w: FontWeight) = TextStyle(fontFamily = f, fontWeight = w, fontSize = size.sp, lineHeight = (line * k).sp, textDirection = androidx.compose.ui.text.style.TextDirection.Content, // un texte français cité dans l'interface arabe garde son sens de lecture
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None))
    return Typography(
        displayLarge = t(46, 52, title, tw), displayMedium = t(38, 44, title, tw), displaySmall = t(32, 38, title, tw),
        headlineLarge = t(30, 36, title, tw), headlineMedium = t(27, 33, title, tw), headlineSmall = t(24, 30, title, tw),
        titleLarge = t(22, 28, title, tw), titleMedium = t(16, 23, body, FontWeight.Medium), titleSmall = t(14, 20, body, FontWeight.Medium),
        bodyLarge = t(16, 25, body, FontWeight.Normal), bodyMedium = t(14, 21, body, FontWeight.Normal), bodySmall = t(12, 17, body, FontWeight.Normal),
        labelLarge = t(14, 20, body, FontWeight.Medium), labelMedium = t(12, 17, body, FontWeight.Medium), labelSmall = t(11, 16, body, FontWeight.Medium),
    )
}

val LocalArabicUi = staticCompositionLocalOf { false }
val LocalDark = staticCompositionLocalOf { false }

@Composable
fun AlQuranTheme(dark: Boolean, arabic: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalArabicUi provides arabic, LocalDark provides dark) {
        MaterialTheme(colorScheme = if (dark) Dark else Light, typography = typography(arabic), content = content,
            shapes = Shapes(extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(16.dp), extraLarge = RoundedCornerShape(24.dp)))
    }
}
