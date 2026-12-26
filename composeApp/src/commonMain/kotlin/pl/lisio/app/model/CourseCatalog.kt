package pl.lisio.app.model

/** A level of a course and the bundled content file it is loaded from. [visible] = false hides a level that is still being written. */
data class LevelFile(val level: String, val file: String, val visible: Boolean = true)

/**
 * A course: one target language taught to Polish speakers (ADR-0012).
 * [id] is the language code, also used as the content ID prefix (`en.w.mother`).
 * [visible] = false hides a course whose first level is not complete yet.
 */
data class CourseInfo(val id: String, val flag: String, val levels: List<LevelFile>, val visible: Boolean = true) {
    fun file(level: String): String? = levels.firstOrNull { it.level == level }?.file

    /** Levels the learner can choose, from the easiest; [hidden] = also those still being written (debug builds). */
    fun ready(hidden: Boolean): List<LevelFile> = levels.filter { it.visible || hidden }
}

/** All courses bundled with the app. Content files: `files/<lang>-<level>.json`. */
object CourseCatalog {
    val all: List<CourseInfo> = listOf(
        CourseInfo("en", "GB", listOf(LevelFile("A1", "files/en-a1.json"))),
        CourseInfo("es", "ES", listOf(LevelFile("A1", "files/es-a1.json"))),
    )

    val default: CourseInfo get() = all.first()
    val visible: List<CourseInfo> get() = all.filter { it.visible }

    fun find(id: String): CourseInfo? = all.firstOrNull { it.id == id }
}
