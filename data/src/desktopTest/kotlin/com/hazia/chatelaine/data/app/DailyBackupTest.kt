package com.hazia.chatelaine.data.app

import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.openChatelaineDatabase
import com.hazia.chatelaine.data.sync.DirectorySyncFolder
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import org.junit.After
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** R60: the daily backup at start, from the settings, once a day however long the device was off. */
class DailyBackupTest {

    @get:Rule val tmp = TemporaryFolder()

    private val hour = 60L * 60 * 1000
    private val now = 1_800_000_000_000L

    /** When the date of [now] began, where the test runs. */
    private val midnight = TimeZone.currentSystemDefault().let { zone ->
        Instant.fromEpochMilliseconds(now).toLocalDateTime(zone).date.atStartOfDayIn(zone).toEpochMilliseconds()
    }
    private val dir by lazy { tmp.newFolder("device") }
    private val backups by lazy { tmp.newFolder("backups") }
    private val settings by lazy { FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json")) }
    private val folderOf = { path: String -> DirectorySyncFolder(File(path).toPath()) }
    private var opened: LocalAppData? = null

    private fun app(): LocalAppData {
        val file = File(dir, DATABASE_NAME)
        return LocalAppData.open(file, dir, open = { openChatelaineDatabase(file) }).also { opened = it }
    }

    @After
    fun close() {
        opened?.close()
    }

    private fun backupFolder(last: Long?) = runBlocking { settings.update { it.copy(backupFolder = backups.path, lastBackupMillis = last) } }

    private fun backupIfDue(app: LocalAppData) = runBlocking { backupIfDue(app, settings, folderOf, now) }

    private fun written() = backups.list()!!.toList()

    @Test
    fun noBackupFolderNothingWritten() {
        assertNull(backupIfDue(app()))
        assertEquals(emptyList(), written())
        assertNull(settings.settings.value.lastBackupMillis)
    }

    @Test
    fun notDueNothingWritten() {
        backupFolder(last = midnight)

        assertNull(backupIfDue(app()))
        assertEquals(emptyList(), written())
        assertEquals(midnight, settings.settings.value.lastBackupMillis)
    }

    @Test
    fun dueWritesAndRecordsTime() {
        backupFolder(last = null)

        val name = assertNotNull(backupIfDue(app()))

        assertEquals(listOf(name), written())
        assertEquals(now, settings.settings.value.lastBackupMillis)
    }

    /** A PC that was off for three days makes one backup at start, not three. */
    @Test
    fun dailyBackupAfterThreeDaysIsOne() {
        backupFolder(last = now - 72 * hour)
        val app = app()

        assertNotNull(backupIfDue(app))
        assertNull(backupIfDue(app))
        assertEquals(1, written().size)
    }

    @Test
    fun heldBackupDoesNotRecordTime() {
        File(dir, DATABASE_NAME).writeBytes(Random(7).nextBytes(4096))
        backupFolder(last = now - 48 * hour)
        val app = app()
        assertTrue(runBlocking { app.recovery() }.backupsHeld)

        assertNull(backupIfDue(app))
        assertEquals(emptyList(), written())
        assertEquals(now - 48 * hour, settings.settings.value.lastBackupMillis)
    }

    /**
     * settings.md States: a backup that cannot be written (the folder gone) is recorded as failed, the last backup's
     * date kept, and the error passed on; the next backup made clears the failure.
     */
    @Test
    fun aFailedBackupIsRecordedUntilOneIsMade() {
        backupFolder(last = now - 48 * hour)
        val app = app()
        val gone = { _: String -> DirectorySyncFolder(File(tmp.root, "gone/not-a-dir").also { it.parentFile.writeText("x") }.toPath()) }

        runCatching { runBlocking { backupIfDue(app, settings, gone, now) } }.also { assertTrue(it.isFailure) }
        assertEquals(now, settings.settings.value.backupFailedMillis)
        assertEquals(now - 48 * hour, settings.settings.value.lastBackupMillis)

        assertNotNull(runBlocking { backupIfDue(app, settings, folderOf, now + hour, force = true) })
        assertNull(settings.settings.value.backupFailedMillis)
        assertEquals(now + hour, settings.settings.value.lastBackupMillis)
    }

    /**
     * R60: the backup carries this install's tag, made once and kept with the settings (outside the database), so it is
     * the same after a restart and after the database is made anew.
     */
    @Test
    fun theBackupTagIsMadeOnceAndKept() {
        backupFolder(last = null)
        val name = assertNotNull(backupIfDue(app()))
        val tag = assertNotNull(settings.settings.value.backupTag)
        assertTrue(Regex("[0-9a-z]{6}").matches(tag), tag)
        assertTrue(name.endsWith("-$tag.zip"), name)
        opened?.close()
        opened = null

        // A restart (a new store over the same file), with the database made anew after damage.
        File(dir, DATABASE_NAME).writeBytes(Random(7).nextBytes(4096))
        assertEquals(tag, FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json")).settings.value.backupTag)
    }

    /** A recorded failure makes the backup due, even with a good one under a day old. */
    @Test
    fun aRecordedFailureMakesTheBackupDue() {
        backupFolder(last = now - hour)
        runBlocking { settings.update { it.copy(backupFailedMillis = now - 1) } }
        assertNotNull(backupIfDue(app()))
        assertNull(settings.settings.value.backupFailedMillis)
    }

    /** A stored tag of another shape is replaced by a new one, saved, and used. */
    @Test
    fun aMisshapenTagIsReplaced() {
        backupFolder(last = null)
        runBlocking { settings.update { it.copy(backupTag = "Not A Tag") } }
        val name = assertNotNull(backupIfDue(app()))
        val tag = assertNotNull(settings.settings.value.backupTag)
        assertTrue(Regex("[0-9a-z]{6}").matches(tag), tag)
        assertTrue(name.endsWith("-$tag.zip"), name)
    }

    /** A backup made while another folder was picked is not credited to the new folder, which still gets its own. */
    @Test
    fun aBackupAfterAFolderChangeIsNotCreditedToTheNewFolder() {
        backupFolder(last = now - 48 * hour)
        val app = app()
        val other = tmp.newFolder("other").path
        val changing = { path: String ->
            runBlocking { settings.update { it.copy(backupFolder = other) } }
            folderOf(path)
        }

        assertNotNull(runBlocking { backupIfDue(app, settings, changing, now) })
        assertEquals(now - 48 * hour, settings.settings.value.lastBackupMillis)
        assertEquals(other, settings.settings.value.backupFolder)
    }

    /** R60, once a day: the date counts, so an app opened a little earlier than the day before makes that day's backup. */
    @Test
    fun aNewDayIsDueBefore24Hours() {
        backupFolder(last = midnight - hour / 2)

        assertNotNull(backupIfDue(app()))
        assertEquals(now, settings.settings.value.lastBackupMillis)
    }
}
