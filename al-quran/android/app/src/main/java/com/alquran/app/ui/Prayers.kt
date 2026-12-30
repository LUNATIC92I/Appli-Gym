package com.alquran.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.provider.Settings as SystemSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.drawText
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.alquran.app.R
import com.alquran.app.reminders.Reminders
import com.alquran.data.ContentRepository
import com.alquran.data.Place
import com.alquran.data.Settings
import com.alquran.design.PaperCard
import com.alquran.design.SectionTitle
import com.alquran.design.starPath
import com.alquran.domain.City
import com.alquran.domain.HijriDate
import com.alquran.domain.HijriEvent
import com.alquran.domain.Method
import com.alquran.domain.Prayer
import com.alquran.domain.PrayerCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.roundToInt

/** Position approximative, demandée une seule fois à la demande de la personne. Elle ne quitte pas l'appareil. */
class Locator(private val c: Context) {
    @SuppressLint("MissingPermission") // appelé uniquement après accord
    suspend fun current(): Location? {
        val lm = c.getSystemService(LocationManager::class.java)
        val providers = lm.getProviders(true).filter { it != LocationManager.PASSIVE_PROVIDER }
        val fresh = withTimeoutOrNull(12_000) {
            val p = providers.firstOrNull { it == "fused" } ?: providers.firstOrNull { it == LocationManager.NETWORK_PROVIDER } ?: return@withTimeoutOrNull null
            suspendCancellableCoroutine<Location?> { k ->
                val cancel = CancellationSignal(); k.invokeOnCancellation { cancel.cancel() }
                if (Build.VERSION.SDK_INT >= 30) lm.getCurrentLocation(p, cancel, c.mainExecutor) { if (k.isActive) k.resume(it) }
                else { val l = object : android.location.LocationListener { override fun onLocationChanged(x: Location) { if (k.isActive) k.resume(x) }; @Deprecated("") override fun onStatusChanged(a: String?, b: Int, e: android.os.Bundle?) {} ; override fun onProviderEnabled(p: String) {}; override fun onProviderDisabled(p: String) {} }
                    k.invokeOnCancellation { lm.removeUpdates(l) }; @Suppress("DEPRECATION") lm.requestSingleUpdate(p, l, c.mainLooper) }
            }
        }
        return fresh ?: (providers + LocationManager.PASSIVE_PROVIDER).mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
    }
}

@HiltViewModel
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class PlaceViewModel @Inject constructor(private val content: ContentRepository, val clock: Clock, val reminders: Reminders) : ViewModel() {
    val query = MutableStateFlow("")
    val cities = query.mapLatest { delay(150); content.cities(it.trim()) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList<City>())
    /** Le nom de la ville est déduit de la base embarquée, sans service extérieur. */
    suspend fun locate(c: Context): Place? = Locator(c).current()?.let { l -> val n = content.nearest(l.latitude, l.longitude); Place(n?.name ?: "%.2f, %.2f".format(Locale.ROOT, l.latitude, l.longitude), n?.country.orEmpty(), l.latitude, l.longitude, ZoneId.systemDefault().id, true) }
}

@Composable
fun PrayersScreen(go: (Any) -> Unit, vm: PlaceViewModel = hiltViewModel(), sv: SettingsViewModel = hiltViewModel()) {
    val s = LocalSettings.current; var tab by rememberSaveable { mutableIntStateOf(0) }; var pick by rememberSaveable { mutableStateOf(false) }
    Page(t(R.string.prayers), actions = { IcButton(R.drawable.ic_settings, t(R.string.settings), { go(SettingsRoute) }) }) { p ->
        Column(Modifier.fillMaxSize().padding(p)) {
            PageTabs(tab, listOf(R.string.times, R.string.qibla, R.string.calendar)) { tab = it }
            when {
                tab == 2 -> CalendarTab(s, vm.clock, sv)
                s.place == null || pick -> PlacePicker(vm, s.place != null, { pick = false }) { sv.set { copy(place = it) }; pick = false }
                tab == 0 -> TimesTab(s, s.place!!, vm, sv) { pick = true }
                else -> QiblaTab(s.place!!, vm.clock) { pick = true }
            }
        }
    }
}

@Composable
private fun PlacePicker(vm: PlaceViewModel, canClose: Boolean, close: () -> Unit, onPick: (Place) -> Unit) {
    val q by vm.query.collectAsStateWithLifecycle(); val cities by vm.cities.collectAsStateWithLifecycle(); val c = LocalContext.current
    var busy by remember { mutableIntStateOf(0) }; var message by remember { mutableStateOf<Int?>(null) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) busy++ else message = R.string.location_denied }
    LaunchedEffect(busy) { if (busy > 0) { val r = vm.locate(c); if (r != null) onPick(r) else { message = R.string.location_failed; busy = 0 } } }
    ListPage(PaddingValues(0.dp)) {
        item { Text(t(R.string.place_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 8.dp)); Meta(t(R.string.place_text)) }
        item { Button({ message = null; ask.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }, enabled = busy == 0) { Ic(R.drawable.ic_location_on, size = 20.dp); Text(t(if (busy > 0) R.string.locating else R.string.use_location), Modifier.padding(start = 8.dp)) }; message?.let { Meta(t(it), Modifier.padding(top = 6.dp), MaterialTheme.colorScheme.error) } }
        item { OutlinedTextField(q, { vm.query.value = it }, Modifier.fillMaxWidth().testTag("city"), label = { Text(t(R.string.search_city)) }, singleLine = true, shape = MaterialTheme.shapes.medium) }
        if (q.trim().length >= 2 && cities.isEmpty()) item { Meta(t(R.string.no_city)) }
        items(cities.size, key = { cities[it].id }) { i -> val x = cities[i]; NavRow(x.name, Locale("", x.country).getDisplayCountry(LocalConfiguration.current.locales[0]), R.drawable.ic_location_on, { vm.query.value = ""; onPick(Place(x.name, x.country, x.lat, x.lon, x.tz)) }) }
        if (canClose) item { TextButton(close) { Text(t(R.string.cancel)) } }
    }
}

private val HM = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

/** Active un rappel après accord explicite, et explique la marche à suivre en cas de refus. */
@Composable
fun rememberNotificationGate(): (() -> Unit) -> Unit {
    val c = LocalContext.current; var pending by remember { mutableStateOf<(() -> Unit)?>(null) }; var refused by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) pending?.invoke() else refused = true; pending = null }
    if (refused) androidx.compose.material3.AlertDialog({ refused = false }, title = { Text(t(R.string.notif_off_title)) }, text = { Text(t(R.string.notif_off_text)) },
        confirmButton = { TextButton({ refused = false; c.startActivity(Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(SystemSettings.EXTRA_APP_PACKAGE, c.packageName)) }) { Text(t(R.string.open_settings)) } }, dismissButton = { TextButton({ refused = false }) { Text(t(R.string.cancel)) } })
    return { f -> if (Reminders.allowed(c)) f() else if (Build.VERSION.SDK_INT >= 33) { pending = f; ask.launch(Manifest.permission.POST_NOTIFICATIONS) } else refused = true }
}

@Composable
private fun TimesTab(s: Settings, place: Place, vm: PlaceViewModel, sv: SettingsViewModel, change: () -> Unit) {
    val zone = ZoneId.of(place.tz); var now by remember { mutableLongStateOf(vm.clock.millis()) }; var shift by rememberSaveable { mutableIntStateOf(0) }; val gate = rememberNotificationGate()
    LaunchedEffect(Unit) { while (true) { delay(20_000); now = vm.clock.millis() } }
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate(); val date = today.plusDays(shift.toLong())
    val day = remember(s, date) { PrayerCalculator.day(place.lat, place.lon, date, s.method, s.hanafi, s.offsets) }
    val next = PrayerCalculator.next(Instant.ofEpochMilli(now), PrayerCalculator.day(place.lat, place.lon, today, s.method, s.hanafi, s.offsets), PrayerCalculator.day(place.lat, place.lon, today.plusDays(1), s.method, s.hanafi, s.offsets))
    ListPage(PaddingValues(0.dp)) {
        item { NavRow(place.name, t(R.string.change_city), R.drawable.ic_location_on, change) }
        item {
            val h = HijriDate.of(date, s.hijriAdjust)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                IcButton(R.drawable.ic_skip_previous, t(R.string.previous_day), { shift-- })
                Column(Modifier.weight(1f).clickable { shift = 0 }, horizontalAlignment = Alignment.CenterHorizontally) { Text(com.alquran.design.num(date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(LocalConfiguration.current.locales[0]))), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center); Meta(t(R.string.hijri_date, h.day, loc(h.monthFr, h.monthAr), h.year)) }
                IcButton(R.drawable.ic_skip_next, t(R.string.next_day), { shift++ })
            }
        }
        item {
            PaperCard(Modifier.fillMaxWidth(), padding = 4.dp) {
                Prayer.entries.forEach { pr ->
                    val at = day.times.getValue(pr); val isNext = next.prayer == pr && next.at == at; val on = pr in s.prayerAlerts
                    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(if (isNext) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent).padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(t(prayerName(pr)), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = if (pr == Prayer.SUNRISE) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                        Text(com.alquran.design.num(HM.format(at.atZone(zone))), style = MaterialTheme.typography.titleLarge.copy(fontFamily = com.alquran.design.Fonts.Sans), fontWeight = if (isNext) FontWeight.SemiBold else FontWeight.Normal)
                        if (pr == Prayer.SUNRISE) Box(Modifier.size(48.dp))
                        else IcButton(if (on) R.drawable.ic_notifications_fill else R.drawable.ic_notifications, t(if (on) R.string.alert_on else R.string.alert_off, t(prayerName(pr))), { if (on) sv.set { copy(prayerAlerts = prayerAlerts - pr) } else gate { sv.set { copy(prayerAlerts = prayerAlerts + pr) } } }, Modifier.testTag("alert_${pr.name}"), tint = if (on) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { Meta(t(R.string.bell_hint)) }
        if (s.prayerAlerts.isNotEmpty()) item { Text(t(R.string.pre_reminder), style = MaterialTheme.typography.titleMedium); Choices(listOf(0, 5, 10, 15, 30), s.preMinutes, { if (it == 0) t(R.string.none) else t(R.string.minutes, it) }) { v -> sv.set { copy(preMinutes = v) } } }
        if (s.prayerAlerts.isNotEmpty() && !vm.reminders.exactAllowed()) item { ExactAlarmCard() }
        item { Meta(t(R.string.method_line, loc(s.method.labelFr, s.method.labelAr), t(if (s.hanafi) R.string.asr_hanafi else R.string.asr_majority))); Gap(4.dp); Meta(t(R.string.times_disclaimer)) }
    }
}

@Composable
fun ExactAlarmCard() {
    val c = LocalContext.current
    PaperCard(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.secondaryContainer, border = false) { Text(t(R.string.exact_text)); Gap(8.dp); OutlinedButton({ if (Build.VERSION.SDK_INT >= 31) c.startActivity(Intent(SystemSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${c.packageName}"))) }) { Text(t(R.string.exact_allow)) } }
}

@Composable
private fun QiblaTab(place: Place, clock: Clock, change: () -> Unit) {
    val c = LocalContext.current; val sm = remember { c.getSystemService(SensorManager::class.java) }; val sensor = remember { sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }
    var heading by remember { mutableFloatStateOf(0f) }; var accuracy by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_HIGH) }
    val qibla = remember(place) { PrayerCalculator.qibla(place.lat, place.lon).toFloat() }
    DisposableEffect(sensor, place) {
        // Le capteur donne le nord magnétique : la déclinaison locale ramène au nord vrai.
        val decl = GeomagneticField(place.lat.toFloat(), place.lon.toFloat(), 0f, clock.millis()).declination
        val l = object : SensorEventListener {
            private val m = FloatArray(9); private val o = FloatArray(3)
            override fun onSensorChanged(e: SensorEvent) { SensorManager.getRotationMatrixFromVector(m, e.values); SensorManager.getOrientation(m, o); heading = smooth(heading, (Math.toDegrees(o[0].toDouble()).toFloat() + decl + 360) % 360) }
            override fun onAccuracyChanged(x: Sensor?, a: Int) { accuracy = a }
        }
        if (sensor != null) sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(l) }
    }
    val h = if (sensor == null) 0f else heading; val gap = ((qibla - h + 540) % 360) - 180; val aligned = sensor != null && abs(gap) < 4
    val line = MaterialTheme.colorScheme.outline; val soft = MaterialTheme.colorScheme.outlineVariant; val green = MaterialTheme.colorScheme.primary; val gold = MaterialTheme.colorScheme.secondary; val face = MaterialTheme.colorScheme.surfaceContainerLow
    val desc = t(R.string.qibla_angle, qibla.roundToInt())
    val north = androidx.compose.ui.text.rememberTextMeasurer().measure(t(R.string.north), MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
    ListPage(PaddingValues(0.dp)) {
        item { NavRow(place.name, t(R.string.change_city), R.drawable.ic_location_on, change) }
        item {
            Box(Modifier.fillMaxWidth(), Alignment.Center) {
                Canvas(Modifier.size(300.dp).aspectRatio(1f).semantics { contentDescription = desc }) {
                    val r = size.minDimension / 2 - 14.dp.toPx(); val o = center
                    drawCircle(face, r, o); drawCircle(if (aligned) green else soft, r, o, style = Stroke((if (aligned) 4 else 2).dp.toPx()))
                    drawPath(starPath(o, r * .62f), gold.copy(alpha = .3f), style = Stroke(1.dp.toPx()))
                    rotate(-h, o) {
                        for (d in 0 until 360 step 15) rotate(d.toFloat(), o) { drawLine(if (d % 90 == 0) line else soft, Offset(o.x, o.y - r + 8.dp.toPx()), Offset(o.x, o.y - r + (if (d % 90 == 0) 24 else 15).dp.toPx()), 2.dp.toPx()) }
                        drawPath(Path().apply { moveTo(o.x, o.y - r - 10.dp.toPx()); lineTo(o.x - 7.dp.toPx(), o.y - r + 2.dp.toPx()); lineTo(o.x + 7.dp.toPx(), o.y - r + 2.dp.toPx()); close() }, line)
                        rotate(qibla, o) { drawPath(Path().apply { moveTo(o.x, o.y - r * .8f); lineTo(o.x - 13.dp.toPx(), o.y - r * .5f); lineTo(o.x, o.y - r * .57f); lineTo(o.x + 13.dp.toPx(), o.y - r * .5f); close() }, green); drawLine(green, o, Offset(o.x, o.y - r * .55f), 3.dp.toPx()) }
                    }
                    drawCircle(gold, 5.dp.toPx(), o)
                    // Repère du nord, maintenu droit pendant la rotation.
                    val a = Math.toRadians(-h.toDouble()); val c = o + Offset((kotlin.math.sin(a) * r * .72f).toFloat(), (-kotlin.math.cos(a) * r * .72f).toFloat())
                    drawText(north, topLeft = c - Offset(north.size.width / 2f, north.size.height / 2f))
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(desc, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(when { sensor == null -> t(R.string.no_compass); aligned -> t(R.string.facing_qibla); gap > 0 -> t(R.string.turn_right, gap.roundToInt()); else -> t(R.string.turn_left, -gap.roundToInt()) }, color = if (aligned) green else MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Gap(8.dp); Meta(t(R.string.kaaba_distance, PrayerCalculator.distanceToKaabaKm(place.lat, place.lon).roundToInt()))
                if (sensor != null && accuracy < SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM) Meta(t(R.string.calibrate), color = MaterialTheme.colorScheme.error)
                Gap(8.dp); Text(t(R.string.compass_note), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
/** Lissage sur le cercle, sans saut entre 359 et 0 degrés. */
internal fun smooth(old: Float, new: Float, k: Float = .15f): Float = (old + k * (((new - old + 540) % 360) - 180) + 360) % 360

@Composable
private fun CalendarTab(s: Settings, clock: Clock, sv: SettingsViewModel) {
    val today = LocalDate.now(clock); val th = HijriDate.of(today, s.hijriAdjust); var shift by rememberSaveable { mutableIntStateOf(0) }
    val index = th.year * 12 + th.month - 1 + shift; val y = index / 12; val m = index % 12 + 1; val len = remember(y, m) { HijriDate.monthLength(y, m) }; val first = HijriDate.gregorian(y, m, 1, s.hijriAdjust); val locale = LocalConfiguration.current.locales[0]
    val title = HijriDate(y, m, 1); val events = HijriEvent.entries.filter { it.month == m }
    ListPage(PaddingValues(0.dp)) {
        item { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { IcButton(R.drawable.ic_skip_previous, t(R.string.previous_month), { shift-- }); Column(Modifier.weight(1f).clickable { shift = 0 }, horizontalAlignment = Alignment.CenterHorizontally) { Text(t(R.string.hijri_month, loc(title.monthFr, title.monthAr), y), style = MaterialTheme.typography.titleLarge); val f = DateTimeFormatter.ofPattern("d MMMM yyyy", locale); Meta(t(R.string.from_to, first.format(f), first.plusDays(len - 1L).format(f))) }; IcButton(R.drawable.ic_skip_next, t(R.string.next_month), { shift++ }) } }
        item {
            PaperCard(Modifier.fillMaxWidth(), padding = 8.dp) {
                Row { for (i in 1..7) Text(java.time.DayOfWeek.of(i).getDisplayName(java.time.format.TextStyle.NARROW, locale), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                val lead = first.dayOfWeek.value - 1
                for (w in 0..(lead + len - 1) / 7) Row {
                    for (d in 0..6) {
                        val n = w * 7 + d - lead + 1
                        if (n !in 1..len) Box(Modifier.weight(1f)) else {
                            val now = shift == 0 && n == th.day; val ev = events.any { it.day == n }
                            Column(Modifier.weight(1f).padding(2.dp).clip(MaterialTheme.shapes.small).background(if (now) MaterialTheme.colorScheme.primary else if (ev) MaterialTheme.colorScheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(com.alquran.design.num(n), style = MaterialTheme.typography.titleSmall, color = if (now) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                                Text(com.alquran.design.num(first.plusDays(n - 1L).dayOfMonth), style = MaterialTheme.typography.labelSmall, color = if (now) MaterialTheme.colorScheme.onPrimary.copy(alpha = .8f) else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        if (events.isNotEmpty()) item { SectionTitle(t(R.string.this_month)); events.forEach { e -> Row(Modifier.padding(vertical = 6.dp), Arrangement.spacedBy(14.dp)) { Text(com.alquran.design.num(e.day), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary); Text(loc(e.fr, e.ar)) } }; HorizontalDivider(Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant) }
        item { Text(t(R.string.hijri_adjust), style = MaterialTheme.typography.titleMedium); Choices(listOf(-2, -1, 0, 1, 2), s.hijriAdjust, { if (it > 0) "+$it" else "$it" }) { v -> sv.set { copy(hijriAdjust = v) } }; Meta(t(R.string.hijri_note)) }
    }
}
