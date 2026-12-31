package pl.lisio.app.data

/** Where the progress is kept. Every platform brings its own one. */
interface KeyValueStore {
    fun getString(key: String): String?

    /** False when the value was not saved and the old one is still there. Some systems write later and always answer true, see [flush]. */
    fun putString(key: String, value: String): Boolean

    fun remove(key: String)

    /** Waits until everything is really on the disk; false when it is not. */
    fun flush(): Boolean = true
}
