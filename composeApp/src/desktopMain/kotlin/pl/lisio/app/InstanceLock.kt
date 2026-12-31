package pl.lisio.app

import java.io.File
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.StandardOpenOption

/**
 * Lets one Lisio at a time use the data folder: two would overwrite each other's progress (#172).
 * The system takes the lock back when the process ends, also after a crash; the empty file stays.
 */
class InstanceLock private constructor(private val channel: FileChannel?) : AutoCloseable {
    override fun close() {
        channel?.close()
    }

    companion object {
        /** Null when another Lisio uses [dir]. Where files cannot be locked at all, the app starts without the protection. */
        fun acquire(dir: File): InstanceLock? {
            val channel = try {
                dir.mkdirs()
                FileChannel.open(File(dir, "lisio.lock").toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE)
            } catch (_: IOException) {
                return InstanceLock(null)
            }
            val taken = try {
                channel.tryLock() == null
            } catch (_: OverlappingFileLockException) {
                true
            } catch (_: IOException) {
                false
            }
            if (taken) channel.close()
            return if (taken) null else InstanceLock(channel)
        }
    }
}
