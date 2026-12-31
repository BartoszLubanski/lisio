package pl.lisio.app.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Migration 1→2: progress keys move from positions to stable content IDs (ADR-0004).
 * - item memory and the answer log: "w|A1|3|7" → "en.w.…", "s|…" → "en.s.…", "g|…" → "en.g.…"
 * - completed lessons: "A1|3|2" → "<unit id>#2"
 * - "write about yourself" texts: "A1|3" → "<unit id>"
 * Keys that do not match a known position are kept unchanged, so no data is dropped.
 */
internal object MigrationV2 {
    fun migrate(state: JsonObject): JsonObject {
        val out = state.toMutableMap()
        (state["mem"] as? JsonObject)?.let { mem -> out["mem"] = JsonObject(mem.mapKeys { itemKey(it.key) }) }
        (state["done"] as? JsonArray)?.let { done ->
            out["done"] = JsonArray(done.map { e -> e.stringOrNull()?.let { JsonPrimitive(lessonKey(it)) } ?: e }.distinct())
        }
        (state["log"] as? JsonArray)?.let { log ->
            out["log"] = JsonArray(
                log.map { e ->
                    val entry = e as? JsonObject
                    val key = entry?.get("k")?.stringOrNull()
                    if (entry == null || key == null) e else JsonObject(entry + ("k" to JsonPrimitive(itemKey(key))))
                },
            )
        }
        (state["writes"] as? JsonObject)?.let { writes -> out["writes"] = JsonObject(writes.mapKeys { unitKey(it.key) }) }
        return JsonObject(out)
    }

    fun itemKey(key: String): String {
        val p = key.split("|")
        if (p.size != 4) return key
        val u = unit(p[1], p[2]) ?: return key
        val i = p[3].toIntOrNull() ?: return key
        val ids = when (p[0]) {
            "w" -> u.words
            "s" -> u.sentences
            "g" -> u.grammar
            else -> return key
        }
        return ids.getOrNull(i) ?: key
    }

    fun lessonKey(key: String): String {
        val p = key.split("|")
        if (p.size != 3) return key
        val u = unit(p[0], p[1]) ?: return key
        val lesson = p[2].toIntOrNull() ?: return key
        return "${u.unit}#$lesson"
    }

    fun unitKey(key: String): String {
        val p = key.split("|")
        if (p.size != 2) return key
        return unit(p[0], p[1])?.unit ?: key
    }

    private fun unit(level: String, index: String): MigrationV2Map.UnitIds? =
        if (level != "A1") null else index.toIntOrNull()?.let { MigrationV2Map.A1.getOrNull(it) }

    private fun kotlinx.serialization.json.JsonElement.stringOrNull(): String? =
        (this as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
}
