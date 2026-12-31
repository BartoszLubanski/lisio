package pl.lisio.app

import pl.lisio.app.data.AppState
import pl.lisio.app.logic.Achievements
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.Exam
import pl.lisio.app.logic.ExamQuestion
import pl.lisio.app.logic.ExamScore
import pl.lisio.app.logic.ExamSkill
import pl.lisio.app.logic.ExerciseFactory
import pl.lisio.app.logic.OwnText
import pl.lisio.app.logic.SkillScore
import pl.lisio.app.logic.UnitSteps
import pl.lisio.app.model.*
import kotlin.random.Random
import kotlin.test.*

/** Units in their complete form: more grammar, a text to read, a text to write and a test (#290). */
class CompleteUnitTest {
    private val base = EngineV2Test.testCourse(2)
    private val typed = TypedGrammar(TypedGrammar.GAP, "I ___ here. (be)", "am", translation = "Jestem tutaj.")

    private fun complete(u: CourseUnit): CourseUnit {
        val nn = u.id.substringAfter(".u").substringBefore('.')
        return u.copy(
            more = List(4) { i ->
                Sentence(
                    "Tom likes ${u.words[i].text}.",
                    "Tom lubi ${u.words[i].translation}.",
                    "en.x.u$nn.0${i + 1}",
                    words = mapOf(u.words[i].id to u.words[i].text),
                )
            },
            gram = u.gram.copy(
                quiz = List(12) { i ->
                    Quiz(
                        "Q$i ___",
                        listOf("a$i", "b$i", "c$i"),
                        id = "en.g.u$nn.${(i + 1).toString().padStart(2, '0')}",
                        typed = typed.takeIf { i >= 6 },
                    )
                },
            ),
            read = Reading(
                "en.r.u$nn",
                "A day",
                "Tom pisze.",
                listOf(ReadLine("I see a cat.", "Widzę kota."), ReadLine("It is black.", "Jest czarny.")),
                q = listOf(
                    ReadQuestion("en.r.u$nn.01", ReadQuestion.PICK, "O czym?", listOf("O kocie", "O psie", "O ptaku")),
                    ReadQuestion("en.r.u$nn.02", ReadQuestion.TRUE_FALSE, "Kot jest biały.", listOf("no"), at = 2),
                    ReadQuestion("en.r.u$nn.03", ReadQuestion.FIND, "Jaki jest kot?", at = 2),
                    ReadQuestion(
                        "en.r.u$nn.04",
                        ReadQuestion.WRITE,
                        "Who can Tom see?",
                        listOf("He can see a cat."),
                        at = 1,
                        key = listOf(listOf("cat")),
                    ),
                ),
            ),
            write = WriteTask(
                "Napisz o sobie.",
                "I am Tom. I like cats.",
                listOf("Kim jesteś?"),
                5,
                listOf(WriteCheck("Jest I am.", listOf("I am"), bad = listOf("I is")), WriteCheck("Kropki.")),
            ),
            culture = Culture("book", "Title", "", "Author", 1900, "Tekst.", listOf("https://one.example/a", "https://two.example/b")),
            test = ExamTask(
                "en.k.u$nn",
                "read",
                "T",
                lines = listOf(ExamLine(text = "Tom is at home.")),
                q = List(2) { Quiz("Q$it", listOf("a", "b", "c"), id = "en.k.u$nn.0${it + 1}") },
            ),
        )
    }

    private val course = base.copy(units = listOf(base.units[0], complete(base.units[1])))
    private val unit = course.units[1]

    @Test fun theOrderOnThePathAndTheSavedNumbers() {
        assertEquals(listOf(0, 1, 2, 3, 4, 5), UnitSteps.of(course.units[0]))
        assertEquals(listOf(0, 1, 2, 3, 6, 4, 5, 7, 8, 9), UnitSteps.of(unit))
        assertEquals(
            listOf(6, 7, 8, 9),
            listOf(UnitSteps.PRACTICE, UnitSteps.READING, UnitSteps.WRITING, UnitSteps.TEST),
            "the numbers are in saved progress",
        )
    }

    @Test fun grammarPracticeHasEveryQuestionAndTheLessonStaysShort() = repeat(10) { seed ->
        val f = ExerciseFactory(course, AppState(), audioOn = true, now = 0, rnd = Random(seed))
        val asked = { l: Int -> f.lesson(1, l).mapNotNull { (it as? Ex.Gq)?.key ?: (it as? Ex.Gw)?.key } }
        assertEquals(unit.gram.quiz.map { it.id }.toSet(), asked(UnitSteps.PRACTICE).toSet())
        assertTrue(
            asked(0).toSet().all { key -> key in unit.gram.quiz.take(6).map { it.id } },
            "the first lesson keeps to the first questions",
        )
        assertEquals(6, f.lesson(1, UnitSteps.PRACTICE).count { it is Ex.Gw })
    }

    @Test fun readingStartsWithTheTextAndEndsWithTheCultureCorner() {
        val steps = ExerciseFactory(course, AppState(), audioOn = true, now = 0, rnd = Random(1)).lesson(1, UnitSteps.READING)
        assertIs<Ex.Text>(steps.first())
        assertIs<Ex.Tip>(steps.last())
        assertEquals(unit.read!!.q, steps.filterIsInstance<Ex.TextQuestion>().map { it.q }, "in the order of the text, never shuffled")
    }

    @Test fun theTopicTestAsksAboutEverythingButOnlyFromThisTopic() = repeat(30) { seed ->
        val qs = Exam.topic(course, 1, audioOn = true, Random(seed))
        assertEquals(
            mapOf(ExamSkill.VOCABULARY to 6, ExamSkill.GRAMMAR to 3, ExamSkill.LISTENING to 1, ExamSkill.READING to 2),
            qs.groupingBy { it.skill }.eachCount(),
        )
        assertTrue(qs.all { it.unit == null || it.unit == 1 })
        val keys = qs.mapNotNull { it.key }
        assertEquals(keys.distinct(), keys, "nothing is asked twice")
        val gaps = qs.filter { it.skill == ExamSkill.VOCABULARY && it.grammar != null }
        assertEquals(2, gaps.size)
        gaps.forEach { assertTrue("___" in it.prompt && it.answer !in it.prompt) }
        assertTrue(
            qs.single { it.skill == ExamSkill.LISTENING }.audio !in gaps.map { it.answer },
            "the sentence by ear is not one of those with a gap",
        )
        assertEquals(
            1,
            Exam.topic(course, 1, audioOn = false, Random(seed)).count { it.skill == ExamSkill.READING && it.task == null },
            "without sound the sentence is read",
        )
    }

    @Test fun theTopicTestHasOneLimit() {
        fun score(ok: Int) = ExamScore(
            mapOf(ExamSkill.VOCABULARY to SkillScore(ok, 11), ExamSkill.LISTENING to SkillScore(0, 1)),
            topic = true,
        )
        assertTrue(score(9).passed) // 9 of 12 = 75%, although the only question by ear is wrong
        assertFalse(score(8).passed)
        assertTrue(Exam.score(emptyList<Pair<ExamQuestion, Boolean>>(), topic = true).let { !it.passed })
    }

    @Test fun badgesForUnitsCountTheSixLessons() {
        val lessons = (0..5).map { "${unit.id}#$it" }.toSet()
        assertEquals(1, Achievements.unitsDone(lessons))
        assertEquals(1, Achievements.unitsDone(lessons + "${unit.id}#7"))
        assertEquals(0, Achievements.unitsDone(lessons - "${unit.id}#5" + (6..9).map { "${unit.id}#$it" }))
    }

    @Test fun ownTextIsCheckedOnlyWhereTheAppCanTell() {
        val twice = WriteCheck("", listOf("used to", "use to"), n = 2)
        assertEquals(OwnText.Result.Found, OwnText.check("I used to play. I didn’t use to read.", twice))
        assertEquals(OwnText.Result.Missing, OwnText.check("I used to play.", twice))
        assertEquals(OwnText.Result.Missing, OwnText.check("They confused tom. Useful to me.", twice), "only whole words")
        assertEquals(OwnText.Result.Ask, OwnText.check("Anything", WriteCheck("")))
        val spelling = WriteCheck("", bad = listOf("didn't used to", "^I use to"))
        assertEquals(OwnText.Result.Mistake("didn't used to"), OwnText.check("We didn’t used to play.", spelling))
        assertEquals(OwnText.Result.Mistake("I use to"), OwnText.check("It was fun. I use to climb trees", spelling))
        assertEquals(OwnText.Result.Ask, OwnText.check("Did I use to sing?", spelling), "a correct question is not a mistake")
        val ends = WriteCheck("", bad = listOf("friend which", "black long", "speaks good$", "^we enough$"))
        listOf(
            "I came with a friend, which was nice.",
            "A black long-sleeved top.",
            "He speaks good English.",
            "Do we enough?",
            "We enough of it.",
        ).forEach { assertEquals(OwnText.Result.Ask, OwnText.check(it, ends), it) }
        assertEquals(OwnText.Result.Mistake("friend which"), OwnText.check("I have a friend which sings.", ends))
        assertEquals(OwnText.Result.Mistake("speaks good"), OwnText.check("Tom is nice. He speaks good!", ends))
        assertEquals(OwnText.Result.Mistake("we enough"), OwnText.check("We enough.", ends))
        assertEquals(6, OwnText.wordCount("I didn't go -- not at 7!"))
        assertEquals(0, OwnText.wordCount(" ... "))
    }

    private fun assertReported(fragment: String, edit: (CourseUnit) -> CourseUnit) {
        val p = ContentValidator.validate(course.copy(units = listOf(course.units[0], edit(unit))))
        assertTrue(p.any { fragment in it }, "expected '$fragment' in $p")
    }
    private fun question(kind: String, edit: (ReadQuestion) -> ReadQuestion) = { u: CourseUnit ->
        u.copy(
            read = u.read!!.let { r -> r.copy(q = r.q.map { if (it.kind == kind) edit(it) else it }) },
        )
    }

    @Test fun theValidatorKnowsCompleteUnits() {
        assertEquals(emptyList(), ContentValidator.validate(course))
        assertReported("complete units need") { it.copy(culture = null) }
        assertReported("complete units need") { it.copy(gram = it.gram.copy(quiz = it.gram.quiz.take(6))) }
        assertReported("outside 0..2", question(ReadQuestion.PICK) { it.copy(at = 3) })
        assertReported("o must be yes or no", question(ReadQuestion.TRUE_FALSE) { it.copy(o = listOf("maybe")) })
        assertReported("no sentence to find", question(ReadQuestion.FIND) { it.copy(at = 0) })
        assertReported("misses its key words", question(ReadQuestion.WRITE) { it.copy(key = listOf(listOf("dog"))) })
        assertReported("unknown kind", question(ReadQuestion.WRITE) { it.copy(kind = "draw") })
        assertReported("is not in the text") { it.copy(read = it.read!!.copy(words = listOf(NewWord("dog", "pies")))) }
        assertReported("the learner has to write 50") { it.copy(write = it.write!!.copy(min = 50)) }
        assertReported("the model text fails") { it.copy(write = it.write!!.copy(ex = "I is Tom and I like cats.")) }
        assertReported("two different sources") {
            it.copy(culture = it.culture!!.copy(src = listOf("https://one.example/a", "https://one.example/b")))
        }
        assertReported("expected 2") { it.copy(test = it.test!!.copy(q = it.test!!.q.take(1))) }
    }
}
