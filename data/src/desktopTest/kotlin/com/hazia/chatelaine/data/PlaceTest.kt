package com.hazia.chatelaine.data

import com.hazia.chatelaine.core.sync.HybridClock
import androidx.room.useWriterConnection
import kotlinx.coroutines.runBlocking
import kotlin.test.assertFails
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaceTest {

    private val dir: File = Files.createTempDirectory("chatelaine-places").toFile().also { it.deleteOnExit() }
    private val open = openChatelaineDatabase(File(dir, DATABASE_NAME))
    private val db = open.database
    private var now = 1_000L
    private val clock = HybridClock("device-a", { now++ })
    private val writes = LocalWrites(db, clock)
    private val inventory = Inventory(db, writes)

    @AfterTest
    fun close() = db.close()

    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }

    /** R32: house > floor > bedroom > chest > drawer > partition. */
    @Test
    fun placesNestToAnyDepth() = run {
        val names = listOf("house", "floor", "bedroom", "chest", "drawer", "partition")
        var parent: String? = null
        var last = ""
        for (name in names) {
            last = inventory.addPlace(name, parent)
            parent = last
        }
        assertEquals(names, inventory.path(last))
        assertEquals(6, inventory.path(last).size)
    }

    @Test
    fun placeCannotMoveIntoItsDescendant() = run {
        val house = inventory.addPlace("house")
        val floor = inventory.addPlace("floor", house)
        val drawer = inventory.addPlace("drawer", floor)
        assertFailsWith<IllegalArgumentException> { inventory.movePlace(house, drawer) }
        assertFailsWith<IllegalArgumentException> { inventory.movePlace(house, house) }
        assertNull(inventory.getPlace(house)?.parentId)
        inventory.movePlace(drawer, house)
        assertEquals(house, inventory.getPlace(drawer)?.parentId)
    }

    /** R111: an item is listed under its box; an item is never a place. */
    @Test
    fun itemInBoxIsListedUnderTheBox() = run {
        val box = inventory.addPlace("box")
        val clip = inventory.addItem("paper clip")
        assertEquals(ItemState.UNPLACED, inventory.state(clip))

        inventory.placeItem(clip, box)

        assertEquals(listOf(clip), inventory.contents(box).items.map { it.id })
        assertEquals(ItemState.PLACED, inventory.state(clip))
        val other = inventory.addItem("stapler")
        assertFailsWith<IllegalArgumentException> { inventory.placeItem(clip, other) }
        assertFailsWith<IllegalArgumentException> { inventory.placeItem(clip, "no-such-place") }
        assertFailsWith<IllegalArgumentException> { inventory.addPlace("drawer", other) }
        assertFailsWith<IllegalArgumentException> { inventory.movePlace(box, other) }
        assertEquals(box, inventory.getItem(clip)?.placeId)

        inventory.placeItem(clip, null)
        assertEquals(ItemState.UNPLACED, inventory.state(clip))
        assertTrue(inventory.contents(box).items.isEmpty())
    }

    /** R30: an item in use / away is placed again by placing it, back in its own place or in another. */
    @Test
    fun placingAnAwayItemMakesItPlacedAgain() = run {
        val box = inventory.addPlace("box")
        val shelf = inventory.addPlace("shelf")
        val clip = inventory.addItem("paper clip")
        val pin = inventory.addItem("pin")
        inventory.moveItems(listOf(clip, pin), box)
        inventory.setAway(clip, true)
        inventory.setAway(pin, true)

        inventory.placeItem(clip, box) // back where it was
        inventory.placeItem(pin, shelf) // somewhere else

        assertEquals(ItemState.PLACED, inventory.state(clip))
        assertEquals(ItemState.PLACED, inventory.state(pin))
        assertEquals(shelf, inventory.getItem(pin)?.placeId)
    }

    /** R31: moving an item, or deleting the place it is in, leaves every flag as it was; the question is the UI's. */
    @Test
    fun movingLeavesTheFlagAsItWas() = run {
        val chest = inventory.addPlace("chest")
        val a = inventory.addPlace("box a", chest)
        val b = inventory.addPlace("box b")
        val clip = inventory.addItem("paper clip")
        val photo = "a".repeat(64)
        for (owner in listOf(chest, a, b)) inventory.addPhoto(null, owner, photo)
        inventory.addPhoto(clip, null, photo)

        inventory.placeItem(clip, a)
        inventory.placeItem(clip, b)
        inventory.placeItem(clip, a)
        inventory.deletePlace(a)

        assertFalse(inventory.getItem(clip)!!.photoOutdated)
        assertFalse(inventory.getPlace(chest)!!.photoOutdated)
        assertFalse(inventory.getPlace(b)!!.photoOutdated)
        assertEquals(chest, inventory.getItem(clip)?.placeId)
    }

    /** R152: the drawer's items and partitions go up to the chest. */
    @Test
    fun deletingPlaceMovesContentsUp() = run {
        val chest = inventory.addPlace("chest")
        val drawer = inventory.addPlace("drawer", chest)
        val partition = inventory.addPlace("partition", drawer)
        val socks = inventory.addItem("socks")
        inventory.placeItem(socks, drawer)
        val tag = inventory.addTag("bedroom")
        inventory.tagPlace(drawer, tag)
        val link = db.placeTagDao().linksOfPlace(drawer).single().id
        assertTrue(link != linkId(drawer, tag), "a place link never takes an item link's id")

        inventory.deletePlace(drawer)

        assertNull(inventory.getPlace(drawer))
        assertEquals(chest, inventory.getItem(socks)?.placeId)
        assertEquals(chest, inventory.getPlace(partition)?.parentId)
        assertEquals(listOf(socks), inventory.contents(chest).items.map { it.id })
        assertEquals(listOf(partition), inventory.contents(chest).places.map { it.id })
        val purged = db.syncDao().purges().map { it.id }
        assertTrue(drawer in purged)
        assertTrue(link in purged)
        assertTrue(db.placeTagDao().allLinks().isEmpty())
    }

    /** R152: a site's items become unplaced and its places stay, with no parent. */
    @Test
    fun deletingSiteLeavesItemsUnplacedKeepsPlaces() = run {
        val site = inventory.addPlace("flat", isSite = true)
        val room = inventory.addPlace("kitchen", site)
        val kettle = inventory.addItem("kettle")
        inventory.placeItem(kettle, site)

        inventory.deletePlace(site)

        assertNull(inventory.getPlace(site))
        assertEquals(ItemState.UNPLACED, inventory.state(kettle))
        assertNull(inventory.getItem(kettle)?.placeId)
        assertNotNull(inventory.getPlace(room))
        assertNull(inventory.getPlace(room)?.parentId)
    }

    /** One transaction: a failure after half the moves leaves nothing moved; the success is one batch of outbox rows. */
    @Test
    fun deletingPlaceWithThousandItemsIsAllOrNothing() = run {
        val chest = inventory.addPlace("chest")
        val drawer = inventory.addPlace("drawer", chest)
        val ids = (1..1000).map { inventory.addItem("item $it") }
        inventory.moveItems(ids, drawer)
        assertEquals(1000, inventory.contents(drawer).items.size)
        db.syncDao().clearOutbox(Long.MAX_VALUE)

        db.useWriterConnection {
            it.usePrepared("CREATE TRIGGER boom BEFORE UPDATE ON item WHEN NEW.name = 'item 500' AND NEW.place_id IS NOT OLD.place_id BEGIN SELECT RAISE(ABORT, 'boom'); END") { s -> s.step() }
        }
        assertFails { inventory.deletePlace(drawer) }
        assertEquals(1000, inventory.contents(drawer).items.size, "nothing moved")
        assertNotNull(inventory.getPlace(drawer))
        assertTrue(db.syncDao().outbox().isEmpty(), "nothing queued")
        assertFalse(drawer in db.syncDao().purges().map { it.id })
        db.useWriterConnection { it.usePrepared("DROP TRIGGER boom") { s -> s.step() } }

        inventory.deletePlace(drawer)

        assertEquals(1000, inventory.contents(chest).items.size)
        assertTrue(ids.all { inventory.getItem(it)?.placeId == chest })
        // 1,000 items, the drawer's row and the drawer's purge: one batch (nothing here has a photo, so no flag is raised).
        assertEquals(1002, db.syncDao().outbox().size)
        assertTrue(drawer in db.syncDao().purges().map { it.id })
    }

    /** R36: what carries the tag, or a sub-tag, and is not in the home or one of its places is away. */
    @Test
    fun keptTogetherTagListsItemsAwayFromHome() = run {
        val winter = inventory.addTag("winter")
        val wool = inventory.addTag("wool", winter)
        val box = inventory.addPlace("storage box")
        val partition = inventory.addPlace("partition", box)
        val closet = inventory.addPlace("closet")
        val blanket = inventory.addItem("blanket")
        val coat = inventory.addItem("coat")
        val scarf = inventory.addItem("scarf")
        val gloves = inventory.addItem("gloves")
        inventory.placeItem(blanket, partition)
        inventory.placeItem(coat, closet)
        inventory.placeItem(scarf, closet)
        inventory.tag(listOf(blanket, coat), winter)
        inventory.tag(listOf(scarf), wool)

        assertTrue(inventory.awayFromHome(winter).isEmpty(), "not kept together: no home to be away from")
        assertFailsWith<IllegalArgumentException> { inventory.setKeptTogether(winter, false, box) }
        assertFailsWith<IllegalArgumentException> { inventory.setKeptTogether(winter, true, blanket) }
        inventory.setKeptTogether(winter, true, box)

        assertEquals(true, inventory.getTag(winter)?.kept)
        assertEquals(box, inventory.getTag(winter)?.homePlaceId)
        assertEquals(listOf(coat, scarf).sorted(), inventory.awayFromHome(winter))
        assertFalse(gloves in inventory.awayFromHome(winter))
    }

    /** Two devices can each make half of a cycle; every walk ends anyway. */
    @Test
    fun cycleFromTwoDevicesCannotLoopTheWalks() = run {
        val a = inventory.addPlace("a")
        val b = inventory.addPlace("b", a)
        writes.edit(PLACE_TABLE, a, PARENT) { mapOf("parentId" to b) } // the other device's move
        assertEquals(listOf("a", "b"), inventory.path(b))
        assertEquals(listOf(b), inventory.contents(a).places.map { it.id })

        val t1 = inventory.addTag("t1")
        val t2 = inventory.addTag("t2", t1)
        writes.edit(TAG, t1, PARENT) { mapOf("parentId" to t2) }
        inventory.setKeptTogether(t1, true, a)
        val item = inventory.addItem("thing")
        inventory.tag(listOf(item), t2)
        assertEquals(listOf(item), inventory.awayFromHome(t1))
        assertTrue(inventory.awayFromHome(t2).isEmpty())
    }

    /** A purge for the place link goes out with its tag, or a peer brings the link back pointing at a purged tag. */
    @Test
    fun deletingTagPurgesItsPlaceLinks() = run {
        val place = inventory.addPlace("shelf")
        val tag = inventory.addTag("books")
        inventory.tagPlace(place, tag)
        val link = db.placeTagDao().linksOfPlace(place).single().id

        inventory.deleteTag(tag)

        assertTrue(link in db.syncDao().purges().map { it.id })
        assertTrue(db.placeTagDao().allLinks().isEmpty())
    }

    /** A missing parent, place or home reads as none. */
    @Test
    fun danglingPlaceIdsReadAsNone() = run {
        val place = inventory.addPlace("shelf")
        val item = inventory.addItem("book")
        val tag = inventory.addTag("books")
        inventory.setKeptTogether(tag, true, place)
        writes.edit(PLACE_TABLE, place, PARENT) { mapOf("parentId" to "gone") }
        writes.edit(ITEM, item, PLACE) { mapOf("placeId" to "gone") }
        writes.edit(TAG, tag, HOME) { mapOf("homePlaceId" to "gone") }

        assertNull(inventory.getPlace(place)?.parentId)
        assertNull(inventory.getItem(item)?.placeId)
        assertEquals(ItemState.UNPLACED, inventory.state(item))
        assertNull(inventory.items().single().placeId)
        assertNull(inventory.getTag(tag)?.homePlaceId)
        assertNull(inventory.places().single().parentId)
    }

    @Test
    fun deletingPlaceClearsTheHomeOfTagsThatKeptThingsThere() = run {
        val box = inventory.addPlace("box")
        val tag = inventory.addTag("winter")
        inventory.setKeptTogether(tag, true, box)

        inventory.deletePlace(box)

        assertNull(db.tagDao().tag(tag)?.homePlaceId)
        assertEquals(true, inventory.getTag(tag)?.kept)
    }

    /** A site is a top-level place. */
    @Test
    fun sitesStayTopLevel() = run {
        val house = inventory.addPlace("house")
        assertFailsWith<IllegalArgumentException> { inventory.addPlace("flat", house, isSite = true) }
        val site = inventory.addPlace("flat", isSite = true)
        assertFailsWith<IllegalArgumentException> { inventory.movePlace(site, house) }
        inventory.movePlace(site, null)

        val room = inventory.addPlace("room", house)
        writes.edit(PLACE_TABLE, site, PARENT) { mapOf("parentId" to room) } // a peer's move, as it can arrive
        inventory.deletePlace(room)
        assertNull(inventory.getPlace(site)?.parentId)
    }

    @Test
    fun movingPlaceToItsParentWritesNothing() = run {
        val house = inventory.addPlace("house")
        val room = inventory.addPlace("room", house)
        db.syncDao().clearOutbox(Long.MAX_VALUE)
        inventory.movePlace(room, house)
        assertTrue(db.syncDao().outbox().isEmpty())
    }

    /** Items that are unplaced or taken out count as away from the home. */
    @Test
    fun unplacedAndAwayItemsCountAsAwayFromHome() = run {
        val tag = inventory.addTag("winter")
        val box = inventory.addPlace("box")
        val unplaced = inventory.addItem("hat")
        val out = inventory.addItem("coat")
        val inside = inventory.addItem("scarf")
        inventory.placeItem(out, box)
        inventory.placeItem(inside, box)
        inventory.setAway(out, true)
        inventory.tag(listOf(unplaced, out, inside), tag)
        inventory.setKeptTogether(tag, true, box)

        assertEquals(listOf(unplaced, out).sorted(), inventory.awayFromHome(tag))
    }

    /** R32: a place cannot move into its own tree, alone or in a bulk move; a refused bulk move moves none. */
    @Test
    fun placeCannotMoveIntoItsOwnTree() = run {
        val house = inventory.addPlace("house")
        val floor = inventory.addPlace("floor", house)
        val drawer = inventory.addPlace("drawer", floor)
        val shed = inventory.addPlace("shed")
        assertFailsWith<PlaceCycle> { inventory.movePlace(house, drawer) }
        assertFailsWith<PlaceCycle> { inventory.movePlaces(listOf(shed, floor), drawer) }
        assertNull(inventory.getPlace(shed)?.parentId, "nothing of a refused bulk move moves")
        inventory.movePlaces(listOf(shed, drawer), house)
        assertEquals(listOf(drawer, floor, shed).sorted(), inventory.childrenOfPlace(house).map { it.id }.sorted())
        val site = inventory.addPlace("cottage", isSite = true)
        assertFailsWith<IllegalArgumentException> { inventory.movePlaces(listOf(site), house) }
        Unit
    }

    /** A bulk move of forty items is one write: one stamp on every item's place. */
    @Test
    fun bulkMoveOfFortyItemsIsOneWrite() = run {
        val box = inventory.addPlace("box")
        val ids = (1..40).map { inventory.addItem("thing $it") }
        inventory.moveItems(ids, box)
        val stamps = db.itemDao().items(ids).map { it.placeHlc to it.placeDevice }.toSet()
        assertEquals(1, stamps.size)
        assertEquals(40, inventory.contents(box).items.size)
    }

    /** R32: a place's counts are of everything under it, at any depth; trashed items are left out (R152). */
    @Test
    fun countsGoThroughTheSubtree() = run {
        val house = inventory.addPlace("house")
        val kitchen = inventory.addPlace("kitchen", house)
        val drawer = inventory.addPlace("drawer", kitchen)
        val empty = inventory.addPlace("attic", house)
        inventory.placeItem(inventory.addItem("pan"), kitchen)
        inventory.placeItem(inventory.addItem("fork"), drawer)
        val spoon = inventory.addItem("spoon")
        inventory.placeItem(spoon, drawer)
        inventory.trashItem(spoon)

        val counts = inventory.placeCounts(listOf(house, kitchen, drawer, empty))
        assertEquals(PlaceCount(items = 2, places = 3), counts[house])
        assertEquals(PlaceCount(items = 2, places = 1), counts[kitchen])
        assertEquals(PlaceCount(items = 1, places = 0), counts[drawer])
        assertEquals(PlaceCount(items = 0, places = 0), counts[empty])
    }

    /** Decision 5: sites are listed apart; a place with no parent that is not a site is top-level. */
    @Test
    fun sitesAndTopLevelAreApart() = run {
        val cottage = inventory.addPlace("cottage", isSite = true)
        val home = inventory.addPlace("home", isSite = true)
        val garage = inventory.addPlace("garage")
        inventory.addPlace("shelf", garage)
        inventory.addPlace("loft", cottage)
        assertEquals(listOf("cottage", "home"), inventory.sites().map { it.name })
        assertEquals(listOf(garage), inventory.topLevelPlaces().map { it.id })
        assertEquals(listOf("shelf"), inventory.childrenOfPlace(garage).map { it.name })
        assertTrue(home in inventory.sites().map { it.id })
    }

    /** R09: before buying a cleaner, the cleaning things are found, each with the cabinet it is in and its path. */
    @Test
    fun beforeBuyingListsTheCabinet() = run {
        val home = inventory.addPlace("Home", isSite = true)
        val bathroom = inventory.addPlace("Bathroom", home)
        val cabinet = inventory.addPlace("Cabinet under the sink", bathroom)
        val cleaning = inventory.addTag("cleaning")
        val bleach = inventory.addItem("bleach")
        val sponge = inventory.addItem("sponge")
        inventory.addItem("towel")
        inventory.tag(listOf(bleach, sponge), cleaning)
        inventory.moveItems(listOf(bleach, sponge), cabinet)

        val found = inventory.search(SearchQuery(tagIds = setOf(cleaning)))
        assertEquals(setOf(bleach, sponge), found.map { it.id }.toSet())
        assertEquals(setOf(cabinet), found.mapNotNull { it.placeId }.toSet())
        assertEquals(listOf("Home", "Bathroom", "Cabinet under the sink"), inventory.path(cabinet))
        assertEquals(setOf(bleach, sponge), inventory.contents(cabinet).items.map { it.id }.toSet())
    }

    /** The Place page edits a place where it is read (place.md decisions 1, 6): its name, its notes, its tags. */
    @Test
    fun aPlaceIsRenamedNotedAndUntagged() = run {
        val cabinet = inventory.addPlace("Cabinet")
        inventory.renamePlace(cabinet, "  Cabinet under the sink ")
        assertEquals("Cabinet under the sink", inventory.getPlace(cabinet)?.name)
        assertFailsWith<IllegalArgumentException> { inventory.renamePlace(cabinet, "  ") }
        inventory.setPlaceNotes(cabinet, "the left door sticks")
        assertEquals("the left door sticks", inventory.getPlace(cabinet)?.notes)
        val cleaning = inventory.addTag("cleaning")
        inventory.tagPlace(cabinet, cleaning)
        assertEquals(listOf("cleaning"), inventory.tagsOfPlace(cabinet).map { it.name })
        inventory.untagPlace(cabinet, cleaning)
        assertTrue(inventory.tagsOfPlace(cabinet).isEmpty())
        inventory.untagPlace(cabinet, cleaning) // nothing to take off: no change, no failure
        inventory.tagPlace(cabinet, cleaning)
        assertEquals(listOf("cleaning"), inventory.tagsOfPlace(cabinet).map { it.name }, "tagged again after the untag")
    }

    /** R152: an item in the trash is not in what the question says, does not stop the delete, and still moves up. */
    @Test
    fun aPlaceHoldingOnlyATrashedItemIsDeletedAsAsked() = run {
        val chest = inventory.addPlace("chest")
        val drawer = inventory.addPlace("drawer", chest)
        val pins = inventory.addItem("pins")
        inventory.placeItem(pins, drawer)
        inventory.trashItem(pins)

        inventory.deletePlace(drawer, PlaceDeleteShape(0, 0, chest))

        assertNull(inventory.getPlace(drawer))
        inventory.restoreFromTrash(pins)
        assertEquals(chest, inventory.getItem(pins)?.placeId)
    }

    /**
     * place.md decision 9, R152: a place is empty only with no item, place, photo, notes, tag or field value. An item in
     * the trash, a field with nothing in it and a value emptied are nothing it holds, as the question does not name them.
     */
    @Test
    fun aPlaceIsEmptyOnlyWithNothingInIt() = run {
        val fields = Fields(db, writes)
        val tag = inventory.addTag("cleaning")
        val room = inventory.addPlace("room")
        val holding = listOf<Pair<String, suspend (String) -> Unit>>(
            "an item" to { inventory.addItem("pins", it) },
            "a place" to { inventory.addPlace("box", it) },
            "a photo" to { inventory.addPhoto(null, it, "a".repeat(64)) },
            "notes" to { inventory.setPlaceNotes(it, "the left key") },
            "a tag" to { inventory.tagPlace(it, tag) },
            "a value" to { p ->
                val width = fields.define("width", FieldType.TEXT, placeId = p)
                fields.set(p, width, FieldInput.Text("60 cm"))
            },
            "a value whose field was taken off" to { p ->
                val depth = fields.define("depth", FieldType.TEXT, placeId = p)
                fields.set(p, depth, FieldInput.Text("40 cm"))
                fields.detachFromPlace(depth, p)
            },
            "a link" to { p ->
                fields.addLink(p, fields.define("key in", FieldType.LINK, placeId = p), room)
            },
        )
        for ((what, put) in holding) {
            val place = inventory.addPlace("with $what", room)
            assertTrue(inventory.placeDeleteShape(place).empty, "before $what")
            put(place)
            assertFalse(inventory.placeDeleteShape(place).empty, what)
        }

        val nothing = listOf<Pair<String, suspend (String) -> Unit>>(
            "an item in the trash" to { inventory.trashItem(inventory.addItem("rag", it)) },
            "blank notes" to { inventory.setPlaceNotes(it, " ") },
            "a tag taken off" to { inventory.tagPlace(it, tag); inventory.untagPlace(it, tag) },
            "a field with nothing in it" to { fields.define("height", FieldType.TEXT, placeId = it) },
            "a value emptied" to { p ->
                val note = fields.define("note", FieldType.TEXT, placeId = p)
                fields.set(p, note, FieldInput.Text("brass"))
                fields.set(p, note, FieldInput.Text(""))
            },
            "a link to what is gone" to { p ->
                val gone = inventory.addPlace("gone")
                fields.addLink(p, fields.define("near", FieldType.LINK, placeId = p), gone)
                inventory.deletePlace(gone)
            },
        )
        for ((what, put) in nothing) {
            val place = inventory.addPlace("with $what", room)
            put(place)
            assertEquals(PlaceDeleteShape(0, 0, room, empty = true), inventory.placeDeleteShape(place), what)
        }
        assertNull(inventory.placeDeleteShape(inventory.addPlace("flat", isSite = true)).parentId)
    }

    /**
     * R152: a place asked about as empty that a sync has since put notes on is not deleted; one asked about with the
     * word, and emptied since, is.
     */
    @Test
    fun aPlaceNoLongerEmptyIsNotDeletedAsAsked() = run {
        val shelf = inventory.addPlace("shelf")
        val asked = inventory.placeDeleteShape(shelf)
        inventory.setPlaceNotes(shelf, "the left key")
        val refused = assertFailsWith<PlaceDeleteChanged> { inventory.deletePlace(shelf, asked) }
        assertFalse(refused.now.empty)
        assertNotNull(inventory.getPlace(shelf))

        inventory.setPlaceNotes(shelf, "")
        inventory.deletePlace(shelf, refused.now)
        assertNull(inventory.getPlace(shelf))
    }

    /** R30, R152: an item taken out of a place that goes, with none above it, is unplaced: it is listed as not placed. */
    @Test
    fun aTakenOutItemOfADeletedSiteIsUnplaced() = run {
        val site = inventory.addPlace("flat", isSite = true)
        val drill = inventory.addItem("drill")
        inventory.placeItem(drill, site)
        inventory.setAway(drill, true)

        inventory.deletePlace(site)

        assertEquals(ItemState.UNPLACED, inventory.state(drill))
        assertEquals(listOf(drill), inventory.search(SearchQuery("", unplacedOnly = true)).map { it.id })
    }

    /** P15: the places items were last put in on this device, newest first, each once, from the items' own stamps. */
    @Test
    fun recentPlacesAreThisDevicesNewestFirst() = run {
        val (shelf, chest, drawer, cabinet) = listOf("shelf", "chest", "drawer", "cabinet").map { inventory.addPlace(it) }
        val (drill, saw, pins, tape) = listOf("drill", "saw", "pins", "tape").map { inventory.addItem(it) }
        assertEquals(emptyList(), inventory.recentPlaces(3))

        inventory.placeItem(drill, shelf)
        inventory.placeItem(saw, chest)
        inventory.placeItem(pins, drawer)
        inventory.placeItem(tape, shelf)
        assertEquals(listOf(shelf, drawer, chest), inventory.recentPlaces(3).map { it.id })
        assertEquals(listOf(shelf, drawer), inventory.recentPlaces(2).map { it.id })

        val peer = LocalWrites(db, HybridClock("device-b", { now++ }))
        Inventory(db, peer).placeItem(pins, cabinet)
        assertEquals(listOf(shelf, chest), inventory.recentPlaces(3).map { it.id }, "another device's move is not this one's")

        inventory.moveItems(listOf(drill, tape), null)
        assertEquals(listOf(chest), inventory.recentPlaces(3).map { it.id }, "an unplaced item names no place")
        inventory.deletePlace(chest)
        assertEquals(emptyList(), inventory.recentPlaces(3))
    }

    /** Decision 3: a top-level place becomes a site and a site a top-level place, at any time; what it holds stays. */
    @Test
    fun aTopLevelPlaceIsMadeASiteAndBack() = run {
        val garden = inventory.addPlace("garden")
        val shed = inventory.addPlace("shed", garden)
        val rake = inventory.addItem("rake")
        inventory.placeItem(rake, garden)

        inventory.setPlaceSite(garden, true)
        assertEquals(listOf(garden), inventory.sites().map { it.id })
        assertTrue(inventory.topLevelPlaces().isEmpty())
        assertEquals(listOf(shed), inventory.childrenOfPlace(garden).map { it.id })
        assertEquals(garden, inventory.getItem(rake)?.placeId)
        assertFailsWith<IllegalArgumentException>("a place inside another is not a site") { inventory.setPlaceSite(shed, true) }
        assertEquals(false, inventory.getPlace(shed)?.isSite)

        inventory.setPlaceSite(garden, false)
        assertEquals(listOf(garden), inventory.topLevelPlaces().map { it.id })
        assertTrue(inventory.sites().isEmpty())
        assertEquals(listOf(shed), inventory.childrenOfPlace(garden).map { it.id })
        assertEquals(garden, inventory.getItem(rake)?.placeId)
    }
}
