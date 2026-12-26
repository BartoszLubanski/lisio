package pl.lisio.app

import pl.lisio.app.data.AppState
import pl.lisio.app.data.Mem
import pl.lisio.app.sync.SyncFormat
import kotlin.test.*

class SyncFormatTest {
    /** The published `firestore.rules` accept two letters after `mem-`, also for a course like `pl-en` (#230). */
    @Test fun memoryOfEveryCourseFitsTheAccessRules() {
        val allowed = Regex("(main|log|mem-[a-z][a-z])[.][0-9]{1,2}") // the same as in firestore.rules
        val st = AppState(mem = listOf("en.w.cat", "es.w.gato", "pl-en.w.kot", "pl-en.s.u01.01").associateWith { Mem(b = 2) })
        val parts = SyncFormat.split(st)
        assertEquals(setOf("main.0", "log.0", "mem-en.0", "mem-es.0", "mem-pl.0"), parts.keys)
        assertTrue(parts.keys.all(allowed::matches))
        assertEquals(st.mem, SyncFormat.join(parts).mem)
    }
}
