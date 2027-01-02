package com.banaye.gym.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.banaye.gym.R

object C {
    val black = Color(0xFF101010); val orange = Color(0xFFFF6B00); val white = Color(0xFFFFFFFF); val card = Color(0xFF222222); val grey = Color(0xFF999999)
    /** Nuances dérivées de la palette : traits, surfaces enfoncées et texte secondaire lisible. */
    val line = Color(0xFF333333); val deep = Color(0xFF181818); val soft = Color(0xFFC9C9C9); val ember = Color(0xFF3A2112); val danger = Color(0xFFFF8A80)
}
val Condensed = FontFamily(Font(R.font.barlow_condensed_medium, FontWeight.Medium), Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold), Font(R.font.barlow_condensed_bold, FontWeight.Bold), Font(R.font.barlow_condensed_extrabold_italic, FontWeight.ExtraBold, FontStyle.Italic))
val Barlow = FontFamily(Font(R.font.barlow_regular, FontWeight.Normal), Font(R.font.barlow_medium, FontWeight.Medium), Font(R.font.barlow_semibold, FontWeight.SemiBold))

object T {
    val slogan = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 46.sp, lineHeight = 44.sp, color = C.white)
    val hero = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 35.sp, color = C.white)
    val title = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 26.sp, color = C.white)
    val item = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 22.sp, color = C.white)
    val number = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 32.sp, color = C.white, fontFeatureSettings = "tnum")
    val giant = number.copy(fontSize = 76.sp, lineHeight = 78.sp)
    val button = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = .6.sp)
    val body = TextStyle(fontFamily = Barlow, fontSize = 15.sp, lineHeight = 22.sp, color = C.soft)
    val strong = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 21.sp, color = C.white)
    val small = TextStyle(fontFamily = Barlow, fontSize = 13.sp, lineHeight = 18.sp, color = C.grey)
    val label = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 17.sp, color = C.soft)
}

@Composable fun BanayeTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = C.orange, onPrimary = C.black, primaryContainer = C.ember, onPrimaryContainer = C.white, secondary = C.soft, onSecondary = C.black, secondaryContainer = C.ember, onSecondaryContainer = C.white, tertiary = C.grey,
        background = C.black, onBackground = C.white, surface = C.black, onSurface = C.white, surfaceVariant = C.card, onSurfaceVariant = C.soft, surfaceContainer = C.card, surfaceContainerLow = C.deep, surfaceContainerLowest = C.black, surfaceContainerHigh = C.card, surfaceContainerHighest = C.line, outline = Color(0xFF5A5A5A), outlineVariant = C.line, error = C.danger, onError = C.black
    ),
    typography = Typography(bodyLarge = T.body, bodyMedium = T.body, bodySmall = T.small, labelLarge = T.button, labelMedium = T.label, labelSmall = T.small, titleLarge = T.title, titleMedium = T.item, headlineSmall = T.title, headlineMedium = T.hero),
    shapes = Shapes(small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(18.dp), extraLarge = RoundedCornerShape(24.dp)), content = content
)
