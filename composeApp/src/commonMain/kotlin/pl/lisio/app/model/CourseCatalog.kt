package pl.lisio.app.model

/** A level of a course and the bundled content file it is loaded from. */
data class LevelFile(val level: String, val file: String)

/**
 * A course: one target language taught to Polish speakers (ADR-0012).
 * [id] is the language code, also used as the content ID prefix (`en.w.mother`).
 * [visible] = false hides a course whose first level is not complete yet.
 */
data class CourseInfo(val id: String, val flag: String, val levels: List<LevelFile>, val visible: Boolean = true) {
    fun file(level: String): String? = levels.firstOrNull { it.level == level }?.file
}

/** All courses bundled with the app. Content files: `files/<lang>-<level>.json`. */
object CourseCatalog {
    val all: List<CourseInfo> = listOf(
        CourseInfo("en", "🇬🇧", listOf(LevelFile("A1", "files/en-a1.json"))),
        // Spanish pilot (units 1–3): hidden in release builds until A1 is complete (#46)
        CourseInfo("es", "🇪🇸", listOf(LevelFile("A1", "files/es-a1.json")), visible = false),
    )

    val default: CourseInfo get() = all.first()
    val visible: List<CourseInfo> get() = all.filter { it.visible }

    fun find(id: String): CourseInfo? = all.firstOrNull { it.id == id }
}
