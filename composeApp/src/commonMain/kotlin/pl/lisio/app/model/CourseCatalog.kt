package pl.lisio.app.model

/** A level of a course and the bundled content file it is loaded from. [visible] = false hides a level that is still being written. */
data class LevelFile(val level: String, val file: String, val visible: Boolean = true)

/**
 * A course: one target language (ADR-0012) explained in one language (ADR-0015).
 * [language] is the code of the target language, [id] the code of the course and the prefix of its content IDs (`en.w.mother`), see [courseId].
 * [from] is the language of translations, grammar cards and story questions. It has nothing to do with the language of the interface.
 * [visible] = false hides a course whose first level is not complete yet.
 */
data class CourseInfo(val language: String, val flag: String, val levels: List<LevelFile>, val visible: Boolean = true, val from: String = "pl") {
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
        CourseInfo("pl", "PL", listOf(LevelFile("A1", "files/pl-en-a1.json")), visible = false, from = "en"), // a pilot of three units (#232)
    )

    val default: CourseInfo get() = all.first()
    val visible: List<CourseInfo> get() = all.filter { it.visible }

    fun find(id: String): CourseInfo? = all.firstOrNull { it.id == id }
}

/** Courses explained in [language] first, the rest after them; both groups keep their order. */
fun List<CourseInfo>.explainedFirst(language: String): List<CourseInfo> = sortedBy { it.from != language }
