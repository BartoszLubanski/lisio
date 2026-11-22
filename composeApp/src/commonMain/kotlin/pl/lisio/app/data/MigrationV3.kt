package pl.lisio.app.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Migration 2→3: per-course progress (ADR-0012). The global `level` and `placementDone` move into
 * `courses["en"]`, and `course` is set to English, the only course before version 3.
 */
internal object MigrationV3 {
    fun migrate(state: JsonObject): JsonObject {
        val english = buildMap {
            state["level"]?.let { put("level", it) }
            state["placementDone"]?.let { put("placementDone", it) }
        }
        val out = state.toMutableMap()
        out.remove("level")
        out.remove("placementDone")
        out["course"] = JsonPrimitive("en")
        out["courses"] = JsonObject(mapOf("en" to JsonObject(english)))
        return JsonObject(out)
    }
}
