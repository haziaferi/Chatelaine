package com.hazia.chatelaine.data

import com.hazia.chatelaine.core.sync.HybridClock
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Marking items on a place's photo (camera.md decisions 8 and 9, R41, R29's settled-area path). */
class RegionTest {

    private val dir: File = Files.createTempDirectory("chatelaine-regions").toFile().also { it.deleteOnExit() }
    private val db = openChatelaineDatabase(File(dir, DATABASE_NAME)).database
    private var now = 1_000L
    private val writes = LocalWrites(db, HybridClock("device-a", { now++ }))
    private val inventory = Inventory(db, writes)
    private val hash = "a".repeat(64)

    @AfterTest
    fun close() = db.close()

    private fun run(block: suspend () -> Unit) = runBlocking { block() }

    /** Decision 8: ✕ removes the mark for good (purged), and the item stays. */
    @Test
    fun removeRegionPurgesTheMark() = run {
        val place = inventory.addPlace("Cabinet")
        val bleach = inventory.addItem("Bleach", place)
        val photo = inventory.addPhoto(null, place, hash)
        val region = inventory.addRegion(photo, 0.1, 0.2, 0.3, 0.4, bleach)

        inventory.removeRegion(region)

        assertTrue(inventory.regions(photo).isEmpty())
        assertNull(inventory.itemAt(photo, 0.2, 0.3))
        assertTrue(region in db.syncDao().purges().map { it.id })
        assertEquals("Bleach", inventory.getItem(bleach)?.name)
        assertFailsWith<IllegalArgumentException> { inventory.removeRegion(region) }
    }

    /** Decision 8's Undo: the same area marked again opens the same item. */
    @Test
    fun undoMarksTheSameAreaAgain() = run {
        val place = inventory.addPlace("Cabinet")
        val bleach = inventory.addItem("Bleach", place)
        val photo = inventory.addPhoto(null, place, hash)
        val region = inventory.addRegion(photo, 0.1, 0.2, 0.3, 0.4, bleach)
        val before = inventory.regions(photo).single()

        inventory.removeRegion(region)
        inventory.addRegion(photo, before.x, before.y, before.w, before.h, before.itemId)

        val after = inventory.regions(photo).single()
        assertEquals(listOf(before.x, before.y, before.w, before.h), listOf(after.x, after.y, after.w, after.h))
        assertEquals(bleach, inventory.itemAt(photo, 0.2, 0.3))
    }

    /** R41: the marks a photo has, with their items; a trashed item's mark is left out, as itemAt leaves it. */
    @Test
    fun regionsSkipTrashedItems() = run {
        val place = inventory.addPlace("Cabinet")
        val bleach = inventory.addItem("Bleach", place)
        val gloves = inventory.addItem("Rubber gloves", place)
        val photo = inventory.addPhoto(null, place, hash)
        inventory.addRegion(photo, 0.1, 0.1, 0.2, 0.2, bleach)
        inventory.addRegion(photo, 0.5, 0.5, 0.2, 0.2, bleach)
        inventory.addRegion(photo, 0.7, 0.1, 0.2, 0.2, gloves)
        assertEquals(mapOf(bleach to 2, gloves to 1), inventory.regions(photo).groupingBy { it.itemId }.eachCount())

        inventory.trashItem(gloves)

        assertEquals(listOf(bleach, bleach), inventory.regions(photo).map { it.itemId })
        assertNull(inventory.itemAt(photo, 0.8, 0.2))
        inventory.restoreFromTrash(gloves)
        assertEquals(gloves, inventory.itemAt(photo, 0.8, 0.2))
    }

    /** R29's third path: "Make and mark it" ends with the item saved in the place, with its mark, in one write. */
    @Test
    fun makeAndMarkSavesTheItemHereWithItsMark() = run {
        val place = inventory.addPlace("Cabinet")
        val photo = inventory.addPhoto(null, place, hash)

        val (item, region) = inventory.addItemWithRegion("Drain cleaner", place, photo, 0.5, 0.6, 0.2, 0.3)

        assertEquals("Drain cleaner", inventory.getItem(item)?.name)
        assertEquals(place, inventory.getItem(item)?.placeId)
        assertEquals(region, inventory.regions(photo).single().id)
        assertEquals(item, inventory.itemAt(photo, 0.6, 0.7))
    }

    /** A make-and-mark that cannot be done leaves nothing behind: no item without its mark. */
    @Test
    fun makeAndMarkIsOneStep() = run {
        val place = inventory.addPlace("Cabinet")
        val photo = inventory.addPhoto(null, place, hash)
        assertFailsWith<IllegalArgumentException> { inventory.addItemWithRegion("Drain cleaner", place, "no-photo", 0.1, 0.1, 0.2, 0.2) }
        assertFailsWith<IllegalArgumentException> { inventory.addItemWithRegion("Drain cleaner", place, photo, 0.9, 0.1, 0.2, 0.2) }
        assertFailsWith<IllegalArgumentException> { inventory.addItemWithRegion(" ", place, photo, 0.1, 0.1, 0.2, 0.2) }
        assertFailsWith<IllegalArgumentException> { inventory.addItemWithRegion("Drain cleaner", "no-place", photo, 0.1, 0.1, 0.2, 0.2) }
        assertTrue(inventory.items().isEmpty())
        assertTrue(inventory.regions(photo).isEmpty())
    }

    /** A trashed item's smaller mark does not hide the larger mark around it: the tap opens the item still here. */
    @Test
    fun aTrashedInnerMarkLetsTheOuterOneOpen() = run {
        val place = inventory.addPlace("Cabinet")
        val box = inventory.addItem("Box of cloths", place)
        val sponge = inventory.addItem("Sponge", place)
        val photo = inventory.addPhoto(null, place, hash)
        inventory.addRegion(photo, 0.1, 0.1, 0.6, 0.6, box)
        inventory.addRegion(photo, 0.2, 0.2, 0.1, 0.1, sponge)
        assertEquals(sponge, inventory.itemAt(photo, 0.25, 0.25))

        inventory.trashItem(sponge)

        assertEquals(box, inventory.itemAt(photo, 0.25, 0.25))
    }

    /**
     * A mark counts while its item is in the photo's place or a place inside it; moved elsewhere, it is not shown and
     * opens nothing, and it shows again when the item comes back (nothing is deleted by a move).
     */
    @Test
    fun aMarkOfAnItemMovedAwayIsNotShown() = run {
        val place = inventory.addPlace("Cabinet")
        val shelf = inventory.addPlace("Top shelf", place)
        val kitchen = inventory.addPlace("Kitchen")
        val bleach = inventory.addItem("Bleach", shelf)
        val photo = inventory.addPhoto(null, place, hash)
        inventory.addRegion(photo, 0.1, 0.2, 0.3, 0.4, bleach)
        assertEquals(bleach, inventory.itemAt(photo, 0.2, 0.3), "an item in a place inside it counts")

        inventory.moveItems(listOf(bleach), kitchen)
        assertTrue(inventory.regions(photo).isEmpty())
        assertNull(inventory.itemAt(photo, 0.2, 0.3))
        assertEquals(0, inventory.regionCount(photo))

        inventory.moveItems(listOf(bleach), place)
        assertEquals(bleach, inventory.regions(photo).single().itemId)
        assertEquals(bleach, inventory.itemAt(photo, 0.2, 0.3))
    }
}
