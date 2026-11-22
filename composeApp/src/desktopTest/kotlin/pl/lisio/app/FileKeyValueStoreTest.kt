package pl.lisio.app

import java.nio.file.Files
import kotlin.test.*

class FileKeyValueStoreTest {
    @Test fun valuesSurviveANewStoreInstance() {
        val dir = Files.createTempDirectory("lisio-store").toFile()
        try {
            FileKeyValueStore(dir).putString("lisio-state-v1", """{"xp":12}""")
            assertEquals("""{"xp":12}""", FileKeyValueStore(dir).getString("lisio-state-v1"))
            assertNull(FileKeyValueStore(dir).getString("missing"))
        } finally { dir.deleteRecursively() }
    }

    @Test fun overwriteLeavesNoTemporaryFile() {
        val dir = Files.createTempDirectory("lisio-store").toFile()
        try {
            val store = FileKeyValueStore(dir)
            store.putString("k", "one")
            store.putString("k", "two")
            assertEquals("two", store.getString("k"))
            assertEquals(listOf("k.json"), dir.list()!!.toList())
        } finally { dir.deleteRecursively() }
    }

    @Test fun unsafeCharactersInKeysAreReplaced() {
        val dir = Files.createTempDirectory("lisio-store").toFile()
        try {
            FileKeyValueStore(dir).putString("../evil key", "x")
            assertEquals(listOf(".._evil_key.json"), dir.list()!!.toList())
        } finally { dir.deleteRecursively() }
    }
}
