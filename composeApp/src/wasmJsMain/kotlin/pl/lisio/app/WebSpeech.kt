@file:OptIn(ExperimentalWasmJsInterop::class)

package pl.lisio.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import pl.lisio.app.platform.SpeechInput
import pl.lisio.app.platform.Tts
import pl.lisio.app.platform.VoiceGuide
import pl.lisio.app.platform.VoiceInfo
import pl.lisio.app.platform.VoiceStatus
import pl.lisio.app.platform.bestVoice
import kotlin.js.ExperimentalWasmJsInterop

/**
 * Text-to-speech of the browser (`speechSynthesis`): the voices of the system, in Chrome and Edge also their own.
 * Browsers load the list of voices in the background, so [status] is CHECKING for a moment after the start.
 */
internal class WebTts : Tts {
    private var tag = "en-US"
    private var voice: VoiceInfo? = null
    private var waited = false

    /** Number of the newest [speak] call that has not finished; 0 = silent. */
    private var active = 0
    private var calls = 0

    override var status by mutableStateOf(VoiceStatus.CHECKING)
        private set
    override val guide = when {
        jsUserAgentHas("Android") -> VoiceGuide.ANDROID
        jsIsAppleMobile() -> VoiceGuide.IOS
        else -> VoiceGuide.WEB
    }
    override val opensVoiceSettings = false
    override val speaking: Boolean get() = active != 0

    init {
        jsOnVoicesChanged { find() }
        jsLater(LOADING_MS) {
            waited = true
            find()
        } // a browser without any voice never says that it has looked
        find()
    }

    override fun setLanguage(tag: String) {
        this.tag = tag
        find()
    }
    override fun refresh() = find()
    override fun openVoiceSettings() = false

    private fun find() {
        val voices = jsVoices().lines().mapNotNull { line ->
            line.split('\t').takeIf { it.size == 3 }?.let {
                VoiceInfo(it[0], it[1], it[2] == "true")
            }
        }
        voice = bestVoice(voices, tag)
        status = when {
            voice != null -> VoiceStatus.READY
            !jsHasSpeech() -> VoiceStatus.NOT_SUPPORTED
            voices.isEmpty() && !waited -> VoiceStatus.CHECKING
            else -> VoiceStatus.MISSING_DATA
        }
    }

    override fun speak(text: String, slow: Boolean, pitch: Float) {
        val v = voice ?: return
        val call = ++calls
        active = call
        jsSpeak(text, v.name, v.lang, if (slow) 0.6 else 0.95, pitch.toDouble()) { if (active == call) active = 0 }
    }

    override fun stop() {
        active = 0
        jsStopSpeaking()
    }

    private companion object {
        const val LOADING_MS = 3000
    }
}

/**
 * Speech recognition of the browser. Chrome sends the recording to Google and Safari to Apple; Firefox has none,
 * and in some browsers it exists but always fails: the exercises then use self-assessment.
 */
internal class WebSpeechInput : SpeechInput {
    private var tag = "en-US"
    override var available: Boolean = jsHasRecognition()
        private set

    override fun setLanguage(tag: String) {
        this.tag = tag
    }

    override fun listen(onResult: (List<String>?) -> kotlin.Unit) = jsListen(tag) { heard, error ->
        if (error == "network" || error == "service-not-allowed" || error == "language-not-supported") available = false
        onResult(heard?.split('\n')?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() })
    }

    override fun cancel() = jsStopListening()
}

private fun jsHasSpeech(): Boolean = js("'speechSynthesis' in window")

private fun jsUserAgentHas(text: String): Boolean = js("navigator.userAgent.includes(text)")

/** An iPad says that it is a Mac, but Macs have no touch screen. */
private fun jsIsAppleMobile(): Boolean =
    js("/iPhone|iPad|iPod/.test(navigator.userAgent) || (navigator.userAgent.includes('Macintosh') && navigator.maxTouchPoints > 1)")

/** One voice in a line: name, language, is it the default one. */
private fun jsVoices(): String =
    js("'speechSynthesis' in window ? speechSynthesis.getVoices().map(v => v.name + '\\t' + v.lang + '\\t' + v.default).join('\\n') : ''")

private fun jsOnVoicesChanged(action: () -> kotlin.Unit) {
    js("{ if ('speechSynthesis' in window) speechSynthesis.onvoiceschanged = () => action() }")
}

private fun jsLater(ms: Int, action: () -> kotlin.Unit) {
    js("setTimeout(() => action(), ms)")
}

/** The utterance is kept in `window`: Chrome forgets one that nobody holds and then never says that it has ended. */
private fun jsSpeak(text: String, name: String, lang: String, rate: Double, pitch: Double, onEnd: () -> kotlin.Unit) {
    js(
        """{
        if (speechSynthesis.speaking || speechSynthesis.pending) speechSynthesis.cancel();
        const u = new SpeechSynthesisUtterance(text);
        u.voice = speechSynthesis.getVoices().find(v => v.name === name && v.lang === lang) || null;
        u.lang = lang;
        u.rate = rate;
        u.pitch = pitch;
        u.onend = () => onEnd();
        u.onerror = () => onEnd();
        window.lisioUtterance = u;
        speechSynthesis.speak(u);
    }""",
    )
}

private fun jsStopSpeaking() {
    js("{ if ('speechSynthesis' in window) speechSynthesis.cancel() }")
}

private fun jsHasRecognition(): Boolean = js("'SpeechRecognition' in window || 'webkitSpeechRecognition' in window")

/** Calls [onEnd] once: with the recognised texts, one in a line, or with null and the name of the error. */
private fun jsListen(tag: String, onEnd: (heard: String?, error: String?) -> kotlin.Unit) {
    js(
        """{
        if (window.lisioRecognition) window.lisioRecognition.abort();
        const r = new (window.SpeechRecognition || window.webkitSpeechRecognition)();
        let done = false;
        const end = (heard, error) => {
            if (done) return;
            done = true;
            if (window.lisioRecognition === r) window.lisioRecognition = null;
            onEnd(heard, error);
        };
        r.lang = tag;
        r.interimResults = false;
        r.continuous = false;
        r.maxAlternatives = 5;
        r.onresult = e => end(Array.from(e.results[0]).map(a => a.transcript).join('\n'), null);
        r.onnomatch = () => end(null, null);
        r.onerror = e => end(null, e.error);
        r.onend = () => end(null, null);
        window.lisioRecognition = r;
        try { r.start() } catch (e) { end(null, 'start') }
    }""",
    )
}

private fun jsStopListening() {
    js("{ if (window.lisioRecognition) window.lisioRecognition.abort() }")
}
