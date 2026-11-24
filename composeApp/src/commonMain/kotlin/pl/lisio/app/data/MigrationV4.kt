package pl.lisio.app.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Migration 3→4: onboarding (#81). A saved state means the app was used before, so the first-run
 * onboarding is marked as done; new installs have no saved state and see it.
 */
internal object MigrationV4 {
    fun migrate(state: JsonObject): JsonObject = JsonObject(state + ("onboarded" to JsonPrimitive(true)))
}
