package com.alquran.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.alquran.app.R
import com.alquran.data.MetalRepository
import com.alquran.data.Settings
import com.alquran.data.SettingsRepository
import com.alquran.data.UserRepository
import com.alquran.data.user.MetalPrice
import com.alquran.data.user.ZakatRecord
import com.alquran.design.LocalArabicUi
import com.alquran.design.PaperCard
import com.alquran.design.SectionTitle
import com.alquran.design.num
import com.alquran.domain.Amounts
import com.alquran.domain.HawlState
import com.alquran.domain.HijriDate
import com.alquran.domain.Metal
import com.alquran.domain.NisabWeight
import com.alquran.domain.School
import com.alquran.domain.Zakat
import com.alquran.domain.ZakatInput
import com.alquran.domain.ZakatItem
import com.alquran.domain.ZakatLine
import com.alquran.domain.ZakatResult
import com.alquran.domain.ZakatRules
import com.alquran.domain.ZakatStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Currency
import java.util.Locale
import javax.inject.Inject

enum class HawlChoice(val label: Int) { YES(R.string.hawl_yes), NO(R.string.hawl_no), DATE(R.string.hawl_date), UNKNOWN(R.string.hawl_unknown) }

/** Saisie du calculateur. Les textes sont gardés tels que saisis. Une règle nulle suit l'école choisie. */
@Serializable
data class ZakatForm(
    val amounts: Map<ZakatItem, String> = emptyMap(), val metal: Metal = Metal.GOLD, val weight: NisabWeight = NisabWeight.COMMON, val gold: String = "", val silver: String = "",
    val hawl: HawlChoice = HawlChoice.UNKNOWN, val start: Long? = null, val debts: Boolean? = null, val worn: Boolean? = null, val receivables: Boolean? = null, val recent: Boolean? = null,
) { fun rules(s: School?) = ZakatRules.of(s).let { ZakatRules(debts ?: it.debts, worn ?: it.worn, receivables ?: it.receivables, recent ?: it.recent) } }
@Serializable data class FitrForm(val people: Int = 1, val money: Boolean = false, val kilos: String = "2,5", val price: String = "", val perPerson: String = "")
/** Contenu conservé avec un calcul enregistré : tout ce qu'il faut pour le relire et le reprendre à l'identique. */
@Serializable data class ZakatDetail(val form: ZakatForm? = null, val fitr: FitrForm? = null, val school: School? = null, val pricePerGram: String = "", val priceDate: String = "", val day: Long = 0)

data class ZakatUi(
    val form: ZakatForm, val fitr: FitrForm, val currency: String, val school: School?, val rules: ZakatRules, val gold: BigDecimal?, val silver: BigDecimal?, val priceDate: LocalDate?, val old: Boolean, val result: ZakatResult, val invalid: Set<ZakatItem>,
    val today: LocalDate, val hawlEnd: LocalDate?, val refreshing: Boolean, val refreshFailed: Boolean, val saved: Boolean, val records: List<ZakatRecord>, val hijriAdjust: Int,
) {
    val decimals get() = decimalsOf(currency); val price get() = if (form.metal == Metal.GOLD) gold else silver; val filled get() = result.lines.isNotEmpty()
    val manual get() = if (form.metal == Metal.GOLD) form.gold.isNotBlank() else form.silver.isNotBlank()
}
fun decimalsOf(code: String) = runCatching { Currency.getInstance(code).defaultFractionDigits }.getOrDefault(2).coerceAtLeast(0)
/** Monnaie choisie, sinon celle du pays de la ville des horaires de prière, sinon l'euro. */
fun currencyOf(s: Settings) = s.currency.ifEmpty { s.place?.let { p -> runCatching { Currency.getInstance(Locale.Builder().setRegion(p.country).build())?.currencyCode }.getOrNull() }?.takeIf { it in MetalRepository.CURRENCIES } ?: "EUR" }

private data class Remote(val busy: Boolean = false, val failed: Boolean = false, val saved: Boolean = false)
private data class Prefs(val currency: String, val school: School?, val hijri: Int)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class ZakatViewModel @Inject constructor(private val saved: SavedStateHandle, private val user: UserRepository, private val settings: SettingsRepository, private val metals: MetalRepository, private val clock: Clock) : ViewModel() {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val form = saved.getStateFlow("form", json.encodeToString(ZakatForm())); private val fitr = saved.getStateFlow("fitr", json.encodeToString(FitrForm())); private val remote = MutableStateFlow(Remote())
    private val prefs = settings.flow.map { Prefs(currencyOf(it), it.school, it.hijriAdjust) }.distinctUntilChanged()
    private val priced = prefs.flatMapLatest { p -> metals.prices(p.currency).map { p to it } }
    val state = combine(combine(form, fitr) { a, b -> json.decodeFromString<ZakatForm>(a) to json.decodeFromString<FitrForm>(b) }, priced, remote, user.dao.zakatRecords()) { (f, x), (p, m), r, rec -> build(f, x, p, m, r, rec) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init { viewModelScope.launch { val c = currencyOf(settings.get()); val last = metals.prices(c).first().minOfOrNull { it.fetchedAt }; if (last == null || clock.millis() - last > 20 * 3_600_000L) refresh() } }

    private fun build(f: ZakatForm, x: FitrForm, p: Prefs, m: List<MetalPrice>, r: Remote, rec: List<ZakatRecord>): ZakatUi {
        val dec = decimalsOf(p.currency); val today = LocalDate.now(clock); val by = m.associateBy { it.metal }
        fun price(manual: String, k: Metal) = Amounts.parse(manual, 4) ?: by[k.name]?.let { BigDecimal.valueOf(it.perGram).setScale(4, java.math.RoundingMode.HALF_UP) }
        val g = price(f.gold, Metal.GOLD); val s = price(f.silver, Metal.SILVER); val parsed = f.amounts.filterValues { it.isNotBlank() }.mapValues { Amounts.parse(it.value, dec) }
        val end = f.start?.let { Zakat.hawlEnd(LocalDate.ofEpochDay(it), p.hijri) }
        val hawl = when (f.hawl) { HawlChoice.YES -> HawlState.COMPLETE; HawlChoice.NO -> HawlState.NOT_YET; HawlChoice.UNKNOWN -> HawlState.UNKNOWN; HawlChoice.DATE -> if (end == null) HawlState.UNKNOWN else if (today >= end) HawlState.COMPLETE else HawlState.NOT_YET }
        val rules = f.rules(p.school); val res = Zakat.compute(ZakatInput(parsed.mapNotNull { (k, v) -> v?.let { k to it } }.toMap(), f.metal, f.weight, if (f.metal == Metal.GOLD) g else s, hawl, rules), dec)
        val date = by[f.metal.name]?.date?.let(LocalDate::parse)
        return ZakatUi(f, x, p.currency, p.school, rules, g, s, date, date != null && date < today.minusDays(7), res, parsed.filterValues { it == null }.keys, today, end, r.busy, r.failed, r.saved, rec, p.hijri)
    }
    fun edit(f: ZakatForm.() -> ZakatForm) { remote.value = remote.value.copy(saved = false); saved["form"] = json.encodeToString(json.decodeFromString<ZakatForm>(form.value).f()) }
    fun fitr(f: FitrForm.() -> FitrForm) { remote.value = remote.value.copy(saved = false); saved["fitr"] = json.encodeToString(json.decodeFromString<FitrForm>(fitr.value).f()) }
    /** Un changement de monnaie efface les prix saisis à la main, qui n'auraient plus de sens. */
    fun currency(c: String) { edit { copy(gold = "", silver = "") }; viewModelScope.launch { settings.update { it.copy(currency = c) } } }
    /** Un changement d'école rétablit ses règles. */
    fun school(s: School?) { edit { copy(debts = null, worn = null, receivables = null, recent = null) }; viewModelScope.launch { settings.update { it.copy(school = s) } } }
    fun refresh() { if (remote.value.busy) return; remote.value = remote.value.copy(busy = true, failed = false); viewModelScope.launch { val ok = metals.refresh(); remote.value = remote.value.copy(busy = false, failed = !ok) } }
    fun save() {
        val s = state.value ?: return; if (!s.filled || s.invalid.isNotEmpty() || s.price == null || remote.value.saved) return; remote.value = remote.value.copy(saved = true)
        val f = s.form.copy(debts = s.rules.debts, worn = s.rules.worn, receivables = s.rules.receivables, recent = s.rules.recent)
        viewModelScope.launch { user.saveZakat("mal", s.result.status.name, s.currency, s.result.base.toPlainString(), s.result.nisab?.toPlainString().orEmpty(), s.result.due.toPlainString(), json.encodeToString(ZakatDetail(f, null, s.school, s.price!!.toPlainString(), if (s.manual) "" else s.priceDate?.toString().orEmpty(), s.today.toEpochDay()))) }
    }
    fun saveFitr(total: BigDecimal, food: BigDecimal?) { val s = state.value ?: return; if (remote.value.saved) return; remote.value = remote.value.copy(saved = true); viewModelScope.launch { user.saveZakat("fitr", if (food != null) "FOOD" else "MONEY", s.currency, food?.toPlainString().orEmpty(), "", total.toPlainString(), json.encodeToString(ZakatDetail(null, s.fitr, s.school, day = s.today.toEpochDay()))) } }
    fun detail(r: ZakatRecord) = runCatching { json.decodeFromString<ZakatDetail>(r.detail) }.getOrDefault(ZakatDetail())
    fun lines(r: ZakatRecord): ZakatResult? = detail(r).let { d -> d.form?.let { f -> Zakat.compute(ZakatInput(f.amounts.mapNotNull { (k, v) -> Amounts.parse(v, decimalsOf(r.currency))?.let { k to it } }.toMap(), f.metal, f.weight, BigDecimal(d.pricePerGram), HawlState.COMPLETE, f.rules(d.school)), decimalsOf(r.currency)) } }
    /** Reprend les montants et les règles, avec les prix actuels. */
    fun reuse(r: ZakatRecord) { val d = detail(r); d.form?.let { f -> edit { f.copy(gold = "", silver = "", hawl = HawlChoice.UNKNOWN, start = null) } }; d.fitr?.let { f -> fitr { f } }; viewModelScope.launch { settings.update { it.copy(currency = r.currency) } } }
    fun delete(id: Long) { viewModelScope.launch { user.dao.removeZakat(id) } }
}

@Composable
fun money(v: BigDecimal, code: String): String { val l = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]; val ar = LocalArabicUi.current; val f = remember(l, code) { NumberFormat.getNumberInstance(if (ar) Locale.ROOT else l).apply { minimumFractionDigits = decimalsOf(code); maximumFractionDigits = decimalsOf(code) } }; return num(f.format(v)).replace('\u202F', '\u00A0') + "\u00A0" + currencyLabel(code) }
@Composable fun currencyLabel(code: String) = when (code) { "XAF" -> t(R.string.cur_xaf); "XOF" -> t(R.string.cur_xof); else -> code }
@Composable private fun day(d: LocalDate) = num(d.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(androidx.compose.ui.platform.LocalConfiguration.current.locales[0])))
@Composable private fun hijri(d: LocalDate, adjust: Int) = HijriDate.of(d, adjust).let { t(R.string.hijri_date, it.day, loc(it.monthFr, it.monthAr), it.year) }

private fun itemLabel(i: ZakatItem) = when (i) { ZakatItem.CASH -> R.string.z_cash; ZakatItem.BANK -> R.string.z_bank; ZakatItem.GOLD -> R.string.z_gold; ZakatItem.SILVER -> R.string.z_silver; ZakatItem.WORN -> R.string.z_worn; ZakatItem.GOODS -> R.string.z_goods; ZakatItem.INVESTMENTS -> R.string.z_invest; ZakatItem.RECEIVABLES -> R.string.z_receivables; ZakatItem.RECENT -> R.string.z_recent; ZakatItem.DEBTS -> R.string.z_debts }
private fun itemHint(i: ZakatItem) = when (i) { ZakatItem.CASH -> R.string.z_cash_h; ZakatItem.BANK -> R.string.z_bank_h; ZakatItem.GOLD -> R.string.z_gold_h; ZakatItem.SILVER -> R.string.z_silver_h; ZakatItem.WORN -> R.string.z_worn_h; ZakatItem.GOODS -> R.string.z_goods_h; ZakatItem.INVESTMENTS -> R.string.z_invest_h; ZakatItem.RECEIVABLES -> R.string.z_receivables_h; ZakatItem.RECENT -> R.string.z_recent_h; ZakatItem.DEBTS -> R.string.z_debts_h }

@Composable
private fun NumberField(value: String, label: String, tag: String, error: Boolean = false, support: String? = null, set: (String) -> Unit) =
    OutlinedTextField(value, { v -> set(v.take(24)) }, Modifier.fillMaxWidth().testTag(tag), label = { Text(label) }, supportingText = support?.let { { Text(it) } }, isError = error, singleLine = true, shape = MaterialTheme.shapes.medium, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next))

@Composable
fun ZakatScreen(tab: Int, go: (Any) -> Unit, back: () -> Unit, vm: ZakatViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); var page by rememberSaveable { mutableStateOf(tab) }; val s = state
    Page(t(R.string.zakat_calculator), back) { p ->
        Column(Modifier.padding(p)) {
            PageTabs(page, listOf(R.string.zakat_tab, R.string.fitr_tab, R.string.zakat_history)) { page = it }
            val none = androidx.compose.foundation.layout.PaddingValues(0.dp)
            if (s == null) Loading() else when (page) { 0 -> MalTab(s, vm, none, go); 1 -> FitrTab(s, vm, none, go); else -> HistoryTab(s, vm, none) { page = it } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MalTab(s: ZakatUi, vm: ZakatViewModel, p: androidx.compose.foundation.layout.PaddingValues, go: (Any) -> Unit) {
    var currency by remember { mutableStateOf(false) }; var weigh by remember { mutableStateOf<ZakatItem?>(null) }; var date by remember { mutableStateOf(false) }; var prices by rememberSaveable { mutableStateOf(false) }
    ListPage(p, gap = 16.dp) {
        item { Text(t(R.string.zakat_intro)) }
        item { SectionTitle(t(R.string.zakat_currency)); NavRow(currencyLabel(s.currency), t(R.string.zakat_currency_text), onClick = { currency = true }) }
        item { SectionTitle(t(R.string.school_title)); Meta(t(R.string.zakat_school_text)); Gap(6.dp); SchoolChoice(s.school, vm::school) }
        item {
            SectionTitle(t(R.string.zakat_assets)); Meta(t(R.string.zakat_assets_text)); Gap(8.dp)
            ZakatItem.entries.forEach { i ->
                val v = s.form.amounts[i].orEmpty(); val bad = i in s.invalid
                NumberField(v, t(itemLabel(i)), "amount_$i", bad, if (bad) t(R.string.amount_invalid) else Amounts.parse(v, s.decimals)?.let { money(it, s.currency) } ?: t(itemHint(i))) { x -> vm.edit { copy(amounts = amounts + (i to x)) } }
                if (i == ZakatItem.GOLD || i == ZakatItem.SILVER || i == ZakatItem.WORN) TextButton({ weigh = i }, contentPadding = p) { Text(t(R.string.from_weight)) } else Gap(4.dp)
            }
        }
        item {
            SectionTitle(t(R.string.zakat_rules)); Meta(t(R.string.zakat_rules_text)); val r = s.rules
            SwitchRow(t(R.string.rule_debts), r.debts, t(R.string.rule_debts_text)) { vm.edit { copy(debts = it) } }; SwitchRow(t(R.string.rule_worn), r.worn, t(R.string.rule_worn_text)) { vm.edit { copy(worn = it) } }
            SwitchRow(t(R.string.rule_receivables), r.receivables, t(R.string.rule_receivables_text)) { vm.edit { copy(receivables = it) } }; SwitchRow(t(R.string.rule_recent), r.recent, t(R.string.rule_recent_text)) { vm.edit { copy(recent = it) } }
        }
        item {
            SectionTitle(t(R.string.nisab)); Meta(t(R.string.nisab_text)); Gap(6.dp)
            Choices(Metal.entries, s.form.metal, { t(if (it == Metal.GOLD) R.string.nisab_gold else R.string.nisab_silver) }) { vm.edit { copy(metal = it) } }
            Choices(NisabWeight.entries, s.form.weight, { t(R.string.grams, it.grams(s.form.metal).toPlainString().replace('.', ',')) }) { vm.edit { copy(weight = it) } }
            Gap(6.dp)
            PaperCard(Modifier.fillMaxWidth().testTag("prices")) {
                Text(t(R.string.metal_prices), style = MaterialTheme.typography.titleMedium)
                if (s.gold != null) Text(t(R.string.price_gold, money(s.gold, s.currency))); if (s.silver != null) Text(t(R.string.price_silver, money(s.silver, s.currency)))
                if (s.priceDate != null) Meta(t(R.string.price_date, day(s.priceDate))); if (s.manual) Meta(t(R.string.price_manual)); if (s.old && !s.manual) Meta(t(R.string.price_old), color = MaterialTheme.colorScheme.error)
                if (s.gold == null && s.silver == null && !s.refreshing) Text(t(R.string.price_none)); if (s.refreshFailed) Meta(t(R.string.price_failed), color = MaterialTheme.colorScheme.error)
                Row { TextButton(vm::refresh, enabled = !s.refreshing, contentPadding = p) { Text(t(if (s.refreshing) R.string.price_refreshing else R.string.price_refresh)) }; Gap(20.dp); TextButton({ prices = !prices }, contentPadding = p) { Text(t(if (prices) R.string.reduce else R.string.price_edit)) } }
                if (prices) { NumberField(s.form.gold, t(R.string.price_gold_field), "price_gold", s.form.gold.isNotBlank() && Amounts.parse(s.form.gold, 4) == null) { v -> vm.edit { copy(gold = v) } }; NumberField(s.form.silver, t(R.string.price_silver_field), "price_silver", s.form.silver.isNotBlank() && Amounts.parse(s.form.silver, 4) == null) { v -> vm.edit { copy(silver = v) } } }
                Meta(t(R.string.price_source))
            }
        }
        item {
            SectionTitle(t(R.string.hawl)); Meta(t(R.string.hawl_text))
            HawlChoice.entries.forEach { h -> RadioRow(t(h.label), if (h == HawlChoice.DATE && s.form.start != null) LocalDate.ofEpochDay(s.form.start).let { day(it) + ", " + hijri(it, s.hijriAdjust) } else null, s.form.hawl == h) { vm.edit { copy(hawl = h) }; if (h == HawlChoice.DATE) date = true } }
            if (s.form.hawl == HawlChoice.DATE && s.hawlEnd != null) Meta(t(R.string.hawl_end, day(s.hawlEnd), hijri(s.hawlEnd, s.hijriAdjust)), color = MaterialTheme.colorScheme.secondary)
        }
        item { if (s.filled) ResultCard(s, vm) else PaperCard(Modifier.fillMaxWidth()) { Text(t(R.string.zakat_empty)) } }
        item { Meta(t(R.string.zakat_not_covered)); TextButton({ go(GuideModuleRoute("zakat")) }, contentPadding = p) { Text(t(R.string.zakat_learn)) } }
    }
    if (currency) Sheet({ currency = false }) { Text(t(R.string.zakat_currency), style = MaterialTheme.typography.titleLarge); MetalRepository.CURRENCIES.forEach { c -> RadioRow(currencyLabel(c), runCatching { Currency.getInstance(c).getDisplayName(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]) }.getOrNull(), c == s.currency) { vm.currency(c); currency = false } } }
    weigh?.let { i -> WeightSheet(i, s, { weigh = null }) { v -> vm.edit { copy(amounts = amounts + (i to v)) } } }
    if (date) {
        val st = rememberDatePickerState(s.form.start?.let { it * 86_400_000L }, yearRange = s.today.year - 5..s.today.year, selectableDates = object : androidx.compose.material3.SelectableDates { override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= s.today.toEpochDay() * 86_400_000L })
        DatePickerDialog({ date = false }, confirmButton = { TextButton({ st.selectedDateMillis?.let { ms -> vm.edit { copy(start = Math.floorDiv(ms, 86_400_000L)) } }; date = false }, enabled = st.selectedDateMillis != null) { Text(t(R.string.ok)) } }, dismissButton = { TextButton({ date = false }) { Text(t(R.string.cancel)) } }) { DatePicker(st) }
    }
}

/** Valeur d'un métal d'après son poids et son titre. Seul le métal pur est compté. */
@Composable
private fun WeightSheet(item: ZakatItem, s: ZakatUi, close: () -> Unit, ok: (String) -> Unit) {
    val gold = item != ZakatItem.SILVER; val price = if (gold) s.gold else s.silver; var grams by rememberSaveable { mutableStateOf("") }; var karat by rememberSaveable { mutableStateOf(if (gold) 18 else 925) }
    val g = Amounts.parse(grams, 3); val fine = if (gold) Zakat.karats(karat) else BigDecimal(karat).movePointLeft(3); val value = if (g != null && price != null) Zakat.metalValue(g, fine, price, s.decimals) else null
    FieldSheet(t(itemLabel(item)), close, value != null, { ok(value!!.toPlainString()); close() }) {
        Column {
            NumberField(grams, t(R.string.weight_grams), "grams", grams.isNotBlank() && g == null) { grams = it }
            Text(t(if (gold) R.string.karats else R.string.fineness)); Choices(if (gold) listOf(24, 22, 21, 18, 14, 9) else listOf(999, 925, 800), karat, { "$it" }) { karat = it }
            if (price == null) Meta(t(R.string.price_none), color = MaterialTheme.colorScheme.error) else if (g != null && value != null) Text(t(R.string.weight_value, num(g.multiply(fine).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().replace('.', ',')), money(value, s.currency)), Modifier.testTag("weight_value"))
        }
    }
}

/** Libellé et montant sur une ligne. Si la place manque, avec de gros caractères par exemple, le montant passe dessous. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AmountRow(amount: String, style: androidx.compose.ui.text.TextStyle, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface, label: @Composable () -> Unit) =
    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) { androidx.compose.foundation.layout.Box(Modifier.padding(end = 10.dp).widthIn(max = 130.dp)) { label() }; Text(amount, style = style, color = color) }
@Composable
private fun LineRow(l: ZakatLine, currency: String) = AmountRow((if (l.effect < 0) "\u2212\u00A0" else "") + money(l.amount, currency), MaterialTheme.typography.bodyMedium, if (l.effect == 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface) {
    Column { Text(t(itemLabel(l.item)), style = MaterialTheme.typography.bodyMedium); if (l.effect == 0) Meta(t(if (l.item == ZakatItem.RECENT) R.string.line_joined else R.string.line_ignored)) }
}
@Composable private fun Total(label: String, value: String) = AmountRow(value, MaterialTheme.typography.titleSmall) { Text(label, style = MaterialTheme.typography.titleSmall) }

@Composable
private fun statusText(r: ZakatResult) = t(when (r.status) { ZakatStatus.NO_PRICE -> R.string.st_no_price; ZakatStatus.BELOW_NISAB -> R.string.st_below; ZakatStatus.HAWL_PENDING -> R.string.st_pending; ZakatStatus.HAWL_UNKNOWN -> R.string.st_unknown; ZakatStatus.DUE -> R.string.st_due })

@Composable
private fun ResultCard(s: ZakatUi, vm: ZakatViewModel) {
    val r = s.result; val cs = MaterialTheme.colorScheme; val c = s.currency
    Column(Modifier.testTag("result"), Arrangement.spacedBy(12.dp)) {
        PaperCard(Modifier.fillMaxWidth(), color = cs.primaryContainer, border = false, padding = 20.dp) {
            Text(statusText(r), style = MaterialTheme.typography.titleMedium); Gap(6.dp)
            if (r.status == ZakatStatus.DUE) Text(money(r.due, c), Modifier.testTag("due"), style = MaterialTheme.typography.headlineMedium)
            else if (r.estimate.signum() > 0) { Meta(t(R.string.zakat_estimate)); Text(money(r.estimate, c), Modifier.testTag("estimate"), style = MaterialTheme.typography.headlineSmall) }
        }
        PaperCard(Modifier.fillMaxWidth()) {
            Text(t(R.string.detail_1), style = MaterialTheme.typography.titleMedium, color = cs.primary); r.lines.forEach { LineRow(it, c) }; HorizontalDivider(color = cs.outlineVariant); Total(t(R.string.zakat_base), money(r.base, c)); Gap(12.dp)
            Text(t(R.string.detail_2), style = MaterialTheme.typography.titleMedium, color = cs.primary)
            if (r.nisab != null && s.price != null) { Text(t(R.string.detail_nisab, s.form.weight.grams(s.form.metal).toPlainString().replace('.', ','), money(s.price!!, c), money(r.nisab!!, c)), style = MaterialTheme.typography.bodyMedium); Total(t(if (r.base >= r.nisab) R.string.nisab_reached else R.string.nisab_not_reached), money(r.nisab!!, c)) } else Text(t(R.string.st_no_price), style = MaterialTheme.typography.bodyMedium)
            Gap(12.dp); Text(t(R.string.detail_3), style = MaterialTheme.typography.titleMedium, color = cs.primary)
            Text(when { s.form.hawl == HawlChoice.DATE && s.hawlEnd != null -> t(if (s.today >= s.hawlEnd) R.string.hawl_reached else R.string.hawl_waiting, day(s.hawlEnd)); s.form.hawl == HawlChoice.YES -> t(R.string.hawl_ok); s.form.hawl == HawlChoice.NO -> t(R.string.hawl_not_ok); else -> t(R.string.hawl_to_check) }, style = MaterialTheme.typography.bodyMedium)
            Gap(12.dp); Text(t(R.string.detail_4), style = MaterialTheme.typography.titleMedium, color = cs.primary)
            Text(if (r.estimate.signum() > 0) t(R.string.detail_rate, money(r.base, c), money(r.estimate, c)) else t(R.string.detail_none), style = MaterialTheme.typography.bodyMedium)
        }
        PaperCard(Modifier.fillMaxWidth(), color = cs.secondaryContainer, border = false) { Text(t(R.string.explain_title), style = MaterialTheme.typography.titleMedium, color = cs.onSecondaryContainer); Text(t(R.string.explain_text) + " " + t(if (s.form.metal == Metal.GOLD) R.string.explain_gold else R.string.explain_silver), color = cs.onSecondaryContainer, style = MaterialTheme.typography.bodyMedium) }
        Button(vm::save, Modifier.fillMaxWidth().testTag("save"), enabled = !s.saved && s.invalid.isEmpty() && r.status != ZakatStatus.NO_PRICE) { Text(t(if (s.saved) R.string.zakat_saved else R.string.zakat_save)) }
    }
}

@Composable
private fun FitrTab(s: ZakatUi, vm: ZakatViewModel, p: androidx.compose.foundation.layout.PaddingValues, go: (Any) -> Unit) {
    val f = s.fitr; val kilos = Amounts.parse(f.kilos, 2); val price = Amounts.parse(f.price, s.decimals); val per = Amounts.parse(f.perPerson, s.decimals)
    val food = if (!f.money && kilos != null && kilos.signum() > 0) Zakat.fitrFood(f.people, kilos) else null; val total = if (f.money) per?.takeIf { it.signum() > 0 }?.let { Zakat.fitrMoney(f.people, it, s.decimals) } else if (food != null && price != null) price.multiply(food).setScale(s.decimals, java.math.RoundingMode.HALF_UP) else null
    ListPage(p, gap = 16.dp) {
        item { Text(t(R.string.fitr_intro)) }
        item {
            SectionTitle(t(R.string.fitr_people)); Meta(t(R.string.fitr_people_text))
            Row(verticalAlignment = Alignment.CenterVertically) { IcButton(R.drawable.ic_remove, t(R.string.fitr_less), { vm.fitr { copy(people = (people - 1).coerceAtLeast(1)) } }, enabled = f.people > 1); Text(num(f.people), Modifier.padding(horizontal = 16.dp).testTag("people"), style = MaterialTheme.typography.headlineMedium); IcButton(R.drawable.ic_add, t(R.string.fitr_more), { vm.fitr { copy(people = (people + 1).coerceAtMost(99)) } }, enabled = f.people < 99) }
        }
        item { SectionTitle(t(R.string.fitr_mode)); RadioRow(t(R.string.fitr_food), t(R.string.fitr_food_text), !f.money) { vm.fitr { copy(money = false) } }; RadioRow(t(R.string.fitr_money), t(R.string.fitr_money_text), f.money) { vm.fitr { copy(money = true) } } }
        item {
            if (f.money) { Meta(t(R.string.fitr_amount_text)); Gap(6.dp); NumberField(f.perPerson, t(R.string.fitr_amount), "per_person", f.perPerson.isNotBlank() && per == null, per?.let { money(it, s.currency) }) { v -> vm.fitr { copy(perPerson = v) } } }
            else {
                Text(t(R.string.fitr_kilos)); Choices(listOf("2,5", "3"), f.kilos, { it }) { v -> vm.fitr { copy(kilos = v) } }
                NumberField(f.kilos, t(R.string.fitr_kilos_field), "kilos", kilos == null || kilos.signum() == 0) { v -> vm.fitr { copy(kilos = v) } }; NumberField(f.price, t(R.string.fitr_price), "kilo_price", f.price.isNotBlank() && price == null, price?.let { money(it, s.currency) } ?: t(R.string.fitr_price_text)) { v -> vm.fitr { copy(price = v) } }
            }
        }
        item {
            PaperCard(Modifier.fillMaxWidth().testTag("fitr_result"), color = MaterialTheme.colorScheme.primaryContainer, border = false, padding = 20.dp) {
                if (food != null) { Text(t(R.string.fitr_total_food, num(food.toPlainString().replace('.', ','))), style = MaterialTheme.typography.headlineSmall); Meta(t(R.string.fitr_detail_food, f.people, f.kilos)); if (total != null) Text(t(R.string.fitr_equivalent, money(total, s.currency))) }
                else if (total != null) { Text(money(total, s.currency), style = MaterialTheme.typography.headlineSmall); Meta(t(R.string.fitr_detail_money, f.people, money(per!!, s.currency))) } else Text(t(R.string.fitr_fill))
            }
            Gap(12.dp); Button({ vm.saveFitr(total ?: BigDecimal.ZERO, food) }, Modifier.fillMaxWidth().testTag("save_fitr"), enabled = !s.saved && (food != null || total != null)) { Text(t(if (s.saved) R.string.zakat_saved else R.string.zakat_save)) }
        }
        item { Meta(t(R.string.fitr_time)); TextButton({ go(GuideStepRoute("zakat_14")) }, contentPadding = p) { Text(t(R.string.fitr_learn)) } }
    }
}

@Composable
private fun HistoryTab(s: ZakatUi, vm: ZakatViewModel, p: androidx.compose.foundation.layout.PaddingValues, show: (Int) -> Unit) {
    var open by remember { mutableStateOf<ZakatRecord?>(null) }; var delete by remember { mutableStateOf<Long?>(null) }
    @Composable fun title(r: ZakatRecord) = if (r.status == "FOOD") t(R.string.fitr_total_food, num(BigDecimal(r.base).toPlainString().replace('.', ','))) else money(BigDecimal(r.due), r.currency)
    ListPage(p) {
        if (s.records.isEmpty()) { item { Empty(t(R.string.zakat_history_empty)) }; return@ListPage }
        item { Meta(t(R.string.zakat_history_text)) }
        items(s.records, key = { it.id }) { r ->
            PaperCard(Modifier.fillMaxWidth().testTag("record"), onClick = { open = r }) {
                Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Meta(t(if (r.kind == "mal") R.string.zakat_tab else R.string.fitr_tab) + ", " + shortDate(r.at)); Text(title(r), style = MaterialTheme.typography.titleLarge); if (r.kind == "mal") Meta(statusText(ZakatResult(emptyList(), BigDecimal.ZERO, null, runCatching { ZakatStatus.valueOf(r.status) }.getOrDefault(ZakatStatus.NO_PRICE), BigDecimal.ZERO, BigDecimal.ZERO))) }; IcButton(R.drawable.ic_delete, t(R.string.delete), { delete = r.id }) }
            }
        }
    }
    delete?.let { id -> Confirm(t(R.string.delete), t(R.string.zakat_delete_confirm), { delete = null }) { vm.delete(id) } }
    open?.let { r ->
        val d = remember(r) { vm.detail(r) }; val l = remember(r) { vm.lines(r) }
        Sheet({ open = null }) {
            Meta(shortDate(r.at)); Text(title(r), style = MaterialTheme.typography.headlineSmall); Gap(8.dp)
            if (l != null && d.form != null) {
                l.lines.forEach { LineRow(it, r.currency) }; HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant); Total(t(R.string.zakat_base), money(BigDecimal(r.base), r.currency)); if (r.nisab.isNotEmpty()) Total(t(R.string.nisab), money(BigDecimal(r.nisab), r.currency))
                Meta(t(if (d.form.metal == Metal.GOLD) R.string.nisab_gold else R.string.nisab_silver) + ", " + t(R.string.grams, d.form.weight.grams(d.form.metal).toPlainString().replace('.', ','))); Meta(if (d.priceDate.isEmpty()) t(R.string.price_manual) else t(R.string.price_date, day(LocalDate.parse(d.priceDate))))
            }
            d.fitr?.let { f -> Meta(if (f.money) t(R.string.fitr_detail_money, f.people, f.perPerson + "\u00A0" + currencyLabel(r.currency)) else t(R.string.fitr_detail_food, f.people, f.kilos)) }
            Meta(t(d.school?.let { schoolName(it) } ?: R.string.school_none)); Gap(12.dp); OutlinedButton({ vm.reuse(r); open = null; show(if (r.kind == "mal") 0 else 1) }, Modifier.fillMaxWidth()) { Text(t(R.string.zakat_reuse)) }
        }
    }
}
