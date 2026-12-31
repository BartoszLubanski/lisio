package pl.lisio.app

import pl.lisio.app.logic.Memory
import pl.lisio.app.model.*
import kotlin.test.*

class ContentIdsTest {
    private fun nn(n: Int) = n.toString().padStart(2, '0')

    private fun unit(n: Int, words: List<Word>, id: String = "en.u${nn(n)}.unit") = CourseUnit(
        id = id,
        title = "U$n",
        desc = "",
        cover = "greetings",
        words = words,
        sent = listOf(Sentence("I am.", "Jestem.", "en.s.u${nn(n)}.01")),
        gram = Grammar("t", emptyList(), Mistake("", "", ""), "", listOf(Quiz("q", listOf("a", "b"), id = "en.g.u${nn(n)}.01"))),
        story = Story("s", emptyList(), emptyList(), listOf(StoryQuestion(1, "q", listOf("a"), "en.q.u${nn(n)}.01"))),
    )

    private fun course(vararg units: CourseUnit) = Course("A1", units.toList())

    @Test
    fun validCourseHasNoProblems() {
        val c = course(unit(1, listOf(Word("cat", "kot", id = "en.w.cat"))), unit(2, listOf(Word("dog", "pies", id = "en.w.dog"))))
        assertEquals(emptyList(), ContentIds.validate(c))
    }

    @Test
    fun sameWordInTwoUnitsSharesAnId() {
        val c = course(unit(1, listOf(Word("cat", "kot", id = "en.w.cat"))), unit(2, listOf(Word("cat", "kot", id = "en.w.cat"))))
        assertEquals(emptyList(), ContentIds.validate(c))
    }

    @Test
    fun differentWordsWithOneIdAreReported() {
        val c = course(unit(1, listOf(Word("cat", "kot", id = "en.w.cat"))), unit(2, listOf(Word("kitten", "kotek", id = "en.w.cat"))))
        assertTrue(ContentIds.validate(c).single().contains("already used by the word 'cat'"))
    }

    @Test
    fun duplicateMissingAndMalformedIdsAreReported() {
        val c = course(
            unit(1, listOf(Word("cat", "kot", id = ""))),
            unit(2, listOf(Word("dog", "pies", id = "en.w.Dog")), id = "en.u01.unit"),
        )
        val problems = ContentIds.validate(c)
        assertTrue(problems.any { "missing id" in it }, problems.toString())
        assertTrue(problems.any { "bad id format 'en.w.Dog'" in it }, problems.toString())
        assertTrue(problems.any { "duplicate id 'en.u01.unit'" in it }, problems.toString())
    }

    /** Polish explained in English is another course than Polish or English (ADR-0015). */
    @Test
    fun idsStartWithTheCodeOfTheCourse() {
        assertEquals(
            listOf("en", "es", "pl-en"),
            listOf("en" to "pl", "es" to "pl", "pl" to "en").map { (language, from) -> courseId(language, from) },
        )
        val english = course(unit(1, listOf(Word("cat", "kot", id = "en.w.cat"))))
        val u = english.units[0]
        val polish = english.copy(
            language = "pl",
            from = "en",
            units = listOf(
                u.copy(
                    id = "pl-en.u01.greetings",
                    words = listOf(Word("kot", "cat", id = "pl-en.w.kot")),
                    sent = u.sent.map { it.copy(id = "pl-en.s.u01.01") },
                    gram = u.gram.copy(quiz = u.gram.quiz.map { it.copy(id = "pl-en.g.u01.01") }),
                    story = u.story.copy(q = u.story.q.map { it.copy(id = "pl-en.q.u01.01") }),
                ),
            ),
        )
        assertEquals("pl-en", polish.id)
        assertEquals(emptyList(), ContentIds.validate(polish))
        assertEquals(
            listOf('w', 's', 'g', null),
            listOf("pl-en.w.kot", "pl-en.s.u01.01", "pl-en.g.u01.01", "pl-en.u01.greetings").map(Memory::kindOf),
        )
        assertEquals(5, ContentIds.validate(english.copy(language = "es")).count { "belongs to another course" in it })
    }
}
