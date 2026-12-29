package com.hbh.data

import com.hbh.domain.Api
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import retrofit2.HttpException
import retrofit2.http.*
import java.io.IOException
import java.util.concurrent.TimeUnit

interface HbhApi {
    @POST("v1/auth/register") suspend fun register(@Body b: Api.Register): Api.Session
    @POST("v1/auth/login") suspend fun login(@Body b: Api.Login): Api.Session
    @POST("v1/auth/logout") suspend fun logout(@Body b: Api.Refresh)
    @POST("v1/auth/password/forgot") suspend fun forgot(@Body b: Api.Forgot)
    @POST("v1/auth/password/reset") suspend fun reset(@Body b: Api.Reset)
    @HTTP(method = "DELETE", path = "v1/me", hasBody = true) suspend fun deleteAccount(@Body b: Api.DeleteAccount)
    @POST("v1/sync") suspend fun sync(@Body b: Api.SyncRequest): Api.SyncResponse
    @GET("v1/content") suspend fun content(@retrofit2.http.Query("since") since: Long): Api.ContentUpdate
    @GET("v1/ai/status") suspend fun aiStatus(): Api.AiStatus
    @POST("v1/ai/tutor") suspend fun tutor(@Body b: Api.TutorRequest): Api.Reply
    @POST("v1/ai/conversation/reply") suspend fun reply(@Body b: Api.ReplyRequest): Api.Reply
    @POST("v1/ai/conversation/evaluate") suspend fun evaluate(@Body b: Api.ReplyRequest): Api.Evaluation
    @POST("v1/ai/writing") suspend fun writing(@Body b: Api.WritingRequest): Api.WritingFeedback
    @POST("v1/certificates") suspend fun certificate(@Body b: Api.CertificateRequest): Api.Certificate
    @GET("v1/certificates") suspend fun certificates(): List<Api.Certificate>
}

sealed interface Outcome<out T> {
    data class Ok<T>(val value: T) : Outcome<T>
    data class Failed(val reason: Reason, val detail: String? = null) : Outcome<Nothing>
}

enum class Reason { NOT_CONFIGURED, OFFLINE, SIGNED_OUT, LIMIT, UNAVAILABLE, INVALID, SERVER }

private val errorJson = Json { ignoreUnknownKeys = true }

suspend fun <T> call(block: suspend () -> T): Outcome<T> = try {
    Outcome.Ok(block())
} catch (e: CancellationException) {
    throw e
} catch (e: HttpException) {
    val body = e.response()?.errorBody()?.string()?.let { runCatching { errorJson.decodeFromString<Api.Error>(it) }.getOrNull() }
    Outcome.Failed(
        when (e.code()) { 401 -> Reason.SIGNED_OUT; 429 -> Reason.LIMIT; 503 -> Reason.UNAVAILABLE; in 400..499 -> Reason.INVALID; else -> Reason.SERVER },
        body?.message,
    )
} catch (_: IOException) {
    Outcome.Failed(Reason.OFFLINE)
} catch (_: kotlinx.serialization.SerializationException) {
    // Réponse illisible (portail Wi-Fi, version incompatible) : l'application continue avec ses données locales.
    Outcome.Failed(Reason.SERVER)
}

/** Ajoute le jeton, le renouvelle une seule fois en cas de 401 et ferme la session si le renouvellement est refusé. */
class SessionAuth(private val prefs: PreferencesRepository, private val baseUrl: String) : Interceptor, Authenticator {
    private val plain = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()
    private val json = Json { ignoreUnknownKeys = true }

    override fun intercept(chain: Interceptor.Chain): Response {
        // Les messages d'erreur du serveur suivent la langue de l'application.
        val req = chain.request().newBuilder().header("Accept-Language", java.util.Locale.getDefault().language).build()
        if ("/v1/auth/" in req.url.encodedPath) return chain.proceed(req)
        val token = runBlocking { prefs.session.first() }?.accessToken ?: return chain.proceed(req)
        return chain.proceed(req.newBuilder().header("Authorization", "Bearer $token").build())
    }

    @Synchronized
    override fun authenticate(route: Route?, response: Response): Request? {
        val used = response.request.header("Authorization")?.removePrefix("Bearer ") ?: return null
        if (response.priorResponse != null) return null
        val current = runBlocking { prefs.session.first() } ?: return null
        val fresh = if (current.accessToken != used) current else {
            val body = json.encodeToString(Api.Refresh.serializer(), Api.Refresh(current.refreshToken)).toRequestBody("application/json".toMediaType())
            try {
                plain.newCall(Request.Builder().url("${baseUrl}v1/auth/refresh").post(body).build()).execute().use { r ->
                    if (r.isSuccessful) json.decodeFromString<Api.Session>(r.body.string()).also { runBlocking { prefs.saveSession(it) } }
                    else { if (r.code == 401) runBlocking { prefs.saveSession(null) }; null }
                }
            } catch (_: IOException) { null }
        } ?: return null
        return response.request.newBuilder().header("Authorization", "Bearer ${fresh.accessToken}").build()
    }
}
