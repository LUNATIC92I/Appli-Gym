package com.hbh.academy

import com.hbh.academy.feature.Ipa
import com.hbh.academy.speech.PauseMeter
import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechMathTest {
    @Test fun syllabes() {
        mapOf("/ˈmiːtɪŋ/" to (2 to 1), "/ɪmˈpruːv/" to (2 to 2), "/ˌɪnfəˈmeɪʃən/" to (4 to 3), "/kæt/" to (1 to null), "/əˈnaʊns/" to (2 to 2), "/ˈteɪbl/" to (2 to 1), "/ˌsaɪbəsɪˈkjʊərəti/" to (6 to 4))
            .forEach { (ipa, e) -> assertEquals(ipa, e, Ipa.syllables(ipa) to Ipa.stressed(ipa)) }
    }

    @Test fun pauses() {
        val m = PauseMeter()
        repeat(20) { m.sample(0, 100) }          // silence initial ignoré
        repeat(10) { m.sample(5000, 100) }
        repeat(5) { m.sample(100, 100) }         // trop court
        repeat(10) { m.sample(5000, 100) }
        repeat(12) { m.sample(100, 100) }        // une vraie pause
        m.sample(5000, 100)
        repeat(30) { m.sample(0, 100) }          // silence final ignoré
        assertEquals(1, m.pauses); assertEquals(1200L, m.silenceMs)
    }
}
