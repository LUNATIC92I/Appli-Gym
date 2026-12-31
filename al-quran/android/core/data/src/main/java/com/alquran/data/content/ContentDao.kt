package com.alquran.data.content

import androidx.room.Dao
import androidx.room.Query

data class DhikrRow(
    val id: Int, val source: String, val titleFr: String, val titleAr: String, val textAr: String, val translit: String, val textFr: String,
    val repeat: Int, val reference: String, val page: Int, val ayahFrom: Int, val ayahTo: Int, val categories: String?,
)
data class CategoryRow(val id: String, val kind: String, val titleFr: String, val titleAr: String, val count: Int)
data class TextRow(val ayah: Int, val text: String, val notes: String)

data class StepCount(val step: String, val count: Int)

@Dao
interface ContentDao {
    @Query("SELECT * FROM source ORDER BY position") suspend fun sources(): List<SourceEntity>
    @Query("SELECT * FROM surah ORDER BY id") suspend fun surahs(): List<SurahEntity>
    @Query("SELECT * FROM ayah ORDER BY id") suspend fun allAyahs(): List<AyahEntity>
    @Query("SELECT * FROM ayah WHERE id BETWEEN :from AND :to ORDER BY id") suspend fun ayahs(from: Int, to: Int): List<AyahEntity>
    @Query("SELECT * FROM ayah WHERE id IN (:ids) ORDER BY id") suspend fun ayahsById(ids: List<Int>): List<AyahEntity>
    @Query("SELECT ayah, text, notes FROM translation WHERE source = :source AND ayah BETWEEN :from AND :to ORDER BY ayah")
    suspend fun translations(source: String, from: Int, to: Int): List<TextRow>
    @Query("SELECT ayah, text, notes FROM translation WHERE source = :source AND ayah IN (:ids)")
    suspend fun translationsById(source: String, ids: List<Int>): List<TextRow>
    @Query("SELECT * FROM ayah WHERE id IN (SELECT MIN(id) FROM ayah GROUP BY juz) ORDER BY id") suspend fun juzStarts(): List<AyahEntity>
    @Query("SELECT * FROM ayah WHERE id IN (SELECT MIN(id) FROM ayah GROUP BY quarter) ORDER BY id") suspend fun quarterStarts(): List<AyahEntity>
    @Query("SELECT * FROM ayah WHERE id IN (SELECT MIN(id) FROM ayah GROUP BY page) ORDER BY id") suspend fun pageStarts(): List<AyahEntity>

    @Query("SELECT * FROM tafsir WHERE source = :source AND ayah = :ayah") suspend fun tafsir(source: String, ayah: Int): TafsirEntity?
    @Query("SELECT * FROM tafsir WHERE source = :source AND ayah < :ayah AND ayah >= :first ORDER BY ayah DESC LIMIT 1") suspend fun previousTafsir(source: String, ayah: Int, first: Int): TafsirEntity?
    @Query("SELECT hash FROM tafsir_hash WHERE source = :source AND ayah = :ayah") suspend fun tafsirHash(source: String, ayah: Int): String?
    @Query("SELECT * FROM tafsir_hash WHERE source = :source AND ayah BETWEEN :from AND :to") suspend fun tafsirHashes(source: String, from: Int, to: Int): List<TafsirHashEntity>

    @Query("SELECT c.id, c.kind, c.titleFr, c.titleAr, COUNT(d.dhikr) AS count FROM category c LEFT JOIN dhikr_category d ON d.category = c.id WHERE c.kind = :kind GROUP BY c.id ORDER BY c.position")
    suspend fun categories(kind: String): List<CategoryRow>
    @Query("SELECT d.*, NULL AS categories FROM dhikr d JOIN dhikr_category c ON c.dhikr = d.id WHERE c.category = :category ORDER BY c.position")
    suspend fun dhikrOf(category: String): List<DhikrRow>
    @Query("SELECT d.*, (SELECT GROUP_CONCAT(category) FROM dhikr_category WHERE dhikr = d.id) AS categories FROM dhikr d WHERE d.id IN (:ids)")
    suspend fun dhikrById(ids: List<Int>): List<DhikrRow>

    @Query("SELECT c.id, c.kind, c.titleFr, c.titleAr, COUNT(t.id) AS count FROM category c LEFT JOIN topic t ON t.category = c.id WHERE c.kind = :kind GROUP BY c.id ORDER BY c.position")
    suspend fun topicCategories(kind: String): List<CategoryRow>
    @Query("SELECT * FROM topic WHERE category = :category ORDER BY position") suspend fun topics(category: String): List<TopicEntity>
    @Query("SELECT * FROM topic WHERE id = :id") suspend fun topic(id: String): TopicEntity?
    @Query("SELECT * FROM topic_ref WHERE topic = :id ORDER BY position") suspend fun topicRefs(id: String): List<TopicRefEntity>
    @Query("SELECT DISTINCT a FROM topic_ref WHERE kind = 'ayah' AND a = b ORDER BY a") suspend fun dailyAyahs(): List<Int>
    @Query("SELECT DISTINCT t.* FROM topic t JOIN topic_ref r ON r.topic = t.id WHERE r.kind = 'ayah' AND :ayah BETWEEN r.a AND r.b ORDER BY t.category, t.position")
    suspend fun topicsForAyah(ayah: Int): List<TopicEntity>
    @Query("SELECT * FROM hadith WHERE id IN (:ids)") suspend fun hadiths(ids: List<Int>): List<HadithEntity>

    @Query("SELECT * FROM guide_module ORDER BY position") suspend fun guideModules(): List<GuideModuleEntity>
    @Query("SELECT s.* FROM guide_step s JOIN guide_module m ON m.id = s.module ORDER BY m.position, s.position") suspend fun guideSteps(): List<GuideStepEntity>
    @Query("SELECT * FROM guide_block WHERE step = :step ORDER BY position") suspend fun guideBlocks(step: String): List<GuideBlockEntity>
    @Query("SELECT step, COUNT(*) AS count FROM guide_block WHERE kind = 'action' GROUP BY step") suspend fun guideActions(): List<StepCount>
    @Query("SELECT * FROM guide_school WHERE step = :step ORDER BY position") suspend fun guideSchools(step: String): List<GuideSchoolEntity>
    @Query("SELECT * FROM guide_quiz WHERE module = :module ORDER BY id") suspend fun guideQuiz(module: String): List<GuideQuizEntity>
    @Query("SELECT * FROM citation WHERE id IN (:ids)") suspend fun citations(ids: List<String>): List<CitationEntity>
    @Query("SELECT topic FROM guide_fts WHERE guide_fts MATCH :q ORDER BY rowid LIMIT :limit") suspend fun searchGuide(q: String, limit: Int): List<String>

    @Query("SELECT * FROM vocab ORDER BY id") suspend fun vocab(): List<VocabEntity>
    @Query("SELECT * FROM city WHERE search LIKE :prefix || '%' OR search LIKE '% ' || :prefix || '%' ORDER BY population DESC LIMIT 40") suspend fun cities(prefix: String): List<CityEntity>
    @Query("SELECT * FROM city WHERE lat BETWEEN :lat - 1.5 AND :lat + 1.5 AND lon BETWEEN :lon - 1.5 AND :lon + 1.5 ORDER BY (lat - :lat) * (lat - :lat) + (lon - :lon) * (lon - :lon) LIMIT 1")
    suspend fun nearest(lat: Double, lon: Double): CityEntity?

    @Query("SELECT rowid FROM ayah_fts WHERE ayah_fts MATCH :q ORDER BY rowid LIMIT :limit") suspend fun searchAyah(q: String, limit: Int): List<Int>
    @Query("SELECT COUNT(*) FROM ayah_fts WHERE ayah_fts MATCH :q") suspend fun countAyah(q: String): Int
    @Query("SELECT rowid FROM dhikr_fts WHERE dhikr_fts MATCH :q LIMIT :limit") suspend fun searchDhikr(q: String, limit: Int): List<Int>
    @Query("SELECT rowid FROM hadith_fts WHERE hadith_fts MATCH :q LIMIT :limit") suspend fun searchHadith(q: String, limit: Int): List<Int>
    @Query("SELECT topic FROM topic_fts WHERE topic_fts MATCH :q LIMIT :limit") suspend fun searchTopic(q: String, limit: Int): List<String>
}
