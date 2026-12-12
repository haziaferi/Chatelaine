package com.hazia.chatelaine.data

import com.hazia.chatelaine.core.sync.HybridClock
import com.hazia.chatelaine.data.blob.MemoryBlobStore
import com.hazia.chatelaine.data.blob.sha256Hex
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.bytesInput
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Taking a picture in: its file stored under its hash, its record in the same call (R41, R56). */
class PhotosTest {

    private val dir: File = Files.createTempDirectory("chatelaine-intake").toFile().also { it.deleteOnExit() }
    private val db = openChatelaineDatabase(File(dir, DATABASE_NAME)).database
    private var now = 1_000L
    private val writes = LocalWrites(db, HybridClock("device-a", { now++ }))
    private val inventory = Inventory(db, writes)
    private val store = MemoryBlobStore()
    private val photos = Photos(db, inventory, store)
    private val jpeg = ByteArray(5000) { (it * 7).toByte() }

    @AfterTest
    fun close() = db.close()

    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }

    private fun source(bytes: ByteArray) = ByteSource { bytesInput(bytes) }

    /** R56: the file is named by the SHA-256 of its bytes, and the photo's record names it. */
    @Test
    fun addStoresTheBlobUnderItsHash() = run {
        val lamp = inventory.addItem("lamp")
        val id = photos.add(lamp, null, source(jpeg))
        val hash = sha256Hex(jpeg)
        assertTrue(store.read(hash)!!.contentEquals(jpeg))
        assertEquals(listOf(PhotoRef(id, hash, photos.of(lamp).single().takenAt, present = true)), photos.of(lamp))
    }

    @Test
    fun sameBytesTwiceAreOneBlob() = run {
        val lamp = inventory.addItem("lamp")
        val shelf = inventory.addPlace("shelf")
        photos.add(lamp, null, source(jpeg))
        photos.add(null, shelf, source(jpeg))
        assertEquals(listOf(sha256Hex(jpeg)), store.list())
        assertEquals(photos.of(lamp).single().hash, photos.of(shelf).single().hash)
    }

    /** The record came with a sync, the file not yet: the photo is listed, not present. */
    @Test
    fun photoNotYetSyncedIsNotPresent() = run {
        val lamp = inventory.addItem("lamp")
        inventory.addPhoto(lamp, null, "b".repeat(64))
        assertFalse(photos.of(lamp).single().present)
    }

    /** A source whose bytes change between its two reads stores nothing and makes no record. */
    @Test
    fun aPictureThatChangesWhileReadIsRefused() = run {
        val lamp = inventory.addItem("lamp")
        var reads = 0
        val shifting = ByteSource { bytesInput(if (reads++ == 0) jpeg else jpeg + 1) }
        assertFailsWith<IllegalStateException> { photos.add(lamp, null, shifting) }
        assertTrue(store.list().isEmpty())
        assertTrue(photos.of(lamp).isEmpty())
    }

    /** A photo with no owner, or with two, is refused before its file is written. */
    @Test
    fun aPhotoWithoutOneOwnerWritesNoFile() = run {
        val lamp = inventory.addItem("lamp")
        val shelf = inventory.addPlace("shelf")
        assertFailsWith<IllegalArgumentException> { photos.add(null, null, source(jpeg)) }
        assertFailsWith<IllegalArgumentException> { photos.add(lamp, shelf, source(jpeg)) }
        assertTrue(store.list().isEmpty())
    }

    /** The file stays when its photo goes: another record may name it, and the sweep collects it later (R56). */
    @Test
    fun removeLeavesTheBlobForTheSweep() = run {
        val lamp = inventory.addItem("lamp")
        val id = photos.add(lamp, null, source(jpeg))
        val region = inventory.addRegion(id, 0.1, 0.1, 0.2, 0.2, lamp)
        photos.remove(id)
        assertTrue(photos.of(lamp).isEmpty())
        assertEquals(listOf(sha256Hex(jpeg)), store.list())
        assertTrue(db.photoDao().photoHashes().isEmpty())
        assertTrue(region in db.syncDao().purges().map { it.id }, "its regions go with it")
    }

    /** R31: a new photo clears the flag; removing the last photo lowers it too, as nothing is left to be outdated. */
    @Test
    fun newPhotoClearsOutdated() = run {
        val lamp = inventory.addItem("lamp")
        val first = photos.add(lamp, null, source(jpeg))
        inventory.setPhotoOutdated(lamp, true)
        val second = photos.add(lamp, null, source(jpeg + 2))
        assertFalse(inventory.getItem(lamp)!!.photoOutdated)

        inventory.setPhotoOutdated(lamp, true)
        photos.remove(first)
        assertTrue(inventory.getItem(lamp)!!.photoOutdated, "a photo is left, so the answer stands")
        photos.remove(second)
        assertFalse(inventory.getItem(lamp)!!.photoOutdated)
    }

    /** The pages show a photo from its stored file; one not here yet reads as null (the "On its way" tile). */
    @Test
    fun aStoredPhotoIsReadBackAndAMissingOneIsNull() = run {
        val shelf = inventory.addPlace("shelf")
        photos.add(null, shelf, source(jpeg))
        val ref = photos.of(shelf).single()
        assertTrue(photos.read(ref.hash)!!.contentEquals(jpeg))
        assertEquals(null, photos.read("0".repeat(64)))
    }
}
