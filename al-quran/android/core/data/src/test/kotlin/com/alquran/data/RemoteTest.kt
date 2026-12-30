package com.alquran.data

import androidx.room.Room
import com.alquran.data.content.ContentDatabase
import com.alquran.data.user.UserDatabase
import com.alquran.domain.Reciters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.*
import org.junit.Assert.*
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException

/** Tafsirs et récitations : réponses exactes, altérées, incomplètes, et miroir de secours. */
@RunWith(RobolectricTestRunner::class)
class RemoteTest {
    @get:Rule val tmp = TemporaryFolder()
    private val app = RuntimeEnvironment.getApplication(); private val server = MockWebServer()
    private val content = ContentDatabase.open(app); private val user = Room.inMemoryDatabaseBuilder(app, UserDatabase::class.java).build()
    private val full = javaClass.getResource("/ibn_kathir_112.json")!!.readText(); private val ayahs = Json.parseToJsonElement(full).jsonArray.map { it.jsonObject }
    private var answer: (String) -> MockResponse = { MockResponse(code = 404) }
    private lateinit var repo: TafsirRepository
    private val ikhlas = 6222

    @Before fun start() {
        server.dispatcher = object : Dispatcher() { override fun dispatch(request: RecordedRequest) = answer(request.url.encodedPath) }; server.start()
        val base = server.url("/").toString()
        val api = Retrofit.Builder().baseUrl(base).addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType())).build().create(TafsirApi::class.java)
        repo = TafsirRepository(content.dao(), user.dao(), api, listOf(base + "a/", base + "b/"))
    }
    @After fun stop() { server.close(); content.close(); user.close() }
    private fun ok(s: String) = MockResponse(body = s)

    @Test fun verset_verifie_puis_disponible_hors_connexion() = runBlocking {
        answer = { if (it == "/a/ar-tafsir-ibn-kathir/112/1.json") ok(ayahs[0].toString()) else MockResponse(code = 500) }
        val r = repo.get("ibn_kathir", ikhlas, ikhlas) as TafsirResult.Text; assertTrue(r.text.length > 200)
        answer = { MockResponse(code = 500) }; assertEquals(r, repo.get("ibn_kathir", ikhlas, ikhlas))
    }
    @Test fun texte_altere_refuse() = runBlocking {
        val j = JsonObject(ayahs[0] + ("text" to JsonPrimitive(ayahs[0]["text"]!!.jsonPrimitive.content + " "))); answer = { ok(j.toString()) }
        assertEquals(TafsirResult.Altered, repo.get("ibn_kathir", ikhlas, ikhlas)); assertNull(user.dao().cached("ibn_kathir", ikhlas))
    }
    @Test fun miroir_et_absence_de_reseau() = runBlocking {
        answer = { if (it.startsWith("/b/")) ok(ayahs[0].toString()) else MockResponse(code = 503) }; assertTrue(repo.get("ibn_kathir", ikhlas, ikhlas) is TafsirResult.Text)
        answer = { MockResponse(code = 503) }; assertEquals(TafsirResult.Offline, repo.get("tabari", ikhlas, ikhlas))
    }
    @Test fun sourate_entiere_ou_rien() = runBlocking {
        answer = { ok(full) }; assertEquals(4, repo.downloadSurah("ibn_kathir", 112)); assertEquals(4, repo.downloaded("ibn_kathir", ikhlas, ikhlas + 3).first())
        user.dao().clearTafsirCache(); answer = { ok(full.replaceFirst("الله", "اللة")) }
        assertThrows(IntegrityException::class.java) { runBlocking { repo.downloadSurah("ibn_kathir", 112) } }; assertEquals(0, repo.downloaded("ibn_kathir", 1, 6236).first())
    }
    @Test fun ouvrages_embarques() = runBlocking {
        assertTrue(repo.get("mokhtasar", 1, 1) is TafsirResult.Text); assertTrue(repo.get("saadi", ikhlas, ikhlas) is TafsirResult.Text)
        val s = ContentRepository(content.dao()); val grouped = (1..6236).firstNotNullOf { a -> repo.get("saadi", a, s.ref(a).first.firstAyah) as? TafsirResult.Grouped }; assertTrue(grouped.text.isNotBlank())
        assertEquals(0, server.requestCount)
    }

    private fun audio(): AudioStore { val u = server.url("/"); return AudioStore(tmp.root, OkHttpClient.Builder().addInterceptor { c -> c.proceed(c.request().newBuilder().url(c.request().url.newBuilder().scheme("http").host(u.host).port(u.port).build()).build()) }.build()) }
    private val mp3 = Buffer().write(byteArrayOf(0x49, 0x44, 0x33, 1, 2, 3, 4, 5))
    @Test fun recitation_telechargee_reprise_supprimee() = runBlocking {
        val r = Reciters.of("alafasy"); val s = ContentRepository(content.dao()).surah(112); val store = audio(); val seen = mutableListOf<String>()
        answer = { seen += it; if (it.endsWith("112003.mp3")) MockResponse(code = 503) else MockResponse.Builder().body(mp3.clone()).build() }
        assertThrows(IOException::class.java) { runBlocking { store.download(r, s) { _, _ -> } } }
        assertEquals(2, store.count(r, s)); assertFalse(store.isComplete(r, s)); seen.clear()
        answer = { seen += it; MockResponse.Builder().body(mp3.clone()).build() }; store.download(r, s) { _, _ -> }
        assertEquals(listOf("112003", "112004"), seen.map { it.takeLast(10).take(6) }); assertTrue(store.isComplete(r, s)); assertEquals(mapOf(1 to 1, 112 to 4), store.counts(r)); assertTrue(store.totalBytes() > 0)
        store.delete(r, s); assertEquals(0, store.count(r, s))
    }
    @Test fun page_web_a_la_place_du_son_refusee() = runBlocking {
        val r = Reciters.of("alafasy"); val s = ContentRepository(content.dao()).surah(112); val store = audio(); answer = { ok("<html>portail</html>") }
        assertThrows(IOException::class.java) { runBlocking { store.download(r, s) { _, _ -> } } }; assertEquals(0L, store.totalBytes())
    }
    @Test fun adresse_des_recitations() = assertEquals("https://everyayah.com/data/Alafasy_128kbps/002255.mp3".toHttpUrl(), Reciters.of("alafasy").url(2, 255).toHttpUrl())
}
