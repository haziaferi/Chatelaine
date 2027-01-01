package com.hazia.chatelaine.data.app

import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.PHOTO
import com.hazia.chatelaine.data.TrashExpired
import com.hazia.chatelaine.data.UNOPENABLE_SUFFIX
import com.hazia.chatelaine.data.backup.restore
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.bytesInput
import com.hazia.chatelaine.data.openChatelaineDatabase
import com.hazia.chatelaine.data.sync.ConflictCopies
import com.hazia.chatelaine.data.sync.DirectorySyncFolder
import com.hazia.chatelaine.data.sync.FolderLayout
import com.hazia.chatelaine.data.sync.SyncFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The app's data composition on one device, across restarts, and two devices through one folder. */
class LocalAppDataTest {

    @get:Rule val tmp = TemporaryFolder()

    private val kept = "$DATABASE_NAME$UNOPENABLE_SUFFIX"
    private val now = 1_800_000_000_000L

    private fun device(dir: File): LocalAppData {
        val file = File(dir, DATABASE_NAME)
        return LocalAppData.open(file, dir, open = { openChatelaineDatabase(file) })
    }

    private fun corrupt(dir: File) = File(dir, DATABASE_NAME).writeBytes(Random(7).nextBytes(4096))

    private fun names(app: LocalAppData) = runBlocking { app.inventory.items() }.map { it.name }.sorted()

    private fun conflictCopies(folder: File) = folder.walk().filter { ConflictCopies.isCopy(it.name) }.map { it.name }.toList()

    @Test
    fun sharedOpensOnePerProcess() {
        val dir = tmp.newFolder("shared")
        val file = File(dir, DATABASE_NAME)
        var opens = 0
        LocalAppData.shared(file, dir) { opens++; openChatelaineDatabase(file) }.use { first ->
            assertSame(first, LocalAppData.shared(file, dir) { opens++; openChatelaineDatabase(file) })
            assertEquals(1, opens)
            val other = File(tmp.newFolder("other"), DATABASE_NAME)
            assertFailsWith<IllegalStateException> { LocalAppData.shared(other, other.parentFile) { openChatelaineDatabase(other) } }
            assertEquals(1, opens)
        }
    }

    /** A closed shared instance is not handed out again: the next call opens the database anew. */
    @Test
    fun aClosedSharedInstanceIsOpenedAgain() {
        val dir = tmp.newFolder("shared")
        val file = File(dir, DATABASE_NAME)
        val first = LocalAppData.shared(file, dir) { openChatelaineDatabase(file) }
        runBlocking { first.inventory.addItem("pins") }
        first.close()

        LocalAppData.shared(file, dir) { openChatelaineDatabase(file) }.use { again ->
            assertNotSame(first, again)
            assertEquals(listOf("pins"), names(again))
        }
    }

    @Test
    fun changesEmitAfterAnItemIsAdded() {
        device(tmp.newFolder("a")).use { app ->
            var seen = 0
            runBlocking {
                withTimeout(10_000) {
                    app.changes(ITEM).take(2).collect {
                        seen++
                        if (seen == 1) app.inventory.addItem("pins")
                    }
                }
            }
            assertEquals(2, seen, "the start emission, then one after the add")
        }
    }

    @Test
    fun recoveryNoticeKeysOnTheKeptFile() {
        val dir = tmp.newFolder("a")
        corrupt(dir)

        device(dir).use { app ->
            val state = runBlocking { app.recovery() }
            assertEquals(listOf(kept), state.keptFiles)
            assertTrue(state.due)
            assertTrue(state.backupsHeld)
        }
        device(dir).use { app ->
            assertEquals(listOf(kept), runBlocking { app.recovery() }.keptFiles, "still listed after a restart")
        }
    }

    /**
     * A kept file beside a healthy database whose own log was read back (no own-log row), such as one left from
     * stage 1: the notice is due on the file alone, and the device keeps its id and its backups, after a reopen too.
     */
    @Test
    fun keptFileShowsEvenWithoutTheMark() {
        val dir = tmp.newFolder("a")
        val folder = DirectorySyncFolder(tmp.newFolder("sync").toPath())
        val id = device(dir).use { app ->
            runBlocking { app.inventory.addItem("pins"); app.sync(folder) }
            app.deviceId
        }
        File(dir, kept).writeBytes(Random(7).nextBytes(4096))

        repeat(2) {
            device(dir).use { app ->
                val state = runBlocking { app.recovery() }
                assertTrue(state.due)
                assertEquals(listOf(kept), state.keptFiles)
                assertFalse(state.backupsHeld)
                assertFalse(state.waitingForOwnLog)
                assertEquals(id, app.deviceId)
            }
        }
    }

    /** A folder that cannot be listed is "unknown" (null), not "no kept file". */
    @Test
    fun keptFilesTellNoneFromUnknown() {
        val dir = tmp.newFolder("listed")
        assertEquals(emptyList(), keptFilesBesideOrNull(File(dir, DATABASE_NAME)))
        File(dir, kept).writeText("x")
        assertEquals(listOf(kept), keptFilesBesideOrNull(File(dir, DATABASE_NAME)))
        assertNull(keptFilesBesideOrNull(File(File(dir, "not-there"), DATABASE_NAME)))
    }

    /** A new database that has not read its own log back, beside a kept file, as a crash before marking leaves it. */
    @Test
    fun keptFileBesideANewDatabaseRenews() {
        val dir = tmp.newFolder("a")
        val id = device(dir).use { it.deviceId }
        File(dir, kept).writeBytes(Random(7).nextBytes(4096))

        device(dir).use { app ->
            assertNotEquals(id, app.deviceId)
            assertTrue(runBlocking { app.recovery() }.backupsHeld)
        }
    }

    /** R61: a restored backup lets backups go on. */
    @Test
    fun restoreLiftsBackupsHeld() {
        val backupsDir = tmp.newFolder("backups")
        val backups = DirectorySyncFolder(backupsDir.toPath())
        val name = device(tmp.newFolder("b")).use { b ->
            runBlocking { b.inventory.addItem("pins"); b.backup(backups, now) }
        }
        val zip = File(backupsDir, assertNotNull(name)).readBytes()
        val dir = tmp.newFolder("a")
        corrupt(dir)

        device(dir).use { a ->
            assertTrue(runBlocking { a.recovery() }.backupsHeld)
            runBlocking { a.restore(zip) }
            assertFalse(runBlocking { a.recovery() }.backupsHeld)
            assertEquals(listOf("pins"), names(a))
        }
    }

    @Test
    fun twoDevicesSyncThroughAFolder() {
        val folder = DirectorySyncFolder(tmp.newFolder("sync").toPath())
        device(tmp.newFolder("a")).use { a ->
            device(tmp.newFolder("b")).use { b ->
                assertNotEquals(a.deviceId, b.deviceId)
                runBlocking {
                    a.inventory.addItem("pins")
                    a.sync(folder)
                    b.sync(folder)
                }
                assertEquals(listOf("pins"), names(b))
            }
        }
    }

    /** An import queues no export the next local write would sync for nothing. */
    @Test
    fun importDoesNotRetrigger() {
        val folder = DirectorySyncFolder(tmp.newFolder("sync").toPath())
        device(tmp.newFolder("a")).use { a ->
            device(tmp.newFolder("b")).use { b ->
                runBlocking {
                    a.inventory.addItem("pins")
                    a.sync(folder)
                    b.sync(folder)
                }
                assertEquals(listOf("pins"), names(b))
                assertEquals(0, runBlocking { b.pendingExport() })
            }
        }
    }

    /** Decision 8: the recovered device takes a new id and reads its old id's log as a peer's. */
    @Test
    fun recoveredDeviceGetsBackItsOldItems() {
        val dir = tmp.newFolder("a")
        val syncDir = tmp.newFolder("sync")
        val folder = DirectorySyncFolder(syncDir.toPath())
        val old = device(dir).use { a ->
            runBlocking { listOf("pins", "thread spool", "tape measure").forEach { a.inventory.addItem(it) }; a.sync(folder) }
            a.deviceId
        }
        corrupt(dir)

        device(dir).use { a ->
            assertNotEquals(old, a.deviceId)
            runBlocking { a.sync(folder) }
            assertEquals(listOf("pins", "tape measure", "thread spool"), names(a))
            assertEquals(emptyList(), conflictCopies(syncDir))
            assertFalse(runBlocking { a.recovery() }.backupsHeld)
        }
    }

    @Test
    fun editBeforeTheOldLogArrivesMakesNoClash() {
        val dir = tmp.newFolder("a")
        val syncDir = tmp.newFolder("sync")
        val folder = DirectorySyncFolder(syncDir.toPath())
        device(tmp.newFolder("b")).use { b ->
            val old = device(dir).use { a ->
                runBlocking { listOf("pins", "thread spool", "tape measure").forEach { a.inventory.addItem(it) }; a.sync(folder) }
                a.deviceId
            }
            runBlocking { b.sync(folder) }
            corrupt(dir)
            val oldDir = File(syncDir, "devices/$old")
            val away = File(tmp.root, "away")
            assertTrue(oldDir.renameTo(away))

            device(dir).use { a ->
                runBlocking { a.inventory.addItem("zip"); a.sync(folder) }
                assertTrue(runBlocking { a.recovery() }.backupsHeld, "the old log is not here yet")

                assertTrue(away.renameTo(oldDir))
                runBlocking {
                    a.sync(folder)
                    b.sync(folder)
                    a.sync(folder)
                }
                val all = listOf("pins", "tape measure", "thread spool", "zip")
                assertEquals(all, names(a))
                assertEquals(all, names(b))
                assertEquals(emptyList(), conflictCopies(syncDir))
            }
        }
    }

    /** Recovered twice before the first old id's log arrived: the wait is for that log, and reading it ends it. */
    @Test
    fun twoRenewalsBeforeTheReadBackWaitForTheFirstOldLog() {
        val dir = tmp.newFolder("a")
        val syncDir = tmp.newFolder("sync")
        val folder = DirectorySyncFolder(syncDir.toPath())
        val old = device(dir).use { a ->
            runBlocking { a.inventory.addItem("pins"); a.sync(folder) }
            a.deviceId
        }
        val oldDir = File(syncDir, "devices/$old")
        val away = File(tmp.root, "away")
        assertTrue(oldDir.renameTo(away))
        corrupt(dir)
        device(dir).use { a -> runBlocking { a.sync(folder) } }
        corrupt(dir)

        device(dir).use { a ->
            runBlocking { a.sync(folder) }
            assertTrue(runBlocking { a.recovery() }.backupsHeld, "still waiting for the first old log")
            assertTrue(away.renameTo(oldDir))
            runBlocking { a.sync(folder) }
            assertEquals(listOf("pins"), names(a))
            assertFalse(runBlocking { a.recovery() }.backupsHeld, "the first old id's log ended the wait")
        }
    }

    /**
     * The old log read back during a run, then the database corrupt again before the next open: the new renewal waits
     * for the id it just replaced, whose log holds what that run did, not for the first one, already read.
     */
    @Test
    fun aReadBackDuringARunOwesNothingOlder() {
        val dir = tmp.newFolder("a")
        val syncDir = tmp.newFolder("sync")
        val folder = DirectorySyncFolder(syncDir.toPath())
        device(dir).use { a -> runBlocking { a.inventory.addItem("pins"); a.sync(folder) } }
        corrupt(dir)
        val second = device(dir).use { a ->
            runBlocking { a.sync(folder) }
            assertFalse(runBlocking { a.recovery() }.backupsHeld, "the first old log was read back in this run")
            a.deviceId
        }
        corrupt(dir)
        val secondDir = File(syncDir, "devices/$second")
        val away = File(tmp.root, "away")
        assertTrue(secondDir.renameTo(away))

        device(dir).use { a ->
            runBlocking { a.sync(folder) }
            assertTrue(runBlocking { a.recovery() }.backupsHeld, "waiting for the log of the id just replaced")
            assertTrue(away.renameTo(secondDir))
            runBlocking { a.sync(folder) }
            assertFalse(runBlocking { a.recovery() }.backupsHeld)
        }
    }

    @Test
    fun backupsStayHeldUntilTheOldLogIsRead() {
        val dir = tmp.newFolder("a")
        val syncDir = tmp.newFolder("sync")
        val folder = DirectorySyncFolder(syncDir.toPath())
        val backups = DirectorySyncFolder(tmp.newFolder("backups").toPath())
        val old = device(dir).use { a ->
            runBlocking { a.inventory.addItem("pins"); a.sync(folder) }
            a.deviceId
        }
        corrupt(dir)
        val oldDir = File(syncDir, "devices/$old")
        val away = File(tmp.root, "away")
        assertTrue(oldDir.renameTo(away))

        val renewed = device(dir).use { a ->
            runBlocking { a.sync(folder) }
            assertNull(runBlocking { a.backup(backups, now) }, "no backup of the near-empty database")
            a.deviceId
        }
        device(dir).use { a ->
            assertEquals(renewed, a.deviceId, "a restart keeps the renewed id")
            assertNull(runBlocking { a.backup(backups, now) }, "nor in the next process")

            assertTrue(away.renameTo(oldDir))
            runBlocking { a.sync(folder) }
            assertNotNull(runBlocking { a.backup(backups, now) }, "backups resume once the old log was read")
        }
    }

    /**
     * settings.md decision 4: Start backups ends the hold without a restore, and only the hold: the database still waits
     * for its old log, which is read back when it arrives.
     */
    @Test
    fun startBackupsEndsTheHoldAndKeepsReadingTheOldLog() {
        val dir = tmp.newFolder("a")
        val syncDir = tmp.newFolder("sync")
        val folder = DirectorySyncFolder(syncDir.toPath())
        val backups = DirectorySyncFolder(tmp.newFolder("backups").toPath())
        val old = device(dir).use { a ->
            runBlocking { a.inventory.addItem("pins"); a.sync(folder) }
            a.deviceId
        }
        corrupt(dir)
        val oldDir = File(syncDir, "devices/$old")
        val away = File(tmp.root, "away")
        assertTrue(oldDir.renameTo(away))

        device(dir).use { a ->
            runBlocking { a.sync(folder) }
            assertNull(runBlocking { a.backup(backups, now) })
            assertTrue(runBlocking { a.startBackups() }, "this call ended the hold")
            assertFalse(runBlocking { a.startBackups() }, "nothing left to end")
            val state = runBlocking { a.recovery() }
            assertFalse(state.backupsHeld)
            assertTrue(state.waitingForOwnLog, "the wait for the old log stays")
            assertNotNull(runBlocking { a.backup(backups, now) }, "backups go on")

            assertTrue(away.renameTo(oldDir))
            runBlocking { a.sync(folder) }
            assertEquals(listOf("pins"), names(a), "the old log is still read back")
            assertFalse(runBlocking { a.recovery() }.waitingForOwnLog)
        }
    }

    /** An export that fails (the own log's last file would not open) still reads the peers' files, then says the failure. */
    @Test
    fun aFailedExportStillImports() {
        val path = tmp.newFolder("sync").toPath()
        val folder = DirectorySyncFolder(path)
        device(tmp.newFolder("a")).use { a ->
            device(tmp.newFolder("b")).use { b ->
                runBlocking {
                    a.inventory.addItem("pins")
                    a.sync(folder)
                    b.inventory.addItem("tape")
                    b.sync(folder)
                    a.inventory.addItem("thread")
                    val own = FolderLayout.dir(a.deviceId) + "/"
                    val hiccup = object : SyncFolder by folder {
                        override fun read(path: String): ByteArray? = if (path.startsWith(own)) null else folder.read(path)
                    }
                    assertFailsWith<IllegalStateException> { a.sync(hiccup) }
                    assertEquals(listOf("pins", "tape", "thread"), names(a), "the peer's item came in all the same")

                    a.sync(folder)
                    b.sync(folder)
                    assertEquals(listOf("pins", "tape", "thread"), names(b), "the line held back went out on the next sync")
                }
            }
        }
    }

    /**
     * R152, R54: an item trashed on both devices and restored on one is not purged by the other, opened for the first
     * time after day 37: it reads the restore from the folder before it deletes anything for good.
     */
    @Test
    fun aRestoreInTheFolderIsReadBeforeTheTrashIsPurged() = runBlocking {
        val day = 86_400_000L
        val folder = DirectorySyncFolder(tmp.newFolder("sync").toPath())
        val (phoneDir, pcDir) = tmp.newFolder("phone") to tmp.newFolder("pc")
        var at = System.currentTimeMillis()
        fun openAt(dir: File) = File(dir, DATABASE_NAME).let { f ->
            LocalAppData.open(f, dir, open = { openChatelaineDatabase(f) }, wallMillis = { at })
        }
        val phone = openAt(phoneDir)
        val pins = phone.inventory.addItem("pins")
        phone.inventory.trashItem(pins)
        phone.sync(folder)
        openAt(pcDir).use { it.sync(folder) }
        at += 5 * day
        phone.inventory.restoreFromTrash(pins)
        phone.sync(folder)

        at += 35 * day
        openAt(pcDir).use { pc ->
            pc.sync(folder)
            assertEquals(listOf("pins"), names(pc))
        }
        phone.sync(folder)
        assertEquals(listOf("pins"), names(phone))
        phone.close()
    }

    /** Two devices on one folder, both at the time [wall]. */
    private inner class TwoDevices(name: String) : AutoCloseable {
        val day = 86_400_000L
        var wall = System.currentTimeMillis()
        val folder = DirectorySyncFolder(tmp.newFolder("sync-$name").toPath())
        val phone = openAt(tmp.newFolder("phone-$name"))
        val pc = openAt(tmp.newFolder("pc-$name"))

        private fun openAt(dir: File) = File(dir, DATABASE_NAME).let { f ->
            LocalAppData.open(f, dir, open = { openChatelaineDatabase(f) }, wallMillis = { wall })
        }

        override fun close() {
            phone.close()
            pc.close()
        }
    }

    /**
     * R152: restored on the phone on day 29, and the PC first syncs on day 31, before that change is in the folder: the
     * item is hidden there, not gone, and comes back on both once the phone has synced.
     */
    @Test
    fun aRestoreOfDay29ReachesADeviceThatSyncsOnDay31() = runBlocking {
        TwoDevices("restored").use { d ->
            val pins = d.phone.inventory.addItem("pins")
            d.phone.inventory.trashItem(pins)
            val trashed = d.phone.inventory.trash().single().trashedAt
            d.phone.sync(d.folder)
            d.pc.sync(d.folder)

            d.wall = trashed + 29 * d.day
            d.phone.inventory.restoreFromTrash(pins)
            d.wall = trashed + 31 * d.day
            d.pc.sync(d.folder)
            assertEquals(emptyList(), names(d.pc))
            assertEquals(0, d.pc.inventory.trashCount(d.wall), "past its days it is not offered")

            d.phone.sync(d.folder)
            d.pc.sync(d.folder)
            assertEquals(listOf("pins"), names(d.phone))
            assertEquals(listOf("pins"), names(d.pc))
        }
    }

    /** R152: with a sync folder an item nobody restored shows nowhere from day 30, and is gone for good from day 37. */
    @Test
    fun anItemNobodyRestoredIsGoneFromDay37() = runBlocking {
        TwoDevices("forgotten").use { d ->
            val pins = d.phone.inventory.addItem("pins")
            d.phone.inventory.addPhoto(pins, null, "a".repeat(64))
            d.phone.inventory.trashItem(pins)
            val trashed = d.phone.inventory.trash().single().trashedAt
            d.phone.sync(d.folder)
            d.pc.sync(d.folder)

            for (at in listOf(30 * d.day, 37 * d.day - 1)) {
                d.wall = trashed + at
                for (one in listOf(d.phone, d.pc)) {
                    one.sync(d.folder)
                    assertEquals(0, one.inventory.trashCount(d.wall))
                    assertTrue(one.inventory.trash().single().isOver(d.wall), "listed nowhere, still kept")
                    assertFailsWith<TrashExpired> { one.inventory.restoreFromTrash(pins) }
                    one.inventory.emptyTrash(emptySet(), d.wall)
                    assertEquals(1, one.photos.of(pins).size, "Empty trash leaves it to the purge")
                }
            }

            d.wall = trashed + 37 * d.day
            for (one in listOf(d.pc, d.phone)) {
                one.sync(d.folder)
                assertEquals(emptyList(), one.inventory.trash())
                assertEquals(emptyList(), one.photos.of(pins))
            }
        }
    }

    /** Every emission of [changes] in, and none more on its way. */
    private suspend fun settled(changes: Channel<Unit>) {
        do {
            val more = withTimeoutOrNull(500) { changes.receive() }
        } while (more != null)
    }

    /** A photo's file that comes after its row, a sync later, is a change too: the page showing it as on its way reads again. */
    @Test
    fun aPhotoFileThatComesLaterIsAChange() = runBlocking {
        val shared = DirectorySyncFolder(tmp.newFolder("sync").toPath())
        val late = LateFiles(shared)
        device(tmp.newFolder("a")).use { a ->
            device(tmp.newFolder("b")).use { b ->
                val item = a.inventory.addItem("pins")
                a.photos.add(item, null, ByteSource { bytesInput(ByteArray(3000) { (it * 7).toByte() }) })
                a.sync(shared)
                b.sync(late)
                assertFalse(b.photos.of(item).single().present)
                val changes = Channel<Unit>(Channel.UNLIMITED)
                val following = launch(Dispatchers.Default) { b.changes(PHOTO).collect { changes.send(it) } }
                settled(changes)

                late.arrived = true
                b.sync(late)
                assertNotNull(withTimeoutOrNull(5_000) { changes.receive() }, "nothing said the file came")
                assertTrue(b.photos.of(item).single().present)
                following.cancel()
            }
        }
    }

    /** So is one a restored backup brings, when its row was here already. */
    @Test
    fun aPhotoFileFromABackupIsAChange() = runBlocking {
        val shared = DirectorySyncFolder(tmp.newFolder("sync").toPath())
        val backupsDir = tmp.newFolder("backups")
        device(tmp.newFolder("a")).use { a ->
            device(tmp.newFolder("b")).use { b ->
                val item = a.inventory.addItem("pins")
                a.photos.add(item, null, ByteSource { bytesInput(ByteArray(3000) { (it * 7).toByte() }) })
                a.sync(shared)
                b.sync(LateFiles(shared))
                assertFalse(b.photos.of(item).single().present)
                val zip = File(backupsDir, assertNotNull(a.backup(DirectorySyncFolder(backupsDir.toPath()), now))).readBytes()
                val changes = Channel<Unit>(Channel.UNLIMITED)
                val following = launch(Dispatchers.Default) { b.changes(PHOTO).collect { changes.send(it) } }
                settled(changes)

                b.restore(zip)
                assertTrue(b.photos.of(item).single().present)
                assertNotNull(withTimeoutOrNull(5_000) { changes.receive() }, "nothing said the file came")
                following.cancel()
            }
        }
    }

    /** So is one that came before another failed in the same sync. */
    @Test
    fun aPhotoFileBeforeAFailedOneIsAChange() = runBlocking {
        val shared = DirectorySyncFolder(tmp.newFolder("sync").toPath())
        val late = LateFiles(shared)
        device(tmp.newFolder("a")).use { a ->
            device(tmp.newFolder("b")).use { b ->
                val item = a.inventory.addItem("pins")
                repeat(2) { n -> a.photos.add(item, null, ByteSource { bytesInput(ByteArray(3000) { (it * 7 + n).toByte() }) }) }
                a.sync(shared)
                b.sync(late)
                val changes = Channel<Unit>(Channel.UNLIMITED)
                val following = launch(Dispatchers.Default) { b.changes(PHOTO).collect { changes.send(it) } }
                settled(changes)

                late.arrived = true
                late.readable = 1
                assertFailsWith<IOException> { b.sync(late) }
                assertNotNull(withTimeoutOrNull(5_000) { changes.receive() }, "nothing said the first file came")
                assertEquals(1, b.photos.of(item).count { it.present })
                following.cancel()
            }
        }
    }

    /** [real], its photo files listed only once they have [arrived], and [readable] of them read before one fails. */
    private class LateFiles(private val real: SyncFolder) : SyncFolder by real {
        @Volatile var arrived = false
        @Volatile var readable = Int.MAX_VALUE
        override fun sizes(dir: String): Map<String, Long?> = if (dir == "blobs" && !arrived) emptyMap() else real.sizes(dir)
        override fun read(path: String): ByteArray? {
            if (path.startsWith("blobs/") && readable-- == 0) throw IOException("a forced failure")
            return real.read(path)
        }
    }

    /** R45, R54: a device started later makes the same preset fields, and never takes back a rename or a hide. */
    @Test
    fun aNewDeviceKeepsTheRenamedPresets() = runBlocking {
        val folder = DirectorySyncFolder(tmp.newFolder("sync").toPath())
        device(tmp.newFolder("phone")).use { phone ->
            val defs = phone.fields.allDefs().associateBy { it.name }
            phone.fields.rename(defs.getValue("expiry date").id, "best before")
            phone.fields.setHidden(defs.getValue("opened on").id, true)
            phone.sync(folder)
            Thread.sleep(5) // the new device's clock is later than the rename
            device(tmp.newFolder("pc")).use { pc ->
                pc.sync(folder)
                phone.sync(folder)
                for (d in listOf(phone, pc)) {
                    val now = d.fields.allDefs()
                    assertEquals(listOf("best before", "months after opening", "opened on"), now.map { it.name })
                    assertEquals(listOf("opened on"), now.filter { it.hidden }.map { it.name })
                }
            }
        }
    }
}
