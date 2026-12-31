@file:OptIn(ExperimentalWasmJsInterop::class)

package pl.lisio.app

import androidx.compose.ui.unit.dp
import pl.lisio.app.platform.Accounts
import pl.lisio.app.platform.KeyValueStore
import pl.lisio.app.platform.PlatformServices
import pl.lisio.app.platform.Reminders
import pl.lisio.app.platform.SpeechInput
import pl.lisio.app.platform.Tts
import pl.lisio.app.platform.WebSignIn
import pl.lisio.app.ui.windowScale
import kotlin.js.ExperimentalWasmJsInterop

/**
 * Browser implementation of the platform services. Progress is saved in the `localStorage` of the browser.
 * A page cannot send daily reminders on its own.
 */
class WebServices : PlatformServices {
    override val name = "Web"
    override val tts: Tts = WebTts()
    override val stt: SpeechInput = WebSpeechInput()
    override val storage: KeyValueStore = LocalStorage("lisio/")
    override val secrets: KeyValueStore = LocalStorage("lisio-secrets/")
    override val reminders: Reminders = object : Reminders {
        override val available = false
        override fun schedule(hour: Int, title: String, body: String, onResult: (allowed: Boolean) -> kotlin.Unit) {}
        override fun cancel() {}
    }

    /** The address decides, so a published page is always a release. */
    override val debugBuild: Boolean = isLocalDebug()

    /** The published page is for everybody, so it creates no accounts; the testers of the app sign in here with theirs. */
    override val accounts: Accounts = if (debugBuild) Accounts.ALL else Accounts.SIGN_IN

    /** With a mouse and hover there is a keyboard as well; a phone or tablet has neither. */
    override val hasKeyboard: Boolean = jsHasMouse()

    override val reducedMotion: Boolean get() = jsReducedMotion()

    /** On a big monitor the form grows with the rest of the app. */
    override val signInPage = WebSignIn { windowScale(jsWindowWidth().dp, jsWindowHeight().dp) }

    override fun beep(ok: Boolean) = jsBeep(ok)
    override fun nowMillis(): Long = jsNow().toLong()
    override fun tzOffsetMillis(): Long = jsTimeZoneOffsetMinutes() * -60_000L
}

/**
 * `localStorage` with a [prefix], because every page of the same address shares it. Only the tab that owns the
 * progress changes it ([OneTab]).
 */
class LocalStorage(private val prefix: String) : KeyValueStore {
    override fun getString(key: String): String? = jsGetItem(prefix + key)

    /** False when the storage is full or the browser forbids it (some private windows). */
    override fun putString(key: String, value: String): Boolean = !OneTab.maySave() || jsSetItem(prefix + key, value)

    override fun remove(key: String) {
        if (OneTab.maySave()) jsRemoveItem(prefix + key)
    }
}

private fun jsWindowWidth(): Int = js("window.innerWidth")

private fun jsWindowHeight(): Int = js("window.innerHeight")

private fun jsReducedMotion(): Boolean = js("matchMedia('(prefers-reduced-motion: reduce)').matches")

private fun jsHasMouse(): Boolean = js("matchMedia('(hover: hover) and (pointer: fine)').matches")

/**
 * The same tones as on desktop: a rising one for a correct answer, a low one for a mistake. Browsers allow sound only after
 * a click, and an answer is one.
 */
private fun jsBeep(ok: Boolean) {
    js(
        """{
        try {
            const audio = window.lisioAudio || (window.lisioAudio = new AudioContext());
            audio.resume();
            const ms = ok ? 90 : 220;
            (ok ? [660, 880] : [220]).forEach((frequency, i) => {
                const start = audio.currentTime + i * ms / 1000, end = start + ms / 1000;
                const tone = audio.createOscillator(), volume = audio.createGain();
                tone.frequency.value = frequency;
                volume.gain.setValueAtTime(0.25, start);
                volume.gain.linearRampToValueAtTime(0, end);
                tone.connect(volume).connect(audio.destination);
                tone.start(start);
                tone.stop(end);
            });
        } catch (e) { }
    }""",
    )
}

private fun jsNow(): Double = js("Date.now()")

/** Minutes from local time to UTC, so it is negative east of Greenwich. */
private fun jsTimeZoneOffsetMinutes(): Int = js("new Date().getTimezoneOffset()")

/** `http://localhost:…/?debug` */
private fun isLocalDebug(): Boolean =
    js("['localhost', '127.0.0.1'].includes(location.hostname) && new URLSearchParams(location.search).has('debug')")

private fun jsGetItem(key: String): String? = js("{ try { return localStorage.getItem(key) } catch (e) { return null } }")

private fun jsSetItem(key: String, value: String): Boolean =
    js("{ try { localStorage.setItem(key, value); return true } catch (e) { return false } }")

private fun jsRemoveItem(key: String) {
    js("{ try { localStorage.removeItem(key) } catch (e) { } }")
}
