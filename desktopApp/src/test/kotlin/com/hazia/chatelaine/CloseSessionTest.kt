package com.hazia.chatelaine

import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.Inventory
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.openChatelaineDatabase
import com.hazia.chatelaine.ui.AppSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Windows' close sequence ([closeSession]): drafts saved first, then the rounds stopped, each within its limit. */
class CloseSessionTest {

    /** [real], with each use of its inventory waiting at [stuck] while it is set: a write that never returns. */
    private class StuckApp(private val real: AppData) : AppData by real {
        @Volatile var stuck: CountDownLatch? = null
        override val inventory: Inventory
            get() {
                stuck?.await()
                return real.inventory
            }
    }

    private fun withSession(block: suspend (LocalAppData, StuckApp, AppSession, CoroutineScope) -> Unit) = runBlocking {
        val dir = Files.createTempDirectory("chatelaine-close").toFile()
        val db = File(dir, DATABASE_NAME)
        val real = LocalAppData.open(db, dir, open = { openChatelaineDatabase(db) })
        val app = StuckApp(real)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val session = AppSession(app, FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json")), scope, "en-GB")
        try {
            block(real, app, session, scope)
        } finally {
            app.stuck?.countDown()
            real.close()
            dir.deleteRecursively()
        }
    }

    @Test
    fun theDraftsAreSavedAndTheRoundsStop() = withSession { real, _, session, scope ->
        val id = real.inventory.addItem("Pins")
        val page = session.itemPage(id)
        withTimeout(5.seconds) { page.state.first { !it.loading } }
        page.editNotes("In the tin")

        assertTrue(closeSession(session::flush, scope))
        assertEquals("In the tin", real.inventory.getItem(id)?.notes)
    }

    /** M1: a write that never returns cannot keep the window's close (and the folder's lock) past its limits. */
    @Test
    fun aWriteThatNeverReturnsDoesNotHoldTheClose() = withSession { real, app, session, scope ->
        val id = real.inventory.addItem("Pins")
        val page = session.itemPage(id)
        withTimeout(5.seconds) { page.state.first { !it.loading } }
        page.editNotes("In the tin")
        app.stuck = CountDownLatch(1)

        val start = TimeSource.Monotonic.markNow()
        val stopped = closeSession(session::flush, scope)
        val took = start.elapsedNow()

        assertFalse(stopped, "the stuck write cannot have finished")
        assertTrue(took < 4.5.seconds, "the close took $took")
    }

    /** L4: a flush that throws still stops the rounds. */
    @Test
    fun aFlushThatFailsStillStopsTheRounds() = withSession { _, _, _, scope ->
        assertTrue(closeSession({ error("a flush that fails") }, scope))
        assertFalse(scope.coroutineContext[kotlinx.coroutines.Job]!!.isActive)
    }
}
