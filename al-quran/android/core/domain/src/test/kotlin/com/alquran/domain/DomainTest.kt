package com.alquran.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

class DomainTest {
    @Test fun rechercheArabeIgnoreLesSignes() {
        assertEquals("بسم الله الرحمن الرحيم", SearchText.arabic("بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ"))
        assertEquals("ar:رحمه*", SearchText.match("رَحْمَة"))
    }
    @Test fun rechercheFrancaiseIgnoreLesAccents() {
        assertEquals("fr:misericorde* fr:coeur*", SearchText.match("Miséricorde cœur"))
        assertNull(SearchText.match(" !? "))
        // Les opérateurs FTS saisis par l'utilisateur ne passent pas dans la requête.
        assertEquals("fr:paix* fr:or* fr:guerre*", SearchText.match("paix\" OR (guerre*"))
    }
    @Test fun referencesDeVersets() {
        assertEquals(VerseRef(2, 255), VerseRef.parse("2:255")); assertEquals(VerseRef(2, 255), VerseRef.parse("٢:٢٥٥"))
        assertEquals(VerseRef(18, null), VerseRef.parse("18")); assertNull(VerseRef.parse("115:1")); assertNull(VerseRef.parse("paix"))
    }
    @Test fun heuresDePriereDeParisCoherentes() {
        val z = ZoneId.of("Europe/Paris")
        for (m in Method.entries) for (month in 1..12) {
            val t = PrayerCalculator.day(48.8566, 2.3522, LocalDate.of(2026, month, 15), m, false).times
            val order = Prayer.entries.map { t.getValue(it) }
            assertEquals("$m $month", order.sorted(), order)
            // Midi solaire à Paris : entre 12 h 35 et 14 h 05 selon l'heure légale.
            val noon = t.getValue(Prayer.DHUHR).atZone(z).toLocalTime().toSecondOfDay() / 60
            assertTrue("$m $month $noon", noon in 755..850)
        }
    }
    @Test fun heuresDeLaMecqueSelonUmmAlQura() {
        // Isha est fixé à 90 minutes après Maghrib dans la méthode Umm al-Qura.
        val t = PrayerCalculator.day(21.4225, 39.8262, LocalDate.of(2026, 6, 1), Method.UMM_AL_QURA, false).times
        assertEquals(90L, java.time.Duration.between(t[Prayer.MAGHRIB], t[Prayer.ISHA]).toMinutes())
    }
    @Test fun asrHanafiPlusTardif() {
        val d = LocalDate.of(2026, 3, 10)
        val a = PrayerCalculator.day(12.13, 15.06, d, Method.MWL, false).times.getValue(Prayer.ASR)
        val b = PrayerCalculator.day(12.13, 15.06, d, Method.MWL, true).times.getValue(Prayer.ASR)
        assertTrue(b > a)
    }
    @Test fun prochainePriereApresIsha() {
        val d = LocalDate.of(2026, 3, 10); val a = PrayerCalculator.day(12.13, 15.06, d, Method.MWL, false); val b = PrayerCalculator.day(12.13, 15.06, d.plusDays(1), Method.MWL, false)
        assertEquals(NextPrayer(Prayer.FAJR, b.times.getValue(Prayer.FAJR)), PrayerCalculator.next(a.times.getValue(Prayer.ISHA), a, b))
        assertEquals(Prayer.DHUHR, PrayerCalculator.next(a.times.getValue(Prayer.FAJR), a, b).prayer)
    }
    @Test fun qibla() {
        assertEquals(119.0, PrayerCalculator.qibla(48.8566, 2.3522), 0.6) // Paris
        assertEquals(58.5, PrayerCalculator.qibla(40.7128, -74.0060), 0.6) // New York
        assertEquals(4490.0, PrayerCalculator.distanceToKaabaKm(48.8566, 2.3522), 40.0)
    }
    @Test fun calendrierHegirien() {
        // Dates officielles Umm al-Qura : 1er ramadan 1446 = 1er mars 2025 ; 1er mouharram 1447 = 26 juin 2025.
        assertEquals(HijriDate(1446, 9, 1), HijriDate.of(LocalDate.of(2025, 3, 1)))
        assertEquals(HijriDate(1447, 1, 1), HijriDate.of(LocalDate.of(2025, 6, 26)))
        assertEquals(HijriDate(1446, 8, 29), HijriDate.of(LocalDate.of(2025, 3, 1), -1))
        assertEquals(LocalDate.of(2025, 3, 2), HijriDate.gregorian(1446, 9, 1, -1))
        assertEquals(HijriEvent.FITR, HijriEvent.on(HijriDate(1446, 10, 1)))
    }
    @Test fun repetitionEspacee() {
        var s = Spacing.start(100); val steps = mutableListOf<Int>()
        repeat(6) { s = Spacing.next(s, Recall.GOOD, s.dueDay); steps += s.intervalDays }
        assertEquals(listOf(1, 4, 10, 25, 63, 158), steps)
        val f = Spacing.next(s, Recall.FORGOT, 500); assertEquals(501L, f.dueDay); assertEquals(0, f.step)
        var h = Spacing.start(0); repeat(20) { h = Spacing.next(h, Recall.EASY, h.dueDay) }; assertEquals(180, h.intervalDays)
    }
    @Test fun serie() {
        assertEquals(3, Streak.of(setOf(8, 9, 10), 10)); assertEquals(3, Streak.of(setOf(7, 8, 9), 10)); assertEquals(0, Streak.of(setOf(7, 8), 10))
    }
    @Test fun masquage() {
        assertEquals(0, Masking.hidden(8, 0, 1).size); assertEquals(8, Masking.hidden(8, 4, 1).size)
        assertEquals(Masking.hidden(8, 2, 5), Masking.hidden(8, 2, 5))
    }
    @Test fun basmala() {
        assertEquals(0, Basmala.prefixLength(1, 1, "a b c d")); assertEquals(0, Basmala.prefixLength(9, 1, "a b c d e")); assertEquals(8, Basmala.prefixLength(2, 1, "a b c d e"))
    }
    @Test fun quizSansReponseAmbigue() {
        val surahs = (1..6).map { Surah(it, "سورة" + "ابتثجح"[it - 1].toString().repeat(3), "S$it", "S$it", true, it, 10 + it, (it - 1) * 10 + 1, 1, 1) }
        val l = "ابتثجحخدذرزسشصضطظعغفقكلمنهوي"
        val verses = (0 until 60).map { i -> val w = (0..5).joinToString(" ") { k -> "" + l[(i * 7 + k * 3) % 28] + l[(i + k) % 28] + l[(i * 3 + k * 5) % 28] + l[i % 28] }
            Verse(Ayah(i + 1, i / 10 + 1, i % 10 + 1, if (i % 10 == 0 && i > 0) "ا ب ت ث $w" else w, "", 1, 1, 1, 0), "Traduction fictive de test numéro $i", "") }
        val qs = QuizFactory(verses, surahs, Random(3)).build(QuizKind.entries.toSet(), 25)
        assertEquals(25, qs.size)
        qs.forEach { q -> assertEquals(4, q.choices.toSet().size); assertTrue(q.answer in 0..3)
            if (q.kind == QuizKind.NEXT_VERSE) assertEquals(verses[q.ayah].ayah.body, q.choices[q.answer])
            if (q.kind == QuizKind.SURAH_FACTS) assertEquals(surahs[q.surah - 1].ayahCount.toString(), q.choices[q.answer]) }
        assertNotNull(qs.firstOrNull { it.kind == QuizKind.MISSING_WORD })
    }
}
