package pl.lisio.app

import pl.lisio.app.logic.Assessment
import pl.lisio.app.logic.FreeAnswer
import pl.lisio.app.logic.SentenceResult
import pl.lisio.app.model.Turn
import kotlin.test.*

/** Grading of the answers in the real-life situations (#121). */
class SituationTest {
    private val name = Turn(
        "What is your name?",
        "Przedstaw się.",
        "My name is Ola.",
        "My name is…",
        listOf("(Hello|) (my name is|I am) *"),
        listOf(listOf("my name is", "i am")),
    )
    private val yes = Turn("Are you a student?", "Potwierdź.", "Yes, I am.", "Yes…", listOf("Yes (I am a student|)"), listOf(listOf("yes")))
    private val order = Turn(
        "What would you like?",
        "Zamów kawę.",
        "I'd like a coffee, please.",
        "I'd like…",
        listOf("(Can I have|) (a|) coffee (please|)"),
        listOf(listOf("coffee", "tea")),
    )
    private val judge = FreeAnswer(EngineV2Test.testCourse(1))

    @Test fun ownNameFitsTheGap() {
        listOf("My name is Bartosz", "hello! I'm Łukasz", "My name's Anna Maria Nowak.").forEach {
            assertEquals(Assessment.Good, judge.assess(name, it), it)
        }
        assertEquals(Assessment.Understood, judge.assess(name, "My name is one two three four five"))
        assertEquals(Assessment.Unknown, judge.assess(name, "Bartosz am"))
    }

    @Test fun acceptedAnswers() {
        listOf("Yes", "yes, i am", "Yes, I'm a student.").forEach { assertEquals(Assessment.Good, judge.assess(yes, it), it) }
        listOf("Coffee, please", "Can I have a coffee?", "I would like a coffee please").forEach {
            assertEquals(Assessment.Good, judge.assess(order, it), it)
        }
        assertEquals(Assessment.Almost(SentenceResult.Detail.ARTICLE), judge.assess(order, "I'd like the coffee, please"))
    }

    @Test fun shortFormCannotEndTheSentence() {
        assertNotEquals<Assessment>(Assessment.Good, judge.assess(yes, "Yes, I'm."))
        assertNotEquals<Assessment>(Assessment.Good, judge.assess(yes, "Yes, I’m"))
    }

    @Test fun otherAnswersAreComparedNotCalledWrong() {
        assertEquals(Assessment.Understood, judge.assess(order, "One big coffee for me"))
        assertEquals(Assessment.Unknown, judge.assess(order, "I don't want coffee"), "a negation changes the meaning")
        assertEquals(Assessment.Unknown, judge.assess(order, "Good morning"))
    }
}
