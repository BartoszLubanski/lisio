package pl.lisio.app

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.InetSocketAddress
import java.time.Instant
import java.util.concurrent.Executors

/**
 * A local server that answers like the web API of Cloud Firestore, as far as the app uses it: `batchGet` and `commit` with conditions.
 * Like the rules on the real server, it lets an account only to its own documents.
 */
class FakeFirestore : AutoCloseable {
    class Document(val fields: JsonObject, val updated: String)

    /** Tokens that are accepted, with the account they belong to. */
    val tokens = mutableMapOf<String, String>()
    val documents = sortedMapOf<String, Document>()
    val requests = mutableListOf<String>()

    /** Names of the documents changed by each commit. */
    val commits = mutableListOf<List<String>>()

    /** Clock of the server (ms); it goes on by itself with every write. */
    var now = 20_000L * 86_400_000L

    /** Runs once before the next commit is looked at: another device is faster. */
    var beforeCommit: (() -> kotlin.Unit)? = null

    /** Answers with this status and text instead of the real answer. */
    var broken: Pair<Int, String>? = null

    /** Commits refused because the condition was not met. */
    var refused = 0
    private val threads = Executors.newCachedThreadPool() // a commit may come while another one waits in [beforeCommit]
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { it.use(::answer) }
        executor = threads
        start()
    }
    val address = "http://127.0.0.1:${server.address.port}/v1"
    override fun close() {
        server.stop(0)
        threads.shutdownNow()
    }

    private fun time() = Instant.ofEpochMilli(now).toString()

    private fun answer(x: HttpExchange) {
        val action = x.requestURI.path.substringAfterLast(':')
        val body = Json.parseToJsonElement(x.requestBody.readBytes().decodeToString()).jsonObject
        requests += action
        broken?.let { (status, text) -> return x.reply(status, text) }
        val account = tokens[x.requestHeaders.getFirst("Authorization").orEmpty().removePrefix("Bearer ")]
            ?: return x.reply(401, error(401, "UNAUTHENTICATED"))
        val names = when (action) {
            "batchGet" -> body.getValue("documents").jsonArray.map { it.jsonPrimitive.content }
            else -> body.getValue("writes").jsonArray.map { nameOf(it.jsonObject) }
        }
        if (names.any { "/documents/learners/$account" != it.substring(it.indexOf("/documents/")).split('/').take(4).joinToString("/") }) {
            return x.reply(403, error(403, "PERMISSION_DENIED"))
        }
        if (action == "batchGet") {
            return x.reply(
                200,
                get(names, body["mask"]?.jsonObject?.get("fieldPaths")?.jsonArray?.map { it.jsonPrimitive.content }).toString(),
            )
        }
        beforeCommit?.let {
            beforeCommit = null
            it()
        }
        val writes = body.getValue("writes").jsonArray.map { it.jsonObject }
        writes.forEach { w ->
            problem(w)?.let {
                refused++
                return x.reply(if (it == "ALREADY_EXISTS") 409 else 400, error(400, it))
            }
        }
        now += 1000
        writes.forEach(::write)
        commits += names
        x.reply(
            200,
            buildJsonObject {
                putJsonArray("writeResults") { writes.forEach { addJsonObject { put("updateTime", time()) } } }
                put("commitTime", time())
            }.toString(),
        )
    }

    private fun nameOf(write: JsonObject) = (write["delete"] ?: write.getValue("update").jsonObject.getValue("name")).jsonPrimitive.content

    private fun get(names: List<String>, only: List<String>?): JsonArray = buildJsonArray {
        names.forEach { name ->
            val d = documents[name]
            addJsonObject {
                if (d == null) {
                    put("missing", name)
                } else {
                    putJsonObject("found") {
                        put("name", name)
                        put("fields", JsonObject(d.fields.filterKeys { only == null || it in only }))
                        put("updateTime", d.updated)
                    }
                }
                put("readTime", time())
            }
        }
    }

    private fun problem(write: JsonObject): String? {
        val condition = write["currentDocument"]?.jsonObject ?: return null
        val there = documents[nameOf(write)]
        condition["exists"]?.let {
            if (it.jsonPrimitive.boolean != (there != null)) {
                return if (there != null) "ALREADY_EXISTS" else "NOT_FOUND"
            }
        }
        condition["updateTime"]?.let {
            if (there?.updated != it.jsonPrimitive.content) {
                return if (there == null) "NOT_FOUND" else "FAILED_PRECONDITION"
            }
        }
        return null
    }

    private fun write(write: JsonObject) {
        val name = nameOf(write)
        if ("delete" in write) {
            documents.remove(name)
            return
        }
        val fields = write.getValue("update").jsonObject.getValue("fields").jsonObject.toMutableMap<String, JsonElement>()
        write["updateTransforms"]?.jsonArray?.forEach { t ->
            fields[t.jsonObject.getValue("fieldPath").jsonPrimitive.content] = buildJsonObject {
                put("timestampValue", JsonPrimitive(time()))
            }
        }
        documents[name] = Document(JsonObject(fields), time())
    }

    private fun error(code: Int, status: String) = """{"error":{"code":$code,"message":"test","status":"$status"}}"""

    private fun HttpExchange.reply(status: Int, text: String) {
        val bytes = text.encodeToByteArray()
        sendResponseHeaders(status, bytes.size.toLong())
        responseBody.write(bytes)
    }
}
