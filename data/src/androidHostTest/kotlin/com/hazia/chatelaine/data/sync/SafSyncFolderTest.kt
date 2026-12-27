package com.hazia.chatelaine.data.sync

import com.hazia.chatelaine.core.sync.HybridClock
import com.hazia.chatelaine.data.Inventory
import com.hazia.chatelaine.data.LocalWrites
import com.hazia.chatelaine.data.backup.Backup
import com.hazia.chatelaine.data.backup.ZipBackup
import com.hazia.chatelaine.data.blob.BlobSync
import com.hazia.chatelaine.data.blob.DirectoryBlobStore
import com.hazia.chatelaine.data.blob.sha256Hex
import com.hazia.chatelaine.data.openChatelaineDatabase
import com.hazia.chatelaine.data.syncedTables
import android.content.pm.ProviderInfo
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The sync folder through the Storage Access Framework, on a tree of a documents provider over a plain directory. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SafSyncFolderTest {

    @get:Rule val tmp = TemporaryFolder()

    private lateinit var dir: File
    private lateinit var tree: Uri

    @Before fun setUp() {
        dir = tmp.newFolder("tree-1")
        StubDocumentsProvider.base = tmp.root
        val info = ProviderInfo().apply {
            authority = StubDocumentsProvider.AUTHORITY
            exported = true
            grantUriPermissions = true
        }
        Robolectric.buildContentProvider(StubDocumentsProvider::class.java).create(info)
        tree = DocumentsContract.buildTreeDocumentUri(StubDocumentsProvider.AUTHORITY, "tree-1")
    }

    @After fun tearDown() {
        StubDocumentsProvider.onCall = {}
        StubDocumentsProvider.twins = emptyMap()
    }

    private fun folder() = SafSyncFolder(RuntimeEnvironment.getApplication(), tree)

    private val path = "devices/A/log-000000.jsonl"
    private val old = "one\n".toByteArray()
    private val new = "one\ntwo\n".toByteArray()

    private fun onDisk(sub: String) = File(dir, sub).list()?.sorted().orEmpty()

    @Test
    fun replaceIsAtomicThroughATempName() {
        val folder = folder()
        val seen = mutableListOf<Pair<String, Boolean>>() // each call, and whether the final name existed when it began
        StubDocumentsProvider.onCall = { call -> seen += call to File(dir, path).exists() }

        folder.replace(path, new)

        val rename = seen.indexOfFirst { it.first.startsWith("rename ") }
        assertTrue(rename > 0, "the file arrives by a rename: $seen")
        assertTrue(seen.take(rename + 1).none { it.second }, "no file under the final name before the rename: $seen")
        assertTrue(seen.any { it.first.contains(".tmp-log-000000.jsonl") }, "the bytes go to a temporary name first: $seen")
        assertEquals(listOf("log-000000.jsonl"), onDisk("devices/A"), "no temporary file is left")
        assertContentEquals(new, folder.read(path))

        // Replacing an existing file lands whole and leaves nothing behind.
        folder.replace(path, old)
        assertContentEquals(old, folder.read(path))
        assertEquals(old.size.toLong(), folder.size(path))
        assertEquals(listOf("log-000000.jsonl"), onDisk("devices/A"))
    }

    /** A temporary file is listed, as a directory lists it, so the code that clears leftovers sees it; never read as its name. */
    @Test
    fun listShowsTempFilesAndReadLeavesThemOut() {
        val folder = folder()
        folder.replace(path, old)
        File(dir, "devices/A/.tmp-log-000001.jsonl").writeBytes(new) // a write a crash cut short

        assertEquals(listOf(".tmp-log-000001.jsonl", "log-000000.jsonl"), folder.list("devices/A").sorted())
        assertEquals(listOf("A"), folder.list("devices"))
        assertEquals(emptyList(), folder.list("devices/B"))
        assertNull(folder.read("devices/A/log-000001.jsonl"))
        assertNull(folder.size("devices/B/log-000000.jsonl"))

        folder.delete(path)
        folder.delete("devices/A/log-000001.jsonl")
        assertNull(folder.read(path))
        assertEquals(emptyList(), onDisk("devices/A"))
    }

    /** A backup cut short on the phone leaves its temporary file; the next backup clears it (R60). */
    @Test
    fun leftoverBackupTempFilesAreClearedOnTheNextWrite() {
        val open = openChatelaineDatabase(RuntimeEnvironment.getApplication())
        try {
            val backup = Backup(open.database, DirectoryBlobStore(tmp.newFolder("photos").toPath()), HybridClock("A", { 0 }), ZipBackup, { 0 })
            File(dir, ".tmp-chatelaine-backup-1999-01-01.zip").writeBytes(new)

            val name = runBlocking { backup.write(folder(), 0) }

            assertEquals(listOfNotNull(name), onDisk(""))
        } finally {
            open.database.close()
        }
    }

    /** A segment write a crash cut short leaves its temporary file in the device's own directory; the next export clears it. */
    @Test
    fun leftoverSegmentTempFilesAreClearedOnTheNextExport() {
        val open = openChatelaineDatabase(RuntimeEnvironment.getApplication())
        try {
            val db = open.database
            val clock = HybridClock("A", { 0 })
            runBlocking { Inventory(db, LocalWrites(db, clock)).addItem("kettle") }
            File(dir, "devices/A").mkdirs()
            File(dir, "devices/A/.tmp-log-000007.jsonl").writeBytes(new)

            runBlocking { FolderSync(db, folder(), "A", clock, db.syncedTables(), wallMillis = { 0 }).export() }

            assertEquals(listOf("log-000000.jsonl"), onDisk("devices/A"))
        } finally {
            open.database.close()
        }
    }

    private class Crash : Error("invented crash")

    @Test
    fun aCrashInsideAnOverwriteLeavesThePreviousCompleteContent() {
        folder().replace(path, old)
        var renames = 0
        // The second rename (the temporary file onto the name) never runs: the process stops after the first.
        StubDocumentsProvider.onCall = { call -> if (call.startsWith("rename ") && ++renames == 2) throw Crash() }

        val failure = runCatching { folder().replace(path, new) }.exceptionOrNull()
        assertTrue(generateSequence(failure) { it.cause }.any { it is Crash }, "the invented crash happened: $failure")
        StubDocumentsProvider.onCall = {}
        assertFalse(File(dir, path).exists(), "the crash left no file under the name")

        val reopened = folder()
        assertContentEquals(old, reopened.read(path), "the last complete content is back")
        // The temporary file of the write cut short is listed, for the exporter to clear; it is never read as the name.
        assertEquals(listOf(".tmp-log-000000.jsonl", "log-000000.jsonl"), reopened.list("devices/A").sorted())
        assertEquals(old.size.toLong(), reopened.size(path))

        reopened.replace(path, new)
        assertContentEquals(new, reopened.read(path))
        assertEquals(listOf("log-000000.jsonl"), onDisk("devices/A"), "no temporary file is left")
    }

    @Test
    fun listAndSizeAlsoBringBackThePreviousContent() {
        folder().replace(path, old)
        File(dir, path).renameTo(File(dir, "devices/A/.tmp-old-log-000000.jsonl")) // as a crash between the two renames leaves it

        assertEquals(listOf("log-000000.jsonl"), folder().list("devices/A"))
        assertContentEquals(old, folder().read(path))

        File(dir, "devices/A/.tmp-old-log-000000.jsonl").let { File(dir, path).renameTo(it) }
        assertEquals(old.size.toLong(), folder().size(path))

        // A previous copy left beside a name that stands again is dropped.
        File(dir, "devices/A/.tmp-old-log-000000.jsonl").writeBytes(new)
        assertContentEquals(old, folder().read(path))
        assertEquals(listOf("log-000000.jsonl"), onDisk("devices/A"))
    }

    /** Of two documents of one name (a cloud drive's folder can hold them), the lengths listed are of the one that is read. */
    @Test
    fun sizesAreOfTheDocumentThatIsRead() {
        folder().replace(path, new)
        File(tmp.root, "older").writeBytes(old)
        StubDocumentsProvider.twins = mapOf("tree-1/devices/A" to ("log-000000.jsonl" to "older"))
        assertContentEquals(new, folder().read(path))
        assertEquals(mapOf<String, Long?>("log-000000.jsonl" to new.size.toLong()), folder().sizes("devices/A"))
    }

    /** Each listing of [block]'s provider calls, by the directory listed. */
    private fun listings(block: () -> Unit): Map<String, Int> {
        val calls = mutableListOf<String>()
        StubDocumentsProvider.onCall = { calls += it }
        block()
        StubDocumentsProvider.onCall = {}
        return calls.filter { it.startsWith("children ") }.groupingBy { it.removePrefix("children ") }.eachCount()
    }

    /** R56: a round with nothing new costs one listing of the photo folder, however many photos it holds. */
    @Test
    fun aRoundListsThePhotoFolderOnce() {
        val open = openChatelaineDatabase(RuntimeEnvironment.getApplication())
        try {
            val db = open.database
            val inventory = Inventory(db, LocalWrites(db, HybridClock("A", { 0 })))
            val store = DirectoryBlobStore(tmp.newFolder("photos").toPath())
            runBlocking {
                val item = inventory.addItem("buttons")
                repeat(100) { n ->
                    val bytes = "photo $n".toByteArray()
                    store.write(sha256Hex(bytes), bytes)
                    inventory.addPhoto(item, null, sha256Hex(bytes))
                }
            }
            runBlocking { BlobSync(db, folder(), store) { 0 }.exchange() }
            assertEquals(100, onDisk("blobs").size)

            val listed = listings { runBlocking { BlobSync(db, folder(), store) { 0 }.exchange() } }

            assertEquals(mapOf("tree-1" to 1, "tree-1/blobs" to 1), listed)
        } finally {
            open.database.close()
        }
    }

    /** R51: a round that finds a peer's files unchanged costs one listing of that peer's directory, however many files. */
    @Test
    fun aRoundListsEachPeersFilesOnce() {
        val open = openChatelaineDatabase(RuntimeEnvironment.getApplication())
        try {
            val db = open.database
            repeat(20) { n -> folder().replace("devices/B/log-${"$n".padStart(6, '0')}.jsonl", "not a record $n\n".toByteArray()) }
            val sync = FolderSync(db, folder(), "A", HybridClock("A", { 0 }), db.syncedTables(), wallMillis = { 0 })
            assertEquals(20, runBlocking { sync.import() }.skipped)

            val listed = listings { assertEquals(0, runBlocking { sync.import() }.skipped, "nothing is read again") }

            assertEquals(1, listed["tree-1/devices/B"], "listings of the peer's directory")
        } finally {
            open.database.close()
        }
    }
}
