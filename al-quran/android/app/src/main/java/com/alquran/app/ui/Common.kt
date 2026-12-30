package com.alquran.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alquran.app.R
import com.alquran.data.Settings
import com.alquran.design.LocalArabicUi
import com.alquran.design.num
import com.alquran.design.Star
import com.alquran.design.mixed
import com.alquran.domain.Dhikr
import com.alquran.domain.Prayer
import com.alquran.domain.Surah
import com.alquran.domain.Verse

val LocalSettings = staticCompositionLocalOf { Settings() }

/** Une référence française citée dans l'interface arabe garde ses chiffres d'origine. */
@Composable fun t(@StringRes id: Int, vararg a: Any): String = stringResource(id, *a).let { if (a.isEmpty() || a.any { x -> x is String && x.any { c -> c in 'a'..'z' } }) it else num(it) }
/** Énumération courte, avec la virgule de la langue. */
@Composable fun commas(vararg p: String) = p.filter { it.isNotEmpty() }.joinToString(if (LocalArabicUi.current) "، " else ", ")
/** Choisit la version française ou arabe d'un contenu bilingue. */
@Composable fun loc(fr: String, ar: String) = if (LocalArabicUi.current) ar.ifEmpty { fr } else fr

@StringRes fun prayerName(p: Prayer) = when (p) {
    Prayer.FAJR -> R.string.fajr; Prayer.SUNRISE -> R.string.sunrise; Prayer.DHUHR -> R.string.dhuhr; Prayer.ASR -> R.string.asr; Prayer.MAGHRIB -> R.string.maghrib; Prayer.ISHA -> R.string.isha
}

@Composable
fun Ic(@DrawableRes id: Int, label: String? = null, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, size: Dp = 24.dp) = Icon(painterResource(id), label, modifier.size(size), tint)

@Composable
fun IcButton(@DrawableRes id: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, enabled: Boolean = true, size: Dp = 24.dp) =
    IconButton(onClick, modifier, enabled) { Ic(id, label, tint = if (enabled) tint else tint.copy(alpha = .35f), size = size) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Page(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}, bottom: @Composable () -> Unit = {}, content: @Composable (PaddingValues) -> Unit) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(mixed(title), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { if (onBack != null) IcButton(R.drawable.ic_arrow_back, t(R.string.back), onBack) }, actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer),
            )
        },
        bottomBar = bottom, containerColor = MaterialTheme.colorScheme.background, content = content,
    )
}

/** Liste verticale centrée, limitée en largeur sur tablette. */
@Composable
fun ListPage(p: PaddingValues, state: LazyListState = rememberLazyListState(), gap: Dp = 12.dp, content: LazyListScope.() -> Unit) {
    Box(Modifier.fillMaxSize().padding(p), Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max = 720.dp).fillMaxSize().testTag("list"), state, PaddingValues(16.dp, 8.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(gap), content = content)
    }
}

@Composable
fun Loading(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().heightIn(min = 160.dp), Alignment.Center) { CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp) }

/** Aucun écran vide : une phrase explique la situation et, si possible, une action permet d'avancer. */
@Composable
fun Empty(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
        Star(36.dp, MaterialTheme.colorScheme.secondary)
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (action != null) Button(onAction) { Text(action) }
    }
}

@Composable
fun NavRow(title: String, subtitle: String? = null, @DrawableRes icon: Int? = null, onClick: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = 12.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        if (icon != null) Ic(icon, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(mixed(title), style = MaterialTheme.typography.titleMedium)
            if (!subtitle.isNullOrEmpty()) Text(mixed(subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trailing != null) trailing() else Ic(R.drawable.ic_chevron_right, tint = MaterialTheme.colorScheme.outline)
    }
}

/** Libellé court d'une donnée. */
@Composable
fun Meta(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) = Text(mixed(text), modifier, style = MaterialTheme.typography.bodySmall, color = color)

@Composable fun Gap(h: Dp = 8.dp) = Spacer(Modifier.size(h))

@Composable fun Surah.label() = loc(nameTr, nameAr)
@Composable fun placeLabel(s: Surah) = t(if (s.meccan) R.string.meccan else R.string.medinan)

fun Context.share(text: String) = startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
fun Context.copy(text: String) = getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("AL-QURAN", text))

/** Le partage garde toujours le texte arabe, la traduction nommée et la référence. */
fun shareVerse(c: Context, v: Verse, s: Surah, translation: String) = buildString {
    append(v.ayah.body); append("\n\n")
    if (v.translation.isNotEmpty()) { append(v.translation.replace(com.alquran.data.ContentRepository.NOTE, "")); append("\n\n") }
    append(c.getString(R.string.share_ref, s.nameTr, v.ayah.key)); append("\n"); append(c.getString(if (translation == "montada") R.string.credit_montada else R.string.credit_rashid))
}
fun shareDhikr(d: Dhikr) = listOf(d.arabic, d.translit, d.french, d.reference).filter { it.isNotBlank() }.joinToString("\n\n")

/** Plafonne l'agrandissement du texte dans un emplacement de largeur fixe. */
@Composable
fun CapFont(max: Float, content: @Composable () -> Unit) {
    val d = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, d.fontScale.coerceAtMost(max)), content = content)
}

/** Onglets d'une page. En très grands caractères, la rangée défile au lieu de couper les mots. */
@Composable
fun PageTabs(selected: Int, labels: List<Int>, pick: (Int) -> Unit) {
    val tabs: @Composable () -> Unit = { labels.forEachIndexed { i, l -> androidx.compose.material3.Tab(selected == i, { pick(i) }, text = { Text(t(l), maxLines = 1, softWrap = false) }) } }
    if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.2f) androidx.compose.material3.PrimaryScrollableTabRow(selected, containerColor = MaterialTheme.colorScheme.background, edgePadding = 8.dp, tabs = tabs)
    else androidx.compose.material3.PrimaryTabRow(selected, containerColor = MaterialTheme.colorScheme.background, tabs = tabs)
}
