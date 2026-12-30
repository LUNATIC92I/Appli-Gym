package com.alquran.data

import com.alquran.domain.Reciter
import com.alquran.domain.Surah
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.Locale

/** Fichiers audio conservés dans l'espace privé de l'application. La présence du fichier final fait foi. */
class AudioStore(private val root: File, private val http: OkHttpClient) {
    fun file(r: Reciter, surah: Int, ayah: Int) = File(File(root, r.folder), "%03d%03d.mp3".format(Locale.ROOT, surah, ayah))
    fun local(r: Reciter, surah: Int, ayah: Int): File? = file(r, surah, ayah).takeIf { it.exists() }
    fun count(r: Reciter, s: Surah): Int = File(root, r.folder).list { _, n -> n.startsWith("%03d".format(Locale.ROOT, s.id)) && n.endsWith(".mp3") }?.size ?: 0
    /** Nombre de versets présents, par sourate. */
    fun counts(r: Reciter): Map<Int, Int> = File(root, r.folder).list { _, n -> n.length == 10 && n.endsWith(".mp3") }.orEmpty().mapNotNull { it.take(3).toIntOrNull() }.groupingBy { it }.eachCount()
    fun isComplete(r: Reciter, s: Surah) = count(r, s) >= s.ayahCount
    fun totalBytes() = root.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    fun delete(r: Reciter, s: Surah) { File(root, r.folder).listFiles { f -> f.name.startsWith("%03d".format(Locale.ROOT, s.id)) }?.forEach { it.delete() } }
    fun deleteAll() { root.deleteRecursively() }

    suspend fun download(r: Reciter, s: Surah, progress: suspend (Int, Int) -> Unit) = withContext(Dispatchers.IO) {
        // La basmala récitée avant la sourate est le premier verset d'Al-Fatiha.
        if (s.id != 1 && s.id != 9 && local(r, 1, 1) == null) fetch(r.url(1, 1), file(r, 1, 1))
        for (n in 1..s.ayahCount) {
            ensureActive()
            if (local(r, s.id, n) == null) fetch(r.url(s.id, n), file(r, s.id, n))
            progress(n, s.ayahCount)
        }
    }
    private fun fetch(url: String, out: File) {
        out.parentFile?.mkdirs()
        val tmp = File(out.path + ".part")
        try {
            http.newCall(Request.Builder().url(url).build()).execute().use { res ->
                if (!res.isSuccessful) throw IOException("HTTP ${res.code}")
                val expected = res.body.contentLength()
                tmp.outputStream().use { res.body.byteStream().copyTo(it) }
                if (expected >= 0 && tmp.length() != expected) throw IOException("Fichier incomplet")
                if (!isMp3(tmp)) throw IOException("Format inattendu")
            }
            if (!tmp.renameTo(out)) throw IOException("Enregistrement impossible")
        } finally { tmp.delete() }
    }
    private fun isMp3(f: File): Boolean = f.inputStream().use { i ->
        val b = ByteArray(3); if (i.read(b) < 3) return false
        (b[0] == 'I'.code.toByte() && b[1] == 'D'.code.toByte() && b[2] == '3'.code.toByte()) || (b[0] == 0xFF.toByte() && (b[1].toInt() and 0xE0) == 0xE0)
    }
}
