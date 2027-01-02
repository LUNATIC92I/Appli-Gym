package com.banaye.gym.ui

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.banaye.data.*
import com.banaye.domain.*
import com.banaye.gym.reminders.Scheduler
import com.banaye.gym.reminders.Signal
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.Clock
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject

sealed interface Gate { data object Loading : Gate; data class SignedOut(val onboarded: Boolean) : Gate; data class Ready(val account: Account) : Gate }

@HiltViewModel class AppViewModel @Inject constructor(private val accounts: Accounts, private val settings: SettingsRepository, private val catalog: Catalog, private val scheduler: Scheduler, private val dao: GymDao, val photos: PhotoStore) : ViewModel() {
    val prefs = settings.flow.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val gate: StateFlow<Gate> = combine(settings.flow, accounts.current) { s, a -> if (a != null) Gate.Ready(a) else if (s.accountId != null) Gate.Loading else Gate.SignedOut(s.onboarded) }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, Gate.Loading)
    val running = accounts.current.flatMapLatest { a -> if (a == null) flowOf(null) else dao.running(a.id) }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val busy = MutableStateFlow(false); val error = MutableStateFlow<String?>(null)
    /** Profil ouvert introuvable dans la base : retour à l'écran d'entrée plutôt qu'un chargement sans fin. */
    init { viewModelScope.launch { settings.get().accountId?.let { if (dao.accountNow(it) == null) accounts.logout() } } }
    private fun auth(block: suspend () -> AuthResult) { if (busy.value) return; busy.value = true; error.value = null; viewModelScope.launch { try { val r = block(); if (r is AuthResult.Refused) error.value = r.message else scheduler.replan() } catch (e: CancellationException) { throw e } catch (_: Exception) { error.value = "L'opération n'a pas abouti. Réessayez." } finally { busy.value = false } } }
    fun register(r: Registration) = auth { accounts.register(r) }
    fun login(mail: String, password: String) = auth { accounts.login(mail, password) }
    fun demo() = auth { AuthResult.Ok(accounts.openDemo(catalog)) }
    fun changePassword(a: Account, old: String, new: String, done: () -> Unit) = auth { accounts.changePassword(a, old, new).also { if (it is AuthResult.Ok) done() } }
    fun clearError() { error.value = null }
    fun logout() { viewModelScope.launch { accounts.logout(); scheduler.replan() } }
    fun delete(a: Account) { viewModelScope.launch { accounts.delete(a); scheduler.replan() } }
    fun save(a: Account) { viewModelScope.launch { accounts.update(a) } }
    fun setPhoto(a: Account, uri: Uri, failed: () -> Unit) { viewModelScope.launch { val f = photos.import(uri, 640); if (f == null) failed() else { a.photo?.let { photos.delete(it) }; accounts.update(a.copy(photo = f)) } } }
    fun set(f: (Settings) -> Settings) { viewModelScope.launch { settings.update(f); scheduler.replan() } }
    fun exactAlarms() = scheduler.exact()
}

/** Base des écrans liés au profil ouvert. */
abstract class AccountViewModel(accounts: Accounts) : ViewModel() {
    protected val accountFlow: Flow<Account> = accounts.current.filterNotNull()
    protected fun <T> scoped(f: (Long) -> Flow<T>): Flow<T> = accountFlow.map { it.id }.distinctUntilChanged().flatMapLatest(f)
    protected suspend fun account() = accountFlow.first()
    protected fun <T> Flow<T>.state(initial: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
    protected fun go(block: suspend () -> Unit) { viewModelScope.launch { block() } }
}

data class HomeState(val account: Account, val weight: Double?, val firstWeight: Double?, val history: List<SessionWithSets>, val running: SessionWithSets?, val plan: Today?, val today: LocalDate, val eaten: Nutrients, val energy: EnergyPlan?) {
    val monday = today.monday(); private val dates = history.map { it.session.startedAt.date() }
    val thisWeek = history.filter { it.session.startedAt.date() >= monday }
    val minutes = (0L..6L).map { d -> thisWeek.filter { it.session.startedAt.date() == monday.plusDays(d) }.sumOf { it.session.seconds } / 60.0 }
    val calories = history.sumOf { it.session.calories.toLong() }; val seconds = history.sumOf { it.session.seconds }
    val doneToday = today in dates
    val streak = Stats.streak(dates.groupingBy { it.monday().toEpochDay() / 7 }.eachCount(), monday.toEpochDay() / 7, account.weeklyGoal)
}
@HiltViewModel class HomeViewModel @Inject constructor(accounts: Accounts, private val dao: GymDao, private val workouts: Workouts, private val catalog: Catalog, clock: Clock) : AccountViewModel(accounts) {
    private val day = flow { while (true) { emit(LocalDate.now(clock)); delay(60_000) } }.distinctUntilChanged()
    private data class Core(val body: List<BodyEntry>, val history: List<SessionWithSets>, val running: SessionWithSets?, val enrollment: Enrollment?)
    val state = combine(accountFlow, scoped { id -> combine(dao.body(id), dao.history(id), dao.running(id), dao.enrollment(id), ::Core) }, day, day.flatMapLatest { d -> scoped { dao.food(it, d.toEpochDay()) } }) { a, c, d, food ->
        val w = c.body.mapNotNull { it.weight }; HomeState(a, w.lastOrNull(), w.firstOrNull(), c.history, c.running, workouts.plan(c.enrollment, d), d, food.mapNotNull { catalog.foodById[it.foodId]?.nutrients(it.grams) }.total(), w.lastOrNull()?.let { Energy.plan(a.sex, it, a.heightCm, a.age(d), a.activity, a.goal, a.customKcal) })
    }.flowOn(Dispatchers.Default).state(null)
    val exercises get() = catalog.byId
    /** Séance à lancer : celle du jour, sinon la suivante dans l'ordre du programme. */
    fun nextDay(s: HomeState): Pair<Int, ProgramDay>? { val p = s.plan ?: return null; if (p.index != null && !s.doneToday) return p.index!! to p.day!!; val last = s.history.firstOrNull { it.session.programId == p.program.id }?.session?.dayIndex; val i = if (last == null) 0 else (last + 1) % p.program.days.size; return i to p.program.days[i] }
    fun start(programId: String?, index: Int?, title: String, items: List<Prescription>, go: (Long) -> Unit) = go { go(workouts.start(account().id, title, items, programId, index)) }
    fun express(go: (Long) -> Unit) = go { val a = account(); val d = catalog.programs.first { it.goal == Goal.FITNESS && it.level == a.level }.days.first(); go(workouts.start(a.id, "Full body express", d.items.take(4))) }
}

@HiltViewModel class TrainingViewModel @Inject constructor(accounts: Accounts, private val dao: GymDao, private val workouts: Workouts, val catalog: Catalog, private val scheduler: Scheduler) : AccountViewModel(accounts) {
    val account = accountFlow.state(null); val history = scoped { dao.history(it) }.map<List<SessionWithSets>, List<SessionWithSets>?> { it }.state(null); val enrollment = scoped { dao.enrollment(it) }.state(null); val enrollmentRead = scoped { dao.enrollment(it) }.map { true }.state(false); val custom = scoped { dao.custom(it) }.map<List<CustomWorkout>, List<CustomWorkout>?> { it }.state(null); val running = scoped { dao.running(it) }.state(null)
    fun sets(exercise: String) = scoped { dao.setsOf(it, exercise) }
    fun items(c: CustomWorkout) = workouts.items(c)
    fun enroll(p: Program, days: List<Int>, start: LocalDate, done: () -> Unit) = go { val a = account(); dao.put(Enrollment(a.id, p.id, start.toEpochDay(), days.sorted().joinToString(","))); scheduler.replan(); done() }
    fun quit() = go { dao.quit(account().id); scheduler.replan() }
    fun start(title: String, items: List<Prescription>, programId: String? = null, index: Int? = null, go: (Long) -> Unit) = go { go(workouts.start(account().id, title, items, programId, index)) }
    fun session(id: Long) = dao.session(id)
    fun deleteSession(id: Long, done: () -> Unit) = go { dao.deleteSession(id); done() }
    suspend fun loadCustom(id: Long) = dao.customNow(id)
    fun saveCustom(id: Long, name: String, items: List<Prescription>, done: () -> Unit) = go { workouts.saveCustom(account().id, id, name, items); done() }
    fun deleteCustom(c: CustomWorkout) = go { dao.delete(c) }
    fun plan(date: LocalDate, e: Enrollment?) = workouts.plan(e, date)
}

data class PlayerState(val data: SessionWithSets, val exercises: List<List<SetLog>>, val position: Int, val suggestions: Map<String, Suggestion>) {
    val sets get() = exercises[position]; val active get() = sets.firstOrNull { !it.done }; val done get() = data.sets.count { it.done }; val complete get() = data.sets.all { it.done }
}
@HiltViewModel class PlayerViewModel @Inject constructor(accounts: Accounts, private val dao: GymDao, private val workouts: Workouts, val catalog: Catalog, private val scheduler: Scheduler, private val signal: Signal, private val settings: SettingsRepository, private val clock: Clock, handle: SavedStateHandle) : AccountViewModel(accounts) {
    val id: Long = handle.get<String>("id")?.toLongOrNull() ?: 0
    val now = flow { while (true) { emit(clock.millis()); delay(200) } }.state(clock.millis())
    private val suggestions = MutableStateFlow<Map<String, Suggestion>>(emptyMap()); val missing = MutableStateFlow(false)
    val state = combine(dao.session(id), suggestions) { s, g -> if (s == null || s.sets.isEmpty()) { missing.value = true; null } else { missing.value = false; val l = s.sets.groupBy { it.rank }.toSortedMap().values.map { x -> x.sortedBy { it.number } }; PlayerState(s, l, s.session.position.coerceIn(l.indices), g) } }.state(null)
    private val mutex = kotlinx.coroutines.sync.Mutex()
    private fun locked(block: suspend () -> Unit) = go { mutex.lock(); try { block() } finally { mutex.unlock() } }
    init { go { dao.sessionNow(id)?.let { suggestions.value = workouts.suggestions(account().id, it) } }
        go { state.map { it?.data?.session?.restUntil }.distinctUntilChanged().collectLatest { u -> if (u != null) { val wait = u - clock.millis(); if (wait > 0) { delay(wait); val s = settings.get(); if (com.banaye.gym.reminders.Foreground.active) signal.end(s.restSound, s.restVibration) }; endRest() } } } }
    fun validate(set: SetLog, weight: Double, reps: Int, seconds: Int) = locked {
        val s = dao.sessionNow(id) ?: return@locked; val x = s.sets.firstOrNull { it.id == set.id && !it.done } ?: return@locked; val t = clock.millis(); dao.update(x.copy(weight = weight, reps = reps, seconds = seconds, done = true, doneAt = t))
        // La charge choisie est reportée sur les séries suivantes du même exercice.
        s.sets.filter { it.rank == x.rank && !it.done && it.id != x.id }.forEach { dao.update(it.copy(weight = weight)) }
        val left = s.sets.filter { !it.done && it.id != x.id }; if (left.isEmpty()) { rest(null); return@locked }
        if (left.none { it.rank == x.rank }) { val ranks = s.sets.map { it.rank }.distinct().sorted(); val next = left.map { it.rank }.distinct().sorted().let { l -> l.firstOrNull { it > x.rank } ?: l.first() }; dao.position(id, ranks.indexOf(next)) }
        rest(t + x.rest * 1000L)
    }
    private suspend fun rest(until: Long?) { dao.rest(id, until); scheduler.rest(until) }
    fun undo(s: SetLog) = locked { dao.update(s.copy(done = false, doneAt = null)); rest(null) }
    fun endRest() = locked { rest(null) }
    fun extendRest(ms: Long) = locked { val u = dao.sessionNow(id)?.session?.restUntil ?: return@locked; val n = u + ms; rest(if (n <= clock.millis()) null else n) }
    fun goTo(i: Int) = locked { dao.position(id, i) }
    fun addSet() = locked { val l = state.value?.sets ?: return@locked; if (l.size < 10) dao.insertSets(listOf(l.last().copy(id = 0, number = l.last().number + 1, done = false, doneAt = null, reps = 0, seconds = 0))) }
    fun removeSet() = locked { val l = state.value?.sets ?: return@locked; if (l.size > 1) l.lastOrNull { !it.done }?.let { dao.delete(it) } }
    fun finish(done: (Boolean) -> Unit) = locked { scheduler.rest(null); val ok = workouts.finish(id, dao.lastWeight(account().id) ?: 70.0); done(ok) }
    fun abandon(done: () -> Unit) = locked { scheduler.rest(null); dao.deleteSession(id); done() }
}
@HiltViewModel class SummaryViewModel @Inject constructor(private val dao: GymDao, private val workouts: Workouts, val catalog: Catalog, handle: SavedStateHandle) : ViewModel() {
    val id: Long = handle.get<String>("id")?.toLongOrNull() ?: 0; val summary = MutableStateFlow<Summary?>(null)
    init { viewModelScope.launch { summary.value = workouts.summary(id) } }
    fun save(note: String, feeling: Int, done: () -> Unit) { viewModelScope.launch { dao.note(id, note.trim(), feeling); done() } }
}

enum class Metric(val label: String, val unit: String, val get: (BodyEntry) -> Double?) { WEIGHT("Poids", "kg", { it.weight }), CHEST("Poitrine", "cm", { it.chest }), WAIST("Taille", "cm", { it.waist }), ARM("Bras", "cm", { it.arm }), THIGH("Cuisse", "cm", { it.thigh }) }
@HiltViewModel class BodyViewModel @Inject constructor(accounts: Accounts, private val dao: GymDao, val store: PhotoStore, private val clock: Clock) : AccountViewModel(accounts) {
    val account = accountFlow.state(null); val entries = scoped { dao.body(it) }.map<List<BodyEntry>, List<BodyEntry>?> { it }.state(null); val photos = scoped { dao.photos(it) }.map<List<ProgressPhoto>, List<ProgressPhoto>?> { it }.state(null); val history = scoped { dao.history(it) }.map<List<SessionWithSets>, List<SessionWithSets>?> { it }.state(null)
    val today: LocalDate get() = LocalDate.now(clock); val message = MutableStateFlow<String?>(null)
    /** Une seule fiche par jour : les champs remplis complètent la fiche existante. */
    fun save(day: LocalDate, v: Map<Metric, Double?>) = go { val a = account(); val d = day.toEpochDay(); val e = dao.bodyOn(a.id, d) ?: BodyEntry(accountId = a.id, day = d); dao.put(e.copy(weight = v[Metric.WEIGHT] ?: e.weight, chest = v[Metric.CHEST] ?: e.chest, waist = v[Metric.WAIST] ?: e.waist, arm = v[Metric.ARM] ?: e.arm, thigh = v[Metric.THIGH] ?: e.thigh)) }
    fun delete(e: BodyEntry) = go { if (e.weight != null && entries.value.orEmpty().count { it.weight != null } <= 1) message.value = "Gardez au moins une pesée : elle sert au calcul de l'IMC et des besoins." else dao.delete(e) }
    fun addPhoto(uri: Uri, pose: String, day: LocalDate) = go { val f = store.import(uri); if (f == null) message.value = "Cette image n'a pas pu être lue." else dao.insert(ProgressPhoto(accountId = account().id, day = day.toEpochDay(), file = f, pose = pose)) }
    fun delete(p: ProgressPhoto) = go { store.delete(p.file); dao.delete(p) }
}

data class DayFood(val date: LocalDate, val logs: List<Pair<FoodLog, Food>>, val plan: EnergyPlan, val account: Account, val weight: Double) { val total = logs.map { (l, f) -> f.nutrients(l.grams) }.total() }
@HiltViewModel class NutritionViewModel @Inject constructor(accounts: Accounts, private val accountsRepo: Accounts, private val dao: GymDao, val catalog: Catalog, private val clock: Clock) : AccountViewModel(accounts) {
    val today: LocalDate get() = LocalDate.now(clock); val date = MutableStateFlow(LocalDate.now(clock))
    val day = combine(accountFlow, scoped { dao.body(it) }, date, date.flatMapLatest { d -> scoped { dao.food(it, d.toEpochDay()) } }) { a, b, d, l -> val w = b.lastOrNull { it.weight != null }?.weight ?: 70.0; DayFood(d, l.mapNotNull { x -> catalog.foodById[x.foodId]?.let { x to it } }, Energy.plan(a.sex, w, a.heightCm, a.age(today), a.activity, a.goal, a.customKcal), a, w) }.flowOn(Dispatchers.Default).state(null)
    val week = scoped { dao.foodBetween(it, today.toEpochDay() - 6, today.toEpochDay()) }.map { l -> val m = l.groupBy { it.day }.mapValues { (_, x) -> x.mapNotNull { catalog.foodById[it.foodId]?.nutrients(it.grams) }.total().kcal }; m }.state(emptyMap())
    fun shift(n: Long) { date.value = minOf(date.value.plusDays(n), today) }
    fun add(meal: Meal, food: Food, grams: Double) = go { dao.insertFood(listOf(FoodLog(accountId = account().id, day = date.value.toEpochDay(), meal = meal, foodId = food.id, grams = grams))) }
    fun update(l: FoodLog, grams: Double) = go { dao.update(l.copy(grams = grams)) }
    fun delete(l: FoodLog) = go { dao.delete(l) }
    fun addMenu(m: DayMenu, done: () -> Unit) = go { val a = account(); dao.insertFood(m.meals.flatMap { (meal, l) -> l.map { FoodLog(accountId = a.id, day = date.value.toEpochDay(), meal = meal, foodId = it.foodId, grams = it.grams) } }); done() }
    fun saveGoals(activity: Activity, goal: Goal, kcal: Int?) = go { accountsRepo.update(account().copy(activity = activity, goal = goal, customKcal = kcal)) }
}

@HiltViewModel class ToolsViewModel @Inject constructor(accounts: Accounts, private val dao: GymDao, private val clock: Clock, private val signal: Signal, private val scheduler: Scheduler, private val settings: SettingsRepository, private val handle: SavedStateHandle) : AccountViewModel(accounts) {
    val now = flow { while (true) { emit(clock.millis()); delay(50) } }.state(clock.millis()); val today: LocalDate get() = LocalDate.now(clock)
    val notes = scoped { dao.notes(it) }.map<List<JournalNote>, List<JournalNote>?> { it }.state(null)
    fun save(n: JournalNote?, text: String, energy: Int) = go { val a = account(); dao.put(n?.copy(text = text.trim(), energy = energy) ?: JournalNote(accountId = a.id, day = today.toEpochDay(), text = text.trim(), energy = energy, createdAt = clock.millis())) }
    fun delete(n: JournalNote) = go { dao.delete(n) }
    // Chronomètre : instant de départ et temps déjà cumulé, pour rester juste même écran éteint.
    val started = handle.getStateFlow("t0", 0L); val kept = handle.getStateFlow("cumul", 0L); val laps = handle.getStateFlow("tours", longArrayOf())
    fun elapsed(t: Long) = kept.value + if (started.value > 0) (t - started.value).coerceAtLeast(0) else 0
    fun toggle() { val t = clock.millis(); if (started.value > 0) { handle["cumul"] = elapsed(t); handle["t0"] = 0L } else handle["t0"] = t }
    fun lap() { handle["tours"] = laps.value + elapsed(clock.millis()) }
    fun reset() { handle["t0"] = 0L; handle["cumul"] = 0L; handle["tours"] = longArrayOf() }
    // Minuteur de récupération.
    val timerEnd = handle.getStateFlow("fin", 0L); val timerTotal = handle.getStateFlow("duree", 90)
    fun setTimer(s: Int) { handle["duree"] = s.coerceIn(5, 1800) }
    fun startTimer() { val u = clock.millis() + timerTotal.value * 1000L; handle["fin"] = u; scheduler.rest(u) }
    fun stopTimer() { handle["fin"] = 0L; scheduler.rest(null) }
    val count = handle.getStateFlow("compte", 0); val series = handle.getStateFlow("series", intArrayOf())
    fun count(n: Int) { handle["compte"] = n.coerceIn(0, 999) }; fun closeSeries() { if (count.value > 0) { handle["series"] = series.value + count.value; handle["compte"] = 0 } }; fun clearSeries() { handle["series"] = intArrayOf(); handle["compte"] = 0 }
    init { go { timerEnd.collectLatest { u -> if (u > 0) { delay((u - clock.millis()).coerceAtLeast(0)); val s = settings.get(); if (com.banaye.gym.reminders.Foreground.active) signal.end(s.restSound, s.restVibration); handle["fin"] = 0L } } } }
    val bar = settings.flow.map { it.barWeight }.state(20.0); fun setBar(w: Double) = go { settings.update { it.copy(barWeight = w) } }
}
fun weeksBetween(a: LocalDate, b: LocalDate) = ChronoUnit.WEEKS.between(a.monday(), b.monday())
