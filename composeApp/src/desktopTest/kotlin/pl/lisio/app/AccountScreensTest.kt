package pl.lisio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import pl.lisio.app.account.*
import pl.lisio.app.platform.Accounts
import pl.lisio.app.platform.SignInForm
import pl.lisio.app.platform.SignInPage
import pl.lisio.app.sync.*
import pl.lisio.app.ui.*
import kotlin.test.*

/** Creating an account, signing in and the account in the profile (#212). */
class AccountScreensTest : ScreenShots() {
    private class FakeAuth(signedIn: Boolean = false) : AuthRepository {
        override var account by mutableStateOf(if (signedIn) Account("1", "ewa.kowalska@example.com") else null)
        var problem: AuthProblem? = null

        /** Requests wait here, like on a slow connection. */
        var gate = CompletableDeferred(kotlin.Unit)
        val calls = mutableListOf<String>()
        private suspend fun request(name: String) {
            calls += name
            gate.await()
            problem?.let { throw AuthException(it) }
        }
        override suspend fun signUp(email: String, password: String) {
            request("signUp $email $password")
            account = Account("1", email)
        }
        override suspend fun signIn(email: String, password: String) {
            request("signIn $email $password")
            account = Account("1", email)
        }
        override suspend fun resetPassword(email: String) = request("reset $email")
        override fun signOut() {
            account = null
        }
        override suspend fun delete(password: String, before: suspend () -> kotlin.Unit) {
            request("delete $password")
            before()
            account =
                null
        }
        override suspend fun token(fresh: Boolean) = "token"
    }

    /** Uses the screen by its texts, like a screen reader does. */
    private inner class Screen(val app: AppController) : AutoCloseable {
        private var frame = 0L
        val scene = TestScene(400, 900) { LisTheme { Root(app) } }
        init {
            settle()
        }

        fun settle() = repeat(15) {
            Thread.sleep(5)
            scene.render(++frame * 60_000_000L)
        }
        private fun SemanticsNode.words() = config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }.orEmpty() +
            config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()
        private fun node(text: String, action: (SemanticsNode) -> Boolean) = scene.spoken().last { text in it.words() && action(it) }
        operator fun contains(text: String) = scene.spoken().any { text in it.words() }

        fun click(text: String) {
            node(text) { SemanticsActions.OnClick in it.config }.config[SemanticsActions.OnClick].let {
                onMainThread { it.action!!() }
            }
            settle()
        }
        fun type(label: String, value: String) {
            node(label) { SemanticsActions.SetText in it.config }
                .config[SemanticsActions.SetText]
                .let {
                    onMainThread {
                        it.action!!(AnnotatedString(value))
                    }
                }
            settle()
        }
        override fun close() = scene.close()
    }

    private fun open(auth: FakeAuth, create: Boolean, test: Screen.() -> kotlin.Unit) {
        val a = app(auth = auth)
        a.nav.home(Tab.Profile)
        a.nav.start(pl.lisio.app.ui.Screen.SignIn(create))
        Screen(a).use(test)
    }

    @Test fun newAccountNeedsAnAddressAPasswordAndTheAge() {
        val auth = FakeAuth()
        open(auth, create = true) {
            click("Załóż konto")
            assertTrue("Sprawdź adres e-mail." in this)
            type("Adres e-mail", "jan@example.com")
            click("Załóż konto")
            assertTrue("Wpisz hasło." in this)
            type("Hasło", "krotkie")
            click("Załóż konto")
            assertTrue("To hasło jest za krótkie" in this)
            type("Hasło", "dlugie-haslo")
            click("Załóż konto")
            assertTrue("Zaznacz pole z wiekiem" in this)
            assertTrue(auth.calls.isEmpty(), "nothing is sent until everything is right")
            click("Mam co najmniej 16 lat")
            click("Załóż konto")
            assertEquals(listOf("signUp jan@example.com dlugie-haslo"), auth.calls)
            assertEquals(pl.lisio.app.ui.Screen.Home, app.screen)
            assertTrue("jan@example.com" in this, "the profile shows who is signed in")
        }
    }

    @Test fun mistakesAreShownAndTheFieldsStay() {
        val auth = FakeAuth().apply { problem = AuthProblem.EMAIL_TAKEN }
        open(auth, create = true) {
            type("Adres e-mail", "ewa@example.com")
            type("Hasło", "dlugie-haslo")
            click("Mam co najmniej 16 lat")
            click("Załóż konto")
            assertTrue("Ten adres ma już konto" in this)
            click("Mam już konto")
            assertFalse("Ten adres ma już konto" in this)
            auth.problem = AuthProblem.WRONG_LOGIN
            click("Zaloguj się")
            assertTrue("Adres e-mail lub hasło się nie zgadza." in this)
            assertEquals("signIn ewa@example.com dlugie-haslo", auth.calls.last(), "nothing has to be typed again")
        }
    }

    @Test fun aSlowConnectionSendsOneRequest() {
        val auth = FakeAuth().apply { gate = CompletableDeferred() }
        open(auth, create = false) {
            type("Adres e-mail", "ewa@example.com")
            type("Hasło", "haslo")
            click("Zaloguj się")
            assertTrue("Chwileczkę" in this)
            assertFailsWith<NoSuchElementException>("the button is off") { click("Zaloguj się") }
            assertEquals(1, auth.calls.size)
            auth.gate.complete(kotlin.Unit)
            settle()
            assertNotNull(auth.account)
        }
    }

    @Test fun forgottenPasswordNeedsOnlyTheAddress() {
        val auth = FakeAuth()
        open(auth, create = false) {
            click("Nie pamiętam hasła")
            assertTrue("Sprawdź adres e-mail." in this)
            type("Adres e-mail", "ewa@example.com")
            click("Nie pamiętam hasła")
            assertTrue("Jeśli ten adres ma konto" in this)
            assertEquals(listOf("reset ewa@example.com"), auth.calls)
        }
    }

    /** In a browser the form is a part of the page (#214); the rules and the messages are the same. */
    @Test fun theFormOfAWebPageFollowsTheSameRules() {
        val page = object : SignInPage {
            var form: SignInForm? = null
            override fun show(form: SignInForm) {
                this.form = form
            }
            override fun hide() {
                form = null
            }
        }
        val auth = FakeAuth()
        val a = app(auth = auth)
        (a.platform as FakeServices).signInPage = page
        a.nav.home(Tab.Profile)
        a.nav.start(pl.lisio.app.ui.Screen.SignIn(create = true))
        Screen(a).use { s ->
            fun form() = page.form!!
            assertEquals("Załóż konto", form().title)
            assertEquals("Mam co najmniej 16 lat", form().age)
            assertTrue(form().create && "Google Firebase" in form().note!!)
            assertFalse("Adres e-mail" in s, "the app draws no second form")
            form().onSubmit("jan@example.com", "dlugie-haslo", false)
            s.settle()
            assertTrue(form().problem!!.startsWith("Zaznacz pole z wiekiem"))
            assertTrue(auth.calls.isEmpty())

            form().onChange()
            s.settle()
            assertEquals("Zaloguj się", form().title)
            assertNull(form().problem)
            assertNull(form().age)
            assertNull(form().note)
            form().onForgot("jan@example.com")
            s.settle()
            assertTrue(form().notice!!.startsWith("Jeśli ten adres ma konto"))
            auth.gate = CompletableDeferred()
            form().onSubmit("jan@example.com", "haslo", false)
            s.settle()
            assertTrue(form().busy)
            auth.gate.complete(kotlin.Unit)
            s.settle()
            assertEquals(listOf("reset jan@example.com", "signIn jan@example.com haslo"), auth.calls)
            assertNull(page.form, "the form is gone with the screen")

            a.nav.start(pl.lisio.app.ui.Screen.SignIn(create = false))
            s.settle()
            form().onClose()
            s.settle()
            assertNull(page.form)
            assertEquals(pl.lisio.app.ui.Screen.Home, a.screen)
        }
    }

    /** The published web page: the account comes from the app on a phone (#241). */
    @Test fun aBuildThatOnlySignsInOffersNoNewAccount() {
        val auth = FakeAuth()
        val a = app(auth = auth)
        (a.platform as FakeServices).accounts = Accounts.SIGN_IN
        a.nav.home(Tab.Profile)
        Screen(a).use { s ->
            assertTrue("Masz konto z aplikacji na telefonie?" in s)
            assertFalse("Załóż konto" in s)
            s.click("Zaloguj się")
            assertFalse("Nie mam jeszcze konta" in s)
            s.type("Adres e-mail", "ewa@example.com")
            s.type("Hasło", "haslo")
            s.click("Zaloguj się")
            assertEquals(listOf("signIn ewa@example.com haslo"), auth.calls)
            assertTrue("Wyloguj się" in s && "Usuń konto" in s)
        }
    }

    @Test fun switchedOffInTheConsole() {
        val auth = FakeAuth().apply { problem = AuthProblem.SWITCHED_OFF }
        open(auth, create = true) {
            type("Adres e-mail", "jan@example.com")
            type("Hasło", "dlugie-haslo")
            click("Mam co najmniej 16 lat")
            click("Załóż konto")
            assertTrue("Ta opcja jest teraz wyłączona." in this)
        }
    }

    @Test fun coloursForTheStyleSheet() {
        assertEquals("#0a0b0c", androidx.compose.ui.graphics.Color(0xFF0A0B0C).hex())
        assertEquals("#ffffff", androidx.compose.ui.graphics.Color.White.hex())
    }

    @Test fun deletingAsksForThePassword() {
        val auth = FakeAuth(signedIn = true)
        val a = app(auth = auth)
        a.nav.home(Tab.Profile)
        Screen(a).use { s ->
            s.click("Usuń konto")
            s.click("Usuń konto")
            assertTrue("Wpisz hasło." in s)
            auth.problem = AuthProblem.WRONG_LOGIN
            s.type("Hasło", "zle")
            s.click("Usuń konto")
            assertTrue("To hasło się nie zgadza." in s)
            assertNotNull(auth.account)
            auth.problem = null
            s.type("Hasło", "dobre")
            s.click("Usuń konto")
            assertEquals("delete dobre", auth.calls.last())
            assertTrue("Konto jest dobrowolne" in s)
        }
    }

    /** A copy on the server that holds nothing, or answers with [answer]. */
    private class FakeCopy(var answer: () -> RemoteHead = { RemoteHead(null, System.currentTimeMillis()) }) : SyncRepository {
        val calls = mutableListOf<String>()

        /** Reading or writing waits here, like on a slow connection. */
        var reading = CompletableDeferred(kotlin.Unit)
        var writing = CompletableDeferred(kotlin.Unit)
        override suspend fun head(): RemoteHead {
            calls += "head"
            reading.await()
            return answer()
        }
        override suspend fun load(): RemoteCopy? = null
        override suspend fun save(
            expected: String?,
            schema: Int,
            parts: Set<String>,
            changed: Map<String, String>,
            removed: Set<String>,
        ): String {
            calls +=
                "save"
            writing.await()
            return "1"
        }
        override suspend fun erase() {
            calls += "erase"
        }
    }

    private fun appWith(auth: FakeAuth, copy: FakeCopy, theme: String = ThemeMode.LIGHT): AppController {
        val services = FakeServices()
        // answers at once, so every request is finished when the next line of the test runs
        return app(
            theme,
            services = services,
            auth = auth,
            sync = { Sync(it, services, auth, copy, CoroutineScope(Dispatchers.Unconfined)) },
        ).also { it.nav.home(Tab.Profile) }
    }

    @Test fun signingInSavesTheProgress() {
        val copy = FakeCopy()
        val a = appWith(FakeAuth(), copy)
        a.nav.start(pl.lisio.app.ui.Screen.SignIn(create = false))
        Screen(a).use { s ->
            s.type("Adres e-mail", "ewa@example.com")
            s.type("Hasło", "haslo")
            s.click("Zaloguj się")
            assertTrue("Postępy są zapisane na koncie." in s)
            assertEquals(listOf("head", "save"), copy.calls)
            s.click("Usuń konto")
            s.type("Hasło", "haslo")
            s.click("Usuń konto")
            assertEquals("erase", copy.calls.last(), "the copy goes together with the account")
        }
    }

    @Test fun withoutConnectionTheLearnerCanTryAgain() {
        val copy = FakeCopy { throw AuthException(AuthProblem.NO_CONNECTION) }
        val a = appWith(FakeAuth(signedIn = true), copy)
        a.onResume()
        Screen(a).use { s ->
            assertTrue("Brak połączenia. Postępy są na tym urządzeniu" in s)
            copy.answer = { RemoteHead(null, System.currentTimeMillis()) }
            s.click("Spróbuj ponownie")
            assertTrue("Postępy są zapisane na koncie." in s)
        }
    }

    @Test fun aFinishedTaskIsSavedAndARunningLessonIsNot() {
        val copy = FakeCopy()
        val a = appWith(FakeAuth(signedIn = true), copy)
        a.startLesson(0, 0)
        a.onResume()
        assertEquals(SyncStatus.WAITING, a.sync!!.status)
        assertFalse("save" in copy.calls)
        a.goHome()
        assertEquals(SyncStatus.DONE, a.sync!!.status)
        a.reward(10)
        assertEquals("save", copy.calls.last())
    }

    @Test fun oneRoundIsEnoughUntilTheProgressIsSent() {
        val copy = FakeCopy().apply {
            reading = CompletableDeferred()
            writing = CompletableDeferred()
        }
        val a = appWith(FakeAuth(signedIn = true), copy)
        repeat(3) { a.onResume() }
        a.reward(10)
        copy.reading.complete(kotlin.Unit)
        assertEquals(listOf("head", "save"), copy.calls, "the points of the reward are already in this round")
        a.reward(10) // too late for the running one
        copy.writing.complete(kotlin.Unit)
        assertEquals(listOf("head", "save", "head", "save"), copy.calls)
        assertEquals(SyncStatus.DONE, a.sync!!.status)
    }

    @Test fun startingAgainTellsThatItCountsEverywhere() {
        val a = appWith(FakeAuth(signedIn = true), FakeCopy())
        Screen(a).use { s ->
            s.click("Zacznij od nowa")
            assertTrue("także na koncie i na innych urządzeniach" in s)
        }
    }

    @Test fun statesOfTheCopy() {
        for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            shot("account-sync-$theme", theme, 360, 1900) {
                Column {
                    for (status in SyncStatus.entries) {
                        val a = appWith(FakeAuth(signedIn = true), FakeCopy(), theme)
                        SectionCard { SavedOnAccount(status, a.sync!!) }
                    }
                }
            }
        }
    }

    @Test fun withoutAProjectThereIsNoAccount() {
        val a = app()
        a.nav.home(Tab.Profile)
        Screen(a).use { assertFalse("Konto jest dobrowolne" in it) }
    }

    @Test fun accountOnRealDevices() {
        for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            val out = app(theme, auth = FakeAuth()).also { it.nav.home(Tab.Profile) }
            val inside = app(theme, auth = FakeAuth(signedIn = true)).also { it.nav.home(Tab.Profile) }
            for (d in if (theme == ThemeMode.LIGHT) {
                listOf(Device.SMALL, Device.S24, Device.BIG_TABLET, Device.WIDE, Device.BIG_MONITOR)
            } else {
                listOf(Device.S24)
            }) {
                for (create in listOf(true, false)) {
                    device(if (create) "account-create" else "account-signin", d, theme) {
                        Box(Modifier.widthIn(max = 640.dp)) { SignInScreen(out, create) } // App keeps text screens this narrow
                    }
                }
                device("account-offer", d, theme) { HomeScreen(out) }
            }
            shot("account-cards-$theme", theme, 360, 520) {
                Column {
                    AccountCard(out, out.auth!!)
                    Spacer(Modifier.height(16.dp))
                    AccountCard(inside, inside.auth!!)
                }
            }
            shot("account-delete-$theme", theme, 360, 780, click = Offset(180f, 192f)) { AccountCard(inside, inside.auth!!) }
        }
        device("account-create", Device.SMALL, ThemeMode.LIGHT, font = 1.5f) { SignInScreen(app(auth = FakeAuth()), create = true) }
    }
}
