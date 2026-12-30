package com.alquran.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Étoile à huit branches (deux carrés croisés), figure de base de la géométrie islamique. */
fun starPath(c: Offset, r: Float): Path = Path().apply {
    val inner = r * cos(PI.toFloat() / 4) / cos(PI.toFloat() / 8)
    for (i in 0 until 16) {
        val a = i * PI.toFloat() / 8 - PI.toFloat() / 2; val q = if (i % 2 == 0) r else inner
        val x = c.x + q * cos(a); val y = c.y + q * sin(a)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Réseau d'étoiles et de croix, tracé au trait fin et à très faible opacité. */
private fun DrawScope.lattice(color: Color, step: Float, stroke: Float) {
    var y = 0f
    while (y < size.height + step) { var x = 0f; while (x < size.width + step) { drawPath(starPath(Offset(x, y), step / 2), color, style = Stroke(stroke)); x += step }; y += step }
}

fun Modifier.geometric(color: Color, step: Dp = 56.dp): Modifier = clipToBounds().drawBehind { lattice(color, step.toPx(), 1.dp.toPx()) }

/** Bandeau vert sombre à motif, réservé aux en-têtes. */
@Composable
fun PatternBanner(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.background(Palette.DeepGreen).geometric(Palette.Gold.copy(alpha = .13f)), content = content)
}

@Composable
fun Star(size: Dp, color: Color, modifier: Modifier = Modifier, filled: Boolean = false) {
    Canvas(modifier.size(size)) { val s = this.size.minDimension; drawPath(starPath(Offset(s / 2, s / 2), s / 2 - 1.dp.toPx()), color, style = if (filled) androidx.compose.ui.graphics.drawscope.Fill else Stroke(1.2.dp.toPx())) }
}

/** Numéro dans une étoile : versets, sourates, étapes. */
/** Chiffres de l'interface : ٠١٢ en arabe, 012 en français, quel que soit le réglage régional du téléphone. */
fun arabicNumerals(s: String) = buildString { s.forEach { append(if (it in '0'..'9') '٠' + (it - '0') else it) } }
@Composable fun num(v: Any): String = if (LocalArabicUi.current) arabicNumerals(v.toString()) else v.toString()

@Composable
fun StarNumber(n: String, modifier: Modifier = Modifier, size: Dp = 40.dp, color: Color = MaterialTheme.colorScheme.secondary, textColor: Color = MaterialTheme.colorScheme.onSurface) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Star(size, color)
        Text(num(n), style = MaterialTheme.typography.labelMedium.copy(fontSize = if (n.length > 2) 10.sp else 12.sp), color = textColor, maxLines = 1)
    }
}

/**
 * La source sépare les signes de pause du mot par une espace. À l'affichage seulement, le signe est posé sur la fin du mot, comme dans les mushafs.
 * Le texte enregistré, copié ou partagé garde sa forme d'origine.
 */
fun drawnQuran(text: String) = text.replace(PAUSE, "")
private val PAUSE = Regex(" (?=[\u06D6-\u06DC])")

/** Texte coranique. Toujours de droite à gauche, quelle que soit la langue de l'interface. */
@Composable
fun QuranText(text: AnnotatedString, size: Int, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface, align: TextAlign = TextAlign.Start) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Text(text, modifier, color = color, textAlign = align, style = TextStyle(fontFamily = Fonts.Quran, fontSize = size.sp, lineHeight = (size * 2.15f).sp, textDirection = TextDirection.Rtl, localeList = LocaleList("ar")))
    }
}
@Composable
fun QuranText(text: String, size: Int, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface, align: TextAlign = TextAlign.Start) = QuranText(AnnotatedString(drawnQuran(text)), size, modifier, color, align)

/** Texte arabe non coranique : invocations, hadiths, commentaires. */
@Composable
fun ArabicText(text: String, modifier: Modifier = Modifier, size: Int = 22, color: Color = MaterialTheme.colorScheme.onSurface, align: TextAlign = TextAlign.Start, bold: Boolean = false, maxLines: Int = Int.MAX_VALUE) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Text(drawnQuran(text), modifier, color = color, textAlign = align, maxLines = maxLines, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Fonts.Arabic, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, fontSize = size.sp, lineHeight = (size * 1.8f).sp, textDirection = TextDirection.Rtl, localeList = LocaleList("ar")))
    }
}

private fun arabicChar(c: Char) = c in '\u0600'..'\u06ff' || c in '\ufb50'..'\ufdff' || c in '\ufe70'..'\ufeff'

/** Insère la police arabe dans un texte français (ﷺ, mots cités) et met les appels de note en exposant doré. */
fun mixed(text: String, note: Color? = null): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        val m = if (note != null && text[i] == '[') Regex("\\[(\\d+)]").matchAt(text, i) else null
        if (m != null) { pushStyle(SpanStyle(color = note!!, fontSize = 11.sp, fontFamily = Fonts.Sans)); append(m.value); pop(); i += m.value.length; continue }
        val ar = arabicChar(text[i]); val s = i
        while (i < text.length && arabicChar(text[i]) == ar && !(note != null && text[i] == '[' && i > s)) i++
        if (ar) { pushStyle(SpanStyle(fontFamily = Fonts.Arabic)); append(text.substring(s, i)); pop() } else append(text.substring(s, i))
    }
}

/** Texte français de lecture : traductions, hadiths, explications. */
@Composable
fun ReadingText(text: String, modifier: Modifier = Modifier, size: Int = 18, color: Color = MaterialTheme.colorScheme.onSurface, italic: Boolean = false, align: TextAlign = TextAlign.Start, notes: Boolean = false, maxLines: Int = Int.MAX_VALUE) {
    Text(mixed(text, if (notes) MaterialTheme.colorScheme.secondary else null), modifier, color = color, textAlign = align, maxLines = maxLines, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        style = TextStyle(textDirection = TextDirection.Content, fontFamily = Fonts.Reading, fontSize = size.sp, lineHeight = (size * 1.45f).sp, fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal))
}

@Composable
fun PaperCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, color: Color = MaterialTheme.colorScheme.surfaceContainerLow, border: Boolean = true, padding: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    val c = CardDefaults.cardColors(containerColor = color, contentColor = MaterialTheme.colorScheme.onSurface); val b = if (border) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
    val e = CardDefaults.cardElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
    if (onClick != null) Card(onClick, modifier, shape = MaterialTheme.shapes.medium, colors = c, border = b, elevation = e) { Column(Modifier.padding(padding), content = content) }
    else Card(modifier, shape = MaterialTheme.shapes.medium, colors = c, border = b, elevation = e) { Column(Modifier.padding(padding), content = content) }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(mixed(text), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        action?.invoke()
    }
}

/** Filet d'or central, séparateur discret. */
@Composable
fun GoldRule(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.secondary.copy(alpha = .45f)) {
    Canvas(modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        val w = size.width; val s = 5.dp.toPx(); val g = 12.dp.toPx(); val h = 1.dp.toPx()
        drawLine(color, Offset(0f, 0f), Offset(w / 2 - g, 0f), h); drawLine(color, Offset(w / 2 + g, 0f), Offset(w, 0f), h); drawPath(starPath(Offset(w / 2, 0f), s), color)
    }
}
