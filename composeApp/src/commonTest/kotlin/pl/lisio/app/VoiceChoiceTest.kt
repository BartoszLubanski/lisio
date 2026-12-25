package pl.lisio.app

import pl.lisio.app.platform.VoiceInfo
import pl.lisio.app.platform.bestVoice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VoiceChoiceTest {
    private fun best(tag: String, vararg voices: Pair<String, String>) = bestVoice(voices.map { VoiceInfo(it.first, it.second) }, tag)?.name

    @Test fun anotherLanguageIsNeverUsed() {
        assertNull(best("en-US", "Paulina" to "pl-PL", "Mónica" to "es-ES"))
        assertNull(best("es-ES", "Estonian" to "et-EE"))
        assertNull(bestVoice(emptyList(), "en-US"))
    }

    @Test fun theCountryOfTheCourseCountsFirst() {
        assertEquals("Mónica", best("es-ES", "Paulina" to "es-MX", "Google español de Estados Unidos" to "es-US", "Mónica" to "es-ES"))
        assertEquals("David", best("en-US", "Google UK English Female" to "en-GB", "David" to "en-US"))
        assertEquals("Hazel", best("en-US", "Catherine" to "en-AU", "Hazel" to "en-GB"))
        assertEquals("Paulina", best("es-ES", "Paulina" to "es-MX"))
    }

    @Test fun naturalVoicesWinWithinACountry() {
        assertEquals("Google US English", best("en-US", "Microsoft David" to "en-US", "Google US English" to "en-US"))
        val default = listOf(VoiceInfo("Zira", "en-US"), VoiceInfo("David", "en-US", default = true))
        assertEquals("David", bestVoice(default, "en-US")?.name)
    }

    @Test fun jokeVoicesOfMacAreTheLastResort() {
        assertEquals("Samantha", best("en-US", "Albert" to "en-US", "Bad News" to "en-US", "Samantha" to "en-US"))
        assertEquals("Daniel", best("en-US", "Zarvox" to "en-US", "Eddy (English (US))" to "en-US", "Daniel" to "en-GB"))
        assertEquals("Fred", best("en-US", "Fred" to "en-US"))
    }

    @Test fun androidWritesTheLanguageWithAnUnderscore() = assertEquals("English", best("en-US", "Polish" to "pl_PL", "English" to "en_US"))
}
