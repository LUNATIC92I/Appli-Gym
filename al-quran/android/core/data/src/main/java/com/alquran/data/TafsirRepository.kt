package com.alquran.data

import com.alquran.data.content.ContentDao
import com.alquran.data.user.TafsirCache
import com.alquran.data.user.UserDao
import com.alquran.domain.Integrity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Streaming
import retrofit2.http.Url
import java.io.IOException

@Serializable data class RemoteAyah(val surah: Int, val ayah: Int, val text: String)
@Serializable data class RemoteSurah(val ayahs: List<RemoteAyah>)

interface TafsirApi {
    @GET suspend fun ayah(@Url url: String): RemoteAyah
    @Streaming @GET suspend fun surah(@Url url: String): ResponseBody
}

sealed interface TafsirResult {
    data class Text(val text: String) : TafsirResult
    /** L'exégète a commenté ce verset avec un verset précédent. */
    data class Grouped(val ayah: Int, val text: String) : TafsirResult
    data object None : TafsirResult
    data object Offline : TafsirResult
    /** Le texte reçu ne correspond pas à l'empreinte enregistrée : il n'est ni affiché ni conservé. */
    data object Altered : TafsirResult
}

class IntegrityException(m: String) : IOException(m)

class TafsirRepository(private val content: ContentDao, private val user: UserDao, private val api: TafsirApi, private val hosts: List<String> = HOSTS) {
    @OptIn(ExperimentalSerializationApi::class) private val json = Json { ignoreUnknownKeys = true }

    suspend fun get(source: String, ayah: Int, firstOfSurah: Int): TafsirResult {
        content.tafsir(source, ayah)?.let { return TafsirResult.Text(it.text) }
        val edition = REMOTE[source]
        if (edition == null) {
            if (source == "saadi") content.previousTafsir(source, ayah, firstOfSurah)?.let { return TafsirResult.Grouped(it.ayah, it.text) }
            return TafsirResult.None
        }
        user.cached(source, ayah)?.let { return TafsirResult.Text(it.text) }
        val expected = content.tafsirHash(source, ayah) ?: return TafsirResult.None
        val surah = content.surahs().last { it.firstAyah <= ayah }
        val r = attempt("$edition/${surah.id}/${ayah - surah.firstAyah + 1}.json") { api.ayah(it) } ?: return TafsirResult.Offline
        if (Integrity.short(r.text) != expected) return TafsirResult.Altered
        user.cache(listOf(TafsirCache(source, ayah, r.text)))
        return TafsirResult.Text(r.text)
    }

    /** Télécharge une sourate entière. Chaque commentaire est vérifié avant l'enregistrement ; une seule anomalie annule l'ensemble. */
    @OptIn(ExperimentalSerializationApi::class)
    suspend fun downloadSurah(source: String, surah: Int): Int = withContext(Dispatchers.IO) {
        val s = content.surahs()[surah - 1]
        val hashes = content.tafsirHashes(source, s.firstAyah, s.firstAyah + s.ayahCount - 1).associate { it.ayah to it.hash }
        val body = attempt("${REMOTE.getValue(source)}/$surah.json") { u -> api.surah(u).use { json.decodeFromStream<RemoteSurah>(it.byteStream()) } } ?: throw IOException("Réseau indisponible")
        val rows = body.ayahs.map { TafsirCache(source, s.firstAyah + it.ayah - 1, it.text) }
        rows.forEach { if (Integrity.short(it.text) != hashes[it.ayah]) throw IntegrityException("$source ${it.ayah}") }
        if (rows.size != hashes.size) throw IntegrityException("$source $surah : ${rows.size} sur ${hashes.size}")
        rows.chunked(50).forEach { user.cache(it) }
        rows.size
    }
    fun downloaded(source: String, from: Int, to: Int): Flow<Int> = user.cachedCount(source, from, to)

    /** Essaie le serveur principal puis le miroir, tous deux figés sur la même version publiée. */
    private suspend fun <T> attempt(path: String, call: suspend (String) -> T): T? {
        for (h in hosts) try { return call(h + path) } catch (e: CancellationException) { throw e } catch (_: Exception) { }
        return null
    }

    companion object {
        const val TAG = "v1.4.1"
        val HOSTS = listOf("https://cdn.jsdelivr.net/gh/spa5k/tafsir_api@$TAG/tafsir/", "https://raw.githubusercontent.com/spa5k/tafsir_api/$TAG/tafsir/")
        val REMOTE = mapOf("ibn_kathir" to "ar-tafsir-ibn-kathir", "tabari" to "ar-tafsir-al-tabari", "qurtubi" to "ar-tafseer-al-qurtubi")
    }
}
