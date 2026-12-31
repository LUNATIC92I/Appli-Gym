package com.alquran.data

import com.alquran.data.content.AyahEntity
import com.alquran.data.content.CategoryRow
import com.alquran.data.content.CityEntity
import com.alquran.data.content.ContentDao
import com.alquran.data.content.DhikrRow
import com.alquran.data.content.HadithEntity
import com.alquran.data.content.TopicEntity
import com.alquran.domain.Ayah
import com.alquran.domain.Category
import com.alquran.domain.Citation
import com.alquran.domain.City
import com.alquran.domain.Dhikr
import com.alquran.domain.GuideHit
import com.alquran.domain.GuideModule
import com.alquran.domain.GuideQuestion
import com.alquran.domain.GuideStep
import com.alquran.domain.GuideStepDetail
import com.alquran.domain.Hadith
import com.alquran.domain.School
import com.alquran.domain.SchoolViews
import com.alquran.domain.Integrity
import com.alquran.domain.SearchText
import com.alquran.domain.Source
import com.alquran.domain.Surah
import com.alquran.domain.Topic
import com.alquran.domain.TopicDetail
import com.alquran.domain.Verse
import com.alquran.domain.VerseRef
import com.alquran.domain.VocabWord
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class SearchResults(
    val direct: Verse? = null, val surahs: List<Surah> = emptyList(), val verses: List<Verse> = emptyList(), val verseCount: Int = 0,
    val dhikr: List<Dhikr> = emptyList(), val topics: List<Topic> = emptyList(), val hadiths: List<Hadith> = emptyList(), val guide: List<GuideHit> = emptyList(),
) { val isEmpty get() = direct == null && surahs.isEmpty() && verses.isEmpty() && dhikr.isEmpty() && topics.isEmpty() && hadiths.isEmpty() && guide.isEmpty() }

/** Accès en lecture au contenu livré avec l'application. Entièrement hors connexion. */
class ContentRepository(private val dao: ContentDao) {
    private val lock = Mutex()
    private var surahCache: List<Surah>? = null

    suspend fun surahs(): List<Surah> = lock.withLock {
        surahCache ?: dao.surahs().map { Surah(it.id, it.nameAr, it.nameTr, it.nameFr, it.meccan, it.revelationOrder, it.ayahCount, it.firstAyah, it.page, it.juz) }.also { surahCache = it }
    }
    suspend fun surah(id: Int) = surahs()[id - 1]
    suspend fun ayahId(surah: Int, number: Int): Int? = surahs().getOrNull(surah - 1)?.takeIf { number in 1..it.ayahCount }?.let { it.firstAyah + number - 1 }
    suspend fun ref(ayah: Int): Pair<Surah, Int> = surahs().last { it.firstAyah <= ayah }.let { it to ayah - it.firstAyah + 1 }

    suspend fun verses(from: Int, to: Int, translation: String): List<Verse> {
        val t = dao.translations(translation, from, to).associateBy { it.ayah }
        return dao.ayahs(from, to).map { Verse(it.model(), t[it.id]?.text.orEmpty(), t[it.id]?.notes.orEmpty()) }
    }
    suspend fun verses(ids: List<Int>, translation: String): List<Verse> = ids.distinct().chunked(400).flatMap { part ->
        val t = dao.translationsById(translation, part).associateBy { it.ayah }
        dao.ayahsById(part).map { Verse(it.model(), t[it.id]?.text.orEmpty(), t[it.id]?.notes.orEmpty()) }
    }
    suspend fun juzStarts() = dao.juzStarts().map { it.model() }
    suspend fun quarterStarts() = dao.quarterStarts().map { it.model() }
    suspend fun pageStarts() = dao.pageStarts().map { it.model() }

    /** Recalcule l'empreinte du texte coranique présent sur l'appareil. */
    suspend fun quranHash(): String = Integrity.sha256(dao.allAyahs().asSequence().map { "${it.surah}|${it.number}|${it.text}" })
    suspend fun sources() = dao.sources().map { Source(it.id, it.kind, it.titleFr, it.titleAr, it.author, it.version, it.url, it.licence, it.offline, it.sha256) }

    suspend fun categories(kind: String) = dao.categories(kind).map(::category)
    suspend fun topicCategories(kind: String) = dao.topicCategories(kind).map(::category)
    suspend fun dhikrOf(category: String) = dao.dhikrOf(category).map { it.model() }
    suspend fun dhikr(ids: List<Int>): List<Dhikr> = dao.dhikrById(ids).associateBy { it.id }.let { m -> ids.mapNotNull { m[it]?.model() } }

    suspend fun topics(category: String) = dao.topics(category).map(::topic)
    suspend fun topicsForAyah(ayah: Int) = dao.topicsForAyah(ayah).map(::topic)
    suspend fun topicDetail(id: String, translation: String): TopicDetail? {
        val t = dao.topic(id) ?: return null; val refs = dao.topicRefs(id)
        val h = dao.hadiths(refs.filter { it.kind == "hadith" }.map { it.a }).associateBy { it.id }
        return TopicDetail(topic(t), refs.filter { it.kind == "ayah" }.map { verses(it.a, it.b, translation) }, refs.filter { it.kind == "hadith" }.mapNotNull { h[it.a]?.let(::hadith) })
    }
    suspend fun guideModules(): List<GuideModule> = dao.guideModules().map { GuideModule(it.id, it.icon, it.titleFr, it.titleAr, it.subtitleFr, it.subtitleAr, it.exerciseFr, lines(it.orderFr)) }
    suspend fun guideSteps(): List<GuideStep> = dao.guideSteps().map { GuideStep(it.id, it.module, it.position, it.titleFr, it.titleAr, it.illustration) }
    /** Nombre d'actions à cocher par étape. */
    suspend fun guideActions(): Map<String, Int> = dao.guideActions().associate { it.step to it.count }
    suspend fun guideQuestions(module: String): List<GuideQuestion> = dao.guideQuiz(module).map { GuideQuestion(it.id, it.step, it.question, it.good, listOf(it.wrong1, it.wrong2), it.explanation) }
    suspend fun guideStep(id: String, translation: String): GuideStepDetail? {
        val steps = guideSteps(); val s = steps.firstOrNull { it.id == id } ?: return null
        val b = dao.guideBlocks(id)
        fun text(kind: String) = b.filter { it.kind == kind }.map { it.textFr }
        fun refs(kind: String) = b.filter { it.kind == kind }.map { it.a }
        val h = dao.hadiths(refs("hadith")).associateBy { it.id }; val keys = b.filter { it.kind == "citation" }.map { it.ref }; val c = dao.citations(keys).associateBy { it.id }
        return GuideStepDetail(s, guideModules().first { it.id == s.module }, steps.count { it.module == s.module }, text("text"), text("action"), text("condition"), text("error"), text("note"),
            dhikr(refs("dhikr")), b.filter { it.kind == "ayah" }.map { verses(it.a, it.b, translation) }, refs("hadith").mapNotNull { h[it]?.let(::hadith) },
            keys.mapNotNull { c[it] }.map { Citation(it.id, it.collection, it.number, it.textAr, it.meaningFr, it.gradeFr, it.gradeAr) },
            dao.guideSchools(id).map { SchoolViews(it.subjectFr, mapOf(School.HANAFI to it.hanafi, School.MALIKI to it.maliki, School.SHAFII to it.shafii, School.HANBALI to it.hanbali), it.pages) },
            guideQuestions(s.module).filter { it.step == id })
    }
    suspend fun hadith(id: Int): Hadith? = dao.hadiths(listOf(id)).firstOrNull()?.let(::hadith)
    /** Verset du jour : tiré, de façon stable pour une date, des passages courts cités dans les sujets de l'application. */
    suspend fun verseOfDay(day: Long, translation: String): Verse {
        val ids = dao.dailyAyahs(); return verses(listOf(ids[Math.floorMod(day * 7, ids.size.toLong()).toInt()]), translation).first()
    }
    suspend fun vocab() = dao.vocab().map { VocabWord(it.id, it.word, it.root, it.fr, it.lesson, it.occurrences, it.ayah, it.wordIndex) }

    suspend fun cities(q: String): List<City> {
        val s = if (SearchText.isArabic(q)) SearchText.arabic(q) else SearchText.latin(q.replace("'", "").replace("’", ""))
        val alt = if (SearchText.isArabic(q)) s else SearchText.latin(q)
        if (s.length < 2) return emptyList()
        return (dao.cities(s) + if (alt != s) dao.cities(alt) else emptyList()).distinctBy { it.id }.map(::city)
    }
    suspend fun nearest(lat: Double, lon: Double) = dao.nearest(lat, lon)?.let(::city)

    suspend fun search(q: String, translation: String): SearchResults {
        val all = surahs(); val ref = VerseRef.parse(q)
        if (ref != null) {
            val s = all[ref.surah - 1]
            return SearchResults(direct = ref.ayah?.let { ayahId(ref.surah, it) }?.let { verses(it, it, translation).first() }, surahs = listOf(s))
        }
        val m = SearchText.match(q) ?: return SearchResults()
        val ar = SearchText.isArabic(q); val n = if (ar) SearchText.arabic(q) else SearchText.latin(q)
        val names = all.filter { s ->
            if (ar) SearchText.arabic(s.nameAr).let { it.contains(n) || it.contains(n.removePrefix("سوره ").trim()) }
            else n.length > 1 && listOf(s.nameTr, s.nameFr).any { x -> SearchText.latin(x).let { it.contains(n) || it.replace(" ", "").contains(n.replace(" ", "")) } }
        }
        return SearchResults(
            surahs = names, verses = verses(dao.searchAyah(m, 100), translation), verseCount = dao.countAyah(m),
            dhikr = dhikr(dao.searchDhikr(m, 40)), topics = dao.searchTopic(m, 40).mapNotNull { dao.topic(it)?.let(::topic) }, hadiths = dao.searchHadith(m, 40).let { dao.hadiths(it) }.map(::hadith),
            guide = dao.searchGuide(m, 40).let { ids -> val modules = guideModules().associateBy { it.id }; val steps = guideSteps().associateBy { it.id }; ids.mapNotNull { steps[it] }.map { s -> modules.getValue(s.module).let { GuideHit(s, it.titleFr, it.titleAr) } } },
        )
    }

    private fun AyahEntity.model() = Ayah(id, surah, number, text, translit.replace("AA", "ʿ"), page, juz, quarter, sajda)
    private fun category(c: CategoryRow) = Category(c.id, c.kind, c.titleFr, c.titleAr, c.count)
    /** Pour un passage coranique, le texte est lu dans la table du Coran, jamais recopié ailleurs. */
    private suspend fun DhikrRow.model(): Dhikr {
        val v = if (ayahFrom > 0) verses(ayahFrom, ayahTo, "rashid") else emptyList()
        val quran = v.isNotEmpty()
        return Dhikr(id, source, titleFr, titleAr, if (quran) v.joinToString(" ") { it.ayah.body + " ﴿" + arabicDigits(it.ayah.number) + "﴾" } else textAr,
            if (quran) v.joinToString(" ") { it.ayah.translit } else translit, if (quran) v.joinToString(" ") { it.translation.replace(NOTE, "") } else textFr,
            repeat, reference, page, ayahFrom, ayahTo, categories?.split(',').orEmpty())
    }
    private fun lines(s: String) = s.split('\n').filter { it.isNotBlank() }
    private fun topic(t: TopicEntity) = Topic(t.id, t.category, t.status == "interpretation", t.dateFr, t.titleFr, t.titleAr, t.bodyFr, t.bodyAr, lines(t.lessonsFr), lines(t.lessonsAr), t.worksFr, t.worksAr)
    private fun hadith(h: HadithEntity) = Hadith(h.id, h.titleFr, h.textFr, h.textAr, h.attributionFr, h.attributionAr, h.gradeFr, h.gradeAr, h.explanationFr, h.explanationAr, lines(h.lessonsFr), lines(h.lessonsAr))
    private fun city(c: CityEntity) = City(c.id, c.name, c.country, c.lat, c.lon, c.tz)

    companion object {
        val NOTE = Regex("\\[\\d+]")
        fun arabicDigits(n: Int) = n.toString().map { '٠' + (it - '0') }.joinToString("")
    }
}
