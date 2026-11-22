package pl.lisio.app

import pl.lisio.app.platform.KeyValueStore
import pl.lisio.app.platform.PlatformServices
import pl.lisio.app.platform.Reminders
import pl.lisio.app.platform.SpeechInput
import pl.lisio.app.platform.Tts
import java.util.TimeZone

/**
 * Desktop implementation of the platform services. First version (#22): no speech, progress kept in memory.
 * File storage, sound and text-to-speech follow in #23.
 */
class DesktopServices : PlatformServices {
    override val name = "Desktop"
    override val tts: Tts = object : Tts {
        override val available = false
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
    override val storage: KeyValueStore = object : KeyValueStore {
        private val values = mutableMapOf<String, String>()
        override fun getString(key: String) = values[key]
        override fun putString(key: String, value: String) { values[key] = value }
    }
    override val reminders: Reminders = object : Reminders {
        override val available = false
        override fun schedule(hour: Int, title: String, body: String) {}
        override fun cancel() {}
    }
    override val debugBuild: Boolean = System.getProperty("lisio.debug") == "true"

    override fun beep(ok: Boolean) {}
    override fun nowMillis(): Long = System.currentTimeMillis()
    override fun tzOffsetMillis(): Long = TimeZone.getDefault().getOffset(nowMillis()).toLong()
}
