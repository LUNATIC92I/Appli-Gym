package com.hbh.server

import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicException
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.models.beta.AnthropicBeta
import com.anthropic.models.beta.messages.BetaCacheControlEphemeral
import com.anthropic.models.beta.messages.BetaJsonOutputFormat
import com.anthropic.models.beta.messages.BetaOutputConfig
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.MessageCreateParams
import com.hbh.domain.Api
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import java.time.Duration

/** Fournisseur Anthropic, par le SDK officiel. La clé reste sur le serveur. */
class AnthropicModel(private val c: Config) : LanguageModel {
    private val client = AnthropicOkHttpClient.builder().apiKey(c.aiKey!!).timeout(Duration.ofSeconds(80)).maxRetries(1).apply { c.aiBaseUrl?.let { baseUrl(it) } }.build()

    override suspend fun complete(system: String, messages: List<Api.ChatMessage>, schema: JsonObject?): String = withContext(Dispatchers.IO) {
        val output = BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.of(c.aiEffort))
        if (schema != null) output.format(BetaJsonOutputFormat.builder().schema(BetaJsonOutputFormat.Schema.builder().putAllAdditionalProperties(schema.mapValues { JsonValue.from(it.value.plain()) }).build()).build())
        val b = MessageCreateParams.builder().model(c.aiModel).maxTokens(if (schema == null) 4_000L else 16_000L).system(system).outputConfig(output.build())
            // Mise en cache du préfixe : les échanges suivants d'une même conversation coûtent moins cher.
            .cacheControl(BetaCacheControlEphemeral.builder().build())
            // En cas de refus par un filtre de sécurité, le service peut répondre avec un autre modèle.
            .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01).fallbacksDefault()
        // Dans une mise en situation, le personnage parle en premier ; l'interface attend un premier message de l'utilisateur.
        if (messages.first().fromLearner.not()) b.addUserMessage("Start the role play with your opening line.")
        messages.forEach { if (it.fromLearner) b.addUserMessage(it.text) else b.addAssistantMessage(it.text) }
        val r = try { client.beta().messages().create(b.build()) } catch (e: AnthropicServiceException) { throw ModelFailure("http_${e.statusCode()}") } catch (e: AnthropicException) { throw ModelFailure(e.javaClass.simpleName) }
        val stop = r.stopReason().orElse(null)
        if (stop == BetaStopReason.REFUSAL) throw ModelFailure("refusal")
        if (stop != BetaStopReason.END_TURN) throw ModelFailure("stop_$stop")
        val texts = r.content().mapNotNull { it.text().orElse(null)?.text() }
        (if (schema == null) texts.joinToString("") else texts.lastOrNull()).orEmpty().trim().ifEmpty { throw ModelFailure("empty") }
    }

    private fun JsonElement.plain(): Any? = when (this) {
        is JsonObject -> mapValues { it.value.plain() }
        is JsonArray -> map { it.plain() }
        is JsonNull -> null
        is JsonPrimitive -> if (isString) content else booleanOrNull ?: longOrNull ?: double
    }
}
