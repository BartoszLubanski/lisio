package pl.lisio.app

import pl.lisio.app.model.*
import kotlin.test.*

class ContentValidatorTest {
    private val base = EngineV2Test.testCourse(1)
    private val unit = base.units[0]

    private fun problems(edit: (CourseUnit) -> CourseUnit) = ContentValidator.validate(base.copy(units = listOf(edit(unit))))

    private fun assertReported(fragment: String, edit: (CourseUnit) -> CourseUnit) {
        val p = problems(edit)
        assertTrue(p.any { fragment in it && "unit 1" in it }, "expected '$fragment' in $p")
    }

    @Test fun validFixtureHasNoProblems() = assertEquals(emptyList(), ContentValidator.validate(base))

    @Test fun wordCount() = assertReported("9 words, expected") { it.copy(words = it.words.drop(1)) }

    @Test fun sentenceCount() = assertReported("6 sentences, expected at least 7") { it.copy(sent = it.sent.take(6)) }

    @Test fun punctuationInWord() = assertReported("punctuation in en") {
        it.copy(words = it.words.mapIndexed { i, w -> if (i == 0) w.copy(en = "hello!") else w })
    }

    @Test fun sentenceFormat() {
        fun withFirst(en: String) = { u: CourseUnit -> u.copy(sent = u.sent.mapIndexed { i, s -> if (i == 0) s.copy(en = en) else s }) }
        assertReported("does not start with a capital letter", withFirst("i see a cat."))
        assertReported("punctuation other than", withFirst("I see: a cat."))
        assertReported("fewer than 2 words", withFirst("Yes."))
        assertReported("double space in en", withFirst("I  see a cat."))
        assertReported("space before punctuation in en", withFirst("I see a cat ."))
    }

    @Test fun quizOptions() {
        fun withQuiz(q: Quiz) = { u: CourseUnit -> u.copy(gram = u.gram.copy(quiz = listOf(q.copy(id = u.gram.quiz[0].id)))) }
        assertReported("fewer than 2 options", withQuiz(Quiz("q", listOf("a"))))
        assertReported("empty correct answer", withQuiz(Quiz("q", listOf("", "b"))))
        assertReported("duplicate options", withQuiz(Quiz("q", listOf("a", "A"))))
        assertReported("more than one gap", withQuiz(Quiz("I ___ a ___.", listOf("a", "b"))))
    }

    @Test fun artKeys() {
        assertReported("unknown cover 'rocket'") { it.copy(cover = "rocket") }
        assertReported("unknown scene 'moon'") { it.copy(sec = "A1.1 · Start", scene = "moon") }
        assertReported("both a name and a scene") { it.copy(sec = "A1.1 · Start", scene = null) }
        assertReported("unknown avatar 'alien'") { u -> u.copy(story = u.story.copy(who = u.story.who.map { it.copy(avatar = "alien") })) }
    }

    @Test fun everyAvatarHasADrawing() {
        assertEquals(pl.lisio.app.model.ArtKeys.AVATARS, pl.lisio.app.ui.Avatars.keys)
    }

    @Test fun storyRules() {
        assertReported("unknown speaker 'X'") { u ->
            u.copy(story = u.story.copy(lines = u.story.lines + StoryLine("X", "Bye now.", "Pa.")))
        }
        assertReported("at = 5 outside 1..1") { u ->
            u.copy(story = u.story.copy(q = listOf(StoryQuestion(5, "Who?", listOf("Tom", "Ann"), "en.q.u01.01"))))
        }
    }

    @Test fun richTextTags() {
        assertReported("unsupported tag <i>") { u -> u.copy(gram = u.gram.copy(funFact = "<i>fun</i>")) }
        assertReported("unclosed <b>") { u -> u.copy(gram = u.gram.copy(mist = u.gram.mist.copy(why = "<b>bad"))) }
        assertEquals(emptyList(), problems { u -> u.copy(gram = u.gram.copy(funFact = "<b>a</b><br><table><tr><td>x</td></tr></table>")) })
    }

    @Test fun fewPicturesAreAWarningNotAnError() {
        val noPictures = base.copy(units = listOf(unit.copy(words = unit.words.map { it.copy(img = "") })))
        assertEquals(emptyList(), ContentValidator.validate(noPictures))
        assertTrue(ContentValidator.warnings(noPictures).single().contains("0 words with a picture"))
    }

    @Test fun spanishNeedsOpeningMarks() {
        fun spanish(en: String) = base.copy(language = "es", units = listOf(unit.copy(sent = unit.sent.mapIndexed { i, s -> if (i == 0) s.copy(en = en) else s })))
        assertEquals(emptyList(), ContentValidator.validate(spanish("¿Cómo estás?")))
        assertEquals(emptyList(), ContentValidator.validate(spanish("¡Hola, Ana!")))
        assertTrue(ContentValidator.validate(spanish("Cómo estás?")).any { "'?' without a matching '¿'" in it })
        assertTrue(ContentValidator.validate(spanish("¿cómo estás?")).any { "capital letter" in it })
        // English has no opening marks
        assertEquals(emptyList(), ContentValidator.validate(base.copy(units = listOf(unit.copy(sent = unit.sent.mapIndexed { i, s -> if (i == 0) s.copy(en = "How are you?") else s })))))
    }
}
