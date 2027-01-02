package com.banaye.gym

import com.banaye.data.Catalog
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Chaque exercice livré doit avoir son animation et son image, chaque groupe sa planche. */
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class MediaTest {
    @Test fun aucune_animation_ne_manque() {
        val app = RuntimeEnvironment.getApplication(); val catalog = Catalog(app)
        val files = app.assets.list("mouvements")!!.toSet(); val plates = app.assets.list("groupes")!!.toSet()
        val missing = catalog.exercises.flatMap { listOf("${it.id}.mp4", "${it.id}.webp") }.filter { it !in files }
        assertTrue("Fichiers absents : $missing", missing.isEmpty())
        assertTrue("Planches : $plates", catalog.exercises.map { it.group }.distinct().size == 12 && plates.size == 12)
        assertTrue("Fichiers en trop", files.size == catalog.exercises.size * 2)
    }
}
