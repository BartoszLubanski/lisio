package pl.lisio.app.logic

import pl.lisio.app.data.Ans
import pl.lisio.app.data.AppState
import pl.lisio.app.logic.ExerciseKind.*
import pl.lisio.app.model.Course

/** What an exercise asks the learner to give. */
enum class Asked { MEANING, WORD, SENTENCE, RULE_CHOSEN, RULE_WRITTEN }

/** The learner's last wrong answer to an item, shown next to its task in the mistakes session (#96). */
data class EarlierMistake(val answer: String?, val type: MistakeType?, val time: Long) {
    companion object {
        /** The last answer to the item, if it was wrong. */
        private fun lastWrong(st: AppState, key: String): Ans? = st.log.lastOrNull { it.k == key }?.takeIf { it.g == Grade.AGAIN.ordinal }

        /**
         * Null when there is nothing to compare with: self-assessment, matching, or speech, where the
         * recogniser may be the one who was wrong.
         */
        private fun asked(kind: ExerciseKind?, key: String): Asked? = when (kind) {
            PICK, CHOOSE, CHOOSE_SENTENCE, SPEED -> Asked.MEANING
            TYPE, DICTATION -> Asked.WORD
            FILL -> if (Memory.kindOf(key) == 'w') Asked.WORD else Asked.SENTENCE
            BUILD, LISTEN, WRITE -> Asked.SENTENCE
            RULE -> Asked.RULE_CHOSEN
            WRITE_RULE -> Asked.RULE_WRITTEN
            else -> null
        }

        fun askedFor(st: AppState, key: String): Asked? = lastWrong(st, key)?.let { asked(ExerciseKind.of(it.x), key) }

        /** For the task [ex], or null when nothing useful is known. The answer is left out when [ex] asks for something else. */
        fun of(st: AppState, ex: Ex, course: Course): EarlierMistake? {
            val key = ex.key ?: return null
            val wrong = lastWrong(st, key) ?: return null
            val answer = wrong.a?.takeIf { asked(ExerciseKind.of(wrong.x), key) == asked(ex.kind, key) && !acceptedNow(it, ex, course) }
            return EarlierMistake(answer, MistakeType.of(wrong.m), wrong.t).takeIf { answer != null || it.type != null }
        }

        /** A course update may have added this version as a correct one: it must not be shown as a mistake any more. */
        private fun acceptedNow(answer: String, ex: Ex, course: Course): Boolean {
            val lang = LanguageProfiles.of(course.language)
            return when (ex) {
                is Ex.Type -> normAnswer(answer, lang) in (ex.w.alts + ex.w.text).map { normAnswer(it, lang) }
                is Ex.Build -> SentenceChecker(course).check(answer, ex.s) is SentenceResult.Correct
                is Ex.Gw -> SentenceChecker(course).check(answer, ex.g) is SentenceResult.Correct
                else -> false
            }
        }
    }
}
