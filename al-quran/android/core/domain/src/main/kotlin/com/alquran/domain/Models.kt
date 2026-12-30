package com.alquran.domain

data class Surah(val id: Int, val nameAr: String, val nameTr: String, val nameFr: String, val meccan: Boolean, val order: Int, val ayahCount: Int, val firstAyah: Int, val page: Int, val juz: Int) {
    val lastAyah get() = firstAyah + ayahCount - 1
}
data class Ayah(val id: Int, val surah: Int, val number: Int, val text: String, val translit: String, val page: Int, val juz: Int, val quarter: Int, val sajda: Int) {
    /** Verset sans la basmala d'ouverture, présentée à part comme dans le Mushaf. Le texte stocké reste intact. */
    val body: String get() = text.substring(Basmala.prefixLength(surah, number, text))
    val basmala: String? get() = Basmala.prefixLength(surah, number, text).takeIf { it > 0 }?.let { text.substring(0, it).trim() }
    val key get() = "$surah:$number"
}
data class Verse(val ayah: Ayah, val translation: String, val notes: String)
data class Source(val id: String, val kind: String, val titleFr: String, val titleAr: String, val author: String, val version: String, val url: String, val licence: String, val offline: Boolean, val sha256: String)
data class Category(val id: String, val kind: String, val titleFr: String, val titleAr: String, val count: Int)
data class Dhikr(
    val id: Int, val source: String, val titleFr: String, val titleAr: String, val arabic: String, val translit: String, val french: String,
    val repeat: Int, val reference: String, val page: Int, val ayahFrom: Int, val ayahTo: Int, val categories: List<String> = emptyList(),
) { val fromQuran get() = ayahFrom > 0 }
data class Hadith(
    val id: Int, val titleFr: String, val textFr: String, val textAr: String, val attributionFr: String, val attributionAr: String, val gradeFr: String, val gradeAr: String,
    val explanationFr: String, val explanationAr: String, val lessonsFr: List<String>, val lessonsAr: List<String>,
)
data class Topic(
    val id: String, val category: String, val interpretation: Boolean, val dateFr: String, val titleFr: String, val titleAr: String, val bodyFr: String, val bodyAr: String,
    val lessonsFr: List<String>, val lessonsAr: List<String>, val worksFr: String, val worksAr: String,
)
data class TopicDetail(val topic: Topic, val passages: List<List<Verse>>, val hadiths: List<Hadith>)
data class VocabWord(val id: Int, val word: String, val root: String, val french: String, val lesson: Int, val occurrences: Int, val ayah: Int, val wordIndex: Int)
data class City(val id: Int, val name: String, val country: String, val lat: Double, val lon: Double, val tz: String)

object Quran {
    const val JUZ = 30; const val HIZB = 60; const val PAGES = 604; const val QUARTERS = 240
    fun hizbOf(quarter: Int) = (quarter - 1) / 4 + 1
}

/** Récitateurs disponibles verset par verset sur everyayah.com. */
data class Reciter(val id: String, val nameFr: String, val nameAr: String, val styleFr: String, val styleAr: String, val folder: String) {
    fun url(surah: Int, ayah: Int) = "https://everyayah.com/data/$folder/%03d%03d.mp3".format(java.util.Locale.ROOT, surah, ayah)
}
object Reciters {
    val all = listOf(
        Reciter("alafasy", "Mishary Rashid Al-Afasy", "مشاري راشد العفاسي", "Murattal", "مرتل", "Alafasy_128kbps"),
        Reciter("husary", "Mahmoud Khalil Al-Husary", "محمود خليل الحصري", "Murattal", "مرتل", "Husary_128kbps"),
        Reciter("husary_muallim", "Mahmoud Khalil Al-Husary", "محمود خليل الحصري", "Récitation d'enseignement", "المصحف المعلم", "Husary_Muallim_128kbps"),
        Reciter("abdulbasit", "Abdul Basit Abdus Samad", "عبد الباسط عبد الصمد", "Murattal", "مرتل", "Abdul_Basit_Murattal_192kbps"),
        Reciter("minshawi", "Mohamed Siddiq Al-Minshawi", "محمد صديق المنشاوي", "Murattal", "مرتل", "Minshawy_Murattal_128kbps"),
        Reciter("sudais", "Abdurrahman As-Sudais", "عبد الرحمن السديس", "Murattal", "مرتل", "Abdurrahmaan_As-Sudais_192kbps"),
        Reciter("shatri", "Abu Bakr Ash-Shatri", "أبو بكر الشاطري", "Murattal", "مرتل", "Abu_Bakr_Ash-Shaatree_128kbps"),
        Reciter("muaiqly", "Maher Al-Muaiqly", "ماهر المعيقلي", "Murattal", "مرتل", "MaherAlMuaiqly128kbps"),
        Reciter("alafasy_light", "Mishary Rashid Al-Afasy", "مشاري راشد العفاسي", "Fichiers légers", "ملفات خفيفة", "Alafasy_64kbps"),
    )
    fun of(id: String) = all.firstOrNull { it.id == id } ?: all.first()
}
