package com.hbh.design

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HbhScreen(
    title: String, onBack: (() -> Unit)? = null, backLabel: String = "", scroll: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {}, bottom: @Composable () -> Unit = {}, content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { if (onBack != null) IconButton(onBack) { Icon(painterResource(R.drawable.ic_back), backLabel) } },
                actions = actions, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = bottom,
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
            // Largeur de lecture limitée sur tablette.
            Column(
                Modifier.widthIn(max = 720.dp).fillMaxSize().then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(horizontal = Space.m).padding(bottom = if (scroll) Space.l else 0.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp), content = content,
            )
        }
    }
}

@Composable
fun HbhCard(onClick: (() -> Unit)? = null, color: Color = MaterialTheme.colorScheme.surface, border: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val stroke = if (border) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
    val body: @Composable () -> Unit = { Column(Modifier.fillMaxWidth().padding(Space.m), verticalArrangement = Arrangement.spacedBy(6.dp), content = content) }
    if (onClick != null) Surface(onClick, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = color, border = stroke) { body() }
    else Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = color, border = stroke) { body() }
}

@Composable
fun SectionTitle(text: String) = Text(text, Modifier.padding(top = 12.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)

@Composable fun Muted(text: String, modifier: Modifier = Modifier) = Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 52.dp), enabled, shape = MaterialTheme.shapes.small) { Text(text, style = MaterialTheme.typography.labelLarge) }

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    OutlinedButton(onClick, modifier.heightIn(min = 48.dp), enabled, shape = MaterialTheme.shapes.small) { Text(text, style = MaterialTheme.typography.labelLarge) }

@Composable
fun Tag(text: String, strong: Boolean = false) = Surface(
    color = if (strong) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
    contentColor = if (strong) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer, shape = RoundedCornerShape(6.dp),
) { Text(text, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall) }

@Composable
fun Choice(text: String, selected: Boolean, onClick: () -> Unit, enabled: Boolean = true) = FilterChip(
    selected, onClick, { Text(text, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.labelLarge) }, enabled = enabled,
    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary),
)

enum class Tone { SUCCESS, WARNING, ERROR, INFO }

@Composable
fun Notice(title: String, body: String?, tone: Tone) {
    val f = LocalFeedback.current
    val c = MaterialTheme.colorScheme
    val (bg, fg) = when (tone) {
        Tone.SUCCESS -> f.success to f.onSuccess
        Tone.WARNING -> f.warning to f.onWarning
        Tone.ERROR -> c.errorContainer to c.onErrorContainer
        Tone.INFO -> c.primaryContainer to c.onPrimaryContainer
    }
    Surface(Modifier.fillMaxWidth(), color = bg, contentColor = fg, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(Space.m), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (!body.isNullOrBlank()) Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun Meter(label: String, value: Double?, valueText: String, color: Color = MaterialTheme.colorScheme.primary) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            if (value != null) Box(Modifier.fillMaxWidth(value.toFloat().coerceIn(0f, 1f)).fillMaxHeight().background(color))
        }
    }
}

/** Histogramme d'activité. La description complète est lue par les lecteurs d'écran. */
@Composable
fun Bars(values: List<Pair<String, Int>>, unit: String, description: String, height: Dp = 120.dp) {
    val max = (values.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = description }, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        values.forEach { (label, v) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (v > 0) "$v$unit" else "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.BottomCenter) {
                    Box(Modifier.fillMaxWidth().widthIn(max = 28.dp).height((height * v / max).coerceAtLeast(2.dp)).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(if (v > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant))
                }
                Text(label, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

@Composable
fun NavRow(title: String, subtitle: String?, onClick: () -> Unit, @DrawableRes icon: Int? = null, trailing: String? = null) = HbhCard(onClick) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (icon != null) Icon(painterResource(icon), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) Muted(subtitle)
        }
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
