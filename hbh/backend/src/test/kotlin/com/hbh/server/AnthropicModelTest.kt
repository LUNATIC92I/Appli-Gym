package com.hbh.server

import com.hbh.domain.Api
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import kotlin.test.*

/** Vérifie la requête envoyée et la lecture des réponses contre un serveur local. Aucun appel réel au fournisseur n'est fait ici. */
class AnthropicModelTest {
    private val web = MockWebServer().apply { start() }
    private val model = AnthropicModel(Config(0, "", "", "", "x".repeat(32), "http://localhost", false, "test", "model-from-config", web.url("/").toString().trimEnd('/'), "low", 1, 1, null))
    @AfterTest fun stop() = web.shutdown()
    private fun answer(stop: String, vararg text: String) = web.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(
        """{"id":"msg_1","type":"message","role":"assistant","model":"m","content":[${text.joinToString(",") { """{"type":"text","text":${JsonPrimitive(it)}}""" }}],"stop_reason":"$stop","stop_sequence":null,"usage":{"input_tokens":1,"output_tokens":1}}"""))

    @Test fun `requete conforme`() = runBlocking {
        answer("end_turn", """{"a":1}""")
        assertEquals("""{"a":1}""", model.complete("sys", listOf(Api.ChatMessage(false, "Welcome."), Api.ChatMessage(true, "Hi")), Prompts.writingSchema))
        val r = web.takeRequest(); val b = Json.parseToJsonElement(r.body.readUtf8()).jsonObject
        assertEquals("model-from-config", b["model"]!!.jsonPrimitive.content); assertEquals(listOf("user", "assistant", "user"), b["messages"]!!.jsonArray.map { it.jsonObject["role"]!!.jsonPrimitive.content })
        val f = b["output_config"]!!.jsonObject; assertEquals("low", f["effort"]!!.jsonPrimitive.content); assertEquals(Prompts.writingSchema, f["format"]!!.jsonObject["schema"]); assertEquals("default", b["fallbacks"]!!.jsonPrimitive.content)
        assertTrue(r.getHeader("anthropic-beta")!!.contains("server-side-fallback")); assertNull(b["temperature"]); assertNull(b["thinking"])
    }

    @Test fun `reponses inexploitables rejetees`() = runBlocking {
        for ((stop, kind) in listOf("refusal" to "refusal", "max_tokens" to "stop_max_tokens", "schema_enforcement_failed" to "stop_schema_enforcement_failed")) { answer(stop, "x"); assertEquals(kind, assertFailsWith<ModelFailure> { model.complete("s", listOf(Api.ChatMessage(true, "Hi"))) }.kind) }
        web.enqueue(MockResponse().setResponseCode(401).setBody("{}")); assertEquals("http_401", assertFailsWith<ModelFailure> { model.complete("s", listOf(Api.ChatMessage(true, "Hi"))) }.kind)
    }
}
