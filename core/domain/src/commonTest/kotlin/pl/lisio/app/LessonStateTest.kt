package pl.lisio.app

import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.LessonState
import pl.lisio.app.logic.needsListening
import pl.lisio.app.model.Word
import kotlin.random.Random
import kotlin.test.*

/** The rules of a lesson without the app (#245). */
class LessonStateTest {
    private val words = List(8) { Word("word$it", "słowo$it") }
    private val tasks: List<Ex> = words.map { Ex.Type(0, it, dictation = false, key = it.text) }
    private val lesson = LessonState(tasks.take(3))

    @Test
    fun aLessonWithoutMistakesEndsAfterTheLastTask() {
        val end = lesson.right().next().right().next().right().next()
        assertTrue(end.finished)
        assertEquals(3, end.done)
        assertEquals(3, end.firstTry)
        assertEquals(100, end.accuracy)
        assertEquals(LessonState.HEARTS, end.hearts)
    }

    @Test
    fun aFailedTaskComesBackAtTheEndAndCostsAHeart() {
        val s = lesson.wrong().next()
        assertEquals(tasks[1], s.current)
        assertEquals(4, s.hearts)
        assertEquals(0, s.done)
        assertEquals(3, s.total)
        val again = s.right().next().right().next()
        assertEquals(tasks[0], again.current)
        assertFalse(again.finished)
        val end = again.right().next()
        assertTrue(end.finished)
        assertEquals(2, end.firstTry)
        assertEquals(75, end.accuracy) // 3 tasks, 1 mistake
    }

    @Test
    fun aGuessCostsNoHeartButTheTaskComesBack() {
        val s = lesson.wrong(guess = true)
        assertEquals(LessonState.HEARTS, s.hearts)
        assertEquals(tasks[0], s.queue.last())
        assertEquals(1, s.mistakes)
    }

    @Test
    fun aSoftMistakeIsOver() {
        val s = lesson.wrong(soft = true)
        assertEquals(LessonState.HEARTS, s.hearts)
        assertEquals(1, s.done)
        assertEquals(lesson.queue, s.queue)
        assertEquals(1, s.mistakes)
    }

    @Test
    fun theFifthMistakeTakesTheLastHeart() {
        val four = (1..4).fold(lesson) { s, _ -> s.wrong().next() }
        assertFalse(four.outOfHearts)
        val five = four.wrong()
        assertTrue(five.outOfHearts)
        val on = five.withoutHearts()
        assertFalse(on.outOfHearts)
        assertFalse(on.wrong().outOfHearts)
    }

    @Test
    fun withoutHeartsTheTaskStillComesBack() {
        val s = LessonState(tasks.take(3), heartsOn = false).wrong()
        assertEquals(LessonState.HEARTS, s.hearts)
        assertEquals(4, s.queue.size)
    }

    @Test
    fun aCheckAsksEveryTaskOnce() {
        val check = LessonState(tasks.take(3), repeats = false)
        assertFalse(check.heartsOn)
        val end = check.wrong().next().right().next().right().next()
        assertTrue(end.finished)
        assertEquals(3, end.queue.size)
        assertEquals(2, end.firstTry)
    }

    @Test
    fun thePlacementTestGrowsWithEveryQuestion() {
        val first = LessonState(tasks.take(1), repeats = false).right().ask(tasks[1]).next()
        assertFalse(first.finished)
        assertEquals(tasks[1], first.current)
        assertEquals(2, first.total)
        assertTrue(first.wrong().next().finished)
    }

    @Test
    fun rightAnswersInARowAreCounted() {
        assertEquals(2, lesson.right().next().right().combo)
        assertEquals(0, lesson.right().next().wrong().combo)
        assertEquals(1, lesson.right().slip().combo) // a wrong pair does not end the row
        assertEquals(1, lesson.right().next().read().combo) // reading does not count
    }

    @Test
    fun skippingEverythingLeavesNothingOfTheLesson() {
        val s = LessonState(words.take(2).map { Ex.Type(0, it, dictation = true, key = it.text) }).skip { it.needsListening() }
        assertEquals(0, s.total)
    }

    @Test
    fun skippingLaterKeepsWhatIsDone() {
        val s = LessonState(listOf(tasks[0], Ex.Type(0, words[1], dictation = true, key = "d"), tasks[2])).right().next().skip {
            it
                .needsListening()
        }
        assertEquals(2, s.total)
        val last = s.next()
        assertEquals(tasks[2], last.current)
        assertTrue(last.right().next().finished)
    }

    @Test
    fun everyLessonComesToAnEnd() {
        repeat(300) { seed ->
            val rnd = Random(seed)
            val mixed = words.mapIndexed { i, w -> Ex.Type(0, w, dictation = i % 3 == 0, key = w.text) }
            var s = LessonState(mixed.shuffled(rnd), repeats = rnd.nextBoolean())
            var steps = 0
            while (!s.finished && s.total > 0) {
                assertTrue(++steps < 200, "seed $seed goes on for ever")
                // "I can't listen now" is offered only in a listening task
                val quiet = s.current.needsListening() && rnd.nextInt(4) == 0
                s = when {
                    quiet -> s.skip { it.needsListening() }
                    rnd.nextInt(3) == 0 -> s.wrong(soft = rnd.nextInt(4) == 0, guess = rnd.nextBoolean())
                    else -> s.right()
                }.next()
                assertTrue(s.done <= s.total, "seed $seed: ${s.done} of ${s.total}")
                assertTrue(s.index < s.queue.size)
            }
        }
    }
}
