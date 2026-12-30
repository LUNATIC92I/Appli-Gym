package com.alquran.domain

import java.security.MessageDigest
import java.text.Normalizer

/** Formes de recherche. Elles servent uniquement à comparer : le texte affiché est toujours celui de la source. */
object SearchText {
    private val marks = Regex("[\u0610-\u061a\u064b-\u065f\u0670\u06d6-\u06ed\u0640]")
    private val notArabic = Regex("[^\u0621-\u064a ]")
    private val combining = Regex("\\p{Mn}+")
    private val notLatin = Regex("[^0-9a-zʿ]+")

    /** Doit rester identique à norm_ar dans pipeline/commun.py (vérifié par un test sur la base livrée). */
    fun arabic(s: String): String = marks.replace(s, "").replace(Regex("[أإآٱ]"), "ا").replace('ى', 'ي').replace('ة', 'ه')
        .replace('ؤ', 'و').replace('ئ', 'ي').let { notArabic.replace(it, " ") }.trim().replace(Regex(" +"), " ")

    fun latin(s: String): String = Normalizer.normalize(s.replace("œ", "oe").replace("Œ", "oe").replace("æ", "ae").replace('’', '\''), Normalizer.Form.NFD)
        .let { combining.replace(it, "") }.lowercase().let { notLatin.replace(it, " ") }.trim()

    fun isArabic(s: String) = s.any { it in '\u0621'..'\u064a' || it == 'ٱ' }

    /** Requête FTS4 : tous les mots exigés, préfixe accepté sur chacun. */
    fun match(q: String): String? {
        val ar = isArabic(q)
        val words = (if (ar) arabic(q) else latin(q)).split(' ').filter { it.isNotBlank() && (ar || it.length > 1 || it[0].isDigit()) }
        return words.takeIf { it.isNotEmpty() }?.joinToString(" ") { (if (ar) "ar:" else "fr:") + it + "*" }
    }
}

/** Référence saisie directement : « 2:255 », « 2 255 », « 18 », « 2:255-257 ». */
data class VerseRef(val surah: Int, val ayah: Int?) {
    companion object {
        private val r = Regex("^\\s*(\\d{1,3})(?:\\s*[:.,\\s/]\\s*(\\d{1,3}))?\\s*$")
        fun parse(q: String): VerseRef? = r.find(western(q))?.let { m ->
            VerseRef(m.groupValues[1].toInt(), m.groupValues[2].toIntOrNull()).takeIf { it.surah in 1..114 && (it.ayah ?: 1) >= 1 }
        }
        private fun western(s: String) = s.map { if (it in '٠'..'٩') '0' + (it - '٠') else it }.joinToString("")
    }
}

object Integrity {
    /** SHA-256 des 6236 versets Tanzil Uthmani, un par ligne au format « sourate|verset|texte ». Calculé par le pipeline sur le fichier d'origine. */
    const val QURAN_SHA256 = "76781116345a687997d203ae154d64ceae9d06722139cd0e454c0d446f6da1d8"
    const val AYAH_COUNT = 6236

    fun sha256(lines: Sequence<String>): String {
        val d = MessageDigest.getInstance("SHA-256")
        lines.forEach { d.update(it.toByteArray(Charsets.UTF_8)); d.update('\n'.code.toByte()) }
        return hex(d.digest())
    }
    /** Empreinte courte (128 bits) d'un commentaire téléchargé. */
    fun short(text: String): String = hex(MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))).take(32)
    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
}

object Basmala {
    /** Longueur, dans le texte source du verset 1, de la basmala qui précède le verset. 0 si la sourate n'en porte pas. */
    fun prefixLength(surah: Int, ayah: Int, text: String): Int {
        if (ayah != 1 || surah == 1 || surah == 9) return 0
        var spaces = 0
        text.forEachIndexed { i, c -> if (c == ' ' && ++spaces == 4) return i + 1 }
        return 0
    }
}

object QuranWords {
    /** Mots d'un verset. Les signes de pause et de division, isolés par des espaces dans la source, restent attachés au mot voisin : la réunion des mots redonne le texte exact. */
    fun of(text: String): List<String> {
        val out = mutableListOf<String>(); var lead = ""
        text.split(' ').forEach { w ->
            if (SearchText.arabic(w).isNotEmpty()) { out += lead + w; lead = "" }
            else if (out.isEmpty()) lead += "$w " else out[out.size - 1] = out.last() + " " + w
        }
        return out
    }
}
