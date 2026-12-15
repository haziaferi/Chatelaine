package com.hazia.chatelaine.data

import com.hazia.chatelaine.core.sync.HybridClock
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PhotoTest {

    private val dir: File = Files.createTempDirectory("chatelaine-photos").toFile().also { it.deleteOnExit() }
    private val open = openChatelaineDatabase(File(dir, DATABASE_NAME))
    private val db = open.database
    private var now = 1_000L
    private val clock = HybridClock("device-a", { now++ })
    private val writes = LocalWrites(db, clock)
    private val inventory = Inventory(db, writes)
    private val fields = Fields(db, writes)
    private val hash = "a".repeat(64)

    @AfterTest
    fun close() = db.close()

    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }

    /** R41: a photo is on an item or on a place, never both and never neither. */
    @Test
    fun photoBelongsToItemOrPlaceNotBoth() = run {
        val item = inventory.addItem("lamp")
        val place = inventory.addPlace("shelf")
        assertFailsWith<IllegalArgumentException> { inventory.addPhoto(item, place, hash) }
        assertFailsWith<IllegalArgumentException> { inventory.addPhoto(null, null, hash) }
        assertFailsWith<IllegalArgumentException> { inventory.addPhoto("no-such-item", null, hash) }
        assertFailsWith<IllegalArgumentException> { inventory.addPhoto(null, "no-such-place", hash) }
        assertTrue(db.photoDao().allPhotos().isEmpty())

        val onItem = inventory.addPhoto(item, null, hash)
        val onPlace = inventory.addPhoto(null, place, hash)
        assertEquals(item, db.photoDao().photo(onItem)?.itemId)
        assertNull(db.photoDao().photo(onItem)?.placeId)
        assertEquals(place, db.photoDao().photo(onPlace)?.placeId)
        assertNull(db.photoDao().photo(onPlace)?.itemId)
        assertEquals(hash, db.photoDao().photo(onItem)?.hash)
    }

    /** R56: a photo points to its content by a 64-digit lower-case hex hash. */
    @Test
    fun hashMustBeSixtyFourHexDigits() = run {
        val item = inventory.addItem("lamp")
        for (bad in listOf("", "a".repeat(63), "a".repeat(65), "A".repeat(64), "g".repeat(64), "a".repeat(63) + "\n")) {
            assertFailsWith<IllegalArgumentException>(bad) { inventory.addPhoto(item, null, bad) }
        }
        assertTrue(inventory.addPhoto(item, null, "0123456789abcdef".repeat(4)).isNotEmpty())
    }

    /** R41: a region on a place photo opens the item it points to. */
    @Test
    fun regionOpensItsItem() = run {
        val place = inventory.addPlace("shelf")
        val item = inventory.addItem("lamp", place)
        val photo = inventory.addPhoto(null, place, hash)
        inventory.addRegion(photo, 0.1, 0.1, 0.2, 0.2, item)

        assertEquals(item, inventory.itemAt(photo, 0.15, 0.15))
        assertEquals(item, inventory.itemAt(photo, 0.1, 0.3))
        assertNull(inventory.itemAt(photo, 0.9, 0.9))
        assertNull(inventory.itemAt(photo, 0.31, 0.15))
        assertNull(inventory.itemAt("no-such-photo", 0.15, 0.15))
    }

    /** camera.md decision 4: the delete question counts a photo's marks; deleting it takes them. */
    @Test
    fun regionCountCountsThePhotosMarks() = run {
        val place = inventory.addPlace("shelf")
        val item = inventory.addItem("lamp", place)
        val photo = inventory.addPhoto(null, place, hash)
        assertEquals(0, inventory.regionCount(photo))
        inventory.addRegion(photo, 0.1, 0.1, 0.2, 0.2, item)
        inventory.addRegion(photo, 0.5, 0.5, 0.2, 0.2, item)
        assertEquals(2, inventory.regionCount(photo))
        inventory.removePhoto(photo)
        assertEquals(0, inventory.regionCount(photo))
    }

    @Test
    fun overlappingRegionsGiveTheSmallest() = run {
        val place = inventory.addPlace("shelf")
        val big = inventory.addItem("box", place)
        val small = inventory.addItem("key", place)
        val photo = inventory.addPhoto(null, place, hash)
        inventory.addRegion(photo, 0.0, 0.0, 0.8, 0.8, big)
        inventory.addRegion(photo, 0.2, 0.2, 0.1, 0.1, small)

        assertEquals(small, inventory.itemAt(photo, 0.25, 0.25))
        assertEquals(big, inventory.itemAt(photo, 0.5, 0.5))
    }

    @Test
    fun regionAreaIsAFractionOfThePhoto() = run {
        val place = inventory.addPlace("shelf")
        val item = inventory.addItem("lamp")
        val photo = inventory.addPhoto(null, place, hash)
        val bad = listOf(
            listOf(-0.1, 0.1, 0.2, 0.2), listOf(0.1, -0.1, 0.2, 0.2),
            listOf(0.1, 0.1, 0.0, 0.2), listOf(0.1, 0.1, 0.2, 0.0), listOf(0.1, 0.1, -0.2, 0.2),
            listOf(0.9, 0.1, 0.2, 0.2), listOf(0.1, 0.9, 0.2, 0.2),
            listOf(Double.NaN, 0.1, 0.2, 0.2), listOf(0.1, 0.1, Double.POSITIVE_INFINITY, 0.2),
        )
        for ((x, y, w, h) in bad) {
            assertFailsWith<IllegalArgumentException>("$x $y $w $h") { inventory.addRegion(photo, x, y, w, h, item) }
        }
        assertFailsWith<IllegalArgumentException> { inventory.addRegion("no-such-photo", 0.1, 0.1, 0.2, 0.2, item) }
        assertFailsWith<IllegalArgumentException> { inventory.addRegion(photo, 0.1, 0.1, 0.2, 0.2, "no-such-item") }
        assertTrue(db.photoRegionDao().allRegions().isEmpty())
        assertTrue(inventory.addRegion(photo, 0.0, 0.0, 1.0, 1.0, item).isNotEmpty())
    }

    /** R31: the person's answer raises the flag; a new photo of the same item or place clears it. */
    @Test
    fun newPhotoClearsOutdatedFlag() = run {
        val box = inventory.addPlace("box")
        val clip = inventory.addItem("paper clip")
        inventory.addPhoto(clip, null, hash)
        inventory.addPhoto(null, box, hash)

        inventory.setPhotoOutdated(clip, true)
        inventory.setPhotoOutdated(box, true)
        assertTrue(inventory.getItem(clip)!!.photoOutdated)
        assertTrue(inventory.getPlace(box)!!.photoOutdated)

        inventory.addPhoto(clip, null, "b".repeat(64))
        assertFalse(inventory.getItem(clip)!!.photoOutdated)
        assertTrue(inventory.getPlace(box)!!.photoOutdated, "the place's own photo is the one that clears it")
        inventory.addPhoto(null, box, "c".repeat(64))
        assertFalse(inventory.getPlace(box)!!.photoOutdated)
    }

    /** R31: no edit raises the flag by itself, and none lowers it: the person may only be catching up with the photo. */
    @Test
    fun editsLeaveTheFlagAsItWas() = run {
        val box = inventory.addPlace("box")
        val clip = inventory.addItem("paper clip")
        inventory.addPhoto(clip, null, hash)
        inventory.addPhoto(null, box, hash)
        val size = fields.define("size", FieldType.TEXT)
        fields.attachToItem(size, clip)
        val edits = listOf<suspend () -> Unit>(
            { inventory.rename(clip, "big paper clip") },
            { inventory.setNotes(clip, "the blue one") },
            { inventory.setQuantity(clip, 2, approx = false) },
            { inventory.setAway(clip, true) },
            { inventory.placeItem(clip, box) },
            { inventory.splitItem(clip, 2) },
            { fields.set(clip, size, FieldInput.Text("big")) },
        )
        for (outdated in listOf(false, true)) {
            inventory.setPhotoOutdated(clip, outdated)
            inventory.setPhotoOutdated(box, outdated)
            for ((i, edit) in edits.withIndex()) {
                if (i == 5) inventory.setQuantity(clip, null, approx = false)
                edit()
                assertEquals(outdated, inventory.getItem(clip)!!.photoOutdated, "edit $i")
                assertEquals(outdated, inventory.getPlace(box)!!.photoOutdated, "edit $i")
            }
            inventory.placeItem(clip, null)
            inventory.setAway(clip, false)
        }
    }

    /** R31: what the question is asked about, among what a save changed: the items and places with a photo. */
    @Test
    fun photographedNamesTheOnesWithAPhoto() = run {
        val box = inventory.addPlace("box")
        val shelf = inventory.addPlace("shelf")
        val clip = inventory.addItem("paper clip")
        val pin = inventory.addItem("pin")
        inventory.addPhoto(clip, null, hash)
        inventory.addPhoto(null, box, hash)

        assertEquals(setOf(clip, box), inventory.photographed(listOf(clip, pin, box, shelf)))
        assertEquals(emptySet(), inventory.photographed(emptyList()))
    }

    /** R31: splitting an item whose photo is outdated keeps its flag; the copies, with no photo, have none raised. */
    @Test
    fun splitCopiesHaveNoOutdatedPhoto() = run {
        val clip = inventory.addItem("paper clip")
        inventory.setQuantity(clip, 3, approx = false)
        inventory.addPhoto(clip, null, hash)
        inventory.setPhotoOutdated(clip, true)

        val copies = inventory.splitItem(clip, 3) - clip

        assertTrue(inventory.getItem(clip)!!.photoOutdated)
        assertEquals(2, copies.size)
        copies.forEach { assertFalse(inventory.getItem(it)!!.photoOutdated, "copy $it") }
    }

    /** R31: the flag is set on an item or place with a photo; one with none, or none at all, is refused. */
    @Test
    fun onlyAPhotoCanBeOutdated() = run {
        val clip = inventory.addItem("paper clip")
        val box = inventory.addPlace("box")
        assertFailsWith<IllegalArgumentException> { inventory.setPhotoOutdated(clip, true) }
        assertFailsWith<IllegalArgumentException> { inventory.setPhotoOutdated(box, true) }
        assertFailsWith<IllegalArgumentException> { inventory.setPhotoOutdated("nothing", true) }
        inventory.addPhoto(clip, null, hash)
        inventory.setPhotoOutdated(clip, true)
        inventory.setPhotoOutdated(clip, false)
        assertFalse(inventory.getItem(clip)!!.photoOutdated)
    }

    /** R152: an item's photos and their regions go with it. */
    @Test
    fun deletingItemDeletesItsPhotos() = run {
        val place = inventory.addPlace("shelf")
        val lamp = inventory.addItem("lamp", place)
        val other = inventory.addItem("vase", place)
        val own = inventory.addPhoto(lamp, null, hash)
        val ownRegion = inventory.addRegion(own, 0.1, 0.1, 0.2, 0.2, other)
        val kept = inventory.addPhoto(other, null, hash)
        val shelf = inventory.addPhoto(null, place, hash)
        val pointing = inventory.addRegion(shelf, 0.5, 0.5, 0.2, 0.2, lamp)
        val staying = inventory.addRegion(shelf, 0.1, 0.1, 0.2, 0.2, other)

        inventory.deleteItem(lamp)

        assertEquals(listOf(kept, shelf).sorted(), db.photoDao().allPhotos().map { it.id }.sorted())
        assertEquals(listOf(staying), db.photoRegionDao().allRegions().map { it.id })
        val purged = db.syncDao().purges().map { it.id }
        assertTrue(own in purged)
        assertTrue(ownRegion in purged)
        assertTrue(pointing in purged, "a region whose item is gone is purged")
        assertFalse(staying in purged)
        assertNull(inventory.itemAt(shelf, 0.55, 0.55))
        assertEquals(other, inventory.itemAt(shelf, 0.15, 0.15))
    }

    /** A place's photos belong to the place. */
    @Test
    fun deletingPlaceDeletesItsPhotos() = run {
        val place = inventory.addPlace("shelf")
        val lamp = inventory.addItem("lamp")
        val photo = inventory.addPhoto(null, place, hash)
        val region = inventory.addRegion(photo, 0.1, 0.1, 0.2, 0.2, lamp)

        inventory.deletePlace(place)

        assertTrue(db.photoDao().allPhotos().isEmpty())
        assertTrue(db.photoRegionDao().allRegions().isEmpty())
        val purged = db.syncDao().purges().map { it.id }
        assertTrue(photo in purged)
        assertTrue(region in purged)
        assertEquals(lamp, inventory.getItem(lamp)?.id)
    }
}
