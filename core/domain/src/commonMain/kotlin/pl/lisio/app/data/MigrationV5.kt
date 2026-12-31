package pl.lisio.app.data

import kotlinx.serialization.json.*

/**
 * Migration 4→5: memory per skill (#118, ADR-0013). The item's box and dates stay as they are; the skills are
 * filled from what is known: every item was at least recognised, the last logged answer of a skill tells whether it
 * works, and a box above 2 was only possible with a produced answer.
 */
internal object MigrationV5 {
    /** Exercise codes of version 4 → skill code. */
    private val SKILL = mapOf("type" to "w", "build" to "w", "write" to "w", "gw" to "w", "dict" to "h", "listen" to "h", "speak" to "s")

    fun migrate(state: JsonObject): JsonObject {
        val mem = state["mem"] as? JsonObject ?: return state
        val last = mutableMapOf<String, MutableMap<String, JsonObject>>() // item → skill → latest answer
        (state["log"] as? JsonArray)?.forEach { e ->
            val a = e as? JsonObject ?: return@forEach
            val skill = SKILL[a["x"]?.jsonPrimitive?.contentOrNull] ?: return@forEach
            last.getOrPut(a["k"]?.jsonPrimitive?.contentOrNull ?: return@forEach) { mutableMapOf() }[skill] = a
        }
        return JsonObject(
            state + (
                "mem" to JsonObject(
                    mem.mapValues { (key, value) ->
                        val m = value as? JsonObject ?: return@mapValues value
                        val box = m["b"]?.jsonPrimitive?.intOrNull ?: 0
                        val time = m["last"]?.jsonPrimitive?.longOrNull ?: 0L
                        fun skill(b: Int, at: Long, ok: Boolean) = buildJsonObject {
                            put("b", b)
                            put("last", at)
                            put("ok", ok)
                        }
                        val skills = mutableMapOf("r" to skill(box, time, true))
                        last[key]?.forEach { (s, a) ->
                            val ok = (a["g"]?.jsonPrimitive?.intOrNull ?: 0) > 0
                            skills[s] = skill(if (ok) box else box / 2, a["t"]?.jsonPrimitive?.longOrNull ?: time, ok)
                        }
                        if (skills.size == 1 && box > 2) skills["w"] = skill(box, time, true)
                        JsonObject(m + ("s" to JsonObject(skills)))
                    },
                )
                ),
        )
    }
}
