package pl.lisio.app.model

/** A level of a course and the bundled content file it is loaded from. [visible] = false hides a level that is still being written. */
data class LevelFile(val level: String, val file: String, val visible: Boolean = true)

/**
 * A course: one target language (ADR-0012) explained in one language (ADR-0015).
 * [language] is the code of the target language, [id] the code of the course and the prefix of its content IDs (`en.w.mother`), see
 * [courseId]. [from] is the language of translations, grammar cards and story questions, and of the whole app while the course is chosen
 * (ADR-0016). [visible] = false hides a course that is still being written.
 * [beta] = nobody who knows the target language has checked the texts yet; the learner is told so before choosing the course.
 * [unitsSoFar] = the course is offered before its first level is complete: how many units it has. Finishing them is not finishing a level.
 */
data class CourseInfo(
    val language: String,
    val levels: List<LevelFile>,
    val visible: Boolean = true,
    val from: String = "pl",
    val beta: Boolean = false,
    val unitsSoFar: Int? = null,
) {
    /** Its levels have all their units, so there are a placement test, an exam and "level completed". */
    val complete: Boolean get() = unitsSoFar == null

    val id: String get() = courseId(language, from)
    fun file(level: String): String? = levels.firstOrNull { it.level == level }?.file

    /** Levels the learner can choose, from the easiest; [hidden] = also those still being written (debug builds). */
    fun ready(hidden: Boolean): List<LevelFile> = levels.filter { it.visible || hidden }
}

/** All courses bundled with the app. Content files: `files/<course>-<level>.json`. */
object CourseCatalog {
    val all: List<CourseInfo> = listOf(
        CourseInfo("en", listOf(LevelFile("A1", "files/en-a1.json"), LevelFile("A2", "files/en-a2.json"))),
        CourseInfo("es", listOf(LevelFile("A1", "files/es-a1.json")), beta = true), // paused, English comes first (#288)
        CourseInfo("pl", listOf(LevelFile("A1", "files/pl-en-a1.json")), from = "en", beta = true, unitsSoFar = 3), // a pilot (#232)
    )

    /** Levels that are not written yet, in the order of the list (ADR-0018). A finished one moves to [all] and its plan is deleted. */
    val planned: List<PlannedLevel> = listOf(
        PlannedLevel("en", "B1"),
        PlannedLevel("de", "A1"),
        PlannedLevel("fr", "A1"),
        PlannedLevel("pl", "A1", from = "en", ready = 3),
        PlannedLevel("es", "A1", from = "en"),
        PlannedLevel("de", "A1", from = "en"),
        PlannedLevel("fr", "A1", from = "en"),
    )

    val default: CourseInfo get() = all.first()
    val visible: List<CourseInfo> get() = all.filter { it.visible }

    fun find(id: String): CourseInfo? = all.firstOrNull { it.id == id }
}

/** Courses for somebody who learns in [language] (ADR-0016). */
fun List<CourseInfo>.explainedIn(language: String): List<CourseInfo> = filter { it.from == language }
