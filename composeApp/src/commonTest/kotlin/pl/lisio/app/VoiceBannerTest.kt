package pl.lisio.app

import pl.lisio.app.data.AppState
import pl.lisio.app.logic.showVoiceBanner
import pl.lisio.app.platform.VoiceStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** When Home asks the learner to add a voice (#109). */
class VoiceBannerTest {
    @Test fun onlyAMissingVoiceIsReported() {
        val shown = VoiceStatus.entries.filter { showVoiceBanner(AppState(), it) }
        assertEquals(listOf(VoiceStatus.MISSING_DATA, VoiceStatus.NOT_SUPPORTED), shown)
    }

    @Test fun learnerWithoutListeningIsNotAsked() {
        assertFalse(showVoiceBanner(AppState(audio = false), VoiceStatus.MISSING_DATA))
    }

    @Test fun closingCountsForOneCourse() {
        var st = AppState(course = "en")
        st = st.copy(voiceBannerClosed = st.voiceBannerClosed + "en")
        assertFalse(showVoiceBanner(st, VoiceStatus.MISSING_DATA))
        st = st.copy(course = "es")
        assertTrue(showVoiceBanner(st, VoiceStatus.MISSING_DATA))
    }
}
