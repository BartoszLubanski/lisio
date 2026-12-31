package pl.lisio.app.logic

import pl.lisio.app.model.CourseUnit
import pl.lisio.app.model.Grammar

/**
 * Steps of a unit in the order of the path. Every unit has the [LESSONS] from 0 to 5; a unit in its complete form (#290) also has
 * grammar in practice, a text to read, a text to write and a test. The numbers are saved with the progress ("en.u22.my-day#7"),
 * so they never change and say nothing about the order.
 *
 * Only the six lessons open the next unit: what was added later must not close a road somebody has already walked.
 */
object UnitSteps {
    const val LESSONS = 6
    const val REVIEW = 4
    const val STORY = 5
    const val PRACTICE = 6
    const val READING = 7
    const val WRITING = 8
    const val TEST = 9

    /** With more questions than this the grammar lesson takes the first [FIRST_QUESTIONS] and the rest is for the practice. */
    private const val MANY_QUESTIONS = 8
    private const val FIRST_QUESTIONS = 6

    fun of(unit: CourseUnit): List<Int> = buildList {
        addAll(0 until REVIEW)
        if (hasPractice(unit.gram)) add(PRACTICE)
        add(REVIEW)
        add(STORY)
        if (unit.read != null) add(READING)
        if (unit.write?.check?.isNotEmpty() == true) add(WRITING)
        if (unit.test != null) add(TEST)
    }

    fun hasPractice(g: Grammar): Boolean = g.quiz.size > MANY_QUESTIONS

    /** How many questions of the unit belong to its lessons. */
    fun lessonQuestions(g: Grammar): Int = if (hasPractice(g)) FIRST_QUESTIONS else g.quiz.size
}
