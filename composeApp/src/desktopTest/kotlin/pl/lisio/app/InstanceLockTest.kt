package pl.lisio.app

import pl.lisio.app.ui.ThemeMode
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Only one Lisio may use a data folder (#172). */
class InstanceLockTest : ScreenShots() {
    @Test fun secondOneWaitsForTheFirst() {
        val dir = Files.createTempDirectory("lisio-lock").toFile()
        val other = Files.createTempDirectory("lisio-lock").toFile()
        try {
            val first = assertNotNull(InstanceLock.acquire(dir))
            assertNull(InstanceLock.acquire(dir))
            assertNull(InstanceLock.acquire(dir), "a refused try does not free the folder")
            assertNotNull(InstanceLock.acquire(other), "another folder is free").close()
            first.close()
            assertNotNull(InstanceLock.acquire(dir)).close()
            assertEquals(listOf("lisio.lock"), dir.list()!!.toList())
        } finally { dir.deleteRecursively(); other.deleteRecursively() }
    }

    @Test fun folderThatCannotBeLockedDoesNotStopTheApp() {
        val file = Files.createTempFile("lisio-lock", "").toFile()
        try { assertNotNull(InstanceLock.acquire(file)).close() } finally { file.delete() }
    }

    @Test fun messageFitsItsWindow() {
        shot("already-open", width = 440, height = 300) { AlreadyOpenScreen {} }
        shot("already-open-font", ThemeMode.DARK, width = 440, height = 300, font = 1.3f) { AlreadyOpenScreen {} }
    }
}
