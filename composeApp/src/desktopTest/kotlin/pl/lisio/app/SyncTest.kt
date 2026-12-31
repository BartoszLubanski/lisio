package pl.lisio.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import pl.lisio.app.account.Account
import pl.lisio.app.account.AuthException
import pl.lisio.app.account.AuthProblem
import pl.lisio.app.account.AuthRepository
import pl.lisio.app.account.Firebase
import pl.lisio.app.data.Mem
import pl.lisio.app.data.StateMigrations
import pl.lisio.app.data.Store
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Streak
import pl.lisio.app.sync.FirestoreSync
import pl.lisio.app.sync.Sync
import pl.lisio.app.sync.SyncStatus
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Two devices and one account, through a local server that answers like Firestore (#213). */
class SyncTest : ScreenShots() {
    private val server = FakeFirestore().apply {
        now = System.currentTimeMillis()
        tokens += mapOf("t-ewa" to "ewa", "t-jan" to "jan")
    }
    private val thread = Executors.newSingleThreadExecutor()
    private val scope = CoroutineScope(Job() + thread.asCoroutineDispatcher())

    @AfterTest fun stop() {
        server.close()
        thread.shutdownNow()
    }

    private inner class FakeAuth(id: String?) : AuthRepository {
        override var account: Account? = id?.let { Account(it, "$it@example.com") }
        override suspend fun signUp(email: String, password: String) = error("not used")
        override suspend fun signIn(email: String, password: String) = error("not used")
        override suspend fun resetPassword(email: String) = error("not used")
        override fun signOut() {
            account = null
        }
        override suspend fun delete(password: String, before: suspend () -> kotlin.Unit) {
            before()
            server.tokens -= "t-${account?.id}"
            account =
                null
        }
        override suspend fun token(fresh: Boolean): String {
            val token = "t-${account?.id ?: throw AuthException(AuthProblem.SIGNED_OUT)}"
            if (fresh && token !in server.tokens) {
                account = null
                throw AuthException(AuthProblem.SIGNED_OUT)
            }
            return token
        }
    }

    private inner class Device(account: String? = "ewa", val services: FakeServices = FakeServices()) {
        val store = Store(services)
        val auth = FakeAuth(account)
        var inLesson = false
        val sync = Sync(store, services, auth, FirestoreSync(Firebase("lisio-test", "key", database = server.address), auth), scope) {
            inLesson
        }
        val st get() = store.state

        fun sync(): SyncStatus {
            sync.request()
            settle()
            return sync.status
        }
        fun lesson(xp: Int = 10) = apply {
            store.update {
                Streak.addXp(it, store.today(), xp).state.copy(onboarded = true, lessons = it.lessons + 1)
            }
        }
        fun knows(key: String) = apply {
            store.update {
                it.copy(mem = it.mem + (key to Mem(b = 1, due = services.nowMillis() + Memory.DAY, last = services.nowMillis(), n = 1)))
            }
        }
    }

    private fun settle() = runBlocking { scope.coroutineContext.job.children.toList().joinAll() }

    @Test fun progressComesToTheSecondDevice() {
        val phone = Device().lesson(10).knows("en.w.hello").knows("es.w.hola")
        assertEquals(SyncStatus.DONE, phone.sync())
        val laptop = Device()
        assertEquals(SyncStatus.DONE, laptop.sync())
        assertEquals(10, laptop.st.xp)
        assertEquals(setOf("en.w.hello", "es.w.hola"), laptop.st.mem.keys.toSet())
        laptop.lesson(5).sync()
        phone.sync()
        assertEquals(15, phone.st.xp)
        assertEquals(2, phone.st.lessons)
    }

    @Test fun whoeverHasNothingToAddWritesNothing() {
        val phone = Device().lesson()
        phone.sync()
        val laptop = Device().also { it.sync() }
        val before = server.commits.size
        repeat(3) {
            phone.sync()
            laptop.sync()
        }
        assertEquals(before, server.commits.size, "${server.commits.drop(before)}")
    }

    @Test fun afterALessonOnlyWhatChangedIsSent() {
        val phone = Device().lesson().knows("en.w.hello").knows("es.w.hola")
        phone.sync()
        phone.knows("en.w.yes").sync()
        assertEquals(setOf("mem-en.0"), server.commits.last().filter { "/parts/" in it }.map { it.substringAfterLast('/') }.toSet())
    }

    @Test fun nothingIsLostWhenBothWriteAtOnce() {
        val phone = Device().lesson(10).also { it.sync() }
        val laptop = Device().also { it.sync() }
        phone.lesson(20)
        laptop.lesson(5)
        val tablet = Device().lesson(1)
        // the tablet reads, the phone writes in between, and the tablet has to begin again
        server.beforeCommit = { phoneWrites(phone) }
        assertEquals(SyncStatus.DONE, tablet.sync())
        assertEquals(1, server.refused)
        assertEquals(31, tablet.st.xp, "what the phone wrote in between is here")
        laptop.sync()
        listOf(phone, laptop, tablet).forEach { it.sync() }
        assertEquals(
            listOf(36, 36, 36),
            listOf(phone, laptop, tablet).map {
                it.sync()
                it.st.xp
            },
        )
    }

    /** In the middle of another commit, so on a scope of its own. */
    private fun phoneWrites(phone: Device) = runBlocking {
        val copy = FirestoreSync(Firebase("lisio-test", "key", database = server.address), phone.auth)
        val head = copy.head()
        val parts = pl.lisio.app.sync.SyncFormat.split(phone.st)
        copy.save(head.revision, StateMigrations.CURRENT, parts.keys, parts, emptySet())
        kotlin.Unit
    }

    @Test fun offlineItWaits() {
        val phone = Device().lesson()
        server.broken = 503 to "<html>"
        assertTrue(phone.sync() in setOf(SyncStatus.OFFLINE, SyncStatus.FAILED))
        assertEquals(10, phone.st.xp)
        server.broken = null
        assertEquals(SyncStatus.DONE, phone.sync())
        assertEquals(10, Device().also { it.sync() }.st.xp)
    }

    @Test fun strangeAnswersDoNotStopTheApp() {
        val phone = Device().lesson()
        for (answer in listOf(
            "[]",
            "{}",
            "[{}]",
            "null",
            "",
            "[{\"found\":{\"name\":7}}]",
            "[{\"missing\":\"x\",\"readTime\":\"yesterday\"}]",
        )) {
            server.broken = 200 to answer
            assertTrue(phone.sync() in setOf(SyncStatus.FAILED, SyncStatus.OFFLINE), answer)
        }
        server.broken = null
        assertEquals(SyncStatus.DONE, phone.sync())
    }

    /** Signed out, "start again" is only for this device: the account is not cleared when somebody signs in again. */
    @Test fun startingAgainSignedOutKeepsTheAccount() {
        val phone = Device().lesson(10).also { it.sync() }
        phone.auth.signOut()
        phone.store.reset()
        phone.sync.startedAgain()
        phone.auth.account = Account("ewa", "ewa@example.com")
        assertEquals(SyncStatus.DONE, phone.sync())
        assertEquals(10, phone.st.xp)
    }

    @Test fun newerFormatIsNotTouched() {
        Device().lesson().sync()
        val name = server.documents.keys.first { "/parts/" !in it }
        val old = server.documents.getValue(name)
        val fields = old.fields + (
            "schema" to kotlinx.serialization.json.Json.parseToJsonElement("""{"integerValue":"${StateMigrations.CURRENT + 1}"}""")
            )
        server.documents[name] = FakeFirestore.Document(kotlinx.serialization.json.JsonObject(fields), old.updated + "x")
        val before = server.commits.size
        val laptop = Device().lesson(7)
        assertEquals(SyncStatus.UPDATE_APP, laptop.sync())
        assertEquals(7, laptop.st.xp)
        assertEquals(before, server.commits.size)
    }

    @Test fun startingAgainClearsEveryDevice() {
        val phone = Device().lesson().knows("en.w.hello").also { it.sync() }
        val laptop = Device().also { it.sync() }
        phone.store.reset()
        phone.sync()
        laptop.sync()
        assertEquals(0, laptop.st.xp)
        assertTrue(laptop.st.mem.isEmpty())
        assertFalse(server.documents.values.any { "en.w.hello" in it.fields.toString() })
    }

    @Test fun duringALessonNothingIsExchanged() {
        Device().lesson(10).sync()
        val laptop = Device().lesson(5)
        laptop.inLesson = true
        assertEquals(SyncStatus.WAITING, laptop.sync())
        assertEquals(5, laptop.st.xp)
        laptop.inLesson = false
        laptop.sync()
        assertEquals(15, laptop.st.xp)
    }

    @Test fun textsOfTheLearnerStayOnTheDevice() {
        val phone = Device().lesson()
        phone.store.update { it.copy(writes = mapOf("en.u02.o-mnie" to "My name is Ewa")) }
        phone.sync()
        assertFalse(server.documents.values.any { "Ewa" in it.fields.toString() || "o-mnie" in it.fields.toString() })
        assertEquals("My name is Ewa", phone.st.writes.values.single())
        phone.lesson().sync()
        assertEquals("My name is Ewa", phone.st.writes.values.single(), "the copy without the text does not remove it here")
    }

    @Test fun progressOfAnotherAccountWaitsForAnAnswer() {
        for (join in listOf(true, false)) {
            server.documents.clear()
            Device("jan").lesson(3).sync()
            val phone = Device("ewa").lesson(10).also { it.sync() }
            phone.auth.account = Account("jan", "jan@example.com")
            assertEquals(SyncStatus.OTHER_ACCOUNT, phone.sync())
            assertEquals(10, phone.st.xp)
            phone.sync.useProgress(join)
            settle()
            assertEquals(SyncStatus.DONE, phone.sync.status)
            assertEquals(if (join) 13 else 3, phone.st.xp)
        }
    }

    @Test fun deletingTheAccountRemovesTheCopy() {
        val phone = Device().lesson().knows("en.w.hello").also { it.sync() }
        val laptop = Device().also { it.sync() }
        runBlocking { phone.auth.delete("secret") { phone.sync.erase() } }
        assertTrue(server.documents.isEmpty(), "${server.documents.keys}")
        assertEquals(10, phone.st.xp, "the progress stays on the device")
        laptop.lesson().sync()
        assertNull(laptop.auth.account, "the account is gone, so the laptop is signed out")
        assertTrue(server.documents.isEmpty())
    }

    @Test fun nobodyReadsAnotherAccount() {
        Device("ewa").lesson().sync()
        val foreign = FakeAuth("ewa").also { server.tokens["t-ewa"] = "jan" }
        val result = runCatching { runBlocking { FirestoreSync(Firebase("lisio-test", "key", database = server.address), foreign).load() } }
        assertTrue(result.isFailure)
    }
}
