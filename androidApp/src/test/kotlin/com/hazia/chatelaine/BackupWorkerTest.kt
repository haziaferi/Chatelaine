package com.hazia.chatelaine

import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.hazia.chatelaine.data.sync.DirectorySyncFolder
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.TimeUnit

/** R60: the daily backup's work, run in the app's process with its data and settings. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupWorkerTest {

    private val context: ChatelaineApplication get() = ApplicationProvider.getApplicationContext()

    @Before
    fun testWorkManager() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context, Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
    }

    @After
    fun systemSeams() {
        BackupWorker.folderOf = BackupWorker.SAF
        BackupWorker.openData = BackupWorker.PROCESS_DATA
        // No backup folder is left for the next test's app to schedule.
        runBlocking { context.settings.update { it.copy(backupFolder = null, backupFailedMillis = null) } }
    }

    private fun runWorker(): ListenableWorker.Result =
        runBlocking { TestListenableWorkerBuilder<BackupWorker>(context).build().doWork() }

    private fun uniqueWork(): List<WorkInfo> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWork(BackupWorker.UNIQUE_NAME).get()

    /** The folder through the seam (a directory instead of a picked tree): one `chatelaine-backup-<date>-<tag>.zip`. */
    @Test
    fun workerWritesToTheStoredFolder() {
        val folder = File(context.filesDir, "backups").apply { mkdirs() }
        BackupWorker.folderOf = { _, ref -> DirectorySyncFolder(File(ref).toPath()) }
        runBlocking {
            context.appData().inventory.addItem("Pins")
            context.settings.update { it.copy(backupFolder = folder.path) }
        }

        assertEquals(ListenableWorker.Result.success(), runWorker())

        val names = folder.list().orEmpty().toList()
        assertEquals(1, names.size)
        assertTrue(names.single(), Regex("""chatelaine-backup-\d{4}-\d{2}-\d{2}-[0-9a-z]{6}\.zip""").matches(names.single()))
        assertNotNull(context.settings.settings.value.lastBackupMillis)
    }

    @Test
    fun pickingABackupFolderSchedulesTheWork() {
        backupFolderChanged(context, "content://backups")
        val work = uniqueWork()
        assertEquals(1, work.size)
        assertTrue(work.single().state.toString(), !work.single().state.isFinished)
    }

    @Test
    fun clearingTheFolderCancelsIt() {
        backupFolderChanged(context, "content://backups")
        // A backup asked for now and not run yet (delayed here, so the test scheduler leaves it waiting).
        WorkManager.getInstance(context).enqueueUniqueWork(
            BackupWorker.NOW_NAME, ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<BackupWorker>().setInitialDelay(1, TimeUnit.HOURS).build(),
        )
        backupFolderChanged(context, null)
        val work = uniqueWork()
        assertTrue(work.isNotEmpty())
        assertTrue(work.all { it.state == WorkInfo.State.CANCELLED })
        val now = WorkManager.getInstance(context).getWorkInfosForUniqueWork(BackupWorker.NOW_NAME).get()
        assertEquals(1, now.size)
        assertEquals(WorkInfo.State.CANCELLED, now.single().state)
    }

    /** The daily and the one-off work back off exponentially from 15 minutes (settings.md decision 14). */
    @Test
    fun theWorkBacksOffExponentiallyFromFifteenMinutes() {
        for (request in listOf(BackupWorker.dailyRequest(), BackupWorker.nowRequest())) {
            assertEquals(androidx.work.BackoffPolicy.EXPONENTIAL, request.workSpec.backoffPolicy)
            assertEquals(15L * 60_000, request.workSpec.backoffDelayDuration)
        }
    }

    /**
     * The manifest removes WorkManager's network-state and foreground-service permissions and its foreground service:
     * no work may need them. A network constraint or a run in the foreground needs them back first.
     */
    @Test
    fun theWorkNeedsNoNetworkAndNoForeground() {
        for (request in listOf(BackupWorker.dailyRequest(), BackupWorker.nowRequest())) {
            assertEquals(androidx.work.NetworkType.NOT_REQUIRED, request.workSpec.constraints.requiredNetworkType)
            assertEquals(false, request.workSpec.expedited)
        }
        val manifest = File("src/main/AndroidManifest.xml").readText()
        for (permission in listOf("ACCESS_NETWORK_STATE", "FOREGROUND_SERVICE")) {
            assertTrue(permission, Regex("""android\.permission\.$permission"\s+tools:node="remove"""").containsMatchIn(manifest))
        }
        assertTrue(Regex("""foreground\.SystemForegroundService"\s+tools:node="remove"""").containsMatchIn(manifest))
    }

    /** Start backups (settings.md decision 4): one backup at once. */
    @Test
    fun startingBackupsRunsOneAtOnce() {
        BackupWorker.runNow(context)
        val work = WorkManager.getInstance(context).getWorkInfosForUniqueWork(BackupWorker.NOW_NAME).get()
        assertEquals(1, work.size)
    }

    /** Fix round 1 (L6): data that will not open in the worker is said in Settings as a failed backup. */
    @Test
    fun dataThatWillNotOpenIsRecordedAsAFailedBackup() {
        BackupWorker.openData = { throw IllegalStateException("the database will not open") }
        runBlocking { context.settings.update { it.copy(backupFolder = "content://backups") } }
        assertEquals(ListenableWorker.Result.retry(), runWorker())
        assertNotNull(context.settings.settings.value.backupFailedMillis)
    }

    /**
     * Round 3 (owner): a failed backup is said at once and tried again 3 times, with growing waits (WorkManager's
     * exponential backoff from 15 minutes); the fourth failure waits for the next daily run.
     */
    @Test
    fun aFailedBackupIsTriedAgainThreeTimes() {
        BackupWorker.folderOf = { _, ref -> throw java.io.IOException("$ref is gone") }
        runBlocking {
            context.appData().inventory.addItem("Pins")
            context.settings.update { it.copy(backupFolder = "content://backups") }
        }
        val results = (0..3).map { attempt ->
            runBlocking { TestListenableWorkerBuilder<BackupWorker>(context).setRunAttemptCount(attempt).build().doWork() }
        }
        assertEquals(List(3) { ListenableWorker.Result.retry() } + ListenableWorker.Result.failure(), results)
        assertNotNull("set on the first failure, kept through the retries", context.settings.settings.value.backupFailedMillis)
        assertNull(context.settings.settings.value.lastBackupMillis)
    }

    @Test
    fun doesNothingWithoutAFolder() {
        assertEquals(ListenableWorker.Result.success(), runWorker())
        assertNull(context.settings.settings.value.lastBackupMillis)
    }
}
