package com.hazia.chatelaine.ui.settings

import com.hazia.chatelaine.data.io.bytesSource
import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.UNOPENABLE_SUFFIX
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.app.backupIfDue
import com.hazia.chatelaine.data.openChatelaineDatabase
import com.hazia.chatelaine.data.sync.DirectorySyncFolder
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.PickedFile
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.testApp
import com.hazia.chatelaine.ui.testDir
import com.hazia.chatelaine.data.app.Settings
import com.hazia.chatelaine.data.app.SettingsStore
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.IOException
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
        val started: java.util.concurrent.atomic.AtomicInteger,
        val uncaught: MutableList<Throwable>,
        val store: BreakableStore,
    ) {
        val model get() = session.settingsScreen
        val settings get() = session.settings

        /** A new folder for this test, by its path. */
        fun folder(name: String): String = File(dir, name).also { it.mkdirs() }.path
    }

    /** A database file that will not open: the app makes a new one, keeps the old, and holds backups (R50). */
    private fun damaged(dir: File) = File(dir, DATABASE_NAME).writeBytes(Random(7).nextBytes(4096))

    /** The settings on disk, whose writes fail while [failing] (a full disk). */
    private class BreakableStore(private val real: SettingsStore) : SettingsStore by real {
        @Volatile var failing = false
        override suspend fun update(change: (Settings) -> Settings): Settings =
            if (failing) throw IOException("the disk is full") else real.update(change)
    }

    private fun withSettings(before: (File) -> Unit = {}, block: suspend Fixture.() -> Unit) = runBlocking {
        val dir = testDir()
        before(dir)
        val app = testApp(dir)
        val uncaught = java.util.Collections.synchronizedList(mutableListOf<Throwable>())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e -> uncaught += e })
        try {
            val settings = BreakableStore(FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json")))
            val files = FakeFiles()
            val changed = java.util.Collections.synchronizedList(mutableListOf<String?>())
            val started = java.util.concurrent.atomic.AtomicInteger()
            val session = AppSession(
                app, settings, scope, "en-GB", files = files, onBackupFolderChanged = { changed += it },
                onBackupsStarted = { started.incrementAndGet() },
            )
            Fixture(app, session, files, dir, changed, started, uncaught, settings).block()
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
            assertNull(model.state.await { it.recoveryKnown }.notice, "no kept file, no note")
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
        files.nextZip = PickedFile("chatelaine-backup-2027-01-15.zip", bytesSource(backupOfPins()))
        assertNotNull(model.restoreBackup())
        assertEquals(listOf("Pins"), app.inventory.items().map { it.name })
        val state = model.state.await { it.notice?.backupsHeld == false && !it.restoring }
        assertEquals(NoticeKind.Resumed, state.noticeKind)
        assertEquals(ResumedBy.Restore, state.resumedBy)
        assertFalse(state.restoring)
        assertNull(state.restoreFailure)
    }

    /** States: a file that is not a backup leaves the note as it was and says so, naming the file. */
    @Test
    fun aRestoreOfAFileThatIsNotABackupLeavesTheNote() = withSettings(before = ::damaged) {
        model.state.await { it.backupsHeld }
        files.nextZip = PickedFile("notes.zip", bytesSource("not a zip".encodeToByteArray()))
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
        // A change that makes the state emit again, read with the recovery just read.
        model.setLanguage("it")
        assertNull(model.state.await { it.language == "it" }.notice, "still hidden for that file")

        // A second kept file later shows it again, naming the newest.
        File(dir, "$kept-1800000000000").writeText("y")
        model.refresh()
        val state = model.state.await { it.notice != null }
        assertEquals(listOf(kept, "$kept-1800000000000"), state.notice?.keptFiles)
    }

    /**
     * Fix round 5 (L2): marks for a kept file that is gone go, so a later damage under the same name shows the note
     * again, and is not said to have started backups.
     */
    @Test
    fun marksForAKeptFileThatIsGoneGo() = withSettings(before = ::damaged) {
        model.state.await { it.backupsHeld }
        model.startBackups()
        assertEquals(setOf(kept), settings.settings.value.backupsStartedFor)
        // The model's state catches up with the settings write on its own collector; dismissing before it does
        // finds the notice still holding backups and is refused.
        model.state.await { !it.backupsHeld }
        assertTrue(model.dismissNotice())
        assertEquals(setOf(kept), settings.settings.value.dismissedNotices)

        assertTrue(File(dir, kept).delete())
        model.refresh()
        assertTrue(settings.settings.value.dismissedNotices.isEmpty())
        assertTrue(settings.settings.value.backupsStartedFor.isEmpty())

        // A second damage, kept under the same name.
        File(dir, kept).writeText("damaged again")
        model.refresh()
        val state = model.state.await { it.notice != null }
        assertEquals(ResumedBy.Restore, state.resumedBy, "not carried over from the first damage")
    }

    /** Fix round 6 (N3): a kept-file listing that failed drops no mark: the hidden note stays hidden. */
    @Test
    fun aListingThatFailedDropsNoMark() = runBlocking {
        val dir = testDir()
        val real = testApp(dir)
        File(dir, kept).writeText("x")
        val failing = java.util.concurrent.atomic.AtomicBoolean(false)
        val app = object : com.hazia.chatelaine.data.app.AppData by real {
            override suspend fun recovery() =
                if (failing.get()) real.recovery().copy(keptFiles = emptyList(), keptFilesListed = false) else real.recovery()
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val model = AppSession(app, settings, scope, "en-GB", files = FakeFiles()).settingsScreen
            model.state.await { it.notice != null }
            assertTrue(model.dismissNotice())
            failing.set(true)
            model.refresh()
            assertEquals(setOf(kept), settings.settings.value.dismissedNotices)
            failing.set(false)
            model.refresh()
            model.setLanguage("it")
            assertNull(model.state.await { it.language == "it" }.notice, "still hidden once the listing works again")
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
            real.close()
            dir.deleteRecursively()
        }
    }

    /** Fix round 5 (L1): Start backups after a restore ended the hold under the lock marks nothing. */
    @Test
    fun startBackupsMarksOnlyWhenItEndedTheHold() = runBlocking {
        val dir = testDir()
        damaged(dir)
        val real = testApp(dir)
        val zip = backupOfPins()
        // A restore lands between Start backups' check and its end of the hold.
        val racing = object : com.hazia.chatelaine.data.app.AppData by real {
            override suspend fun startBackups(): Boolean {
                real.restore(bytesSource(zip))
                return real.startBackups()
            }
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val started = java.util.concurrent.atomic.AtomicInteger()
            val session = AppSession(racing, settings, scope, "en-GB", files = FakeFiles(), onBackupsStarted = { started.incrementAndGet() })
            settings.update { it.copy(backupFolder = File(dir, "backups").also { f -> f.mkdirs() }.path) }
            session.settingsScreen.state.await { it.backupsHeld }
            session.settingsScreen.startBackups()
            // The mark written before the hold ended was taken back: the note settles on "restored".
            session.settingsScreen.state.await { it.notice?.backupsHeld == false && it.resumedBy == ResumedBy.Restore }
            assertTrue(settings.settings.value.backupsStartedFor.isEmpty())
            assertEquals(0, started.get(), "no backup asked for: Start backups did not start them")
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
            real.close()
            dir.deleteRecursively()
        }
    }

    /** Fix round 5 (M2): a real backup cut short, under a backup's name, is "couldn't be read", not "not a backup". */
    @Test
    fun aBackupCutShortIsUnreadableNotNotABackup() = withSettings(before = ::damaged) {
        model.state.await { it.backupsHeld }
        val whole = backupOfPins()
        files.nextZip = PickedFile("chatelaine-backup-2027-01-15-k3x9q2.zip", bytesSource(whole.copyOf(whole.size / 2)))
        assertNull(model.restoreBackup())
        assertEquals(RestoreFailure.Unreadable, model.state.await { it.restoreFailure != null && !it.restoring }.restoreFailure)
    }

    /** Fix round 5 (M1): another backup folder starts with no last backup and no failure; the same one keeps its date. */
    @Test
    fun anotherBackupFolderStartsWithNoLastBackup() = withSettings {
        val first = folder("first")
        settings.update { it.copy(backupFolder = first, lastBackupMillis = now, backupFailedMillis = now) }
        files.nextFolder = first
        model.pickBackupFolder()
        assertEquals(now, settings.settings.value.lastBackupMillis, "the same folder keeps its last backup")
        assertNull(settings.settings.value.backupFailedMillis)

        files.nextFolder = folder("second")
        model.pickBackupFolder()
        assertNull(settings.settings.value.lastBackupMillis)
        assertNull(model.state.await { it.backupFolderName == "second" }.lastBackupMillis)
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
        val state = model.state.await { it.resumedBy == ResumedBy.StartBackups }
        assertFalse(state.askingStartBackups)
        assertEquals(false, state.notice?.backupsHeld)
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

    /** The device's language may change while the app runs: only "Same as the device" follows it. */
    @Test
    fun theDevicesLanguageIsFollowed() = withSettings {
        session.deviceLanguageIs("it-IT")
        session.language.await { it == AppLanguage.IT }
        model.state.await { it.deviceLanguage == AppLanguage.IT }
        model.setLanguage("en")
        session.language.await { it == AppLanguage.EN }
        session.deviceLanguageIs("fr-FR")
        model.state.await { it.deviceLanguage == AppLanguage.EN }
        session.deviceLanguageIs("it-IT")
        model.state.await { it.deviceLanguage == AppLanguage.IT }
        assertEquals(AppLanguage.EN, session.language.value)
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

    /**
     * Fix round 1 (M1): settings that cannot be written (a full disk) never crash the app: a pick says so in its
     * section, and every other action ends quietly.
     */
    @Test
    fun settingsThatCannotBeWrittenShowAFailureNotACrash() = withSettings(before = ::damaged) {
        model.state.await { it.backupsHeld }
        store.failing = true
        files.nextFolder = folder("sync")
        model.launch { pickSyncFolder() }.join()
        assertEquals(FolderKind.Sync, model.state.await { it.pickFailed != null }.pickFailed)
        assertNull(settings.settings.value.syncFolder)
        model.launch { setLanguage("it") }.join()
        model.launch { clearBackupFolder() }.join()
        model.launch { startBackups() }.join()
        files.nextFolder = folder("backups")
        model.launch { pickBackupFolder() }.join()
        model.state.await { it.pickFailed == FolderKind.Backup }
        assertEquals(emptyList(), uncaught.toList())
        assertNull(settings.settings.value.language)
    }

    /** M1: a scheduler that throws (WorkManager not ready) leaves the folder picked, with no crash. */
    @Test
    fun aFailingSchedulerIsNotACrash() = runBlocking {
        val dir = testDir()
        val app = testApp(dir)
        val uncaught = java.util.Collections.synchronizedList(mutableListOf<Throwable>())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e -> uncaught += e })
        try {
            val files = FakeFiles()
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val session = AppSession(
                app, settings, scope, "en-GB", files = files,
                onBackupFolderChanged = { throw IllegalStateException("WorkManager is not initialized") },
            )
            files.nextFolder = File(dir, "backups").also { it.mkdirs() }.path
            session.settingsScreen.launch { pickBackupFolder() }.join()
            session.settingsScreen.state.await { it.backupFolderName == "backups" }
            assertEquals(emptyList(), uncaught.toList())
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
            app.close()
            dir.deleteRecursively()
        }
    }

    /** M2: a backup file that cannot be read (locked) says so; the note stays. */
    @Test
    fun aBackupFileThatCannotBeReadSaysSo() = withSettings(before = ::damaged) {
        model.state.await { it.backupsHeld }
        files.zipUnreadable = true
        assertNull(model.restoreBackup())
        val state = model.state.await { it.restoreFailure != null }
        assertEquals(RestoreFailure.Unreadable, state.restoreFailure)
        assertFalse(state.restoring)
        assertTrue(state.backupsHeld)
    }

    /**
     * M3: the kept file deleted while backups wait: the note (without its kept-file sentence), the "new ones wait" line
     * and Search's pointer stay, with Restore and Start backups; Start backups ends them.
     */
    @Test
    fun theHoldShowsWithNoKeptFile() = withSettings(before = ::damaged) {
        model.state.await { it.backupsHeld }
        assertTrue(File(dir, kept).delete())
        model.refresh()
        app.inventory.addItem("Pins") // Search reads again
        val state = model.state.await { it.notice?.keptFiles?.isEmpty() == true }
        assertTrue(state.backupsHeld)
        assertEquals(NoticeKind.Restore, state.noticeKind)
        session.search.state.await { it.backupsWaiting && it.results.isNotEmpty() }

        model.startBackups()
        model.state.await { it.notice == null && !it.backupsHeld }
        session.search.state.await { !it.backupsWaiting }
    }

    /** L3: a restore's failure goes once the hold ends. */
    @Test
    fun aRestoreFailureGoesOnceTheHoldEnds() = withSettings(before = ::damaged) {
        model.state.await { it.backupsHeld }
        files.nextZip = PickedFile("notes.zip", bytesSource("not a zip".encodeToByteArray()))
        model.restoreBackup()
        model.state.await { it.restoreFailure != null }
        model.startBackups()
        model.state.await { it.resumedBy == ResumedBy.StartBackups && it.restoreFailure == null }
    }

    /** L4: Start backups after a restore already ended the hold changes nothing: the note keeps "restored". */
    @Test
    fun startBackupsAfterTheHoldEndedChangesNothing() = withSettings(before = ::damaged) {
        model.state.await { it.backupsHeld }
        files.nextZip = PickedFile("chatelaine-backup-2027-01-15.zip", bytesSource(backupOfPins()))
        assertNotNull(model.restoreBackup())
        model.startBackups()
        assertEquals(ResumedBy.Restore, model.state.await { it.notice?.backupsHeld == false }.resumedBy)
        assertTrue(settings.settings.value.backupsStartedFor.isEmpty())
        assertEquals(0, started.get())
    }

    /** Start backups makes a backup at once when a backup folder is set. */
    @Test
    fun startBackupsBacksUpAtOnce() = withSettings(before = ::damaged) {
        model.state.await { it.backupsHeld }
        settings.update { it.copy(backupFolder = folder("backups")) }
        model.startBackups()
        assertEquals(1, started.get())
    }

    /**
     * Round 3 (owner): the sync folder is refused as the backup folder, and the backup folder as the sync folder, by the
     * same canonical path; each is said in its section, and the folder stays in use by the other one.
     */
    @Test
    fun theSyncAndBackupFoldersAreNeverTheSame() = withSettings {
        val sync = folder("sync")
        files.nextFolder = sync
        model.pickSyncFolder()
        files.nextFolder = File(sync, "../sync").path // the same folder by another spelling
        model.pickBackupFolder()
        val refused = model.state.await { it.pickFailed == FolderKind.Backup }
        assertEquals(com.hazia.chatelaine.ui.FolderClash.Same, refused.pickClash)
        assertNull(settings.settings.value.backupFolder)

        val backups = folder("backups")
        files.nextFolder = backups
        model.pickBackupFolder()
        model.state.await { it.pickFailed == null && it.backupFolderName == "backups" }
        files.nextFolder = backups
        model.pickSyncFolder()
        val again = model.state.await { it.pickFailed == FolderKind.Sync }
        assertEquals(com.hazia.chatelaine.ui.FolderClash.Same, again.pickClash)
        assertEquals(sync, settings.settings.value.syncFolder)
        // The identical reference shares the other section's grant: kept. Another spelling has its own: let go.
        assertEquals(listOf(File(sync, "../sync").path), files.released.toList())
    }

    /**
     * Fix round 4: a folder inside the other section's, or holding it, is refused too, both ways round, and its own
     * grant let go; a sibling whose name only starts the same is not.
     */
    @Test
    fun aFolderInsideTheOtherOrHoldingItIsRefused() = withSettings {
        val sync = folder("sync")
        files.nextFolder = sync
        model.pickSyncFolder()

        val inside = folder("sync/backups")
        files.nextFolder = inside
        model.pickBackupFolder()
        assertEquals(com.hazia.chatelaine.ui.FolderClash.Inside, model.state.await { it.pickFailed == FolderKind.Backup }.pickClash)
        val holding = dir.path
        files.nextFolder = holding
        model.pickBackupFolder()
        model.state.await { it.pickClash == com.hazia.chatelaine.ui.FolderClash.Contains }
        assertNull(settings.settings.value.backupFolder)
        assertEquals(listOf(inside, holding), files.released.toList())

        val sibling = folder("sync2")
        files.nextFolder = sibling
        model.pickBackupFolder()
        model.state.await { it.pickFailed == null && it.backupFolderName == "sync2" }

        // The sync side: inside the backup folder, or holding it.
        files.nextFolder = folder("sync2/inner")
        model.pickSyncFolder()
        assertEquals(com.hazia.chatelaine.ui.FolderClash.Inside, model.state.await { it.pickFailed == FolderKind.Sync }.pickClash)
        files.nextFolder = dir.path
        model.pickSyncFolder()
        model.state.await { it.pickFailed == FolderKind.Sync && it.pickClash == com.hazia.chatelaine.ui.FolderClash.Contains }
        assertEquals(sync, settings.settings.value.syncFolder)
    }

    /** Round 3 (owner): a backup newer than this device's clock gets its own message; the note stays. */
    @Test
    fun aBackupNewerThanTheClockSaysSo() = withSettings(before = ::damaged) {
        model.state.await { it.backupsHeld }
        val otherDir = testDir()
        val db = File(otherDir, DATABASE_NAME)
        val ahead = LocalAppData.open(db, otherDir, open = { openChatelaineDatabase(db) }, wallMillis = {
            System.currentTimeMillis() + 3 * 86_400_000L
        })
        val zip = try {
            val folder = File(otherDir, "backups")
            val name = ahead.inventory.addItem("Pins").let { ahead.backup(DirectorySyncFolder(folder.toPath()), now) }
            File(folder, assertNotNull(name)).readBytes()
        } finally {
            ahead.close()
            otherDir.deleteRecursively()
        }
        files.nextZip = PickedFile("chatelaine-backup-2027-01-15.zip", bytesSource(zip))
        assertNull(model.restoreBackup())
        val state = model.state.await { it.restoreFailure != null }
        assertEquals(RestoreFailure.ClockBehind, state.restoreFailure)
        assertTrue(state.backupsHeld)
    }

    /**
     * Fix round 2: a picked folder not taken (it won't open, or the settings can't be written) is let go of, unless it is
     * the other section's folder.
     */
    @Test
    fun aPickedFolderNotTakenIsLetGo() = withSettings {
        val bad = folder("bad")
        files.unreadable += bad
        files.nextFolder = bad
        model.pickSyncFolder()
        assertEquals(listOf(bad), files.released.toList())

        val backups = folder("backups")
        settings.update { it.copy(backupFolder = backups) }
        val other = folder("other")
        store.failing = true
        files.nextFolder = other
        model.pickSyncFolder()
        files.nextFolder = backups
        model.pickSyncFolder()
        assertEquals(listOf(bad, other), files.released.toList(), "the backup folder is still in use")
    }

    /** L2: another sync folder starts without the last one's status. L5: a folder no longer used is let go of. */
    @Test
    fun changingFoldersForgetsTheOldStatusAndLetsGo() = withSettings {
        val gone = folder("gone")
        files.unreadable += gone
        settings.update { it.copy(syncFolder = gone) }
        session.sync.syncNow()
        model.state.await { it.sync.failure != null && !it.sync.running }

        // The round on the new folder is held before it can end: the old folder's failure is gone meanwhile.
        val gate = java.util.concurrent.CountDownLatch(1)
        files.roundGate = gate
        val a = folder("a")
        files.nextFolder = a
        model.pickSyncFolder()
        assertNull(session.sync.status.value.failure, "the failure was the old folder's")
        assertNull(session.sync.status.value.lastDoneMillis)
        files.roundGate = null
        gate.countDown()
        model.state.await { it.sync.lastDoneMillis != null && it.sync.failure == null }
        assertEquals(listOf(gone), files.released.toList())

        val b = folder("b")
        settings.update { it.copy(backupFolder = a) }
        files.nextFolder = b
        model.pickSyncFolder()
        assertEquals(listOf(gone), files.released.toList(), "a is still the backup folder")
        model.clearSyncFolder()
        model.clearBackupFolder()
        assertEquals(listOf(gone, b, a), files.released.toList())
    }

    /** Decision 16: the row counts what the Trash lists: an item past its 30 days, waiting for the sync, is in neither. */
    @Test
    fun theTrashCountIsWhatTheTrashLists() = withSettings(before = { dir ->
        val file = File(dir, DATABASE_NAME)
        val monthAgo = System.currentTimeMillis() - 31 * 86_400_000L
        LocalAppData.open(file, dir, wallMillis = { monthAgo }, open = { openChatelaineDatabase(file) }).use { app ->
            runBlocking { app.inventory.trashItem(app.inventory.addItem("Old rag")) }
        }
        // A sync folder that is not there: no sync comes to purge the old one.
        val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
        runBlocking { settings.update { it.copy(syncFolder = File(dir, "gone").path) } }
    }) {
        assertEquals(1, app.inventory.trash().size, "still there, waiting for a sync")
        assertEquals(0, model.trashCount.await { it != null })
        app.inventory.trashItem(app.inventory.addItem("Pins"))
        model.trashCount.await { it == 1 }
    }
}
