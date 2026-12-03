package com.hazia.chatelaine.ui.settings

import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.UNOPENABLE_SUFFIX
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.app.backupIfDue
import com.hazia.chatelaine.data.sync.DirectorySyncFolder
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.PickedFile
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.testApp
import com.hazia.chatelaine.ui.testDir
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Settings' model (docs/design/settings.md) over a real database, with the pickers answered by [FakeFiles]. */
class SettingsModelTest {

    private val now = 1_800_000_000_000L
    private val kept = "$DATABASE_NAME$UNOPENABLE_SUFFIX"

    private class Fixture(
        val app: LocalAppData,
        val session: AppSession,
        val files: FakeFiles,
        val dir: File,
        val changed: MutableList<String?>,
    ) {
        val model get() = session.settingsScreen
        val settings get() = session.settings

        /** A new folder for this test, by its path. */
        fun folder(name: String): String = File(dir, name).also { it.mkdirs() }.path
    }

    /** A database file that will not open: the app makes a new one, keeps the old, and holds backups (R50). */
    private fun damaged(dir: File) = File(dir, DATABASE_NAME).writeBytes(Random(7).nextBytes(4096))

    private fun withSettings(before: (File) -> Unit = {}, block: suspend Fixture.() -> Unit) = runBlocking {
        val dir = testDir()
        before(dir)
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val files = FakeFiles()
            val changed = java.util.Collections.synchronizedList(mutableListOf<String?>())
            val session = AppSession(app, settings, scope, "en-GB", files = files, onBackupFolderChanged = { changed += it })
            Fixture(app, session, files, dir, changed).block()
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
            app.close()
            dir.deleteRecursively()
        }
    }

    /** A backup of a device holding "Pins", made in its own folder: the zip's bytes. */
    private fun backupOfPins(): ByteArray {
        val dir = testDir()
        val other = testApp(dir)
        try {
            val folder = File(dir, "backups")
            val name = runBlocking {
                other.inventory.addItem("Pins")
                other.backup(DirectorySyncFolder(folder.toPath()), now)
            }
            return File(folder, assertNotNull(name)).readBytes()
        } finally {
            other.close()
            dir.deleteRecursively()
        }
    }

    @Test
    fun pickingTheSyncFolderStoresItAndSyncs() = withSettings {
        app.inventory.addItem("Pins")
        val sync = folder("Chatelaine sync")
        files.nextFolder = sync
        model.pickSyncFolder()
        assertEquals(sync, settings.settings.value.syncFolder)
        model.state.await { it.sync.lastDoneMillis != null }
        assertTrue(File(sync, "devices").isDirectory, "the sync ran into the folder")
        assertEquals("Chatelaine sync", model.state.value.syncFolderName)

        // Nothing picked changes nothing; Stop syncing clears the setting and leaves the folder.
        files.nextFolder = null
        model.pickSyncFolder()
        assertEquals(sync, settings.settings.value.syncFolder)
        model.clearSyncFolder()
        assertNull(settings.settings.value.syncFolder)
        model.state.await { it.syncFolderName == null }
        assertTrue(File(sync, "devices").isDirectory)
    }

    @Test
    fun pickingTheBackupFolderStoresItAndSchedules() = withSettings {
        val backups = folder("Chatelaine backups")
        files.nextFolder = backups
        model.pickBackupFolder()
        assertEquals(backups, settings.settings.value.backupFolder)
        assertEquals(listOf<String?>(backups), changed.toList())
        model.state.await { it.backupFolderName == "Chatelaine backups" }

        model.clearBackupFolder()
        assertNull(settings.settings.value.backupFolder)
        assertEquals(listOf(backups, null), changed.toList())
    }

    /** States: a folder that cannot be opened is said in its section, and the folder stays as it was. */
    @Test
    fun aPickedFolderThatCannotBeOpenedIsSaid() = withSettings {
        val bad = folder("gone")
        files.unreadable += bad
        files.nextFolder = bad
        model.pickSyncFolder()
        assertNull(settings.settings.value.syncFolder)
        model.state.await { it.pickFailed == FolderKind.Sync }
        val good = folder("sync")
        files.nextFolder = good
        model.pickSyncFolder()
        model.state.await { it.pickFailed == null && it.syncFolderName == "sync" }
    }

    @Test
    fun noticeShowsWhileAKeptFileIsThere() {
        withSettings {
            model.refresh()
            assertNull(model.state.value.notice, "no kept file, no note")
        }
        withSettings(before = ::damaged) {
            val state = model.state.await { it.notice != null }
            assertEquals(listOf(kept), state.notice?.keptFiles)
            assertTrue(state.backupsHeld)
        }
    }

    /** Decision 3: with no sync folder the note is "a backup brings them back"; picking one makes it "being read back". */
    @Test
    fun noticeOffersRestoreWithNoSyncFolder() = withSettings(before = ::damaged) {
        assertEquals(NoticeKind.Restore, model.state.await { it.notice != null }.noticeKind)
        files.nextFolder = folder("sync")
        model.pickSyncFolder()
        model.state.await { it.noticeKind == NoticeKind.ReadBack }
    }

    /** R61: the zip's items appear, and backups go on. */
    @Test
    fun restoreFromTheNoticeMergesTheBackup() = withSettings(before = ::damaged) {
        model.state.await { it.backupsHeld }
        files.nextZip = PickedFile("chatelaine-backup-2027-01-15.zip", backupOfPins())
        assertNotNull(model.restoreBackup())
        assertEquals(listOf("Pins"), app.inventory.items().map { it.name })
        val state = model.state.await { it.notice?.backupsHeld == false }
        assertEquals(NoticeKind.Resumed, state.noticeKind)
        assertEquals(ResumedBy.Restore, state.resumedBy)
        assertFalse(state.restoring)
        assertNull(state.restoreFailure)
    }

    /** States: a file that is not a backup leaves the note as it was and says so, naming the file. */
    @Test
    fun aRestoreOfAFileThatIsNotABackupLeavesTheNote() = withSettings(before = ::damaged) {
        model.state.await { it.backupsHeld }
        files.nextZip = PickedFile("notes.zip", "not a zip".encodeToByteArray())
        assertNull(model.restoreBackup())
        val state = model.state.await { it.restoreFailure != null }
        assertEquals(RestoreFailure.NotBackup("notes.zip"), state.restoreFailure)
        assertTrue(state.backupsHeld)
        assertFalse(state.restoring)
    }

    @Test
    fun dismissedNoticeStaysDismissedForThatFile() = withSettings {
        // A kept file beside a database whose backups go on: the note can be hidden.
        File(dir, kept).writeText("x")
        model.refresh()
        model.state.await { it.notice != null }
        assertTrue(model.dismissNotice())
        model.state.await { it.notice == null }
        model.refresh()
        assertNull(model.state.value.notice, "still hidden for that file")

        // A second kept file later shows it again, naming the newest.
        File(dir, "$kept-1800000000000").writeText("y")
        model.refresh()
        val state = model.state.await { it.notice != null }
        assertEquals(listOf(kept, "$kept-1800000000000"), state.notice?.keptFiles)
    }

    /** Decision 5: while backups wait, the note stays. */
    @Test
    fun hideIsRefusedWhileBackupsAreHeld() = withSettings(before = ::damaged) {
        model.state.await { it.backupsHeld }
        assertFalse(model.dismissNotice())
        assertTrue(settings.settings.value.dismissedNotices.isEmpty())
        assertNotNull(model.state.value.notice)
    }

    /** Decision 4: the question first; Start backups ends the hold, keeps the wait for the own log, and says so. */
    @Test
    fun startBackupsClearsTheHoldAndKeepsReadingTheOwnLog() = withSettings(before = ::damaged) {
        model.state.await { it.backupsHeld }
        model.askStartBackups()
        model.state.await { it.askingStartBackups }
        model.cancelStartBackups()
        model.state.await { !it.askingStartBackups }
        assertTrue(app.recovery().backupsHeld, "Keep waiting changes nothing")

        model.askStartBackups()
        model.startBackups()
        val state = model.state.await { it.notice?.backupsHeld == false }
        assertFalse(state.askingStartBackups)
        assertEquals(ResumedBy.StartBackups, state.resumedBy)
        assertTrue(app.recovery().waitingForOwnLog, "earlier changes are still read back")
        assertEquals(setOf(kept), settings.settings.value.backupsStartedFor)
    }

    @Test
    fun languageChoiceIsStoredAndApplied() = withSettings {
        assertEquals(AppLanguage.EN, session.language.value)
        model.setLanguage("it")
        assertEquals("it", settings.settings.value.language)
        session.language.await { it == AppLanguage.IT }
        model.state.await { it.language == "it" }
        model.setLanguage(null)
        session.language.await { it == AppLanguage.EN }
    }

    @Test
    fun unreachableSyncFolderShowsAFailureNotACrash() = withSettings {
        val gone = folder("gone")
        files.unreadable += gone
        settings.update { it.copy(syncFolder = gone) }
        session.sync.syncNow()
        val state = model.state.await { it.sync.failure != null }
        assertEquals("gone", state.syncFolderName)
    }

    /** States: a backup that cannot be written shows `backupFailed`; the last backup's date stays. */
    @Test
    fun aFailingBackupShowsBackupFailed() = withSettings {
        val gone = folder("gone")
        files.unreadable += gone
        settings.update { it.copy(backupFolder = gone, lastBackupMillis = now - 86_400_000L * 2) }
        runCatching { backupIfDue(app, settings, files::folder, now) }
        val state = model.state.await { it.backupFailure }
        assertEquals(now - 86_400_000L * 2, state.lastBackupMillis)
        // A folder picked anew starts without the failure.
        files.nextFolder = folder("backups")
        model.pickBackupFolder()
        model.state.await { !it.backupFailure }
    }
}
