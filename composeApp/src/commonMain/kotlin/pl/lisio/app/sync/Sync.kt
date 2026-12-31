package pl.lisio.app.sync

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.lisio.app.account.AuthException
import pl.lisio.app.account.AuthProblem
import pl.lisio.app.account.AuthRepository
import pl.lisio.app.data.AppState
import pl.lisio.app.data.StateMerge
import pl.lisio.app.data.StateMigrations
import pl.lisio.app.data.Store
import pl.lisio.app.platform.PlatformServices

/** What the learner is told about the copy on the account. [OTHER_ACCOUNT] waits for an answer, see [Sync.useProgress]. */
enum class SyncStatus { WAITING, WORKING, DONE, OFFLINE, UPDATE_APP, OTHER_ACCOUNT, FAILED }

/**
 * Keeps the progress of this device and the copy on the account the same (#213).
 *
 * The device is always right for the learner: learning never waits for the network. A round reads the copy, joins it with the
 * progress ([StateMerge]) and writes back what the copy did not know. When another device writes in between, the round starts again.
 */
class Sync(
    private val store: Store,
    private val platform: PlatformServices,
    private val auth: AuthRepository,
    private val server: SyncRepository,
    private val scope: CoroutineScope,
    /** True during a lesson: the progress under it must not be exchanged. */
    var busy: () -> Boolean = { false },
) {
    var status by mutableStateOf(SyncStatus.WAITING)
        private set

    private var job: Job? = null
    private var again = false

    // What this run of the app knows about the copy. Not saved: a restored or repaired progress may be older than the copy.
    private var seen: String? = null
    private var known: Map<String, String> = emptyMap()

    /** The account the progress on this device belongs to; it stays after signing out. */
    private var owner: String?
        get() = platform.secrets.getString(OWNER)
        set(value) {
            if (value == null) platform.secrets.remove(OWNER) else platform.secrets.putString(OWNER, value)
        }

    /** Starts a round. During a round one more follows, but only when the progress was already exchanged and may have changed since. */
    fun request() {
        if (auth.account == null || store.needsUpdate) return
        if (job?.isActive == true) {
            again = true
            return
        }
        job = scope.launch {
            do {
                again = false
                round()
            } while (again)
        }
    }

    /**
     * The answer when the progress on this device belongs to another account. [join] = it is added to the account that is
     * signed in now, otherwise it is removed from the device and the learner goes on with the progress of the account.
     */
    fun useProgress(join: Boolean) {
        if (status != SyncStatus.OTHER_ACCOUNT) return
        if (!join) store.replace(withoutProgress(store.state))
        owner = null
        request()
    }

    /** After "start again": signed in, it counts on every device of the account; signed out, the account keeps its progress. */
    fun startedAgain() {
        if (auth.account == null) owner = null else request()
    }

    /** Removes the copy before the account is deleted. The progress on the device stays and belongs to nobody. */
    suspend fun erase() {
        again = false
        job?.cancelAndJoin()
        status = SyncStatus.WAITING
        server.erase()
        owner = null
        forget()
    }

    private suspend fun round() {
        status = SyncStatus.WORKING
        status = try {
            exchange()
        } catch (e: CancellationException) {
            throw e
        } catch (e: AuthException) {
            if (e.problem == AuthProblem.NO_CONNECTION) SyncStatus.OFFLINE else SyncStatus.FAILED
        } catch (_: Exception) {
            SyncStatus.FAILED // whatever is wrong with the copy, learning goes on
        }
    }

    private suspend fun exchange(): SyncStatus {
        val account = auth.account?.id ?: return SyncStatus.WAITING
        if (owner != account) forget()
        repeat(TRIES) {
            if (owner != null && owner != account) return SyncStatus.OTHER_ACCOUNT
            val head = server.head()
            // the copy is gone: deleted together with the account on another device? Then this fails and signs out
            if (head.revision == null && owner == account) auth.token(fresh = true)
            val copy = if (head.revision == null || head.revision == seen) null else server.load()
            if (copy != null && copy.schema > StateMigrations.CURRENT) return SyncStatus.UPDATE_APP
            val theirs = copy?.let { withContext(Dispatchers.Default) { read(it) } }

            // no waiting from here until the progress is exchanged, so no answer of the learner can get lost
            if (busy()) return SyncStatus.WAITING
            if (auth.account?.id != account) return SyncStatus.WAITING
            again = false
            if (theirs != null) {
                val mine = if (owner == account) store.state else joining(store.state, theirs)
                store.replace(StateMerge.merge(mine, theirs, copy.now, (copy.now + platform.tzOffsetMillis()) / Store.DAY_MS))
                seen = copy.revision
                known = copy.parts
            } else if (head.revision == null) {
                forget()
            }
            owner = account

            val parts = SyncFormat.split(store.state)
            val changed = parts.filter { (name, text) -> known[name] != text }
            val removed = known.keys - parts.keys
            if (changed.isEmpty() && removed.isEmpty()) return SyncStatus.DONE
            val revision = server.save(seen, StateMigrations.CURRENT, parts.keys, changed, removed)
            if (revision != null) {
                seen = revision
                known = parts
                return SyncStatus.DONE
            }
            forget() // another device was faster
        }
        return SyncStatus.FAILED
    }

    private fun read(copy: RemoteCopy): AppState = try {
        SyncFormat.join(copy.parts)
    } catch (e: Exception) {
        throw SyncException("unreadable: ${e.message}", e)
    }

    private fun forget() {
        seen = null
        known = emptyMap()
    }

    companion object {
        const val OWNER = "progress-owner"
        private const val TRIES = 5

        /**
         * [mine] when it meets the copy of an account for the first time. "Start again" counts only on devices of one account,
         * so earlier ones on this device neither remove the progress of the account nor are removed by it.
         * Whoever has not learned here yet gets the settings of the account, not those of the first start.
         */
        fun joining(mine: AppState, theirs: AppState): AppState = mine.copy(
            resets = theirs.resets,
            onboarded = mine.onboarded && (mine.xp > 0 || mine.done.isNotEmpty() || mine.mem.isNotEmpty()),
        )

        /** The device as it is, with nothing learned. */
        fun withoutProgress(st: AppState) = AppState(
            course = st.course, onboarded = st.onboarded, courseChosen = st.courseChosen,
            goal = st.goal, newPerDay = st.newPerDay, hearts = st.hearts, unlockAll = st.unlockAll,
            audio = st.audio, sound = st.sound, speak = st.speak, useMic = st.useMic, theme = st.theme, language = st.language,
            reminder = st.reminder, reminderHour = st.reminderHour, device = st.device,
        )
    }
}
