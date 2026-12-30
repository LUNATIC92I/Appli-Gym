package com.alquran.domain

import com.batoulapps.adhan2.CalculationMethod
import com.batoulapps.adhan2.CalculationParameters
import com.batoulapps.adhan2.Coordinates
import com.batoulapps.adhan2.HighLatitudeRule
import com.batoulapps.adhan2.Madhab
import com.batoulapps.adhan2.PrayerTimes
import com.batoulapps.adhan2.Qibla
import com.batoulapps.adhan2.data.DateComponents
import java.time.Instant
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class Prayer { FAJR, SUNRISE, DHUHR, ASR, MAGHRIB, ISHA }

enum class Method(val labelFr: String, val labelAr: String) {
    MWL("Ligue islamique mondiale", "رابطة العالم الإسلامي"),
    UMM_AL_QURA("Umm Al-Qura, La Mecque", "أم القرى، مكة المكرمة"),
    EGYPT("Autorité égyptienne", "الهيئة المصرية العامة للمساحة"),
    KARACHI("Université de Karachi", "جامعة العلوم الإسلامية بكراتشي"),
    ISNA("Amérique du Nord (ISNA)", "الجمعية الإسلامية لأمريكا الشمالية"),
    FRANCE_12("France, angles de 12 degrés", "فرنسا، زاوية ١٢ درجة"),
    TURKEY("Turquie (Diyanet)", "رئاسة الشؤون الدينية التركية"),
    DUBAI("Dubaï", "دبي"),
    QATAR("Qatar", "قطر"),
    KUWAIT("Koweït", "الكويت"),
    SINGAPORE("Singapour, Asie du Sud-Est", "سنغافورة"),
}

data class DayTimes(val date: LocalDate, val times: Map<Prayer, Instant>)
data class NextPrayer(val prayer: Prayer, val at: Instant)

@OptIn(kotlin.time.ExperimentalTime::class)
object PrayerCalculator {
    fun day(lat: Double, lon: Double, date: LocalDate, method: Method, hanafi: Boolean, offsets: Map<Prayer, Int> = emptyMap()): DayTimes {
        val c = Coordinates(lat, lon)
        // Aux latitudes élevées, le crépuscule peut ne pas disparaître : règle du septième de nuit, recommandée par la bibliothèque au-delà de 48 degrés.
        val rule = if (abs(lat) > 48) HighLatitudeRule.SEVENTH_OF_THE_NIGHT else HighLatitudeRule.MIDDLE_OF_THE_NIGHT
        val p = base(method).copy(madhab = if (hanafi) Madhab.HANAFI else Madhab.SHAFI, highLatitudeRule = rule)
        val t = PrayerTimes(c, DateComponents(date.year, date.monthValue, date.dayOfMonth), p)
        val raw = mapOf(Prayer.FAJR to t.fajr, Prayer.SUNRISE to t.sunrise, Prayer.DHUHR to t.dhuhr, Prayer.ASR to t.asr, Prayer.MAGHRIB to t.maghrib, Prayer.ISHA to t.isha)
        return DayTimes(date, raw.mapValues { (k, v) -> Instant.ofEpochMilli(v.toEpochMilliseconds()).plusSeconds(60L * (offsets[k] ?: 0)) })
    }

    private fun base(m: Method): CalculationParameters = when (m) {
        Method.MWL -> CalculationMethod.MUSLIM_WORLD_LEAGUE.parameters
        Method.UMM_AL_QURA -> CalculationMethod.UMM_AL_QURA.parameters
        Method.EGYPT -> CalculationMethod.EGYPTIAN.parameters
        Method.KARACHI -> CalculationMethod.KARACHI.parameters
        Method.ISNA -> CalculationMethod.NORTH_AMERICA.parameters
        Method.FRANCE_12 -> CalculationMethod.OTHER.parameters.copy(fajrAngle = 12.0, ishaAngle = 12.0)
        Method.TURKEY -> CalculationMethod.TURKEY.parameters
        Method.DUBAI -> CalculationMethod.DUBAI.parameters
        Method.QATAR -> CalculationMethod.QATAR.parameters
        Method.KUWAIT -> CalculationMethod.KUWAIT.parameters
        Method.SINGAPORE -> CalculationMethod.SINGAPORE.parameters
    }

    /** Prochaine prière obligatoire après [now], en regardant aujourd'hui puis demain. Le lever du soleil n'est pas une prière. */
    fun next(now: Instant, today: DayTimes, tomorrow: DayTimes): NextPrayer =
        (today.times.entries + tomorrow.times.entries).filter { it.key != Prayer.SUNRISE && it.value > now }.minBy { it.value }.let { NextPrayer(it.key, it.value) }

    fun current(now: Instant, today: DayTimes): Prayer? = today.times.entries.filter { it.value <= now }.maxByOrNull { it.value }?.key

    /** Direction de la Kaaba, en degrés depuis le nord vrai, dans le sens horaire. */
    fun qibla(lat: Double, lon: Double): Double = Qibla(Coordinates(lat, lon)).direction

    fun distanceToKaabaKm(lat: Double, lon: Double): Double {
        val la = Math.toRadians(lat); val lb = Math.toRadians(21.4225); val dLat = lb - la; val dLon = Math.toRadians(39.8262 - lon)
        val h = sin(dLat / 2).let { it * it } + cos(la) * cos(lb) * sin(dLon / 2).let { it * it }
        return 2 * 6371.0 * atan2(sqrt(h), sqrt(1 - h))
    }
}

data class HijriDate(val year: Int, val month: Int, val day: Int) {
    val monthFr get() = MONTHS_FR[month - 1]
    val monthAr get() = MONTHS_AR[month - 1]
    companion object {
        val MONTHS_FR = listOf("Mouharram", "Safar", "Rabi al-awwal", "Rabi ath-thani", "Joumada al-oula", "Joumada ath-thania", "Rajab", "Chaabane", "Ramadan", "Chawwal", "Dhou al-qi'da", "Dhou al-hijja")
        val MONTHS_AR = listOf("محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة")
        /** Calendrier Umm al-Qura. [adjust] corrige l'écart avec l'observation locale du croissant. */
        fun of(date: LocalDate, adjust: Int = 0): HijriDate = HijrahDate.from(date.plusDays(adjust.toLong())).let {
            HijriDate(it.get(ChronoField.YEAR), it.get(ChronoField.MONTH_OF_YEAR), it.get(ChronoField.DAY_OF_MONTH))
        }
        fun monthLength(year: Int, month: Int) = HijrahDate.of(year, month, 1).lengthOfMonth()
        fun gregorian(year: Int, month: Int, day: Int, adjust: Int = 0): LocalDate = LocalDate.from(HijrahDate.of(year, month, day)).minusDays(adjust.toLong())
    }
}

/** Jours signalés dans le calendrier. Seules des dates communément admises sont listées. */
enum class HijriEvent(val month: Int, val day: Int, val fr: String, val ar: String) {
    NEW_YEAR(1, 1, "Premier jour de l'année hégirienne", "رأس السنة الهجرية"),
    TASUA(1, 9, "Tassoua, jeûne recommandé", "تاسوعاء، صيام مستحب"),
    ASHURA(1, 10, "Achoura, jeûne recommandé", "عاشوراء، صيام مستحب"),
    RAMADAN(9, 1, "Début du mois de Ramadan", "أول رمضان"),
    LAST_TEN(9, 21, "Dix dernières nuits de Ramadan", "العشر الأواخر من رمضان"),
    FITR(10, 1, "Aïd al-Fitr", "عيد الفطر"),
    DHUL_HIJJA(12, 1, "Dix premiers jours de Dhou al-hijja", "عشر ذي الحجة"),
    ARAFA(12, 9, "Jour de Arafat, jeûne recommandé hors pèlerinage", "يوم عرفة، صيام مستحب لغير الحاج"),
    ADHA(12, 10, "Aïd al-Adha", "عيد الأضحى");
    companion object { fun on(h: HijriDate) = entries.firstOrNull { it.month == h.month && it.day == h.day } }
}
