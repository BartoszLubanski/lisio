package pl.lisio.app.account

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.http.isSuccess
import io.ktor.http.parametersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import pl.lisio.app.platform.KeyValueStore
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * [AuthRepository] with the web API of Firebase Authentication (https://firebase.google.com/docs/reference/rest/auth).
 *
 * The password is only passed on, never kept. What stays on the device is the refresh token: in [secrets], outside the progress
 * and its backups. The token for requests is valid for an hour and lives only in memory.
 */
class FirebaseAuth(
    private val firebase: Firebase,
    private val secrets: KeyValueStore,
    private val time: TimeSource = TimeSource.Monotonic, // the clock of the device may be changed at any moment
    /** Language of the e-mails, asked for before every request. */
    private val language: () -> String = { "en" },
    private val http: HttpClient = HttpClient { install(HttpTimeout) { requestTimeoutMillis = TIMEOUT_MS } },
) : AuthRepository {
    @Serializable
    private data class Login(val id: String, val email: String, val refresh: String)

    private class Token(val value: String, val validUntil: TimeMark)

    private val json = Json { ignoreUnknownKeys = true }
    private var login by mutableStateOf(
        secrets.getString(LOGIN)?.let { saved ->
            try {
                json.decodeFromString(Login.serializer(), saved)
            } catch (_: Exception) {
                null
            } // unreadable = sign in again
        },
    )
    private var token: Token? = null
    private val refreshing = Mutex()

    override val account: Account? get() = login?.let { Account(it.id, it.email) }

    override suspend fun signUp(email: String, password: String) = enter("signUp", email, password)
    override suspend fun signIn(email: String, password: String) = enter("signInWithPassword", email, password)

    private suspend fun enter(action: String, email: String, password: String) {
        val answer = account(action) {
            put("email", email.trim())
            put("password", password)
            put("returnSecureToken", true)
        }
        token = Token(answer.text("idToken"), validFor(answer.text("expiresIn")))
        keep(Login(answer.text("localId"), answer.text("email"), answer.text("refreshToken")))
    }

    override suspend fun resetPassword(email: String) {
        try {
            account("sendOobCode") {
                put("requestType", "PASSWORD_RESET")
                put("email", email.trim())
            }
        } catch (e: AuthException) {
            if (!e.detail.startsWith("EMAIL_NOT_FOUND")) throw e // older projects tell who has an account; the app does not
        }
    }

    override fun signOut() {
        login = null
        token = null
        secrets.remove(LOGIN)
    }

    override suspend fun delete(password: String, before: suspend () -> kotlin.Unit) {
        val email = login?.email ?: throw AuthException(AuthProblem.SIGNED_OUT)
        signIn(email, password) // checks the password, and the server wants a fresh login for this
        before()
        val proof = token()
        account("delete") { put("idToken", proof) }
        signOut()
    }

    override suspend fun token(fresh: Boolean): String = refreshing.withLock {
        val current = login ?: throw AuthException(AuthProblem.SIGNED_OUT)
        token?.takeIf { !fresh && it.validUntil.hasNotPassedNow() }?.let { return it.value }
        val answer = try {
            call(
                firebase.tokens,
                FormDataContent(parametersOf("grant_type" to listOf("refresh_token"), "refresh_token" to listOf(current.refresh))),
            )
        } catch (e: AuthException) {
            if (e.problem == AuthProblem.SIGNED_OUT && login == current) signOut()
            throw e
        }
        // meanwhile the learner may have signed out or in to another account
        if (login != current) throw AuthException(AuthProblem.SIGNED_OUT)
        val next = Token(answer.text("id_token"), validFor(answer.text("expires_in")))
        token = next
        keep(current.copy(refresh = answer.text("refresh_token")))
        next.value
    }

    private fun keep(value: Login) {
        login = value
        secrets.putString(LOGIN, json.encodeToString(Login.serializer(), value)) // not saved = only until the app is closed
    }

    private fun validFor(seconds: String): TimeMark = time.markNow() + (seconds.toLongOrNull() ?: 0).seconds - SAFETY

    private suspend fun account(action: String, body: JsonObjectBuilder.() -> kotlin.Unit): JsonObject =
        call("${firebase.accounts}:$action", TextContent(buildJsonObject(body).toString(), ContentType.Application.Json)) {
            header("X-Firebase-Locale", language()) // language of the e-mail with the link
        }

    private suspend fun call(url: String, body: OutgoingContent, more: HttpRequestBuilder.() -> kotlin.Unit = {}): JsonObject {
        val (ok, text) = try {
            val answer = http.post(url) {
                parameter("key", firebase.webKey)
                more()
                setBody(body)
            }
            answer.status.isSuccess() to answer.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw AuthException(AuthProblem.NO_CONNECTION, e.message.orEmpty(), e)
        }
        val answer = try {
            json.parseToJsonElement(text).jsonObject
        } catch (_: Exception) {
            null
        }
        if (ok && answer != null) return answer
        // for example a login page of a hotel network answers with a web page
        val code = ((answer?.get("error") as? JsonObject)?.get("message") as? JsonPrimitive)?.contentOrNull ?: throw AuthException(
            AuthProblem.NO_CONNECTION,
            "no JSON",
        )
        throw AuthException(problemOf(code), code)
    }

    private fun JsonObject.text(name: String): String =
        (get(name) as? JsonPrimitive)?.contentOrNull ?: throw AuthException(AuthProblem.UNKNOWN, "no $name in the answer")

    internal companion object {
        const val LOGIN = "login"
        private const val TIMEOUT_MS = 15_000L

        /** A token is replaced a bit earlier, so it does not run out on the way. */
        private val SAFETY = 5.minutes

        /** The server adds details after some codes: "WEAK_PASSWORD : Password should be at least 6 characters". */
        fun problemOf(code: String): AuthProblem = when (code.substringBefore(' ')) {
            "EMAIL_EXISTS" -> AuthProblem.EMAIL_TAKEN
            "INVALID_LOGIN_CREDENTIALS", "INVALID_PASSWORD", "EMAIL_NOT_FOUND" -> AuthProblem.WRONG_LOGIN
            "INVALID_EMAIL", "MISSING_EMAIL" -> AuthProblem.BAD_EMAIL
            "WEAK_PASSWORD", "MISSING_PASSWORD", "PASSWORD_DOES_NOT_MEET_REQUIREMENTS" -> AuthProblem.WEAK_PASSWORD
            "TOO_MANY_ATTEMPTS_TRY_LATER", "RESET_PASSWORD_EXCEED_LIMIT", "QUOTA_EXCEEDED" -> AuthProblem.TOO_MANY_ATTEMPTS
            "TOKEN_EXPIRED", "USER_DISABLED", "USER_NOT_FOUND" -> AuthProblem.SIGNED_OUT
            "INVALID_REFRESH_TOKEN", "INVALID_ID_TOKEN", "CREDENTIAL_TOO_OLD_LOGIN_AGAIN" -> AuthProblem.SIGNED_OUT
            // in the console: creating or deleting accounts, or the password login
            "ADMIN_ONLY_OPERATION", "OPERATION_NOT_ALLOWED" -> AuthProblem.SWITCHED_OFF
            else -> AuthProblem.UNKNOWN
        }
    }
}
