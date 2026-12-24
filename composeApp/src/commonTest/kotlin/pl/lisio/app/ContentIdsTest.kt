package pl.lisio.app

import pl.lisio.app.model.*
import kotlin.test.*

class ContentIdsTest {
    private fun nn(n: Int) = n.toString().padStart(2, '0')

    private fun unit(n: Int, words: List<Word>, id: String = "en.u${nn(n)}.unit") = CourseUnit(
        id = id, title = "U$n", desc = "", cover = "greetings",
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
}
