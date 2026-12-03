package com.hazia.chatelaine.data.app

import com.hazia.chatelaine.data.sync.SyncFolder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** Decision 9: on start, 3 s after the last local change while something is to export, and every 5 minutes. */
@OptIn(ExperimentalCoroutinesApi::class)
class SyncRunnerTest {

    private object Folder : SyncFolder {
        override fun list(dir: String) = emptyList<String>()
        override fun size(path: String): Long? = null
        override fun read(path: String): ByteArray? = null
        override fun replace(path: String, bytes: ByteArray) = Unit
        override fun delete(path: String) = Unit
    }

    /** When each sync started, in virtual milliseconds. */
    private val started = mutableListOf<Long>()

    private fun TestScope.runner(
        folder: SyncFolder? = Folder,
        writes: Flow<Unit> = emptyFlow(),
        pending: Int = 1,
        sync: suspend (SyncFolder) -> Int = { started += testScheduler.currentTime; 1 },
    ) = SyncRunner(sync, { folder }, writes, { pending }, backgroundScope, wallMillis = { testScheduler.currentTime })

    @Test
    fun noFolderNoSync() = runTest {
        runner(folder = null).start()
        advanceTimeBy(600_000)
        runCurrent()

        assertEquals(emptyList(), started)
    }

    @Test
    fun syncsAtStart() = runTest {
        val runner = runner()
        runner.start()
        runCurrent()

        assertEquals(listOf(0L), started)
        assertEquals(0L, runner.status.value.lastDoneMillis)
        assertFalse(runner.status.value.running)
    }

    @Test
    fun localWriteSyncsAfterQuietPeriod() = runTest {
        val writes = MutableSharedFlow<Unit>()
        runner(writes = writes).start()
        runCurrent()

        writes.emit(Unit)
        advanceTimeBy(1_000)
        writes.emit(Unit)
        advanceTimeBy(9_000)
        runCurrent()

        assertEquals(listOf(0L, 4_000L), started)
    }

    @Test
    fun nothingPendingNoSync() = runTest {
        val writes = MutableSharedFlow<Unit>()
        runner(writes = writes, pending = 0).start()
        runCurrent()

        writes.emit(Unit)
        advanceTimeBy(10_000)
        runCurrent()

        assertEquals(listOf(0L), started, "only the start sync")
    }

    @Test
    fun syncsEveryFiveMinutes() = runTest {
        runner().start()
        advanceTimeBy(600_000)
        runCurrent()

        assertEquals(listOf(0L, 300_000L, 600_000L), started)
    }

    @Test
    fun failureIsReportedNotThrown() = runTest {
        var calls = 0
        val runner = runner(sync = { if (calls++ == 0) throw IOException("the folder is not there") else 1 })
        runner.start()
        runCurrent()

        assertEquals("the folder is not there", runner.status.value.failure)
        assertFalse(runner.status.value.running)
        assertNull(runner.status.value.lastDoneMillis)

        advanceTimeBy(300_000)
        runCurrent()
        assertEquals(2, calls)
        assertNull(runner.status.value.failure, "the next round cleared it")
        assertEquals(300_000L, runner.status.value.lastDoneMillis)
    }

    /** A cancellation thrown by the sync itself, not by stopping the runner, is a failed round like any other. */
    @Test
    fun aCancellationFromTheSyncIsAFailedRound() = runTest {
        var calls = 0
        val runner = runner(sync = { if (calls++ == 0) throw CancellationException("the folder went away") else 1 })
        runner.start()
        runCurrent()

        assertEquals("the folder went away", runner.status.value.failure)
        advanceTimeBy(300_000)
        runCurrent()
        assertEquals(2, calls, "the runner went on")
        assertNull(runner.status.value.failure)
    }

    /** A failing write flow is subscribed again; the start-up and periodic rounds go on meanwhile. */
    @Test
    fun aLocalWritesErrorEndsNoRounds() = runTest {
        var subscriptions = 0
        val writes = flow {
            if (subscriptions++ == 0) throw IOException("the database closed")
            emit(Unit)
            awaitCancellation()
        }
        runner(writes = writes).start()
        advanceTimeBy(600_000)
        runCurrent()

        assertEquals(2, subscriptions)
        assertEquals(listOf(0L, 6_000L, 300_000L, 600_000L), started, "start, the write seen on the second subscription, every 5 min")
    }

    /** A write flow that fails is shown as a failure, as a failed round is, until a round goes well. */
    @Test
    fun aLocalWritesErrorIsShown() = runTest {
        var subscriptions = 0
        val writes = flow<Unit> {
            if (subscriptions++ == 0) {
                delay(1_000)
                throw IOException("the change feed broke")
            }
            awaitCancellation()
        }
        val runner = runner(writes = writes)
        runner.start()
        advanceTimeBy(2_000)
        runCurrent()

        assertEquals("the change feed broke", runner.status.value.failure)
        advanceTimeBy(300_000)
        runCurrent()
        assertNull(runner.status.value.failure, "the round at 5 min went well")
    }

    @Test
    fun stopStopsTheRunner() = runTest {
        val writes = MutableSharedFlow<Unit>()
        val runner = runner(writes = writes)
        runner.start()
        runCurrent()
        writes.emit(Unit)
        advanceTimeBy(1_000)

        runner.stop()
        runner.syncNow()
        advanceTimeBy(600_000)
        runCurrent()

        assertEquals(listOf(0L), started, "neither the write waiting for quiet nor any later round ran")
    }

    @Test
    fun neverTwoAtOnce() = runTest {
        var running = 0
        var most = 0
        var calls = 0
        val writes = MutableSharedFlow<Unit>()
        val runner = runner(writes = writes, sync = {
            calls++
            running++
            most = maxOf(most, running)
            delay(10_000)
            running--
            1
        })
        runner.start()
        runCurrent()
        runner.syncNow()
        runner.syncNow()
        writes.emit(Unit)
        advanceTimeBy(60_000)
        runCurrent()

        assertEquals(1, most)
        assertEquals(2, calls, "the start, then one round for the two asked for during it and the write")
        assertFalse(runner.status.value.running)
    }

    /** Another folder picked: what the runner said of the last one (its failure, its last good round) goes. */
    @Test
    fun forgetClearsTheLastFoldersStatus() = runTest {
        val runner = runner(sync = { throw IOException("gone") })
        runner.start()
        runCurrent()
        assertEquals("gone", runner.status.value.failure)

        runner.forget()
        assertNull(runner.status.value.failure)
        assertNull(runner.status.value.lastDoneMillis)
    }

    /** A round on the old folder that ends after [SyncRunner.forget] says nothing: neither its failure nor its end. */
    @Test
    fun aRoundOnTheOldFolderReportsNothingAfterForget() = runTest {
        var fail = true
        val runner = runner(sync = {
            delay(10_000)
            if (fail) throw IOException("old folder gone")
            1
        })
        runner.start()
        runCurrent()
        assertEquals(true, runner.status.value.running)
        runner.forget()
        advanceTimeBy(11_000)
        runCurrent()
        assertNull(runner.status.value.failure, "the old folder's failure")
        assertFalse(runner.status.value.running)

        fail = false
        runner.syncNow()
        runCurrent()
        runner.forget()
        advanceTimeBy(11_000)
        runCurrent()
        assertNull(runner.status.value.lastDoneMillis, "the old folder's good round")
    }
}
