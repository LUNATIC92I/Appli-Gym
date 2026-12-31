package com.alquran.data.content

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SourceEntity::class, SurahEntity::class, AyahEntity::class, TranslationEntity::class, TafsirEntity::class, TafsirHashEntity::class,
        CategoryEntity::class, DhikrEntity::class, DhikrCategoryEntity::class, HadithEntity::class, TopicEntity::class, TopicRefEntity::class,
        VocabEntity::class, CityEntity::class, AyahFts::class, DhikrFts::class, HadithFts::class, TopicFts::class,
        GuideModuleEntity::class, GuideStepEntity::class, GuideBlockEntity::class, GuideSchoolEntity::class, GuideQuizEntity::class, CitationEntity::class, GuideFts::class],
    version = 2, exportSchema = true,
)
abstract class ContentDatabase : RoomDatabase() {
    abstract fun dao(): ContentDao

    companion object {
        const val FILE = "content.db"
        /** Le contenu n'est jamais modifié sur l'appareil : une nouvelle version remplace le fichier entier. */
        fun open(context: Context): ContentDatabase = Room.databaseBuilder(context, ContentDatabase::class.java, FILE)
            .createFromAsset(FILE).fallbackToDestructiveMigration(true).build()
    }
}
