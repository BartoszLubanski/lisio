package pl.lisio.app.model

import kotlinx.serialization.Serializable

/**
 * A level that is planned but not written yet (ADR-0018): the app shows what it will teach, nobody can learn it.
 * [language] and [from] as in [CourseInfo]. [ready] = how many of its first units a course already has.
 */
data class PlannedLevel(val language: String, val level: String, val from: String = "pl", val ready: Int = 0) {
    /** Code of the course it will belong to, see [courseId]. */
    val course: String get() = courseId(language, from)

    val file: String get() = "files/plan-$course-${level.lowercase()}.json"

    companion object {
        /** Every level has as many units as the finished ones. */
        const val UNITS = 48
    }
}

/** The topics of a [PlannedLevel], written in the language of the course. */
@Serializable
data class CoursePlan(val sections: List<Section>) {
    @Serializable
    data class Section(val title: String, val units: List<Topic>)

    /** [topic] = what the unit teaches, [cover] = one of [ArtKeys.COVERS]. */
    @Serializable
    data class Topic(val title: String, val topic: String, val cover: String)
}
