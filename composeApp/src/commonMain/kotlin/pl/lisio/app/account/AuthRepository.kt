package pl.lisio.app.account

/** A signed-in learner. [id] never changes, the e-mail address can. */
data class Account(val id: String, val email: String)

/** Why something with the account did not work, as far as the learner can do something about it. */
enum class AuthProblem {
    EMAIL_TAKEN,
    WRONG_LOGIN,
    BAD_EMAIL,
    WEAK_PASSWORD,
    TOO_MANY_ATTEMPTS,
    NO_CONNECTION,
    SIGNED_OUT,
    SWITCHED_OFF,
    UNKNOWN,
}

/** [detail] is the answer of the server, for the log and not for the learner. */
class AuthException(val problem: AuthProblem, val detail: String = "", cause: Throwable? = null) : Exception("$problem $detail", cause)

/**
 * The optional account (ADR-0011). The app works without one, and nothing is sent before the learner uses one of these functions.
 * They throw [AuthException]. No screen knows which service is behind.
 */
interface AuthRepository {
    /** Null = nobody is signed in. Reading it in a composable is enough to follow the changes. */
    val account: Account?

    suspend fun signUp(email: String, password: String)
    suspend fun signIn(email: String, password: String)

    /** Sends a link to set a new password. For privacy it does not say whether the address has an account. */
    suspend fun resetPassword(email: String)

    /** Forgets the login on this device. The progress stays. */
    fun signOut()

    /**
     * Deletes the account for good. The password is asked again, because a phone may lie around unlocked.
     * [before] removes what belongs to the account while it still exists; when it fails, the account stays.
     */
    suspend fun delete(password: String, before: suspend () -> kotlin.Unit = {})

    /**
     * Proof for the server that the request comes from [account]. [fresh] = a new one, which the server gives only
     * to an account that still exists.
     */
    suspend fun token(fresh: Boolean = false): String
}
