package pl.lisio.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import pl.lisio.app.platform.Tts
import pl.lisio.app.platform.VoiceGuide
import pl.lisio.app.platform.VoiceStatus
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin

/**
 * Text-to-speech through the system voices, without extra libraries:
 * Windows – System.Speech via PowerShell, macOS – `say`, Linux – `espeak-ng`.
 * The text is passed on stdin or as a separate argument, never through a shell.
 * On Windows both directions are UTF-8 on purpose: the console has its own code page, and "año" would arrive as "a├▒o" (#166).
 * The voice for the current language is looked up in the background; until then [status] is CHECKING.
 */
class DesktopTts : Tts {
    private enum class Os { WINDOWS, MAC, LINUX }

    private val os = System.getProperty("os.name").lowercase().let {
        when {
            "win" in it -> Os.WINDOWS
            "mac" in it -> Os.MAC
            else -> Os.LINUX
        }
    }

    @Volatile private var tag = "en-US"

    @Volatile private var voice: String? = null

    @Volatile private var current: Process? = null

    /** Number of the newest [speak] call that has not finished; 0 = silent. */
    @Volatile private var active = 0
    private var calls = 0

    override val speaking: Boolean get() = active != 0

    override var status by mutableStateOf(VoiceStatus.CHECKING)
        private set
    override val guide = when (os) {
        Os.WINDOWS -> VoiceGuide.WINDOWS
        Os.MAC -> VoiceGuide.MACOS
        Os.LINUX -> VoiceGuide.LINUX
    }

    override fun setLanguage(tag: String) {
        this.tag = tag
        voice = null
        status = VoiceStatus.CHECKING
        probe()
    }

    /** The search starts a system program, so it runs only while a voice is missing. */
    override fun refresh() {
        if (status.missing) probe()
    }

    /** No common screen to open: the learner gets the steps as text. */
    override fun openVoiceSettings() = false

    private fun probe() {
        val tag = tag
        thread(isDaemon = true, name = "lisio-tts-probe") {
            val found = runCatching { findVoice(tag) }
            if (this.tag == tag) {
                voice = found.getOrNull()
                status = when {
                    found.isFailure -> VoiceStatus.NOT_SUPPORTED // the speech program is not installed
                    voice == null -> VoiceStatus.MISSING_DATA
                    else -> VoiceStatus.READY
                }
            }
        }
    }

    override fun speak(text: String, slow: Boolean, pitch: Float) {
        val v = voice ?: return
        stop()
        val call = ++calls
        active = call
        thread(isDaemon = true, name = "lisio-tts") {
            runCatching {
                val p = when (os) {
                    Os.WINDOWS -> ProcessBuilder(powerShell(WINDOWS_SPEAK))
                        .also {
                            it.environment()["LISIO_VOICE"] = v
                            it.environment()["LISIO_RATE"] = if (slow) "-5" else "0"
                        }.start()
                        .also { proc -> proc.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(text) } }
                    // the space keeps a text that starts with "-" from being read as an option
                    Os.MAC -> ProcessBuilder("say", "-v", v, "-r", if (slow) "110" else "175", " $text").start()
                    Os.LINUX -> ProcessBuilder("espeak-ng", "-v", v, "-s", if (slow) "110" else "160", " $text").start()
                }
                current = p
                p.waitFor()
            }
            if (active == call) active = 0
        }
    }

    override fun stop() {
        current?.destroy()
        current = null
    }

    /** Returns the system voice name (or espeak language) for a BCP 47 tag, or null when none is installed. */
    private fun findVoice(tag: String): String? {
        val lang = tag.substringBefore('-')
        return when (os) {
            Os.WINDOWS -> run(*powerShell(WINDOWS_VOICES).toTypedArray())
                .lines()
                .map { it.trim().split('|') }
                .filter { it.size == 2 }
                .let { voices -> voices.firstOrNull { it[1].equals(tag, true) } ?: voices.firstOrNull { it[1].startsWith("$lang-", true) } }
                ?.get(0)
            Os.MAC -> run("say", "-v", "?")
                .lines()
                .mapNotNull { line -> Regex("""^(.+?)\s+([a-z]{2})[_-]([A-Z]{2})\s""").find(line)?.groupValues }
                .let { voices -> voices.firstOrNull { "${it[2]}-${it[3]}".equals(tag, true) } ?: voices.firstOrNull { it[2] == lang } }
                ?.get(1)
                ?.trim()
            Os.LINUX -> if (run("espeak-ng", "--voices=$lang").lines().size > 1) lang else null
        }
    }

    private fun run(vararg cmd: String): String {
        val p = ProcessBuilder(*cmd).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader(Charsets.UTF_8).readText()
        p.waitFor()
        return out
    }

    internal companion object {
        /** Everything from stdin. `[Console]::In` would read it with the code page of the console. */
        const val READ_UTF8 = "(New-Object System.IO.StreamReader([Console]::OpenStandardInput(), [Text.Encoding]::UTF8)).ReadToEnd()"

        /** Writes the lines in `$lines` to stdout. */
        const val WRITE_UTF8 = "\$bytes = [Text.Encoding]::UTF8.GetBytes(\$lines -join [char]10); [Console]::OpenStandardOutput().Write(\$bytes, 0, \$bytes.Length)"

        /** With the full path, so no other program of this name is started. */
        fun powerShell(command: String): List<String> {
            val windows = System.getenv("SystemRoot") ?: "C:\\Windows"
            return listOf(
                "$windows\\System32\\WindowsPowerShell\\v1.0\\powershell.exe",
                "-NoProfile",
                "-NonInteractive",
                "-Command",
                command,
            )
        }

        private const val WINDOWS_VOICES =
            "Add-Type -AssemblyName System.Speech; " +
                "\$lines = (New-Object System.Speech.Synthesis.SpeechSynthesizer).GetInstalledVoices() | " +
                "Where-Object { \$_.Enabled } | ForEach-Object { \$_.VoiceInfo.Name + '|' + \$_.VoiceInfo.Culture.Name }; " + WRITE_UTF8
        private const val WINDOWS_SPEAK =
            "Add-Type -AssemblyName System.Speech; " +
                "\$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; " +
                "\$s.SelectVoice(\$env:LISIO_VOICE); \$s.Rate = [int]\$env:LISIO_RATE; " +
                "\$s.Speak($READ_UTF8)"
    }
}

/** Short answer sounds generated in code: a rising tone for correct answers, a low one for mistakes. */
object Tones {
    fun play(ok: Boolean) {
        thread(isDaemon = true, name = "lisio-beep") {
            runCatching {
                val rate = 22050f
                val notes = if (ok) listOf(660.0, 880.0) else listOf(220.0)
                val ms = if (ok) 90 else 220
                val samples = notes
                    .flatMap { f ->
                        val n = (rate * ms / 1000).toInt()
                        List(n) { i -> (sin(2 * PI * f * i / rate) * 0.25 * 127 * (1 - i.toDouble() / n)).toInt().toByte() }
                    }.toByteArray()
                val format = AudioFormat(rate, 8, 1, true, false)
                AudioSystem.getSourceDataLine(format).use { line ->
                    line.open(format)
                    line.start()
                    line.write(samples, 0, samples.size)
                    line.drain()
                }
            }
        }
    }
}
