package pl.lisio.app

import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import kotlin.test.*

class FileKeyValueStoreTest {
    @Test fun valuesSurviveANewStoreInstance() {
        val dir = Files.createTempDirectory("lisio-store").toFile()
        try {
            FileKeyValueStore(dir).putString("lisio-state-v1", """{"xp":12}""")
            assertEquals("""{"xp":12}""", FileKeyValueStore(dir).getString("lisio-state-v1"))
            assertNull(FileKeyValueStore(dir).getString("missing"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun overwriteLeavesNoTemporaryFile() {
        val dir = Files.createTempDirectory("lisio-store").toFile()
        try {
            val store = FileKeyValueStore(dir)
            store.putString("k", "one")
            store.putString("k", "two")
            assertEquals("two", store.getString("k"))
            assertEquals(listOf("k.json"), dir.list()!!.toList())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun removedKeyLeavesNoFile() {
        val dir = Files.createTempDirectory("lisio-store").toFile()
        try {
            val store = FileKeyValueStore(dir)
            store.putString("k", "one")
            File(dir, "k.json.tmp").writeText("left by a crash")
            store.remove("k")
            store.remove("missing")
            assertNull(store.getString("k"))
            assertEquals(0, dir.list()!!.size)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun failedWriteIsReportedAndTheNextOneWorks() {
        val dir = Files.createTempDirectory("lisio-store").toFile()
        try {
            val store = FileKeyValueStore(dir)
            val inTheWay = File(dir, "k.json/full").apply { mkdirs() }
            assertFalse(store.putString("k", "one"))
            inTheWay.parentFile.deleteRecursively()
            assertTrue(store.putString("k", "two"))
            assertEquals("two", store.getString("k"))
        } finally {
            dir.deleteRecursively()
        }
    }

    /** Only Windows refuses to replace a file that another program reads (antivirus, backup). */
    @Test fun fileHeldByAnotherProgramKeepsItsContent() {
        if (!System.getProperty("os.name").startsWith("Windows")) return
        val dir = Files.createTempDirectory("lisio-store").toFile()
        try {
            val store = FileKeyValueStore(dir)
            assertTrue(store.putString("k", "one"))
            RandomAccessFile(File(dir, "k.json"), "r").use { assertFalse(store.putString("k", "two")) }
            assertEquals("one", store.getString("k"))
            assertTrue(store.putString("k", "three"))
            assertEquals("three", store.getString("k"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun unsafeCharactersInKeysAreReplaced() {
        val dir = Files.createTempDirectory("lisio-store").toFile()
        try {
            FileKeyValueStore(dir).putString("../evil key", "x")
            assertEquals(listOf(".._evil_key.json"), dir.list()!!.toList())
        } finally {
            dir.deleteRecursively()
        }
    }
}
