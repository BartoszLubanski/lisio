package pl.lisio.app

import pl.lisio.app.model.Course
import pl.lisio.app.model.CourseUnit
import pl.lisio.app.model.GramCard
import pl.lisio.app.model.Grammar
import pl.lisio.app.model.Mistake
import pl.lisio.app.model.Story
import pl.lisio.app.model.Word

/** A course with ten made-up words in every unit, for tests that need no more. */
internal fun wordCourse(units: Int) = Course(
    level = "A1",
    units = List(units) { ui ->
        CourseUnit(
            id = "en.u0${ui + 1}.unit$ui",
            title = "Unit $ui",
            desc = "",
            cover = "greetings",
            words = List(10) { i -> Word("word$ui$i", "słowo$ui$i", id = "en.w.word$ui$i", img = "pic$i") },
            sent = emptyList(),
            gram = Grammar("Topic $ui", listOf(GramCard("h", "body")), Mistake("bad", "good", "why"), "fun", emptyList()),
            story = Story("S", emptyList(), emptyList(), emptyList()),
        )
    },
)
