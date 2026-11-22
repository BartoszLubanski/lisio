package pl.lisio.app

import pl.lisio.app.platform.KeyValueStore
import pl.lisio.app.platform.PlatformServices
import pl.lisio.app.platform.Reminders
import pl.lisio.app.platform.SpeechInput
import pl.lisio.app.platform.Tts
import java.io.File
import java.util.TimeZone

/**
 * Desktop implementation of the platform services (Windows, macOS, Linux).
 * Progress is saved in files, sounds are generated tones, text-to-speech uses the system voices
 * ([DesktopTts]); speech recognition and reminders are not available.
 */
class DesktopServices(dataDir: File = defaultDataDir()) : PlatformServices {
    override val name = "Desktop"
    override val tts: Tts = DesktopTts()
    override val stt: SpeechInput = object : SpeechInput {
        override val available = false
        override fun setLanguage(tag: String) {}
        override fun listen(onResult: (List<String>?) -> kotlin.Unit) = onResult(null)
        override fun cancel() {}
    }
    override val storage: KeyValueStore = FileKeyValueStore(dataDir)
    override val reminders: Reminders = object : Reminders {
        override val available = false
        override fun schedule(hour: Int, title: String, body: String) {}
        override fun cancel() {}
    }
    override val debugBuild: Boolean = System.getProperty("lisio.debug") == "true"

    override fun beep(ok: Boolean) = Tones.play(ok)
    override fun nowMillis(): Long = System.currentTimeMillis()
    override fun tzOffsetMillis(): Long = TimeZone.getDefault().getOffset(nowMillis()).toLong()

    companion object {
        /** Windows: %APPDATA%\Lisio, macOS: ~/Library/Application Support/Lisio, Linux: $XDG_DATA_HOME/lisio or ~/.local/share/lisio. */
        fun defaultDataDir(): File {
            val home = System.getProperty("user.home")
            val os = System.getProperty("os.name").lowercase()
            return when {
                "win" in os -> File(System.getenv("APPDATA") ?: home, "Lisio")
                "mac" in os -> File(home, "Library/Application Support/Lisio")
                else -> File(System.getenv("XDG_DATA_HOME") ?: "$home/.local/share", "lisio")
            }
        }
    }
}

/** One file per key; writes go to a temporary file first, so a crash never leaves half-written progress. */
class FileKeyValueStore(private val dir: File) : KeyValueStore {
    private fun fileFor(key: String) = File(dir, key.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".json")

    override fun getString(key: String): String? = fileFor(key).takeIf { it.exists() }?.readText()

    override fun putString(key: String, value: String) {
        dir.mkdirs()
        val target = fileFor(key)
        val tmp = File(dir, target.name + ".tmp")
        tmp.writeText(value)
        if (!tmp.renameTo(target)) {
            target.delete()
            tmp.renameTo(target)
        }
    }
}
