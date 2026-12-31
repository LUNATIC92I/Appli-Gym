package com.alquran.data.content

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.PrimaryKey

/** Base de contenu, en lecture seule, produite par al-quran/pipeline. Chaque texte religieux renvoie à une ligne de [SourceEntity]. */
@Entity(tableName = "source")
data class SourceEntity(
    @PrimaryKey val id: String, val kind: String, val titleFr: String, val titleAr: String, val author: String,
    val version: String, val url: String, val licence: String, val offline: Boolean, val sha256: String, val position: Int,
)

@Entity(tableName = "surah")
data class SurahEntity(
    @PrimaryKey val id: Int, val nameAr: String, val nameTr: String, val nameFr: String, val meccan: Boolean, val revelationOrder: Int,
    val ayahCount: Int, val firstAyah: Int, val page: Int, val juz: Int,
)

@Entity(tableName = "ayah", indices = [Index("surah", "number"), Index("page"), Index("juz"), Index("quarter")])
data class AyahEntity(
    @PrimaryKey val id: Int, val surah: Int, val number: Int, val text: String, val translit: String,
    val page: Int, val juz: Int, val quarter: Int, val sajda: Int,
)

@Entity(tableName = "translation", primaryKeys = ["source", "ayah"])
data class TranslationEntity(val source: String, val ayah: Int, val text: String, val notes: String)

@Entity(tableName = "tafsir", primaryKeys = ["source", "ayah"])
data class TafsirEntity(val source: String, val ayah: Int, val text: String)

/** Empreintes des tafsirs téléchargés à la demande : un texte altéré est refusé. */
@Entity(tableName = "tafsir_hash", primaryKeys = ["source", "ayah"])
data class TafsirHashEntity(val source: String, val ayah: Int, val hash: String)

@Entity(tableName = "category")
data class CategoryEntity(@PrimaryKey val id: String, val kind: String, val titleFr: String, val titleAr: String, val position: Int)

/** Zikr ou invocation. Si [ayahFrom] > 0, le texte est un passage du Coran, lu dans la table ayah. */
@Entity(tableName = "dhikr")
data class DhikrEntity(
    @PrimaryKey val id: Int, val source: String, val titleFr: String, val titleAr: String, val textAr: String, val translit: String, val textFr: String,
    val repeat: Int, val reference: String, val page: Int, val ayahFrom: Int, val ayahTo: Int,
)

@Entity(tableName = "dhikr_category", primaryKeys = ["category", "dhikr"], indices = [Index("dhikr")])
data class DhikrCategoryEntity(val category: String, val dhikr: Int, val position: Int)

@Entity(tableName = "hadith")
data class HadithEntity(
    @PrimaryKey val id: Int, val titleFr: String, val textFr: String, val textAr: String, val attributionFr: String, val attributionAr: String,
    val gradeFr: String, val gradeAr: String, val explanationFr: String, val explanationAr: String, val lessonsFr: String, val lessonsAr: String,
)

/** Sujets des « merveilles » et de l'histoire. [status] : « texte » (contenu explicite) ou « interpretation » (avis partagés). */
@Entity(tableName = "topic", indices = [Index("category")])
data class TopicEntity(
    @PrimaryKey val id: String, val category: String, val position: Int, val status: String, val dateFr: String,
    val titleFr: String, val titleAr: String, val bodyFr: String, val bodyAr: String,
    val lessonsFr: String, val lessonsAr: String, val worksFr: String, val worksAr: String,
)

/** Référence d'un sujet : kind = « ayah » (a..b) ou « hadith » (a). */
@Entity(tableName = "topic_ref", primaryKeys = ["topic", "position"], indices = [Index("a")])
data class TopicRefEntity(val topic: String, val position: Int, val kind: String, val a: Int, val b: Int)

@Entity(tableName = "vocab")
data class VocabEntity(
    @PrimaryKey val id: Int, val word: String, val root: String, val fr: String, val lesson: Int, val occurrences: Int, val ayah: Int, val wordIndex: Int,
)

@Entity(tableName = "city", indices = [Index("country"), Index("population")])
data class CityEntity(
    @PrimaryKey val id: Int, val name: String, val search: String, val country: String, val lat: Double, val lon: Double, val tz: String, val population: Int,
)

@Fts4(tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "ayah_fts")
data class AyahFts(@PrimaryKey @ColumnInfo(name = "rowid") val id: Int, val ar: String, val fr: String)

@Fts4(tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "dhikr_fts")
data class DhikrFts(@PrimaryKey @ColumnInfo(name = "rowid") val id: Int, val ar: String, val fr: String)

@Fts4(tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "hadith_fts")
data class HadithFts(@PrimaryKey @ColumnInfo(name = "rowid") val id: Int, val ar: String, val fr: String)

@Fts4(tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "topic_fts")
data class TopicFts(@PrimaryKey @ColumnInfo(name = "rowid") val id: Int, val topic: String, val ar: String, val fr: String)

/** Guide pratique : un module réunit des étapes. [orderFr] : éléments de l'exercice de remise en ordre, dans le bon ordre, un par ligne. */
@Entity(tableName = "guide_module")
data class GuideModuleEntity(
    @PrimaryKey val id: String, val position: Int, val icon: String, val titleFr: String, val titleAr: String, val subtitleFr: String, val subtitleAr: String,
    val exerciseFr: String, val orderFr: String,
)

@Entity(tableName = "guide_step", indices = [Index("module", "position")])
data class GuideStepEntity(@PrimaryKey val id: String, val module: String, val position: Int, val titleFr: String, val titleAr: String, val illustration: String)

/**
 * Contenu d'une étape. kind = text, action, condition, error, note (texte rédigé dans [textFr]),
 * dhikr ([a] : identifiant), ayah ([a]..[b]), hadith ([a] : HadeethEnc) ou citation ([ref] : [CitationEntity]).
 */
@Entity(tableName = "guide_block", primaryKeys = ["step", "position"])
data class GuideBlockEntity(val step: String, val position: Int, val kind: String, val textFr: String, val a: Int, val b: Int, val ref: String)

/** Avis des quatre écoles sur un point, avec les pages de l'ouvrage de fiqh comparé consulté. */
@Entity(tableName = "guide_school", primaryKeys = ["step", "position"])
data class GuideSchoolEntity(val step: String, val position: Int, val subjectFr: String, val hanafi: String, val maliki: String, val shafii: String, val hanbali: String, val pages: String)

@Entity(tableName = "guide_quiz", indices = [Index("module"), Index("step")])
data class GuideQuizEntity(@PrimaryKey val id: Int, val module: String, val step: String, val question: String, val good: String, val wrong1: String, val wrong2: String, val explanation: String)

/** Extrait de hadith découpé dans le recueil par le générateur. [meaningFr] est une paraphrase de la rédaction, signalée comme telle. */
@Entity(tableName = "citation")
data class CitationEntity(@PrimaryKey val id: String, val collection: String, val number: Int, val textAr: String, val meaningFr: String, val gradeFr: String, val gradeAr: String)

@Fts4(tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "guide_fts")
data class GuideFts(@PrimaryKey @ColumnInfo(name = "rowid") val id: Int, val topic: String, val ar: String, val fr: String)
