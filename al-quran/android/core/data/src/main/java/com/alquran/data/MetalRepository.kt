package com.alquran.data

import com.alquran.data.user.MetalPrice
import com.alquran.data.user.UserDao
import com.alquran.domain.Metal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.Clock
import java.time.LocalDate

/**
 * Prix indicatifs de l'or et de l'argent, publiés une fois par jour par onces troy. Aucune donnée personnelle n'est envoyée :
 * le même fichier public est demandé quelle que soit la monnaie. Le dernier prix reste disponible hors connexion, avec sa date.
 */
class MetalRepository(private val dao: UserDao, private val http: OkHttpClient, private val clock: Clock, private val hosts: List<String> = HOSTS) {
    fun prices(currency: String): Flow<List<MetalPrice>> = dao.metalPrices(currency)

    /** Vrai si les deux métaux ont été mis à jour. En cas d'échec, les prix déjà enregistrés ne changent pas. */
    suspend fun refresh(): Boolean = withContext(Dispatchers.IO) {
        for (h in hosts) try { val rows = read(h, Metal.GOLD, "xau") + read(h, Metal.SILVER, "xag"); dao.putPrices(rows); return@withContext true } catch (e: CancellationException) { throw e } catch (_: Exception) { }
        false
    }

    private fun read(host: String, metal: Metal, code: String): List<MetalPrice> {
        val body = http.newCall(Request.Builder().url("$host$code.min.json").build()).execute().use { r -> if (!r.isSuccessful) throw IOException("${r.code}"); r.body.string() }
        val j = Json.parseToJsonElement(body).jsonObject; val date = LocalDate.parse(j.getValue("date").jsonPrimitive.content); val rates = j.getValue(code).jsonObject
        if (date.isAfter(LocalDate.now(clock).plusDays(2))) throw IOException("Date incohérente")
        return CURRENCIES.map { c ->
            val ounce = rates[c.lowercase()]?.jsonPrimitive?.doubleOrNull ?: throw IOException("$c absent")
            if (!ounce.isFinite() || ounce <= 0) throw IOException("$c incohérent")
            MetalPrice(metal.name, c, ounce / TROY_OUNCE, date.toString(), clock.millis())
        }
    }

    companion object {
        const val TROY_OUNCE = 31.1034768
        val HOSTS = listOf("https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/", "https://latest.currency-api.pages.dev/v1/currencies/")
        val CURRENCIES = listOf("XAF", "XOF", "EUR", "USD", "MAD", "DZD", "TND", "MRU", "GNF", "CDF", "NGN", "KMF", "DJF", "EGP", "SAR", "AED", "QAR", "KWD", "TRY", "CHF", "CAD", "GBP")
    }
}
