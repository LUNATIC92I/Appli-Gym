package com.banaye.gym.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.banaye.domain.fr
import com.banaye.domain.parseNumber
import kotlin.math.roundToInt

/** Faux lorsque l'utilisateur désactive les animations dans les réglages. */
val LocalMotion = staticCompositionLocalOf { true }
val LocalBottom = compositionLocalOf { 0.dp }

@Composable fun Modifier.press(onClick: () -> Unit, label: String? = null, role: Role = Role.Button, enabled: Boolean = true): Modifier {
    val s = remember { MutableInteractionSource() }; val p by s.collectIsPressedAsState(); val k by animateFloatAsState(if (p && LocalMotion.current) .975f else 1f, spring(stiffness = 900f), label = "appui")
    return graphicsLayer { scaleX = k; scaleY = k }.clickable(s, LocalIndication.current, enabled, label, role, onClick)
}
@Composable fun Primary(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, busy: Boolean = false, onClick: () -> Unit) {
    val h = LocalHapticFeedback.current
    Row(modifier.heightIn(min = 54.dp).clip(RoundedCornerShape(14.dp)).background(if (enabled) C.orange else C.line).press({ if (!busy) { h.performHapticFeedback(HapticFeedbackType.ContextClick); onClick() } }, enabled = enabled).padding(horizontal = 20.dp, vertical = 12.dp), Arrangement.Center, Alignment.CenterVertically) {
        if (busy) CircularProgressIndicator(Modifier.size(22.dp), C.black, 2.5.dp) else { if (icon != null) { Icon(icon, null, Modifier.size(22.dp), if (enabled) C.black else C.grey); Spacer(Modifier.width(8.dp)) }; Text(text, style = T.button, color = if (enabled) C.black else C.grey, textAlign = TextAlign.Center) }
    }
}
@Composable fun Secondary(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, color: Color = C.white, onClick: () -> Unit) =
    Row(modifier.heightIn(min = 50.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, Color(0xFF4A4A4A), RoundedCornerShape(14.dp)).press(onClick, enabled = enabled).padding(horizontal = 18.dp, vertical = 11.dp), Arrangement.Center, Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp), if (enabled) color else C.grey); Spacer(Modifier.width(8.dp)) }; Text(text, style = T.button.copy(fontSize = 17.sp), color = if (enabled) color else C.grey, textAlign = TextAlign.Center)
    }
@Composable fun LinkText(text: String, modifier: Modifier = Modifier, color: Color = C.orange, onClick: () -> Unit) = Box(modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 6.dp), Alignment.Center) { Text(text, style = T.strong, color = color) }
@Composable fun Panel(modifier: Modifier = Modifier, padding: Dp = 16.dp, color: Color = C.card, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(color).then(if (onClick != null) Modifier.press(onClick) else Modifier).padding(padding), content = content)
@Composable fun Section(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) = Row(modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(title, Modifier.weight(1f).semantics { heading() }, style = T.title); if (action != null) LinkText(action, onClick = onAction) }
@Composable fun IconBtn(icon: ImageVector, label: String, modifier: Modifier = Modifier, tint: Color = C.white, bg: Color = Color.Transparent, enabled: Boolean = true, onClick: () -> Unit) = Box(modifier.size(48.dp).clip(CircleShape).background(bg).clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label }, Alignment.Center) { Icon(icon, null, Modifier.size(24.dp), if (enabled) tint else Color(0xFF5A5A5A)) }

/** Écran secondaire : barre de titre avec retour, contenu défilant à la charge de l'appelant. */
@Composable fun Page(title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}, bottom: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxSize().background(C.black).statusBarsPadding().imePadding()) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) { if (onBack != null) IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Retour", onClick = onBack) else Spacer(Modifier.width(16.dp)); Text(title, Modifier.weight(1f).padding(start = 4.dp).semantics { heading() }, style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis); actions() }
    Column(Modifier.weight(1f), content = content)
    if (bottom != null) Box(Modifier.fillMaxWidth().background(C.black).navigationBarsPadding().padding(16.dp, 10.dp)) { bottom() }
}
@Composable fun ColumnScope.Scroll(modifier: Modifier = Modifier, gap: Dp = 14.dp, state: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) = Column(modifier.weight(1f).fillMaxWidth().verticalScroll(state).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp + LocalBottom.current), Arrangement.spacedBy(gap), content = content)

@Composable fun Photo(@DrawableRes id: Int, modifier: Modifier = Modifier, align: Alignment = Alignment.Center, shade: Float = .85f, top: Float = .15f) = Box(modifier) { Image(painterResource(id), null, Modifier.matchParentSize(), align, ContentScale.Crop); Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to C.black.copy(alpha = top), .45f to C.black.copy(alpha = top), 1f to C.black.copy(alpha = shade)))) }

@Composable fun Chip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) C.orange else C.card, label = "puce")
    Box(modifier.heightIn(min = 48.dp).selectable(selected, role = Role.RadioButton, onClick = onClick), Alignment.Center) { Box(Modifier.clip(RoundedCornerShape(12.dp)).background(bg).padding(14.dp, 9.dp)) { Text(text, style = T.label.copy(fontSize = 14.sp), color = if (selected) C.black else C.white, maxLines = 1) } }
}
@Composable fun <E> Chips(all: List<E>, selected: E, label: (E) -> String, modifier: Modifier = Modifier, onPick: (E) -> Unit) = Row(modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) { all.forEach { e -> Chip(label(e), e == selected) { onPick(e) } } }
@Composable fun <E> Tabs(all: List<E>, selected: E, label: (E) -> String, modifier: Modifier = Modifier, onPick: (E) -> Unit) = Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp)) { all.forEach { e -> val on = e == selected; Column(Modifier.width(IntrinsicSize.Max).selectable(on, role = Role.Tab) { onPick(e) }.padding(horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(label(e), Modifier.padding(vertical = 12.dp), style = T.item, color = if (on) C.white else C.grey, maxLines = 1); Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(if (on) C.orange else Color.Transparent)) } } }
@Composable fun Choice(title: String, subtitle: String?, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val line by animateColorAsState(if (selected) C.orange else Color.Transparent, label = "choix")
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.card).border(1.5.dp, line, RoundedCornerShape(14.dp)).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(16.dp, 13.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(title, style = T.item); if (subtitle != null) Text(subtitle, style = T.small) }; if (selected) Icon(Icons.Rounded.CheckCircle, null, Modifier.padding(start = 10.dp).size(24.dp), C.orange) }
}
@Composable fun Tag(text: String, color: Color = C.soft, bg: Color = C.line) = Text(text, Modifier.clip(RoundedCornerShape(8.dp)).background(bg).padding(8.dp, 4.dp), style = T.label, color = color)
@Composable fun Info(text: String, modifier: Modifier = Modifier, icon: ImageVector = Icons.Rounded.Info) = Row(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.deep).padding(14.dp), Arrangement.spacedBy(10.dp)) { Icon(icon, null, Modifier.size(20.dp), C.grey); Text(text, Modifier.weight(1f), style = T.small, color = C.soft) }
@Composable fun Empty(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) = Column(modifier.fillMaxWidth().padding(24.dp, 32.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) { Icon(icon, null, Modifier.size(44.dp), C.orange); Text(title, style = T.title, textAlign = TextAlign.Center); Text(text, style = T.body, textAlign = TextAlign.Center); if (action != null) { Spacer(Modifier.height(8.dp)); Primary(action, onClick = onAction) } }

/** Chargement : une barre dont les disques se remplissent. */
@Composable fun Loading(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "charge"); val x by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "x")
    Box(modifier.fillMaxSize().semantics { contentDescription = "Chargement" }, Alignment.Center) { Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) { val h = listOf(22, 38, 54, 54, 38, 22); h.forEachIndexed { i, v -> if (i == 3) Box(Modifier.width(44.dp).height(5.dp).background(C.grey)); val k = if (i < 3) 2 - i else i - 3; val a = (1f - ((x * 3.6f - k * .6f).let { kotlin.math.abs(it - 1f) })).coerceIn(.25f, 1f); Box(Modifier.width(9.dp).height(v.dp).clip(RoundedCornerShape(3.dp)).background(C.orange.copy(alpha = a))) } } }
}

@Composable fun Counter(value: Double, style: TextStyle, modifier: Modifier = Modifier, digits: Int = 0, color: Color = C.white, suffix: String = "") {
    val motion = LocalMotion.current; val a = remember { Animatable(if (motion) 0f else value.toFloat()) }
    LaunchedEffect(value) { if (motion) a.animateTo(value.toFloat(), tween(900, easing = FastOutSlowInEasing)) else a.snapTo(value.toFloat()) }
    Text((if (a.isRunning) fr(a.value.toDouble(), digits) else fr(value, digits)) + suffix, modifier, color, style = style, maxLines = 1)
}
@Composable fun Stat(label: String, value: Double, unit: String, icon: ImageVector, modifier: Modifier = Modifier, digits: Int = 0, text: String? = null, onClick: (() -> Unit)? = null) = Panel(modifier, 14.dp, onClick = onClick) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Icon(icon, null, Modifier.size(18.dp), C.orange); Text(label, style = T.label, maxLines = 2) }; Spacer(Modifier.height(6.dp))
    FlowRow(itemVerticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) { if (text != null) Text(text, style = T.number, maxLines = 1) else Counter(value, T.number, digits = digits); if (unit.isNotEmpty()) Text(unit, Modifier.padding(bottom = 3.dp), style = T.small) }
}

@Composable fun Field(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, error: String? = null, keyboard: KeyboardType = KeyboardType.Text, suffix: String? = null, secret: Boolean = false, single: Boolean = true, ime: ImeAction = ImeAction.Next, caps: KeyboardCapitalization = KeyboardCapitalization.None, help: String? = null, onDone: (() -> Unit)? = null) {
    var show by remember { mutableStateOf(false) }
    OutlinedTextField(value, onChange, modifier.fillMaxWidth(), label = { Text(label) }, singleLine = single, minLines = if (single) 1 else 3, isError = error != null, supportingText = (error ?: help)?.let { { Text(it, style = T.small, color = if (error != null) C.danger else C.grey) } }, suffix = suffix?.let { { Text(it, style = T.small) } }, textStyle = T.strong.copy(fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
        visualTransformation = if (secret && !show) PasswordVisualTransformation() else VisualTransformation.None, trailingIcon = if (secret) { { IconBtn(if (show) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (show) "Masquer le mot de passe" else "Afficher le mot de passe", tint = C.grey) { show = !show } } } else null,
        keyboardOptions = KeyboardOptions(caps, keyboardType = if (secret) KeyboardType.Password else keyboard, imeAction = ime), keyboardActions = if (onDone != null) KeyboardActions(onAny = { onDone() }) else KeyboardActions.Default, shape = RoundedCornerShape(14.dp), colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = C.deep, focusedContainerColor = C.deep, errorContainerColor = C.deep, unfocusedBorderColor = Color(0xFF4A4A4A), focusedBorderColor = C.orange, unfocusedLabelColor = C.grey))
}
@Composable fun NumberField(value: String, onChange: (String) -> Unit, label: String, unit: String, modifier: Modifier = Modifier, error: String? = null, ime: ImeAction = ImeAction.Next, help: String? = null) = Field(value, { s -> if (s.length <= 7 && s.all { it.isDigit() || it == ',' || it == '.' }) onChange(s) }, label, modifier, error, KeyboardType.Decimal, unit, ime = ime, help = help)

/** Valeur réglable par boutons ou par saisie directe. */
@Composable fun Stepper(label: String, value: Double, step: Double, range: ClosedFloatingPointRange<Double>, unit: String, modifier: Modifier = Modifier, onChange: (Double) -> Unit) {
    var edit by remember { mutableStateOf(false) }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = T.label); Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            IconBtn(Icons.Rounded.Remove, "Diminuer : $label", bg = C.line, enabled = value > range.start) { onChange((value - step).coerceIn(range)) }
            Column(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = "Saisir") { edit = true }, Arrangement.Center, Alignment.CenterHorizontally) { Text(fr(value), style = T.number, maxLines = 1); Text(unit, style = T.small) }
            IconBtn(Icons.Rounded.Add, "Augmenter : $label", bg = C.line, enabled = value < range.endInclusive) { onChange((value + step).coerceIn(range)) }
        }
    }
    if (edit) { var s by remember { mutableStateOf(fr(value).replace("\u202f", "")) }; val v = parseNumber(s); val ok = v != null && v in range
        AlertDialog({ edit = false }, { TextButton({ onChange(v!!); edit = false }, enabled = ok) { Text("Valider") } }, dismissButton = { TextButton({ edit = false }) { Text("Annuler") } }, title = { Text(label) }, text = { NumberField(s, { s = it }, label, unit, error = if (ok) null else "Entre ${fr(range.start)} et ${fr(range.endInclusive)}.", ime = ImeAction.Done) }) }
}
@Composable fun Confirm(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) = AlertDialog(onDismiss, { TextButton({ onDismiss(); onConfirm() }) { Text(confirm) } }, dismissButton = { TextButton(onDismiss) { Text("Annuler") } }, title = { Text(title) }, text = { Text(text, style = T.body) })
@Composable fun Sheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) = ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(true), containerColor = C.deep, dragHandle = { BottomSheetDefaults.DragHandle(color = C.grey) }) { Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(start = 16.dp, end = 16.dp, bottom = 24.dp), Arrangement.spacedBy(12.dp), content = content) }
@Composable fun Toggle(title: String, text: String?, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) = Row(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Switch) { onChange(!on) }.semantics(true) { toggleableState = androidx.compose.ui.state.ToggleableState(on) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f).padding(end = 12.dp)) { Text(title, style = T.strong); if (text != null) Text(text, style = T.small) }; Switch(on, null, colors = SwitchDefaults.colors(checkedTrackColor = C.orange, checkedThumbColor = C.black, uncheckedTrackColor = C.line, uncheckedThumbColor = C.grey, uncheckedBorderColor = C.line)) }
@Composable fun Line(label: String, value: String, modifier: Modifier = Modifier, strong: Boolean = false) = FlowRow(modifier.fillMaxWidth().padding(vertical = 5.dp), Arrangement.SpaceBetween) { Text(label, Modifier.padding(end = 10.dp), style = if (strong) T.strong else T.body); Text(value, style = T.strong, color = if (strong) C.orange else C.white) }
@Composable fun Divider() = HorizontalDivider(color = C.line)
@Composable fun Row2(content: @Composable RowScope.() -> Unit) = Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), Arrangement.spacedBy(12.dp), content = content)
@Composable fun DateField(label: String, date: java.time.LocalDate?, modifier: Modifier = Modifier, error: String? = null, max: java.time.LocalDate = java.time.LocalDate.now(), onPick: (java.time.LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) { Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).clip(RoundedCornerShape(14.dp)).background(C.deep).border(1.dp, if (error != null) C.danger else Color(0xFF4A4A4A), RoundedCornerShape(14.dp)).clickable(role = Role.Button) { open = true }.padding(16.dp, 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Column { Text(label, style = T.small); if (date != null) Text(date.long(), style = T.strong) }; Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(22.dp), C.grey) }; if (error != null) Text(error, Modifier.padding(16.dp, 4.dp), style = T.small, color = C.danger) }
    if (open) { val st = rememberDatePickerState((date ?: max).toEpochDay() * 86_400_000, selectableDates = object : SelectableDates { override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= max.toEpochDay() * 86_400_000; override fun isSelectableYear(year: Int) = year <= max.year }, yearRange = 1930..max.year); DatePickerDialog({ open = false }, { TextButton({ st.selectedDateMillis?.let { onPick(java.time.LocalDate.ofEpochDay(it / 86_400_000)) }; open = false }) { Text("Valider") } }, dismissButton = { TextButton({ open = false }) { Text("Annuler") } }) { DatePicker(st) } }
}

private val french = java.util.Locale.FRENCH
fun java.time.LocalDate.long(): String = (if (dayOfMonth == 1) "1er " else "$dayOfMonth ") + format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", french))
fun java.time.LocalDate.short(): String = format(java.time.format.DateTimeFormatter.ofPattern("d MMM", french))
fun java.time.LocalDate.weekday(): String = format(java.time.format.DateTimeFormatter.ofPattern("EEEE", french)).replaceFirstChar { it.uppercase() }
fun Long.date(): java.time.LocalDate = java.time.Instant.ofEpochMilli(this).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
fun Long.time(): String = java.time.Instant.ofEpochMilli(this).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
val dayLetters = listOf("L", "M", "M", "J", "V", "S", "D"); val dayNames = listOf("Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche")
@Composable fun DayPicker(days: Set<Int>, onChange: (Set<Int>) -> Unit, modifier: Modifier = Modifier) = Row(modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) { (1..7).forEach { d -> val on = d in days; Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(if (on) C.orange else C.line).selectable(on, role = Role.Checkbox) { onChange(if (on) days - d else days + d) }.semantics { contentDescription = dayNames[d - 1] }, Alignment.Center) { Text(dayLetters[d - 1], style = T.button, color = if (on) C.black else C.white) } } }
fun Double.r(): Int = roundToInt()
