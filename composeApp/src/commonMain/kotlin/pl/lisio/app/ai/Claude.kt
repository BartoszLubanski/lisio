package pl.lisio.app.ai

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.content.TextContent
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import pl.lisio.app.model.CourseUnit

class AiException(message: String, cause: Throwable? = null) : Exception(message, cause)

data class ChatMsg(val role: String, val text: String) // role: "user" | "assistant"

/**
 * Minimal Claude API client (Messages API).
 *
 * NOTE: the API key is entered by the user and stored locally on the device.
 * That is enough for personal testing. Before a store release a proxy server is required:
 * the key must never be embedded in the app.
 */
class ClaudeClient(private val apiKey: () -> String) {
    private val http = HttpClient()
    private val json = Json { ignoreUnknownKeys = true }

    val configured: Boolean get() = apiKey().isNotBlank()

    suspend fun send(system: String, messages: List<ChatMsg>, maxTokens: Int = 500): String {
        val key = apiKey().trim()
        if (key.isEmpty()) throw AiException("Brak klucza API – dodaj go w Profilu.")
        val body = buildJsonObject {
            put("model", MODEL)
            put("max_tokens", maxTokens)
            put("system", system)
            putJsonArray("messages") {
                messages.forEach { m ->
                    addJsonObject {
                        put("role", m.role)
                        put("content", m.text)
                    }
                }
            }
        }
        val resp = try {
            http.post(URL) {
                header("x-api-key", key)
                header("anthropic-version", "2023-06-01")
                setBody(TextContent(body.toString(), ContentType.Application.Json))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw AiException("Brak połączenia z internetem.", e)
        }
        val text = resp.bodyAsText()
        if (!resp.status.isSuccess()) {
            val msg = try {
                json.parseToJsonElement(text).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
            } catch (_: Exception) {
                null
            }
            throw AiException("Błąd API (${resp.status.value}): ${msg ?: "nieznany"}")
        }
        val content = json.parseToJsonElement(text).jsonObject["content"]?.jsonArray ?: throw AiException("Pusta odpowiedź.")
        return content
            .mapNotNull { el ->
                val o = el.jsonObject
                if (o["type"]?.jsonPrimitive?.content == "text") o["text"]?.jsonPrimitive?.content else null
            }.joinToString("")
            .trim()
    }

    companion object {
        const val URL = "https://api.anthropic.com/v1/messages"
        const val MODEL = "claude-haiku-5-5"
    }
}

/** Ready-made prompts for the AI features. */
object Prompts {
    /** Marks the correction line in role-play replies; the app shows it with a pencil icon, without the mark. */
    const val FIX_MARK = "✏️"

    /** System prompt for one-off teacher requests (e.g. mnemonics). */
    const val TEACHER = "Jesteś pomocnym nauczycielem angielskiego."

    fun roleplay(unit: CourseUnit, level: String): String {
        val role = unit.role
        val words = unit.words.joinToString(", ") { it.text }
        return """
            You are a conversation partner in an English-learning app for Polish speakers at CEFR level $level.
            Role-play scenario: ${role?.ai ?: "Have a friendly simple conversation about: ${unit.title}."}
            Rules:
            - Stay in character. Use VERY simple English for level $level: short sentences, max 2 sentences per reply.
            - Use these words when natural: $words.
            - Always end your reply with a simple question to keep the conversation going.
            - If the learner's last message has a mistake, add ONE extra line at the end starting with "$FIX_MARK " with a short, kind correction written in Polish (show the corrected English sentence).
            - If the learner writes in Polish, gently help them say it in English.
            - Never use markdown.
        """.trimIndent()
    }

    fun roleplaySummary(level: String): String = """
        You are a kind English teacher. Below is a role-play conversation between a Polish learner (level $level) and an AI partner.
        Write a short summary IN POLISH (max 6 lines, no markdown):
        1) Ocena: liczba od 1 do 5 w formacie "Ocena: 4/5".
        2) Co poszło dobrze (1 zdanie).
        3) Do poprawy: maks. 3 błędy ucznia w formacie: "błąd → poprawnie".
        4) Jedna wskazówka na następny raz.
    """.trimIndent()

    fun writingFeedback(level: String, task: String): String = """
        You are a kind English teacher for a Polish learner at CEFR level $level.
        Task given to the learner (in Polish): "$task"
        Check the learner's text. Reply IN POLISH, no markdown, max 8 lines:
        1) Ocena: "Bez błędów" albo "Są błędy".
        2) Poprawiona wersja tekstu po angielsku.
        3) Wyjaśnienie maks. 3 najważniejszych błędów, każdy w jednej linii.
        4) Jedna pochwała.
    """.trimIndent()

    fun mnemonic(word: String, translation: String): String = """
        Wymyśl po polsku krótkie, zabawne skojarzenie (maks. 2 zdania), które pomoże dziecku zapamiętać angielskie słowo "$word" (znaczy: "$translation").
        Podaj też przybliżoną wymowę zapisaną polskimi literami w nawiasie. Bez markdown.
    """.trimIndent()
}
