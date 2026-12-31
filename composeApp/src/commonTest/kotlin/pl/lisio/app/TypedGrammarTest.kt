package pl.lisio.app

import pl.lisio.app.data.AppState
import pl.lisio.app.data.Mem
import pl.lisio.app.logic.*
import pl.lisio.app.logic.SentenceResult.*
import pl.lisio.app.model.ContentValidator
import pl.lisio.app.model.TypedGrammar
import kotlin.random.Random
import kotlin.test.*

class TypedGrammarTest {
    private val base = EngineV2Test.testCourse(2)
    private val checker = SentenceChecker(base)
    private fun gap(q: String, a: String, vararg alts: String) = TypedGrammar("gap", q, a, alts.toList())
    private fun course(t: TypedGrammar) = base.copy(
        units = base.units.map { u -> u.copy(gram = u.gram.copy(quiz = u.gram.quiz.map { it.copy(typed = t) })) },
    )

    @Test fun aFormMustBeExact() {
        val g = gap("Look! She ___ a red dress. (wear)", "is wearing", "'s wearing")
        assertEquals("Look! She is wearing a red dress.", g.full)
        assertEquals(Correct(true), checker.check(" Is wearing. ", g))
        assertEquals(Correct(false), checker.check("’s wearing", g))
        assertEquals(Correct(true), checker.check("look she is wearing a red dress", g))
        for (wrong in listOf("wears", "is wear", "wearing", "is waering", "")) assertEquals(Wrong, checker.check(wrong, g), wrong)
        assertEquals("Mañana voy a viajar.", gap("Mañana (yo) ___ a viajar. (ir)", "voy").full)
        assertEquals(
            Almost(Detail.ACCENT),
            SentenceChecker(base.copy(language = "es")).check("estan", gap("Los libros ___ en la mesa. (estar)", "están")),
        )
    }

    @Test fun sentencesFollowTheRulesOfTypedSentences() {
        val g = TypedGrammar("neg", "I like coffee.", "I don't like coffee.")
        assertEquals(Correct(true), checker.check("I do not like coffee", g))
        assertEquals(Wrong, checker.check("I like coffee", g)) // sent back unchanged
        assertIs<Close>(checker.check("I not like coffee", TypedGrammar("neg", "x", "I can not like coffee")))
    }

    @Test fun choiceComesBeforeWriting() {
        val c = course(gap("She ___ here. (be)", "is"))
        val key = c.units[0].gram.quiz[0].id
        fun step(box: Int?) = ExerciseFactory(
            c,
            AppState(mem = if (box == null) emptyMap() else mapOf(key to Mem(b = box))),
            audioOn = true,
            now = 0,
            rnd = Random(1),
        ).adaptive(key)
        assertTrue(step(null).let { it is Ex.Gq && it.effort == Effort.RECOGNITION })
        assertTrue(step(0) is Ex.Gq)
        assertTrue(step(1).let { it is Ex.Gw && it.effort == Effort.RECALL && it.key == key })
        assertEquals(Effort.ONLY_CHOICE, ExerciseFactory(base, AppState(), audioOn = true, now = 0).gram(0, 0).effort)
    }

    @Test fun testsAskForWritingToo() {
        val c = course(TypedGrammar("ask", "You are here.", "Are you here?"))
        val typed = Exam.section(c, 0, audioOn = false, Random(3)).filter { it.grammar != null }
        assertTrue(typed.isNotEmpty())
        assertTrue(Exam.isCorrect(typed[0], "are you here", EnglishProfile, checker))
        assertFalse(Exam.isCorrect(typed[0], "you are here", EnglishProfile, checker))
    }

    @Test fun validatorFindsBrokenItems() {
        fun problems(t: TypedGrammar) = ContentValidator.validate(course(t)).filter { "typed grammar" in it }
        assertTrue(problems(gap("She ___ here. (be)", "is")).isEmpty())
        assertTrue(problems(gap("She here.", "is")).any { "gaps" in it })
        assertTrue(problems(TypedGrammar("fix", "I am here.", "I'm here.", translation = "Jestem tutaj.")).any { "prompt itself" in it })
        assertTrue(problems(TypedGrammar("turn", "I am here.", "Am I here?")).any { "unknown kind" in it })
    }
}
