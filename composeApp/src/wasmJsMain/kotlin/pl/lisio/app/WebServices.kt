@file:OptIn(ExperimentalWasmJsInterop::class)

package pl.lisio.app

import kotlin.js.ExperimentalWasmJsInterop
import pl.lisio.app.platform.KeyValueStore
import pl.lisio.app.platform.PlatformServices
import pl.lisio.app.platform.Reminders
import pl.lisio.app.platform.SpeechInput
import pl.lisio.app.platform.Tts
import pl.lisio.app.platform.VoiceGuide
import pl.lisio.app.platform.VoiceStatus

/**
 * Browser implementation of the platform services. Progress is saved in the `localStorage` of the browser.
 * Voice, recognition and sounds are still to be added (#199); a page cannot send daily reminders on its own.
 */
class WebServices : PlatformServices {
    override val name = "Web"
    override val tts: Tts = object : Tts {
        override val status = VoiceStatus.NOT_SUPPORTED
        override val guide = VoiceGuide.WINDOWS
        override val speaking = false
        override fun refresh() {}
        override fun openVoiceSettings() = false
        override fun setLanguage(tag: String) {}
        override fun speak(text: String, slow: Boolean, pitch: Float) {}
        override fun stop() {}
    }
    override val stt: SpeechInput = object : SpeechInput {
        override val available = false
        override fun setLanguage(tag: String) {}
        override fun listen(onResult: (List<String>?) -> kotlin.Unit) = onResult(null)
        override fun cancel() {}
    }
    override val storage: KeyValueStore = LocalStorage("lisio/")
    override val secrets: KeyValueStore = LocalStorage("lisio-secrets/")
    override val reminders: Reminders = object : Reminders {
        override val available = false
        override fun schedule(hour: Int, title: String, body: String, onResult: (allowed: Boolean) -> kotlin.Unit) {}
        override fun cancel() {}
    }
    /** The address decides, so a published page is always a release. */
    override val debugBuild: Boolean = isLocalDebug()

    override fun beep(ok: Boolean) {}
    override fun nowMillis(): Long = jsNow().toLong()
    override fun tzOffsetMillis(): Long = jsTimeZoneOffsetMinutes() * -60_000L
}

/** `localStorage` with a [prefix], because every page of the same address shares it. */
class LocalStorage(private val prefix: String) : KeyValueStore {
    override fun getString(key: String): String? = jsGetItem(prefix + key)

    /** False when the storage is full or the browser forbids it (some private windows). */
    override fun putString(key: String, value: String): Boolean = jsSetItem(prefix + key, value)

    override fun remove(key: String) = jsRemoveItem(prefix + key)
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

private fun jsRemoveItem(key: String) { js("{ try { localStorage.removeItem(key) } catch (e) { } }") }
