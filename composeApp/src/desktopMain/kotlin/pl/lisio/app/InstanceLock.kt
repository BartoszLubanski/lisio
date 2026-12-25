package pl.lisio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.resources.Res
import pl.lisio.app.resources.already_open_close
import pl.lisio.app.resources.already_open_text
import pl.lisio.app.resources.already_open_title
import pl.lisio.app.ui.Btn3D
import pl.lisio.app.ui.C
import pl.lisio.app.ui.LisTheme
import pl.lisio.app.ui.PageHeading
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
    override fun close() { channel?.close() }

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

/** The whole window of a second Lisio. */
@Composable
fun AlreadyOpenScreen(onClose: () -> kotlin.Unit) = LisTheme {
    Column(
        Modifier.fillMaxSize().background(C.Ground).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        PageHeading(stringResource(Res.string.already_open_title), stringResource(Res.string.already_open_text))
        Btn3D(stringResource(Res.string.already_open_close), Modifier.fillMaxWidth(), onClick = onClose)
    }
}
