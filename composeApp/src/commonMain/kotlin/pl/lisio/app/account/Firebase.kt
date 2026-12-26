package pl.lisio.app.account

/**
 * Address of a Firebase project. These values are public by design: every browser that opens the web version gets them.
 * They only say which project is meant; the access rules of the database protect the data.
 * See https://firebase.google.com/docs/projects/api-keys
 */
class Firebase(
    val projectId: String,
    val webKey: String,
    val accounts: String = "https://identitytoolkit.googleapis.com/v1/accounts",
    val tokens: String = "https://securetoken.googleapis.com/v1/token",
)

/** The project of the app; null until its address is known. */
val LISIO_FIREBASE: Firebase? = null
