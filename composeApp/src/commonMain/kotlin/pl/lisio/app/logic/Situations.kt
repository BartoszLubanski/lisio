package pl.lisio.app.logic

import pl.lisio.app.model.Course
import pl.lisio.app.model.Sentence
import pl.lisio.app.model.Situation
import pl.lisio.app.model.Turn

/** What the partner made of the learner's line. None of these says "wrong": a script cannot know every correct answer. */
sealed interface Assessment {
    /** One of the accepted answers. */
    data object Good : Assessment

    /** Accepted with a detail to look at. */
    data class Almost(val detail: SentenceResult.Detail) : Assessment

    /** The important words are there, the rest could not be checked: show the model answer to compare. */
    data object Understood : Assessment

    /** Not recognised: show the model answer, the learner may try again or go on. */
    data object Unknown : Assessment
}

/** The other person in a real-life situation. Today a script; a language model can take over by implementing this (roadmap). */
interface SituationPartner {
    /** Opening line of the turn. */
    suspend fun line(turn: Int): String
    suspend fun answer(turn: Int, text: String): Assessment
}

/** Works offline: fixed lines, accepted answers from the course file. */
class ScriptedPartner(course: Course, private val situation: Situation) : SituationPartner {
    private val judge = FreeAnswer(course)

    override suspend fun line(turn: Int) = situation.turns[turn].line
    override suspend fun answer(turn: Int, text: String) = judge.assess(situation.turns[turn], text)
}

/** Judges an answer in the learner's own words: in a conversation and under a text to read. */
class FreeAnswer(course: Course) {
    private val checker = SentenceChecker(course)

    fun assess(turn: Turn, text: String): Assessment {
        val (own, fixed) = turn.ok.partition { '*' in it }
        if (own.any { checker.fits(text, it) }) return Assessment.Good
        return when (val r = checker.check(text, Sentence(turn.model, turn.goal, alts = fixed))) {
            is SentenceResult.Correct -> Assessment.Good
            is SentenceResult.Almost -> Assessment.Almost(r.detail)
            else -> if (isUnderstood(turn, text)) Assessment.Understood else Assessment.Unknown
        }
    }

    fun isUnderstood(turn: Turn, text: String): Boolean = checker.contains(text, turn.key, turn.model)
}
