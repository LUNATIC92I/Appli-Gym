package com.hbh.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Brand {
    val Navy = Color(0xFF0B1F3A)
    val Royal = Color(0xFF1F4FB5)
    val Sky = Color(0xFF8FB8E8)
    val Silver = Color(0xFFC5CDD8)
}

object Space { val xs = 4.dp; val s = 8.dp; val m = 16.dp; val l = 24.dp; val xl = 32.dp }

/** Couleurs de retour pédagogique, toujours doublées d'un texte : la couleur seule ne porte jamais l'information. */
@Immutable data class Feedback(val success: Color, val onSuccess: Color, val warning: Color, val onWarning: Color)

val LocalFeedback = staticCompositionLocalOf { Feedback(Color(0xFFDDF1E4), Color(0xFF14532D), Color(0xFFFCEFD2), Color(0xFF6B4400)) }

private val Light = lightColorScheme(
    primary = Brand.Royal, onPrimary = Color.White, primaryContainer = Color(0xFFDFE9FA), onPrimaryContainer = Brand.Navy,
    secondary = Brand.Navy, onSecondary = Color.White, secondaryContainer = Color(0xFFE6EBF2), onSecondaryContainer = Brand.Navy,
    tertiary = Color(0xFF3D6FA8), onTertiary = Color.White,
    background = Color(0xFFF6F8FB), onBackground = Color(0xFF14202F), surface = Color.White, onSurface = Color(0xFF14202F),
    surfaceVariant = Color(0xFFEAEEF4), onSurfaceVariant = Color(0xFF4A5768), surfaceContainer = Color.White, surfaceContainerLow = Color.White, surfaceContainerHigh = Color(0xFFEEF2F7),
    outline = Color(0xFF7A8798), outlineVariant = Color(0xFFD5DCE5), error = Color(0xFFA32020), errorContainer = Color(0xFFFBE3E1), onErrorContainer = Color(0xFF6E1111),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF9CC0F2), onPrimary = Color(0xFF08203F), primaryContainer = Color(0xFF1C3C70), onPrimaryContainer = Color(0xFFDFE9FA),
    secondary = Brand.Silver, onSecondary = Brand.Navy, secondaryContainer = Color(0xFF22334B), onSecondaryContainer = Color(0xFFE1E8F1),
    tertiary = Brand.Sky, onTertiary = Brand.Navy,
    background = Color(0xFF08162A), onBackground = Color(0xFFE6ECF4), surface = Color(0xFF0F2038), onSurface = Color(0xFFE6ECF4),
    surfaceVariant = Color(0xFF1B2E49), onSurfaceVariant = Color(0xFFB4C0CF), surfaceContainer = Color(0xFF0F2038), surfaceContainerLow = Color(0xFF0F2038), surfaceContainerHigh = Color(0xFF172A45),
    outline = Color(0xFF8595A9), outlineVariant = Color(0xFF2C405C), error = Color(0xFFF2B0AA), errorContainer = Color(0xFF5B1A1A), onErrorContainer = Color(0xFFFBE3E1),
)

val Plex = FontFamily(
    Font(R.font.plex_sans_regular), Font(R.font.plex_sans_medium, FontWeight.Medium),
    Font(R.font.plex_sans_semibold, FontWeight.SemiBold), Font(R.font.plex_sans_bold, FontWeight.Bold),
)

private fun style(size: Int, line: Int, w: FontWeight = FontWeight.Normal) = TextStyle(fontFamily = Plex, fontSize = size.sp, lineHeight = line.sp, fontWeight = w)

private val Type = Typography(
    displaySmall = style(34, 40, FontWeight.SemiBold), headlineMedium = style(26, 32, FontWeight.SemiBold), headlineSmall = style(22, 28, FontWeight.SemiBold),
    titleLarge = style(20, 26, FontWeight.SemiBold), titleMedium = style(17, 24, FontWeight.SemiBold), titleSmall = style(15, 20, FontWeight.Medium),
    bodyLarge = style(17, 26), bodyMedium = style(15, 23), bodySmall = style(13, 19),
    labelLarge = style(15, 20, FontWeight.Medium), labelMedium = style(13, 18, FontWeight.Medium), labelSmall = style(12, 16, FontWeight.Medium),
)

@Composable
fun HbhTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val feedback = if (dark) Feedback(Color(0xFF12402A), Color(0xFFC4EBD2), Color(0xFF4A3508), Color(0xFFF8E2B4)) else LocalFeedback.current
    CompositionLocalProvider(LocalFeedback provides feedback) {
        MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, shapes = Shapes(small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(16.dp)), content = content)
    }
}
