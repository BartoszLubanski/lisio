package pl.lisio.app

import pl.lisio.app.data.AppState
import pl.lisio.app.logic.EnglishProfile
import pl.lisio.app.logic.Exam
import pl.lisio.app.logic.ExamQuestion
import pl.lisio.app.logic.ExamScore
import pl.lisio.app.logic.ExamSkill
import pl.lisio.app.logic.Plan
import pl.lisio.app.logic.Planner
import pl.lisio.app.logic.SentenceChecker
import pl.lisio.app.logic.SkillScore
import pl.lisio.app.logic.isTypo
import pl.lisio.app.model.*
import kotlin.random.Random
import kotlin.test.*

class ExamTest {
    private fun task(kind: String, n: Int) = ExamTask(
        "en.x.$kind$n",
        kind,
        "T",
        lines = listOf(ExamLine(text = "Text.")),
        q = List(3) { Quiz("Q$n$it", listOf("a", "b", "c"), id = "en.x.$kind$n.$it") },
    )
    private val course = EngineV2Test.testCourse(20).let { c ->
        c.copy(
            units = c.units.mapIndexed { i, u -> if (i % 5 == 0) u.copy(sec = "A1.${i / 5 + 1}") else u },
            exam = ExamPool(List(6) { task("listen", it) } + List(6) { task("read", it) }),
        )
    }

    private fun withWords(vararg words: Word) = course.copy(units = listOf(course.units[0].copy(words = words.toList())))
    private fun score(v: Int, g: Int, l: Int, r: Int) = ExamScore(
        mapOf(
            ExamSkill.VOCABULARY to SkillScore(v, 12),
            ExamSkill.GRAMMAR to SkillScore(g, 10),
            ExamSkill.LISTENING to SkillScore(l, 9),
            ExamSkill.READING to SkillScore(r, 9),
        ),
    )

    @Test fun sectionsStartAtUnitsWithAHeader() = assertEquals(listOf(0..4, 5..9, 10..14, 15..19), course.sections)

    @Test fun finalExamHasAllSkillsAndNoRepeats() = repeat(30) { seed ->
        val qs = Exam.final(course, Random(seed))
        assertEquals(
            mapOf(ExamSkill.VOCABULARY to 12, ExamSkill.GRAMMAR to 10, ExamSkill.LISTENING to 9, ExamSkill.READING to 9),
            qs.groupingBy { it.skill }.eachCount(),
        )
        val keys = qs.mapNotNull { it.key }
        assertEquals(keys.size, keys.toSet().size)
        qs.filter { !it.typed }.forEach { assertTrue(it.answer in it.options && it.options.toSet().size == it.options.size) }
    }

    @Test fun sectionTestStaysInItsSection() = course.sections.forEachIndexed { i, range ->
        val qs = Exam.section(course, i, audioOn = true, Random(i))
        assertEquals(12, qs.size)
        assertTrue(qs.all { it.unit in range })
    }

    @Test fun withoutSoundSentencesAreRead() {
        val qs = Exam.section(course, 0, audioOn = false, Random(1))
        assertTrue(qs.none { it.skill == ExamSkill.LISTENING })
        assertTrue(qs.filter { it.skill == ExamSkill.READING }.all { it.prompt.isNotEmpty() && it.audio == null })
    }

    @Test fun passNeedsBothTheTotalAndEverySkill() {
        assertTrue(score(9, 7, 6, 6).passed) // 28/40 = 70%
        assertFalse(score(9, 7, 6, 5).passed)
        assertFalse(score(12, 10, 4, 9).passed) // 87%, but listening 44%
        assertFalse(ExamScore(emptyMap()).passed)
    }

    @Test fun typedAnswersAreExactButSynonymsCount() {
        val c = withWords(Word("angry", "zły", id = "1"), Word("bad", "zły, kiepski", alts = listOf("poor"), id = "2"))
        fun question(en: String) = (0..200).firstNotNullOf { s ->
            Exam.section(c, 0, false, Random(s)).firstOrNull {
                it.typed && it.answer == en
            }
        }
        fun ok(q: ExamQuestion, a: String) = Exam.isCorrect(q, a, EnglishProfile, SentenceChecker(EngineV2Test.testCourse(1)))
        assertTrue(ok(question("angry"), " Angry ") && ok(question("angry"), "bad"))
        assertFalse(ok(question("bad"), "angry"), "angry does not mean kiepski")
        assertFalse(ok(question("angry"), "angri"))
        assertFalse(ok(question("angry"), ""))
    }

    @Test fun recordKeepsTheBestResultAndReportsTheFirstPassOnce() {
        val l = Learner()
        val key = Exam.key(course, null)
        assertFalse(l.change { Exam.record(it, key, score(3, 3, 3, 3)) })
        assertTrue(l.change { Exam.record(it, key, score(12, 10, 9, 9)) })
        assertFalse(l.change { Exam.record(it, key, score(12, 10, 9, 9)) })
        assertFalse(l.change { Exam.record(it, key, score(1, 1, 1, 1)) })
        assertTrue(Exam.passed(l.st, key))
        assertEquals(100, l.st.progress.exams.getValue(key).best)
        assertEquals(4, l.st.progress.exams.getValue(key).tries)
    }

    @Test fun aSectionAddedBeforeOthersDoesNotTakeOverTheirResults() {
        assertEquals(listOf("A1#0", "A1#1", "A1#2", "A1#3"), course.sections.indices.map { Exam.key(course, it) })
        // the third section is new: the one after it keeps the number it had
        val grown = course.copy(units = course.units.mapIndexed { i, u -> u.copy(secId = mapOf(10 to 3, 15 to 2)[i]) })
        assertEquals(listOf("A1#0", "A1#1", "A1#3", "A1#2"), grown.sections.indices.map { Exam.key(grown, it) })
    }

    @Test fun plannerSendsToTheExamAfterTheLastLesson() {
        assertEquals(Plan.Exam, Planner.recommend(0, 0, 10, null, examPending = true))
        assertEquals(Plan.LevelDone, Planner.recommend(0, 0, 10, null, examPending = false))
    }

    @Test fun anotherCourseWordIsNotATypo() {
        val c = withWords(Word("want", "chcieć"), Word("went", "poszedł"), Word("coffee", "kawa"))
        assertTrue(isTypo("coffe", listOf("coffee"), c, EnglishProfile))
        assertFalse(isTypo("want", listOf("went"), c, EnglishProfile))
    }
}
