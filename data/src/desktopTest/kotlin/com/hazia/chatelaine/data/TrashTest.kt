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

/** R152: a deleted item waits 30 days in the trash, hidden everywhere, restorable whole, then goes for good. */
class TrashTest {

    private val dir: File = Files.createTempDirectory("chatelaine-trash").toFile().also { it.deleteOnExit() }
    private val open = openChatelaineDatabase(File(dir, DATABASE_NAME))
    private val db = open.database
    private var now = 1_000_000L
    private val clock = HybridClock("device-a", { now })
    private val writes = LocalWrites(db, clock)
    private val inventory = Inventory(db, writes)
    private val fields = Fields(db, writes)
    private val hash = "a".repeat(64)
    private val day = 86_400_000L

    @AfterTest
    fun close() = db.close()

    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }

    @Test
    fun trashedItemIsHiddenEverywhere() = run {
        val tag = inventory.addTag("sewing")
        val parent = inventory.addTag("crafts")
        inventory.setParent(tag, parent)
        val box = inventory.addPlace("box")
        val pins = inventory.addItem("pins")
        val needles = inventory.addItem("needles")
        inventory.tag(listOf(pins, needles), tag)
        inventory.moveItems(listOf(pins, needles), box)
        val link = fields.define("goes with", FieldType.LINK)
        fields.attachToItem(link, needles)
        fields.set(needles, link, FieldInput.Link(listOf(pins)))
        // Both are kept together in a drawer they are not in, so both are away from it (R36).
        inventory.setKeptTogether(tag, true, inventory.addPlace("drawer"))
        // The box's photo has a region on the pins (R41).
        val photo = inventory.addPhoto(null, box, "a".repeat(64))
        inventory.addRegion(photo, 0.0, 0.0, 1.0, 1.0, pins)
        assertEquals(listOf(needles, pins).sorted(), inventory.awayFromHome(tag))
        assertEquals(pins, inventory.itemAt(photo, 0.5, 0.5))

        inventory.trashItem(pins)

        assertEquals(listOf(pins), inventory.trash().map { it.item.id }, "the trash")
        assertEquals(listOf("box"), inventory.trash().single().placePath, "its place, for the trash screen")
        assertEquals(listOf(needles), inventory.awayFromHome(tag), "away from the tag's home")
        assertNull(inventory.itemAt(photo, 0.5, 0.5), "a region on it")
        assertEquals(listOf(needles), inventory.search(SearchQuery("")).map { it.id }, "search")
        assertEquals(emptyList(), inventory.search(SearchQuery("pins")), "search by name")
        assertEquals(listOf(needles), inventory.itemsWith(tag).map { it.id }, "items with the tag")
        assertEquals(listOf(needles), inventory.contents(box).items.map { it.id }, "the place's contents")
        assertEquals(listOf(needles), inventory.items().map { it.id }, "every item")
        assertNull(inventory.getItem(pins), "the item itself")
        assertEquals(1, inventory.tagItemCounts()[tag], "the tag's count")
        assertEquals(1, inventory.subTreeItemCounts(listOf(parent))[parent], "the parent tag's count")
        assertEquals(1, inventory.tagCounts(listOf(pins, needles)).single().items, "the counts on a result list")
        assertEquals(FieldInput.Link(emptyList()), fields.get(needles, link), "a link to it")
    }

    @Test
    fun restoreBringsBackItsTagsPhotosAndPlace() = run {
        val tag = inventory.addTag("sewing")
        val box = inventory.addPlace("box")
        val pins = inventory.addItem("pins")
        inventory.tag(listOf(pins), tag)
        inventory.moveItems(listOf(pins), box)
        val photo = inventory.addPhoto(pins, null, hash)
        inventory.setNotes(pins, "the glass-headed ones")

        inventory.trashItem(pins)
        assertEquals(listOf(pins), inventory.trash().map { it.item.id })
        assertEquals(listOf("box"), inventory.trash().single().placePath)
        inventory.restoreFromTrash(pins)

        val back = requireNotNull(inventory.getItem(pins))
        assertEquals(box, back.placeId)
        assertEquals("the glass-headed ones", back.notes)
        assertEquals(listOf(tag), inventory.tagsOf(pins).map { it.id })
        assertEquals(photo, db.photoDao().photosOfItem(pins).single().id)
        assertEquals(emptyList(), inventory.trash())
    }

    /** Deleting its drawer moves a trashed item with the rest, so it comes back in the chest. */
    @Test
    fun restoreAfterItsPlaceWasDeletedComesBackInTheParent() = run {
        val chest = inventory.addPlace("chest")
        val drawer = inventory.addPlace("drawer", chest)
        val pins = inventory.addItem("pins")
        inventory.moveItems(listOf(pins), drawer)
        inventory.trashItem(pins)

        inventory.deletePlace(drawer)
        inventory.restoreFromTrash(pins)

        assertEquals(chest, inventory.getItem(pins)?.placeId)
    }

    /** trash.md decision 3: the trash tells an item whose place was deleted meanwhile from one that never had one. */
    @Test
    fun theTrashKnowsAPlaceDeletedMeanwhile() = run {
        val drawer = inventory.addPlace("drawer")
        val pins = inventory.addItem("pins")
        val loose = inventory.addItem("loose button")
        inventory.moveItems(listOf(pins), drawer)
        inventory.trashItem(pins)
        inventory.trashItem(loose)
        assertTrue(inventory.trash().none { it.placeLost })

        inventory.deletePlace(drawer)

        val lost = inventory.trash().associate { it.item.id to it.placeLost }
        assertEquals(mapOf(pins to true, loose to false), lost)
    }

    /** An item directly in a deleted site, or in a place deleted where it was not known, comes back unplaced. */
    @Test
    fun restoreToAGonePlaceIsUnplaced() = run {
        val site = inventory.addPlace("old flat", isSite = true)
        val pins = inventory.addItem("pins")
        inventory.moveItems(listOf(pins), site)
        inventory.trashItem(pins)

        inventory.deletePlace(site)
        assertNull(inventory.trash().single().placePath, "no place to show")
        inventory.restoreFromTrash(pins)

        assertNull(inventory.getItem(pins)?.placeId)
        assertEquals(ItemState.UNPLACED, inventory.state(pins))
    }

    @Test
    fun purgeAfterThirtyDays() = run {
        val pins = inventory.addItem("pins")
        val shelf = inventory.addPlace("shelf")
        val photo = inventory.addPhoto(pins, null, hash)
        val shelfPhoto = inventory.addPhoto(null, shelf, "b".repeat(64))
        val region = inventory.addRegion(shelfPhoto, 0.1, 0.1, 0.2, 0.2, pins)
        inventory.trashItem(pins)
        // The stamp's time: never behind the wall clock, a few ticks past it after the writes above.
        val trashedAt = inventory.trash().single().trashedAt
        assertTrue(trashedAt >= now)

        assertEquals(0, inventory.purgeExpiredTrash(trashedAt + 30 * day - 60_000), "a minute early")
        assertEquals(listOf(pins), inventory.trash().map { it.item.id })

        now = trashedAt + 30 * day
        assertFailsWith<TrashExpired>("its days are over, though not purged yet") { inventory.restoreFromTrash(pins) }
        assertEquals(1, inventory.purgeExpiredTrash(now))
        assertEquals(emptyList(), inventory.trash())
        assertNull(db.itemDao().item(pins))
        assertNull(db.photoDao().photo(photo))
        assertTrue(db.photoRegionDao().regions(listOf(region)).isEmpty())
        val purged = db.syncDao().purges().map { it.id }.toSet()
        assertTrue(setOf(pins, photo, region).all { it in purged }, "through the purge registry (R59)")
    }

    @Test
    fun emptyTrashRefusesAChangedSet() = run {
        val pins = inventory.addItem("pins")
        val thread = inventory.addItem("thread")
        inventory.trashItem(pins)
        val shown = inventory.trash().map { it.item.id }.toSet()
        inventory.trashItem(thread) // as a sync would bring it in from the other device

        val refused = assertFailsWith<TrashChanged> { inventory.emptyTrash(shown, now) }

        assertEquals(setOf(pins, thread), refused.now)
        assertEquals(2, inventory.trash().size, "nothing went")
        inventory.emptyTrash(refused.now, now)
        assertEquals(emptyList(), inventory.trash())
        assertNull(db.itemDao().item(thread))
    }

    /** The count Settings shows is what the trash lists: an item past its days, waiting for the purge, is in neither. */
    @Test
    fun theCountIsWhatTheTrashLists() = run {
        val day = 86_400_000L
        assertEquals(0, inventory.trashCount(0))
        listOf("Bleach", "Pins").forEach { inventory.trashItem(inventory.addItem(it)) }
        inventory.addItem("Sponges")
        val at = inventory.trash().map { it.trashedAt }
        for (now in listOf(at.min(), at.min() + 30 * day - 1, at.min() + 30 * day, at.max() + 30 * day - 1, at.max() + 30 * day)) {
            assertEquals(inventory.trash().count { !it.isOver(now) }, inventory.trashCount(now), "at $now")
        }
    }

    /** [Inventory.items] and [Inventory.liveIds] of some ids: those still items, once each; gone, trashed and unknown ones left out. */
    @Test
    fun someItemsByTheirIds() = run {
        val pins = inventory.addItem("pins")
        val tape = inventory.addItem("tape")
        val rag = inventory.addItem("rag")
        val gone = inventory.addItem("gone")
        val shelf = inventory.addPlace("shelf")
        inventory.placeItem(pins, shelf)
        listOf(rag, gone).forEach { inventory.trashItem(it) }
        inventory.emptyTrash(setOf(rag, gone), now)
        inventory.trashItem(tape)
        inventory.addItem("not asked for")

        val asked = listOf(pins, tape, rag, gone, "no such id", pins)
        assertEquals(setOf(pins), inventory.liveIds(asked))
        assertEquals(listOf(inventory.getItem(pins)), inventory.items(asked))
        assertEquals(emptySet(), inventory.liveIds(emptyList()))
        // More ids than one query takes.
        val many = List(1_200) { "unknown $it" } + pins
        assertEquals(setOf(pins), inventory.liveIds(many))
        assertEquals(listOf(pins), inventory.items(many).map { it.id })
    }
}
