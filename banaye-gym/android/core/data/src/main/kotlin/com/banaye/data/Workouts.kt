package com.banaye.data

import com.banaye.domain.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import java.time.*
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import javax.inject.Singleton

data class Record(val exerciseId: String, val kind: String, val value: String)
data class Summary(val session: SessionWithSets, val done: List<SetLog>, val records: List<Record>, val previousVolume: Double?)
data class Today(val program: Program, val enrollment: Enrollment, val day: ProgramDay?, val index: Int?, val next: LocalDate?, val week: Int, val finished: Boolean)

fun LocalDate.monday(): LocalDate = with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

@Singleton class Workouts @Inject constructor(private val dao: GymDao, private val catalog: Catalog, private val clock: Clock) {
    private val json = Json { ignoreUnknownKeys = true }
    fun today(): LocalDate = LocalDate.now(clock)
    fun items(c: CustomWorkout): List<Prescription> = runCatching { json.decodeFromString<List<Prescription>>(c.items) }.getOrDefault(emptyList()).filter { it.exerciseId in catalog.byId }
    suspend fun saveCustom(accountId: Long, id: Long, name: String, items: List<Prescription>) = dao.put(CustomWorkout(id, accountId, name.trim(), json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Prescription.serializer()), items)))

    /** Séance prévue à une date : la n-ième séance du programme correspond au n-ième jour choisi dans la semaine. */
    fun plan(e: Enrollment?, date: LocalDate): Today? {
        val p = catalog.program(e?.programId) ?: return null; val days = e!!.days.sorted(); val start = LocalDate.ofEpochDay(e.startDay); val week = ChronoUnit.WEEKS.between(start.monday(), date.monday()).toInt() + 1; val over = week > p.weeks
        fun index(d: LocalDate) = if (d < start || ChronoUnit.WEEKS.between(start.monday(), d.monday()) >= p.weeks) null else days.indexOf(d.dayOfWeek.value).takeIf { it in p.days.indices }
        val i = index(date); return Today(p, e, i?.let { p.days[it] }, i, (1L..14L).map { date.plusDays(it) }.firstOrNull { index(it) != null }, week.coerceIn(1, p.weeks), over)
    }
    /** Crée la séance et toutes ses séries à faire. La charge proposée vient de la dernière séance. */
    suspend fun start(accountId: Long, title: String, items: List<Prescription>, programId: String? = null, dayIndex: Int? = null): Long {
        dao.dropRunning(accountId); val id = dao.insert(Session(accountId = accountId, title = title, programId = programId, dayIndex = dayIndex, startedAt = clock.millis())); val past = dao.allSets(accountId, id)
        dao.insertSets(items.flatMapIndexed { r, p -> val s = suggestion(past, p); (1..p.sets).map { n -> SetLog(sessionId = id, exerciseId = p.exerciseId, rank = r, number = n, min = p.min, max = p.max, rest = p.rest, weight = s.weight ?: 0.0) } }); return id
    }
    private fun suggestion(past: List<ExerciseSet>, p: Prescription): Suggestion { val mine = past.filter { it.exerciseId == p.exerciseId }; val last = mine.lastOrNull()?.sessionId; return Progression.next(mine.filter { it.sessionId == last }.map { DoneSet(it.weight, it.reps, it.seconds) }, catalog.byId.getValue(p.exerciseId), p) }
    suspend fun suggestions(accountId: Long, s: SessionWithSets): Map<String, Suggestion> { val past = dao.allSets(accountId, s.session.id); return s.sets.groupBy { it.exerciseId }.mapValues { (id, l) -> suggestion(past, Prescription(id, l.size, l.first().min, l.first().max, l.first().rest)) } }

    suspend fun finish(id: Long, weightKg: Double): Boolean {
        val s = dao.sessionNow(id) ?: return false; val done = s.sets.filter { it.done }
        if (done.isEmpty()) { dao.deleteSession(id); return false }
        // Une séance oubliée ouverte s'arrête à la dernière série validée, plus dix minutes.
        val end = minOf(clock.millis(), done.maxOf { it.doneAt ?: s.session.startedAt } + 10 * 60_000); val seconds = ((end - s.session.startedAt) / 1000).coerceAtLeast(1)
        val met = done.map { catalog.byId.getValue(it.exerciseId).met }.average()
        dao.update(s.session.copy(finishedAt = end, seconds = seconds, calories = Energy.burned(met, weightKg, seconds).toInt(), volume = Stats.volume(done.map { DoneSet(it.weight, it.reps) }), restUntil = null)); return true
    }
    suspend fun summary(id: Long): Summary? {
        val s = dao.sessionNow(id) ?: return null; val done = s.sets.filter { it.done }.sortedWith(compareBy({ it.rank }, { it.number })); val past = dao.allSets(s.session.accountId, id).filter { it.startedAt < s.session.startedAt }.groupBy { it.exerciseId }
        val records = done.groupBy { it.exerciseId }.mapNotNull { (ex, l) ->
            val before = past[ex] ?: return@mapNotNull null; val w = l.maxOf { it.weight }; val w0 = before.maxOf { it.weight }; val r = l.maxOf { it.reps }; val r0 = before.maxOf { it.reps }; val t = l.maxOf { it.seconds }; val t0 = before.maxOf { it.seconds }
            val m = l.mapNotNull { Strength.oneRepMax(it.weight, it.reps) }.maxOrNull(); val m0 = before.mapNotNull { Strength.oneRepMax(it.weight, it.reps) }.maxOrNull()
            when { w > w0 -> Record(ex, "Charge la plus lourde", "${fr(w)} kg"); m != null && m0 != null && m > m0 + .1 -> Record(ex, "Meilleure 1RM estimée", "${fr(m, 1)} kg"); w0 == 0.0 && r > r0 -> Record(ex, "Plus de répétitions", "$r"); t > t0 -> Record(ex, "Durée la plus longue", duration(t.toLong())); else -> null }
        }
        val prev = dao.history(s.session.accountId).first().firstOrNull { it.session.title == s.session.title && it.session.startedAt < s.session.startedAt }?.session?.volume
        return Summary(s, done, records, prev)
    }
}
