package pl.lisio.app

import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.resources.Res
import pl.lisio.app.resources.already_open_close
import pl.lisio.app.resources.already_open_here
import pl.lisio.app.resources.already_open_tab_text
import pl.lisio.app.resources.already_open_text
import pl.lisio.app.ui.AlreadyOpenScreen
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
        } finally {
            dir.deleteRecursively()
            other.deleteRecursively()
        }
    }

    @Test fun folderThatCannotBeLockedDoesNotStopTheApp() {
        val file = Files.createTempFile("lisio-lock", "").toFile()
        try {
            assertNotNull(InstanceLock.acquire(file)).close()
        } finally {
            file.delete()
        }
    }

    @Test fun messageFitsItsWindow() {
        shot("already-open", width = 440, height = 300) {
            AlreadyOpenScreen(stringResource(Res.string.already_open_text), stringResource(Res.string.already_open_close)) {}
        }
        shot("already-open-font", ThemeMode.DARK, width = 440, height = 300, font = 1.3f) {
            AlreadyOpenScreen(stringResource(Res.string.already_open_text), stringResource(Res.string.already_open_close)) {}
        }
    }

    @Test fun messageOfTheBrowserFitsPhonesAndBigMonitors() {
        for (d in listOf(Device.SMALL, Device.S24, Device.BIG_MONITOR)) {
            shot("already-open-tab-${d.w}", width = d.w, height = d.h, font = if (d == Device.BIG_MONITOR) 1f else 1.3f) {
                AlreadyOpenScreen(stringResource(Res.string.already_open_tab_text), stringResource(Res.string.already_open_here)) {}
            }
        }
    }
}
