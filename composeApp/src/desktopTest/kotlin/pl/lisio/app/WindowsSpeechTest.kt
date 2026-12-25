package pl.lisio.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The voice must get exactly the letters of the course (#166). Needs PowerShell, so it checks something only on Windows. */
class WindowsSpeechTest {
    private val windows = System.getProperty("os.name").startsWith("Windows")

    private fun run(command: String, input: String = ""): String {
        val p = ProcessBuilder(DesktopTts.powerShell(command)).redirectErrorStream(true).start()
        p.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(input) }
        return p.inputStream.bufferedReader(Charsets.UTF_8).readText().also { p.waitFor() }
    }

    @Test fun lettersArriveUnchanged() {
        if (!windows) return
        val text = "¿Qué año? ¡Mañana! It’s five o’clock – café"
        val codes = run("\$t = ${DesktopTts.READ_UTF8}; (\$t.ToCharArray() | ForEach-Object { [int]\$_ }) -join ' '", text)
        assertEquals(text.map { it.code }, codes.trim().split(" ").map(String::toInt))
    }

    @Test fun voiceNamesComeBackUnchanged() {
        if (!windows) return
        // built from codes, so the test does not depend on how the command itself is passed
        val lines = run("\$lines = @(('Mar' + [char]0xED + 'a|es-ES'), 'Zira|en-US'); ${DesktopTts.WRITE_UTF8}")
        assertEquals(listOf("María|es-ES", "Zira|en-US"), lines.lines())
    }

    @Test fun powerShellIsStartedWithItsFullPath() {
        assertTrue(DesktopTts.powerShell("").first().endsWith("\\System32\\WindowsPowerShell\\v1.0\\powershell.exe"))
    }
}
