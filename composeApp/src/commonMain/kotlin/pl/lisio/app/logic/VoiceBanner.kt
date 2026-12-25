package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.platform.VoiceStatus

/**
 * Whether Home asks for the missing voice (#109): only when it is really missing, the learner wants listening exercises
 * and has not closed the message for this course. The profile and the lessons keep their own hint either way.
 */
fun showVoiceBanner(st: AppState, status: VoiceStatus): Boolean = status.missing && st.audio && st.course !in st.voiceBannerClosed
