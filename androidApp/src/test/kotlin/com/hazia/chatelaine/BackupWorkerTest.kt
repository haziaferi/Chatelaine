package com.hazia.chatelaine

import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ListenableWorker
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
    fun systemFolders() {
        BackupWorker.folderOf = BackupWorker.SAF
    }

    private fun runWorker(): ListenableWorker.Result =
        runBlocking { TestListenableWorkerBuilder<BackupWorker>(context).build().doWork() }

    private fun uniqueWork(): List<WorkInfo> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWork(BackupWorker.UNIQUE_NAME).get()

    /** The folder through the seam (a directory instead of a picked tree): one `chatelaine-backup-<date>.zip`. */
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
        assertTrue(names.single(), Regex("""chatelaine-backup-\d{4}-\d{2}-\d{2}\.zip""").matches(names.single()))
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
        backupFolderChanged(context, null)
        assertTrue(uniqueWork().all { it.state == WorkInfo.State.CANCELLED })
    }

    @Test
    fun doesNothingWithoutAFolder() {
        assertEquals(ListenableWorker.Result.success(), runWorker())
        assertNull(context.settings.settings.value.lastBackupMillis)
    }
}
