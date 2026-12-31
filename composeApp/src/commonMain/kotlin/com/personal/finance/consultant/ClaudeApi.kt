package com.personal.finance.consultant

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** One turn of the conversation as sent to the Messages API. */
sealed interface Turn {
    data class User(val text: String) : Turn
    /** A mid-conversation system message: the money summary. */
    data class Context(val text: String) : Turn
    /** A past reply, replayed with its full `content` array, unchanged. */
    data class Assistant(val contentJson: String) : Turn
}

sealed interface ClaudeResult {
    /** Tokens used by every response that came back, retries included: each one is billed. */
    val usage: List<TokenUsage>

    /** [text] is Claude's JSON answer; [contentJson] is the whole content array, to store and replay. */
    data class Answer(val text: String, val contentJson: String, override val usage: List<TokenUsage> = emptyList()) : ClaudeResult
    data class Failed(val problem: Problem, override val usage: List<TokenUsage> = emptyList()) : ClaudeResult
}

/** The `usage` block of one response. */
data class TokenUsage(
    val model: String,
    val inputTokens: Long,
    val outputTokens: Long,
    val cacheReadTokens: Long,
    val cacheWriteTokens: Long,
)

enum class Problem(val explanation: String) {
    NO_KEY("Add your Claude API key in Settings first."),
    KEY_REJECTED("Anthropic didn't accept the API key. Check it in Settings."),
    NOT_ALLOWED("This API key isn't allowed to use Claude. Check its permissions at console.anthropic.com."),
    NO_CREDIT("Your Anthropic account has a billing problem or no credit left. Check console.anthropic.com."),
    MODEL_UNAVAILABLE("Your Anthropic account can't use this Claude model yet."),
    RATE_LIMITED("Too many questions at once, or your spend limit was reached. Try again in a minute."),
    BUSY("Claude is busy right now. Try again in a moment."),
    OFFLINE("Couldn't reach Anthropic. Check that your VPN is on."),
    DECLINED("Claude declined to answer that one. Try asking it another way."),
    INCOMPLETE("The answer came back incomplete. Try again."),
    BAD_REQUEST("Anthropic couldn't take this request. If it keeps happening, check your account's credit balance."),
}

/**
 * Talks to the Claude Messages API over HTTPS, straight from the phone (no server, as agreed).
 *
 * Plain HTTP via Ktor instead of Anthropic's Java SDK, because this code lives in commonMain and has
 * to run on the iPhone build later too, where the Java SDK can't go.
 */
class ClaudeApi(private val http: HttpClient) {

    suspend fun ask(
        apiKey: String,
        turns: List<Turn>,
        model: ClaudeModel = ClaudeModel.DEFAULT,
        effort: ClaudeEffort = ClaudeEffort.DEFAULT,
    ): ClaudeResult {
        val body = buildRequestBody(turns, model, effort).toString()
        var attempt = 0
        var schemaRetried = false
        val usage = mutableListOf<TokenUsage>()
        while (true) {
            attempt++
            val outcome = try {
                val response = http.post(URL) {
                    header("x-api-key", apiKey)
                    header("anthropic-version", API_VERSION)
                    header("anthropic-beta", FALLBACK_BETA)
                    contentType(ContentType.Application.Json)
                    setBody(body)
                }
                val text = response.bodyAsText()
                if (response.status.value == 200) readUsage(text)?.let(usage::add)
                read(response.status.value, text, response.headers["retry-after"]?.toLongOrNull())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Outcome.Retry(Problem.OFFLINE, waitSeconds = null)
            }
            when (outcome) {
                is Outcome.Done -> return when (val r = outcome.result) {
                    is ClaudeResult.Answer -> r.copy(usage = usage)
                    is ClaudeResult.Failed -> r.copy(usage = usage)
                }
                is Outcome.Retry -> {
                    // Structured output that didn't fit the schema is worth one more try; busy servers a few more.
                    val again = if (outcome.problem == Problem.INCOMPLETE) !schemaRetried.also { schemaRetried = true }
                    else attempt < MAX_ATTEMPTS
                    if (!again) return ClaudeResult.Failed(outcome.problem, usage)
                    delay(1000L * (outcome.waitSeconds?.coerceIn(1, 20) ?: (2L * attempt)))
                }
            }
        }
    }

    private sealed interface Outcome {
        data class Done(val result: ClaudeResult) : Outcome
        data class Retry(val problem: Problem, val waitSeconds: Long?) : Outcome
    }

    private fun read(status: Int, text: String, retryAfter: Long?): Outcome {
        val json = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
        if (status != 200) {
            val type = (json?.get("error") as? JsonObject)?.get("type")?.jsonPrimitive?.content
            return when {
                status == 401 -> fail(Problem.KEY_REJECTED)
                status == 403 -> fail(Problem.NOT_ALLOWED)
                status == 402 || type == "billing_error" -> fail(Problem.NO_CREDIT)
                status == 404 -> fail(Problem.MODEL_UNAVAILABLE)
                status == 429 -> Outcome.Retry(Problem.RATE_LIMITED, retryAfter)
                status >= 500 -> Outcome.Retry(Problem.BUSY, retryAfter)
                // A 400 also covers "credit balance too low"; the message is for people, so it isn't parsed.
                else -> fail(Problem.BAD_REQUEST)
            }
        }
        json ?: return Outcome.Retry(Problem.INCOMPLETE, null)
        val content = json["content"] as? JsonArray ?: JsonArray(emptyList())
        return when (json["stop_reason"]?.jsonPrimitive?.content) {
            "end_turn", "stop_sequence" -> {
                val answer = content.filterIsInstance<JsonObject>()
                    .filter { it["type"]?.jsonPrimitive?.content == "text" }
                    .joinToString("") { it["text"]?.jsonPrimitive?.content.orEmpty() }
                if (ConsultantReply.parse(answer) == null) Outcome.Retry(Problem.INCOMPLETE, null)
                else Outcome.Done(ClaudeResult.Answer(answer, content.toString()))
            }
            "refusal" -> fail(Problem.DECLINED)
            // max_tokens, schema_enforcement_failed, or anything new: discard the output.
            else -> Outcome.Retry(Problem.INCOMPLETE, null)
        }
    }

    private fun fail(problem: Problem) = Outcome.Done(ClaudeResult.Failed(problem))

    private fun readUsage(text: String): TokenUsage? = runCatching {
        val json = Json.parseToJsonElement(text).jsonObject
        val u = json["usage"]?.jsonObject ?: return null
        fun n(key: String) = u[key]?.jsonPrimitive?.longOrNull ?: 0L
        TokenUsage(
            model = json["model"]?.jsonPrimitive?.content ?: ClaudeModel.DEFAULT.id,
            inputTokens = n("input_tokens"),
            outputTokens = n("output_tokens"),
            cacheReadTokens = n("cache_read_input_tokens"),
            cacheWriteTokens = n("cache_creation_input_tokens"),
        )
    }.getOrNull()

    companion object {
        const val URL = "https://api.anthropic.com/v1/messages"
        const val API_VERSION = "2026-10-21"
        const val FALLBACK_BETA = "server-side-fallback-2026-07-01"
        const val MAX_TOKENS = 16000
        const val MAX_ATTEMPTS = 3
    }
}

/** The JSON body for one Messages API call. */
internal fun buildRequestBody(
    turns: List<Turn>,
    model: ClaudeModel = ClaudeModel.DEFAULT,
    effort: ClaudeEffort = ClaudeEffort.DEFAULT,
): JsonObject = buildJsonObject {
    put("model", model.id)
    put("max_tokens", ClaudeApi.MAX_TOKENS)
    put("system", buildJsonArray {
        add(buildJsonObject {
            put("type", "text")
            put("text", ConsultantPrompt.instructions)
        })
    })
    put("messages", buildJsonArray { turns.forEach { add(it.toMessage()) } })
    putJsonObject("output_config") {
        // Chosen in Settings. Sent every time, since the models' own defaults differ.
        put("effort", effort.key)
        putJsonObject("format") {
            put("type", "json_schema")
            put("schema", ConsultantPrompt.replySchema)
        }
    }
    // If a safety check declines the request, the API retries it on a fallback model it picks.
    // (Haiku 5.5 has none: a declined request just stays declined.)
    put("fallbacks", "default")
    // Caches the conversation so far; the next question then re-reads it at a tenth of the price.
    putJsonObject("cache_control") { put("type", "ephemeral") }
}

private fun Turn.toMessage(): JsonElement = when (this) {
    is Turn.User -> buildJsonObject {
        put("role", "user")
        put("content", text)
    }
    is Turn.Context -> buildJsonObject {
        put("role", "system")
        put("content", text)
    }
    is Turn.Assistant -> buildJsonObject {
        put("role", "assistant")
        put("content", Json.parseToJsonElement(contentJson))
    }
}
