package pl.lisio.app.sync

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArrayBuilder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import pl.lisio.app.account.AuthException
import pl.lisio.app.account.AuthProblem
import pl.lisio.app.account.AuthRepository
import pl.lisio.app.account.Firebase
import kotlin.time.Instant

/**
 * [SyncRepository] with the web API of Cloud Firestore (https://firebase.google.com/docs/firestore/reference/rest).
 *
 * `learners/{account}` says which parts there are, and `learners/{account}/parts/{name}` holds them. Every write also changes
 * the first document, so its time of change is the revision of the whole copy. Who may read and write: `firestore.rules`.
 */
class FirestoreSync(
    private val firebase: Firebase,
    private val auth: AuthRepository,
    private val http: HttpClient = HttpClient { install(HttpTimeout) { requestTimeoutMillis = TIMEOUT_MS } },
) : SyncRepository {
    private val root = "projects/${firebase.projectId}/databases/(default)/documents"
    private val home: String get() = "$root/learners/${auth.account?.id ?: throw AuthException(AuthProblem.SIGNED_OUT)}"

    private class Document(val fields: JsonObject, val updated: String)
    private class Documents(val found: Map<String, Document>, val now: Long)

    override suspend fun head(): RemoteHead = home.let { home ->
        val answer = read(listOf(home), withContent = false)
        RemoteHead(answer.found[home]?.updated, answer.now)
    }

    override suspend fun load(): RemoteCopy? {
        val home = home
        var names = emptySet<String>()
        // the names of the parts are in the first document, and all of it has to be read in one request to be from one moment
        repeat(TRIES) {
            val answer = read(listOf(home) + names.map { "$home/parts/$it" })
            val head = answer.found[home] ?: return null
            val saved = understood {
                head.fields
                    .value(PARTS, "arrayValue")
                    .jsonObject["values"]
                    ?.jsonArray
                    .orEmpty()
                    .map {
                        it.jsonObject
                            .getValue("stringValue")
                            .jsonPrimitive.content
                    }.toSet()
            }
            if (saved == names) {
                return understood {
                    RemoteCopy(
                        head.updated,
                        head.fields.value(SCHEMA, "integerValue").jsonPrimitive.content.toInt(),
                        names.associateWith {
                            (answer.found["$home/parts/$it"] ?: throw SyncException("part $it is missing"))
                                .fields
                                .value(JSON, "stringValue")
                                .jsonPrimitive.content
                        },
                        answer.now,
                    )
                }
            }
            names = saved
        }
        throw SyncException("the copy changes all the time")
    }

    override suspend fun save(
        expected: String?,
        schema: Int,
        parts: Set<String>,
        changed: Map<String, String>,
        removed: Set<String>,
    ): String? {
        val home = home
        val answer = commit {
            addJsonObject {
                putJsonObject("update") {
                    put("name", home)
                    putJsonObject("fields") {
                        putJsonObject(SCHEMA) { put("integerValue", schema.toString()) }
                        putJsonObject(PARTS) {
                            putJsonObject("arrayValue") {
                                putJsonArray("values") {
                                    parts.sorted().forEach {
                                        addJsonObject {
                                            put("stringValue", it)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                // Firestore keeps the old time of change when a write changes nothing, so the document gets the time of the server
                putJsonArray("updateTransforms") {
                    addJsonObject {
                        put("fieldPath", SAVED)
                        put("setToServerValue", "REQUEST_TIME")
                    }
                }
                putJsonObject("currentDocument") { if (expected == null) put("exists", false) else put("updateTime", expected) }
            }
            changed.forEach { (name, text) ->
                addJsonObject {
                    putJsonObject("update") {
                        put("name", "$home/parts/$name")
                        putJsonObject("fields") { putJsonObject(JSON) { put("stringValue", text) } }
                    }
                }
            }
            removed.forEach { addJsonObject { put("delete", "$home/parts/$it") } }
        } ?: return null
        return understood { answer.getValue("writeResults").jsonArray.first().jsonObject.getValue("updateTime").jsonPrimitive.content }
    }

    override suspend fun erase() {
        repeat(TRIES) {
            val home = home
            val copy = load() ?: return
            val done = commit {
                copy.parts.keys.forEach { addJsonObject { put("delete", "$home/parts/$it") } }
                addJsonObject {
                    put("delete", home)
                    putJsonObject("currentDocument") { put("updateTime", copy.revision) }
                }
            }
            if (done != null) return
        }
        throw SyncException("the copy changes all the time")
    }

    private suspend fun read(names: List<String>, withContent: Boolean = true): Documents {
        val answer = call("batchGet") {
            putJsonArray("documents") { names.forEach { add(it) } }
            if (!withContent) putJsonObject("mask") { putJsonArray("fieldPaths") { add(SCHEMA) } }
        }
        if (answer.status != HttpStatusCode.OK) throw SyncException(answer.text)
        val json = answer.json()
        return understood {
            val entries = json.jsonArray.map { it.jsonObject }
            Documents(
                entries.mapNotNull { it["found"]?.jsonObject }.associate { d ->
                    d.getValue("name").jsonPrimitive.content to Document(
                        d["fields"]?.jsonObject ?: JsonObject(emptyMap()),
                        d.getValue("updateTime").jsonPrimitive.content,
                    )
                },
                entries.maxOf { Instant.parse(it.getValue("readTime").jsonPrimitive.content).toEpochMilliseconds() },
            )
        }
    }

    /** Reads an answer; one of another form than expected is a [SyncException] and not a crash. */
    private inline fun <T> understood(read: () -> T): T = try {
        read()
    } catch (e: IllegalArgumentException) {
        throw SyncException(e.message.orEmpty(), e)
    } catch (e: NoSuchElementException) {
        throw SyncException(e.message.orEmpty(), e)
    }

    /** All writes or none. Null = the copy is not the expected one any more. */
    private suspend fun commit(writes: JsonArrayBuilder.() -> kotlin.Unit): JsonObject? {
        val answer = call("commit") { putJsonArray("writes", writes) }
        if (answer.status.isSuccess()) return answer.json().let { understood { it.jsonObject } }
        if (CHANGED_MEANWHILE.any { "\"$it\"" in answer.text }) return null
        throw SyncException(answer.text)
    }

    private class Answer(val status: HttpStatusCode, val text: String) {
        fun json(): JsonElement = try {
            Json.parseToJsonElement(text)
        } catch (_: Exception) {
            throw AuthException(AuthProblem.NO_CONNECTION, "no JSON")
        }
    }

    private suspend fun call(action: String, body: JsonObjectBuilder.() -> kotlin.Unit): Answer {
        val content = buildJsonObject(body).toString()
        val answer = send(action, content, auth.token())
        // the clock that measures the life of the token stands still while a phone sleeps, so it may have run out unnoticed
        return if (answer.status == HttpStatusCode.Unauthorized) send(action, content, auth.token(fresh = true)) else answer
    }

    private suspend fun send(action: String, content: String, token: String): Answer = try {
        val answer = http.post("${firebase.database}/$root:$action") {
            bearerAuth(token)
            setBody(TextContent(content, ContentType.Application.Json))
        }
        Answer(answer.status, answer.bodyAsText())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw AuthException(AuthProblem.NO_CONNECTION, e.message.orEmpty(), e)
    }

    private fun JsonObject.value(field: String, type: String): JsonElement =
        this[field]?.jsonObject?.get(type) ?: throw SyncException("no $field")

    private companion object {
        const val SCHEMA = "schema"
        const val PARTS = "parts"
        const val SAVED = "saved"
        const val JSON = "json"
        const val TIMEOUT_MS = 30_000L
        const val TRIES = 5

        /** Answers to a write whose condition is not met, or that met another write. */
        val CHANGED_MEANWHILE = listOf("FAILED_PRECONDITION", "ALREADY_EXISTS", "NOT_FOUND", "ABORTED")
    }
}
