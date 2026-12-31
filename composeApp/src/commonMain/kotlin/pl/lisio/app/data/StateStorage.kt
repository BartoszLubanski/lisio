package pl.lisio.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import pl.lisio.app.platform.KeyValueStore

/** A migration step: takes the saved state of version n and returns version n + 1. */
typealias Migration = (JsonObject) -> JsonObject

/**
 * Saved state versions and migrations, run on the raw JSON before decoding into [AppState].
 * Rules: see the data chapter of the wiki (05 §4).
 */
object StateMigrations {
    /** Version written by this app. Raise it together with a new step in [steps]. */
    const val CURRENT = 6
    const val FIELD = "schemaVersion"

    /** Step n migrates version n to n + 1. Never change a released step; add a new one. */
    val steps: Map<Int, Migration> = mapOf(
        1 to MigrationV2::migrate,
        2 to MigrationV3::migrate,
        3 to MigrationV4::migrate,
        4 to MigrationV5::migrate,
        5 to MigrationV6::migrate,
    )

    /** A missing field means version 1 (state saved before versioning). */
    fun versionOf(obj: JsonObject): Int = obj[FIELD]?.jsonPrimitive?.intOrNull ?: 1

    fun migrate(obj: JsonObject, steps: Map<Int, Migration> = this.steps, target: Int = CURRENT): JsonObject {
        var current = obj
        var version = versionOf(obj)
        while (version < target) {
            val step = steps[version] ?: error("No migration from version $version")
            current = step(current)
            version++
        }
        return JsonObject(current + (FIELD to JsonPrimitive(target)))
    }
}

/**
 * Why saved progress could not be loaded. [CORRUPTED]: a copy of the raw data is kept, see [StateStorage.unreadableKeys].
 * [NEWER_VERSION]: the record stays as it is and must not be written, so the newer app finds everything after an update.
 */
enum class LoadProblem { CORRUPTED, NEWER_VERSION }

/** [secret] = the API key that an earlier version saved together with the progress. */
class LoadedState(val state: AppState, val problem: LoadProblem? = null, val secret: String? = null)

/** Reads and writes [AppState] in the key-value store. Never silently drops saved progress. */
object StateStorage {
    const val KEY = "lisio-state-v1"
    const val KEY_UNREADABLE = "lisio-state-unreadable"

    /** Places for copies of corrupted progress; an older copy is not overwritten while there is a free place. */
    val unreadableKeys = listOf(KEY_UNREADABLE, "$KEY_UNREADABLE-2", "$KEY_UNREADABLE-3")
    private const val SECRET = "apiKey"
    fun backupKey(fromVersion: Int) = "lisio-state-backup-v$fromVersion"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(state: AppState): String = json.encodeToString(AppState.serializer(), state)

    // the same format in parts for the server, see SyncFormat
    fun toJson(state: AppState): JsonObject = json.encodeToJsonElement(AppState.serializer(), state).jsonObject
    fun parse(text: String): JsonElement = json.parseToJsonElement(text)

    /** Reads a state of this or an earlier version and corrects values out of range. */
    fun fromJson(obj: JsonObject): AppState = StateCheck.repaired(
        json.decodeFromJsonElement(AppState.serializer(), StateMigrations.migrate(obj)),
    )

    /**
     * Loads the state. Before a migration the raw JSON is copied to [backupKey]. If the state cannot be read,
     * a fresh one is returned together with the [LoadProblem], so the app can tell the learner.
     * Values out of range are corrected, see [StateCheck]; the raw JSON is then copied as well.
     * No copy has the API key of earlier versions: it is returned as [LoadedState.secret].
     * [fresh] = the state of a learner who has no saved progress.
     */
    fun load(
        storage: KeyValueStore,
        steps: Map<Int, Migration> = StateMigrations.steps,
        target: Int = StateMigrations.CURRENT,
        fresh: () -> AppState = ::AppState,
    ): LoadedState {
        var raw = storage.getString(KEY) ?: return LoadedState(fresh())
        return try {
            var obj = json.parseToJsonElement(raw).jsonObject
            val from = StateMigrations.versionOf(obj)
            if (from > target) return LoadedState(fresh(), LoadProblem.NEWER_VERSION)
            val secret = (obj[SECRET] as? JsonPrimitive)?.contentOrNull
            if (secret != null) {
                obj = JsonObject(obj - SECRET)
                raw = obj.toString()
            }
            if (from < target) keepBackup(storage, from, target, raw)
            val migrated = StateMigrations.migrate(obj, steps, target)
            val read = json.decodeFromJsonElement(AppState.serializer(), migrated)
            val state = StateCheck.repaired(read)
            if (state != read) keepUnreadable(storage, raw)
            LoadedState(state, secret = secret)
        } catch (_: Exception) {
            keepUnreadable(storage, raw)
            LoadedState(fresh(), LoadProblem.CORRUPTED)
        }
    }

    /** Only the newest backup is kept. */
    private fun keepBackup(storage: KeyValueStore, from: Int, target: Int, raw: String) {
        val kept = storage.putString(backupKey(from), raw)
        if (!kept) return
        for (version in 1 until target) if (version != from) storage.remove(backupKey(version))
    }

    /** Removes every copy of earlier progress. */
    fun removeCopies(storage: KeyValueStore) {
        for (version in 1 until StateMigrations.CURRENT) storage.remove(backupKey(version))
        unreadableKeys.forEach(storage::remove)
    }

    private fun keepUnreadable(storage: KeyValueStore, raw: String) {
        val copies = unreadableKeys.associateWith { storage.getString(it) }
        if (raw !in copies.values) storage.putString(unreadableKeys.firstOrNull { copies[it] == null } ?: unreadableKeys.last(), raw)
    }
}
