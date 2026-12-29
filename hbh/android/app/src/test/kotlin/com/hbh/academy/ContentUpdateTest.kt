package com.hbh.academy

import com.hbh.data.ContentRepository
import com.hbh.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class ContentUpdateTest {
    @Test fun corrections_de_la_redaction_appliquees_au_demarrage_suivant() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        java.io.File(app.filesDir, "content-updates.json").delete()
        val word = VocabularyItem(id = "nouveau", word = "handover", fr = "relève", domain = "Cybersecurity", level = Cefr.B2, ipa = "", definition = "", synonyms = emptyList(), antonyms = emptyList(), example = "", exampleFr = "", collocations = emptyList(), register = "")
        ContentRepository(app).store(Api.ContentUpdate(3, emptyList(), listOf(word)))
        ContentRepository(app).store(Api.ContentUpdate(4, emptyList(), listOf(word.copy(fr = "passation"))))
        val all = ContentRepository(app).vocabulary()
        assertEquals("passation", all.single { it.id == "nouveau" }.fr)
    }
}
