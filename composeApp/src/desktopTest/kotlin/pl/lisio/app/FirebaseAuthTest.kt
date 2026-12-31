package pl.lisio.app

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import pl.lisio.app.account.*
import java.net.InetSocketAddress
import java.net.URLDecoder
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource

/** The login against a server on this computer that answers like Firebase; the real project is never used in tests (#212). */
class FirebaseAuthTest : ScreenShots() {
    /** Accounts of the fake server: e-mail address -> password. */
    private val users = mutableMapOf("ewa@example.com" to "stare-haslo")
    private val calls = mutableListOf<Pair<String, Map<String, String>>>()
    private var refreshes = 0

    /** Language of the app, and the one the last e-mail was asked for in. */
    private var language = "pl"
    private var mailLanguage: String? = null

    /** Answer for the next request instead of the normal one: status and body. */
    private var next: Pair<Int, String>? = null

    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { x ->
            val body = x.requestBody.readBytes().decodeToString()
            val action = x.requestURI.path.substringAfterLast(':').substringAfterLast('/')
            val fields = if (action == "token") {
                body.split('&').associate {
                    it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8")
                }
            } else {
                Json.parseToJsonElement(body).jsonObject.mapValues { it.value.jsonPrimitive.content }
            }
            synchronized(calls) { calls += action to fields }
            if (action == "sendOobCode") mailLanguage = x.requestHeaders.getFirst("X-Firebase-Locale")
            val (status, answer) = next?.also { next = null }
                ?: if (x.requestURI.query != "key=web-key") {
                    error("API key not valid.")
                } else {
                    answer(action, fields)
                }
            val bytes = answer.encodeToByteArray()
            x.sendResponseHeaders(status, bytes.size.toLong())
            x.responseBody.use { it.write(bytes) }
        }
        start()
    }

    private fun error(code: String) = 400 to """{"error":{"code":400,"message":"$code"}}"""
    private fun login(email: String) =
        200 to """{"idToken":"id-0","email":"$email","refreshToken":"refresh-0","expiresIn":"3600","localId":"uid-$email"}"""

    private fun answer(action: String, f: Map<String, String>): Pair<Int, String> = when (action) {
        "signUp" -> if (f["email"] in users) {
            error("EMAIL_EXISTS")
        } else {
            users[f.getValue("email")] = f.getValue("password")
            login(f.getValue("email"))
        }
        "signInWithPassword" -> if (users[f["email"]] == f["password"]) login(f.getValue("email")) else error("INVALID_LOGIN_CREDENTIALS")
        "sendOobCode" -> 200 to """{"email":"${f["email"]}"}"""
        "delete" -> {
            users -= "ewa@example.com"
            200 to "{}"
        }
        "token" -> {
            refreshes++
            200 to """{"expires_in":"3600","refresh_token":"refresh-$refreshes","id_token":"id-$refreshes","user_id":"uid"}"""
        }
        else -> error("unknown $action")
    }

    private val services = FakeServices()
    private val clock = TestTimeSource()
    private fun auth(address: String = "http://127.0.0.1:${server.address.port}") =
        FirebaseAuth(Firebase("test", "web-key", "$address/v1/accounts", "$address/v1/token"), services.secrets, clock, { language })

    @AfterTest fun stop() = server.stop(0)

    private fun problem(block: suspend () -> kotlin.Unit) = assertFailsWith<AuthException> { runBlocking { block() } }.problem

    @Test fun newAccountStaysSignedInAfterARestart() = runBlocking {
        val auth = auth()
        assertNull(auth.account)
        auth.signUp(" jan@example.com ", "nowe-haslo")
        assertEquals(Account("uid-jan@example.com", "jan@example.com"), auth.account)
        assertEquals(auth.account, auth().account, "the next start of the app")
        assertEquals("id-0", auth.token())
    }

    @Test fun thePasswordIsNeverKept() = runBlocking {
        val auth = auth()
        auth.signIn("ewa@example.com", "stare-haslo")
        pl.lisio.app.data.Store(services).update { it }
        assertFalse((services.saved.values + services.savedSecrets.values).any { "stare-haslo" in it })
        assertFalse(services.saved.values.any { "ewa@" in it || "refresh-0" in it }, "nothing about the login is in the progress")
    }

    @Test fun nothingIsSentWithoutTheLearner() {
        auth().account
        assertTrue(calls.isEmpty())
    }

    @Test fun wrongPasswordAndTakenAddress() {
        val auth = auth()
        assertEquals(AuthProblem.WRONG_LOGIN, problem { auth.signIn("ewa@example.com", "inne") })
        assertEquals(AuthProblem.EMAIL_TAKEN, problem { auth.signUp("ewa@example.com", "nowe-haslo") })
        assertNull(auth.account)
    }

    @Test fun everyAnswerOfTheServerHasAProblem() {
        val expected = mapOf(
            "WEAK_PASSWORD : Password should be at least 6 characters" to AuthProblem.WEAK_PASSWORD,
            "INVALID_EMAIL" to AuthProblem.BAD_EMAIL,
            "TOO_MANY_ATTEMPTS_TRY_LATER : Access to this account has been temporarily disabled." to AuthProblem.TOO_MANY_ATTEMPTS,
            "INVALID_PASSWORD" to AuthProblem.WRONG_LOGIN,
            "EMAIL_NOT_FOUND" to AuthProblem.WRONG_LOGIN,
            "OPERATION_NOT_ALLOWED" to AuthProblem.SWITCHED_OFF,
            "ADMIN_ONLY_OPERATION" to AuthProblem.SWITCHED_OFF,
            "SOMETHING_NEW" to AuthProblem.UNKNOWN,
        )
        for ((code, problem) in expected) {
            next = error(code)
            assertEquals(problem, problem { auth().signIn("a@b.pl", "x") }, code)
        }
        next = 200 to "<html>Zaloguj się do sieci hotelu</html>"
        assertEquals(AuthProblem.NO_CONNECTION, problem { auth().signIn("a@b.pl", "x") })
        next = 200 to "{}"
        assertEquals(AuthProblem.UNKNOWN, problem { auth().signIn("a@b.pl", "x") })
        assertEquals(AuthProblem.NO_CONNECTION, problem { auth("http://127.0.0.1:1").signIn("a@b.pl", "x") })
    }

    @Test fun tokenIsRefreshedOnceBeforeItRunsOut() = runBlocking {
        val auth = auth()
        auth.signIn("ewa@example.com", "stare-haslo")
        clock += 54.minutes
        assertEquals("id-0", auth.token())
        clock += 2.minutes
        assertEquals(
            listOf("id-1", "id-1", "id-1"),
            List(3) { async { auth.token() } }.awaitAll(),
            "three requests at once need one refresh",
        )
        assertEquals("refresh-0", calls.last().second["refresh_token"])
        val restarted = auth()
        assertEquals("id-2", restarted.token())
        assertEquals("refresh-1", calls.last().second["refresh_token"], "the newest one was saved")
    }

    @Test fun brokenConnectionDoesNotSignOutButTheServerDoes() = runBlocking {
        auth().signIn("ewa@example.com", "stare-haslo")
        val offline = auth("http://127.0.0.1:1")
        assertEquals(AuthProblem.NO_CONNECTION, problem { offline.token() })
        assertNotNull(offline.account)
        val auth = auth()
        next = 503 to """{"error":{"code":503,"message":"UNAVAILABLE"}}"""
        assertEquals(AuthProblem.UNKNOWN, problem { auth.token() })
        assertNotNull(auth.account)
        next = error("TOKEN_EXPIRED") // the password was changed on another device
        assertEquals(AuthProblem.SIGNED_OUT, problem { auth.token() })
        assertNull(auth.account)
        assertNull(auth().account)
    }

    @Test fun resetDoesNotTellWhoHasAnAccount() = runBlocking {
        auth().resetPassword(" ewa@example.com ")
        assertEquals("sendOobCode" to mapOf("requestType" to "PASSWORD_RESET", "email" to "ewa@example.com"), calls.single())
        assertEquals("pl", mailLanguage)
        language = "en"
        auth().resetPassword("ewa@example.com")
        assertEquals("en", mailLanguage, "the e-mail comes in the language of the app")
        next = error("EMAIL_NOT_FOUND")
        auth().resetPassword("nikt@example.com")
        next = error("INVALID_EMAIL")
        assertEquals(AuthProblem.BAD_EMAIL, problem { auth().resetPassword("ewa") })
    }

    @Test fun signingOutForgetsTheLoginAndKeepsOtherSecrets() = runBlocking {
        services.savedSecrets["device-id"] = "phone"
        val auth = auth()
        auth.signIn("ewa@example.com", "stare-haslo")
        auth.signOut()
        assertNull(auth.account)
        assertEquals(mapOf("device-id" to "phone"), services.savedSecrets.toMap())
        assertEquals(AuthProblem.SIGNED_OUT, problem { auth.token() })
    }

    @Test fun deletingNeedsThePassword() = runBlocking {
        val auth = auth()
        auth.signIn("ewa@example.com", "stare-haslo")
        assertEquals(AuthProblem.WRONG_LOGIN, problem { auth.delete("zle") })
        assertNotNull(auth.account)
        assertTrue("ewa@example.com" in users)
        auth.delete("stare-haslo")
        assertEquals("id-0", calls.last().second["idToken"])
        assertNull(auth.account)
        assertTrue(users.isEmpty())
    }

    @Test fun unreadableLoginMeansSignedOut() {
        services.savedSecrets["login"] = "{broken"
        assertNull(auth().account)
    }
}
