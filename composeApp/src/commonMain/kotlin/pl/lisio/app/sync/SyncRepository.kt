package pl.lisio.app.sync

/**
 * The copy of the progress on the server, one per account (ADR-0011). Every function works on the account that is signed in,
 * and throws [pl.lisio.app.account.AuthException] or [SyncException].
 */
interface SyncRepository {
    /** The state of the copy without its content: enough to see whether another device has written since. */
    suspend fun head(): RemoteHead

    /** The whole copy as it was at one moment; null = nothing is saved. */
    suspend fun load(): RemoteCopy?

    /**
     * Writes [changed] and removes [removed], all or nothing, and only if the copy is still at [expected] (null = there is none).
     * [parts] are the names of everything that is saved afterwards. Returns the new revision, or null when another device was faster.
     */
    suspend fun save(expected: String?, schema: Int, parts: Set<String>, changed: Map<String, String>, removed: Set<String>): String?

    /** Removes the copy for good. */
    suspend fun erase()
}

/** [revision] changes with every write; null = nothing is saved. [now] is the clock of the server (ms). */
class RemoteHead(val revision: String?, val now: Long)

/** [schema] is the version of the saved state format, [parts] the content, see [SyncFormat]. */
class RemoteCopy(val revision: String, val schema: Int, val parts: Map<String, String>, val now: Long)

/** The server answered, but not with what was asked for. [detail] is for the log and not for the learner. */
class SyncException(val detail: String, cause: Throwable? = null) : Exception(detail, cause)
