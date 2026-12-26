package pl.lisio.app.model

/** A level of a course and the bundled content file it is loaded from. [visible] = false hides a level that is still being written. */
data class LevelFile(val level: String, val file: String, val visible: Boolean = true)

/**
 * A course: one target language (ADR-0012) explained in one language (ADR-0015).
 * [language] is the code of the target language, [id] the code of the course and the prefix of its content IDs (`en.w.mother`), see [courseId].
 * [from] is the language of translations, grammar cards and story questions, and of the whole app while the course is chosen (ADR-0016).
 * [visible] = false hides a course that is still being written.
 * [betaUnits] = the course is offered before its first level is complete: how many units it has so far. Finishing them is not finishing a level.
 */
data class CourseInfo(
    val language: String, val flag: String, val levels: List<LevelFile>, val visible: Boolean = true, val from: String = "pl", val betaUnits: Int? = null,
) {
    val beta: Boolean get() = betaUnits != null

    val id: String get() = courseId(language, from)
    fun file(level: String): String? = levels.firstOrNull { it.level == level }?.file

    /** Levels the learner can choose, from the easiest; [hidden] = also those still being written (debug builds). */
    fun ready(hidden: Boolean): List<LevelFile> = levels.filter { it.visible || hidden }
}

/** All courses bundled with the app. Content files: `files/<course>-<level>.json`. */
object CourseCatalog {
    val all: List<CourseInfo> = listOf(
        CourseInfo("en", "GB", listOf(LevelFile("A1", "files/en-a1.json"), LevelFile("A2", "files/en-a2.json"))),
        CourseInfo("es", "ES", listOf(LevelFile("A1", "files/es-a1.json"))),
        CourseInfo("pl", "PL", listOf(LevelFile("A1", "files/pl-en-a1.json")), from = "en", betaUnits = 3), // a pilot (#232)
    )

    val default: CourseInfo get() = all.first()
    val visible: List<CourseInfo> get() = all.filter { it.visible }

    fun find(id: String): CourseInfo? = all.firstOrNull { it.id == id }
}

/** Courses for somebody who learns in [language] (ADR-0016). */
fun List<CourseInfo>.explainedIn(language: String): List<CourseInfo> = filter { it.from == language }
