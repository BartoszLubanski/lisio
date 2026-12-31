package pl.lisio.app

import android.speech.tts.TextToSpeech
import pl.lisio.app.platform.VoiceStatus
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the answers of the Android speech engine mean for the app (#109). */
class AndroidVoiceTest {
    private val us = Locale.forLanguageTag("en-US")
    private val spain = Locale.forLanguageTag("es-ES")

    @Test fun resultsOfSetLanguage() {
        for (found in listOf(TextToSpeech.LANG_AVAILABLE, TextToSpeech.LANG_COUNTRY_AVAILABLE, TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE)) {
            assertEquals(VoiceStatus.READY, voiceStatus(found, setOf("networkTimeoutMs")))
        }
        assertEquals(VoiceStatus.MISSING_DATA, voiceStatus(TextToSpeech.LANG_MISSING_DATA, emptySet()))
        assertEquals(VoiceStatus.NOT_SUPPORTED, voiceStatus(TextToSpeech.LANG_NOT_SUPPORTED, emptySet()))
    }

    /** Google's engine answers "available" for a voice that is not downloaded and then stays silent. */
    @Test fun voiceThatIsNotDownloadedIsMissing() {
        assertEquals(
            VoiceStatus.MISSING_DATA,
            voiceStatus(TextToSpeech.LANG_COUNTRY_AVAILABLE, setOf("networkTimeoutMs", TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)),
        )
    }

    /** Status for the course language and the voices the engine was asked for, in order. */
    private fun choose(tag: String, answers: Map<Locale, VoiceStatus>): Pair<VoiceStatus, List<Locale>> {
        val asked = mutableListOf<Locale>()
        return chooseVoice(tag) {
            asked += it
            answers[it] ?: VoiceStatus.NOT_SUPPORTED
        } to asked
    }

    @Test fun courseVoiceComesFirst() {
        assertEquals(VoiceStatus.READY to listOf(us), choose("en-US", mapOf(us to VoiceStatus.READY)))
    }

    @Test fun englishFallsBackToTheBritishVoice() {
        assertEquals(
            VoiceStatus.READY to listOf(us, Locale.UK),
            choose("en-US", mapOf(us to VoiceStatus.MISSING_DATA, Locale.UK to VoiceStatus.READY)),
        )
    }

    @Test fun voiceThatCanBeDownloadedIsNotUnsupported() {
        assertEquals(VoiceStatus.MISSING_DATA, choose("en-US", mapOf(us to VoiceStatus.MISSING_DATA)).first)
        assertEquals(VoiceStatus.MISSING_DATA, choose("en-US", mapOf(Locale.UK to VoiceStatus.MISSING_DATA)).first)
        assertEquals(VoiceStatus.NOT_SUPPORTED, choose("en-US", emptyMap()).first)
    }

    @Test fun spanishIsNeverReadByAnEnglishVoice() {
        assertEquals(
            VoiceStatus.MISSING_DATA to listOf(spain),
            choose("es-ES", mapOf(spain to VoiceStatus.MISSING_DATA, Locale.UK to VoiceStatus.READY)),
        )
    }
}
