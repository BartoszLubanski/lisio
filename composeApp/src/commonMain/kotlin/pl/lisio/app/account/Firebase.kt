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
    val database: String = "https://firestore.googleapis.com/v1",
)

/** The project of the app. Tests use a server of their own, never this one. */
val LISIO_FIREBASE = Firebase(projectId = "lisio-ff974", webKey = "AIzaSyB0fz2ThmRirScBLZBAK8Effra9Rz_ZmlU")
