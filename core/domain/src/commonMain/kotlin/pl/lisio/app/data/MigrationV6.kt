package pl.lisio.app.data

import kotlinx.serialization.json.*

/**
 * Migration 5→6: language of the interface (#228, ADR-0015). Until now the app was only in Polish, so whoever has progress keeps it,
 * also on a phone set to another language. New learners get the language of their system.
 */
internal object MigrationV6 {
    fun migrate(state: JsonObject): JsonObject = JsonObject(state + ("language" to JsonPrimitive("pl")))
}
