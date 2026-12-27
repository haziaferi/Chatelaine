package com.hazia.chatelaine.data

import com.hazia.chatelaine.core.sync.HybridClock
import kotlinx.coroutines.runBlocking
import kotlin.concurrent.thread
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchTest {

    private val dir: File = Files.createTempDirectory("chatelaine-search").toFile().also { it.deleteOnExit() }
    private val open = openChatelaineDatabase(File(dir, DATABASE_NAME))
    private val db = open.database
    private var now = 1_000L
    private val clock = HybridClock("device-a", { now++ })
    private val inventory = Inventory(db, LocalWrites(db, clock))

    @AfterTest
    fun close() = db.close()

    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }

    private suspend fun ids(query: SearchQuery) = inventory.search(query).map { it.id }

    /** R25: an item with only a name is found by it. */
    @Test
    fun itemWithOnlyANameIsFoundByName() = run {
        val id = inventory.addItem("scale remover")
        inventory.addItem("pins")
        assertEquals(listOf(id), ids(SearchQuery("scale")))
    }

    /** Quick add's same-name note: names compare as Search compares them, case and outer spaces ignored. */
    @Test
    fun sharedNamesIgnoreCaseAndOuterSpaces() = run {
        val pins = inventory.addItem("Pins")
        val pinsAgain = inventory.addItem("pins ")
        val thimble = inventory.addItem("thimble")
        val perche = inventory.addItem("perché")
        val percheUpper = inventory.addItem("PERCHÉ")
        val perche2 = inventory.addItem("perche")
        assertEquals(setOf(pins, pinsAgain), inventory.withSharedName(listOf(pins, pinsAgain, thimble)))
        assertEquals(setOf(perche, percheUpper), inventory.withSharedName(listOf(perche, percheUpper, perche2)))
        assertEquals(emptySet(), inventory.withSharedName(listOf(thimble, "no such item")))
        // The same answer from items read once.
        assertEquals(setOf(pins, pinsAgain), withSharedName(inventory.items(), listOf(pins, pinsAgain, thimble)))
        assertTrue(sameItemName(" Pins", "pins "))
        assertFalse(sameItemName("pins", "pin"))
    }

    /** Names with numbers sort as people count: "box 2" before "box 10", case ignored, ties by id. */
    @Test
    fun resultsSortNumbersInNamesByValue() = run {
        val names = listOf("Box 10", "box 2", "Box 1", "Thimble", "box 02", "A10", "a2", "A1", "Box 2b")
        names.forEach { inventory.addItem(it) }
        assertEquals(
            listOf("A1", "a2", "A10", "Box 1", "box 2", "box 02", "Box 2b", "Box 10", "Thimble"),
            inventory.search(SearchQuery()).map { it.name },
        )
    }

    @Test
    fun nameOrderComparesDigitRunsByValue() {
        val sorted = listOf("pin 100", "pin 9", "pin", "pin 9a", "pin 09", "99999999999999999999 pins", "1 pin")
            .sortedWith(nameOrder())
        assertEquals(listOf("1 pin", "99999999999999999999 pins", "pin", "pin 9", "pin 09", "pin 9a", "pin 100"), sorted)
        assertEquals(0, compareNames("Pins", "pins"))
    }

    /** Italian names: an accented letter sorts with its plain letter; equal but for an accent, the plain one first. */
    @Test
    fun accentedLettersSortWithTheirPlainLetter() = run {
        listOf("Forbici", "Èlica", "ditale", "Àncora", "perché", "perchi", "perche", "Zip").forEach { inventory.addItem(it) }
        assertEquals(
            listOf("Àncora", "ditale", "Èlica", "Forbici", "perche", "perché", "perchi", "Zip"),
            inventory.search(SearchQuery()).map { it.name },
        )
    }

    @Test
    fun searchIgnoresCaseAndOuterSpaces() = run {
        val scale = inventory.addItem("scale remover")
        val perche = inventory.addItem("perché")
        assertEquals(listOf(scale), ids(SearchQuery("  SCALE ")))
        assertEquals(listOf(perche), ids(SearchQuery("PERCHÉ")))
        // Stage 3 (search.md S4): accents are ignored too.
        assertEquals(listOf(perche), ids(SearchQuery("perche")))
    }

    /** search.md S4: "cafe" finds "Café", and an accented word finds the plain name. */
    @Test
    fun accentsAreIgnored() = run {
        val cafe = inventory.addItem("Café beans")
        val tag = inventory.addTag("perché no")
        val plain = inventory.addItem("plain")
        inventory.tag(listOf(plain), tag)
        assertEquals(listOf(cafe), ids(SearchQuery("cafe")))
        assertEquals(listOf(cafe), ids(SearchQuery("CAFÉ")))
        assertEquals(listOf(plain), ids(SearchQuery("perche")))
    }

    /** search.md S4: every word must match, each in the name, a tag or the place path. */
    @Test
    fun everyWordMustMatchSomewhere() = run {
        val winter = inventory.addTag("winter")
        val scarf = inventory.addItem("wool scarf")
        val socks = inventory.addItem("wool socks")
        inventory.tag(listOf(scarf), winter)
        assertEquals(listOf(scarf), ids(SearchQuery("wool winter")))
        assertEquals(setOf(scarf, socks), ids(SearchQuery("  wool  ")).toSet())
        assertEquals(emptyList(), ids(SearchQuery("wool summer")))
    }

    /** Plan, Task 14: words match the place path, any part of it, as well as the name and tags. */
    @Test
    fun placePathWordsMatch() = run {
        val home = inventory.addPlace("Home", isSite = true)
        val bathroom = inventory.addPlace("Bathroom", home)
        val cabinet = inventory.addPlace("Cabinet under the sink", bathroom)
        val kitchen = inventory.addPlace("Kitchen", home)
        val bleach = inventory.addItem("Bleach")
        val other = inventory.addItem("bleach spray")
        inventory.moveItems(listOf(bleach), cabinet)
        inventory.moveItems(listOf(other), kitchen)
        assertEquals(listOf(bleach), ids(SearchQuery("bathroom bleach")))
        assertEquals(setOf(bleach, other), ids(SearchQuery("home bleach")).toSet())
        assertEquals(listOf(bleach), ids(SearchQuery("sink")))
        assertEquals(emptyList(), ids(SearchQuery("garage bleach")))
    }

    /** R11's move part (Task 14): twelve winter clothes found by their tag and moved in one selection. */
    @Test
    fun seasonalSwapMovesTheWinterClothes() = run {
        val wardrobe = inventory.addPlace("Wardrobe")
        val cellar = inventory.addPlace("Cellar")
        val unit = inventory.addPlace("Shelving unit", cellar)
        val shelf = inventory.addPlace("Shelf 3", unit)
        val winter = inventory.addTag("winter")
        val clothes = List(12) { inventory.addItem("winter thing $it") }
        val summer = inventory.addItem("summer dress")
        inventory.tag(clothes, winter)
        inventory.moveItems(clothes + summer, wardrobe)

        val found = ids(SearchQuery(tagIds = setOf(winter)))
        assertEquals(clothes.toSet(), found.toSet())
        inventory.moveItems(found, shelf)

        clothes.forEach { assertEquals(shelf, inventory.getItem(it)?.placeId) }
        assertEquals(wardrobe, inventory.getItem(summer)?.placeId)
        assertEquals(12, ids(SearchQuery("cellar")).size)
    }

    /** R81: a parent tag's name finds the items of its sub-tags. */
    @Test
    fun parentTagFindsSubTagItems() = run {
        val sewing = inventory.addTag("sewing")
        val red = inventory.addTag("red skirt", sewing)
        val item = inventory.addItem("zip")
        inventory.tag(listOf(item), red)
        inventory.addItem("pins")
        assertEquals(listOf(item), ids(SearchQuery("sewing")))
    }

    @Test
    fun tagFilterIncludesSubTags() = run {
        val sewing = inventory.addTag("sewing")
        val red = inventory.addTag("red skirt", sewing)
        val other = inventory.addTag("garden")
        val a = inventory.addItem("pins")
        val b = inventory.addItem("zip")
        val c = inventory.addItem("rake")
        inventory.addItem("untagged")
        inventory.tag(listOf(a), sewing)
        inventory.tag(listOf(b), red)
        inventory.tag(listOf(c), other)
        assertEquals(setOf(a, b), ids(SearchQuery(tagIds = setOf(sewing))).toSet())
    }

    @Test
    fun twoTagFiltersMeanBoth() = run {
        val sewing = inventory.addTag("sewing")
        val red = inventory.addTag("red skirt", sewing)
        val winter = inventory.addTag("winter")
        val both = inventory.addItem("wool thread")
        val viaChild = inventory.addItem("red scarf")
        val onlySewing = inventory.addItem("pins")
        val onlyWinter = inventory.addItem("boots")
        inventory.tag(listOf(both), sewing)
        inventory.tag(listOf(both, viaChild, onlyWinter), winter)
        inventory.tag(listOf(viaChild), red)
        inventory.tag(listOf(onlySewing), sewing)
        assertEquals(setOf(both, viaChild), ids(SearchQuery(tagIds = setOf(sewing, winter))).toSet())
    }

    @Test
    fun unplacedOnlyLeavesOutPlacedAndAway() = run {
        val place = inventory.addPlace("shelf")
        val placed = inventory.addItem("placed")
        val away = inventory.addItem("away")
        val loose = inventory.addItem("loose")
        inventory.placeItem(placed, place)
        inventory.placeItem(away, place) // only a placed item can be taken out (R30)
        inventory.setAway(away, true)
        assertEquals(listOf(loose), ids(SearchQuery(unplacedOnly = true)))
    }

    @Test
    fun suggestedTagDoesNotMatch() = run {
        val item = inventory.addItem("zip")
        val tag = inventory.suggestTag(item, "sewing")
        assertTrue(ids(SearchQuery("sewing")).isEmpty())
        assertTrue(ids(SearchQuery(tagIds = setOf(tag))).isEmpty())
        inventory.acceptSuggestion(item, tag)
        assertEquals(listOf(item), ids(SearchQuery("sewing")))
    }

    @Test
    fun resultsSortByNameIgnoringCase() = run {
        val b = inventory.addItem("b")
        val a = inventory.addItem("A")
        val c = inventory.addItem("c")
        assertEquals(listOf(a, b, c), ids(SearchQuery()))
    }

    @Test
    fun blankQueryListsEveryItem() = run {
        inventory.addItem("one")
        inventory.addItem("two")
        assertEquals(2, ids(SearchQuery("   ")).size)
    }

    @Test
    fun matchingTagsPutsPrefixFirst() = run {
        val kit = inventory.addTag("hand sewing kit")
        val sewing = inventory.addTag("sewing")
        inventory.addTag("garden")
        assertEquals(listOf(sewing, kit), inventory.matchingTags(" SEW ").map { it.id })
        assertEquals(emptyList(), inventory.matchingTags("  "))
        assertEquals(1, inventory.matchingTags("sew", limit = 1).size)
    }

    @Test
    fun subTagWalkStopsOnACycle() = run {
        val a = inventory.addTag("a")
        val b = inventory.addTag("b", a)
        val rows = db.tagDao().tags(listOf(a)).map { it.copy(parentId = b) }
        db.tagDao().putTags(rows)
        // The walk never suspends, so a coroutine timeout could not stop it: a thread with a deadline does.
        var found: Set<String>? = null
        val walk = thread(isDaemon = true) { found = runBlocking { inventory.subTagIds(a) } }
        walk.join(5_000)
        assertFalse(walk.isAlive, "subTagIds did not return within 5 s: the walk loops on a cycle")
        assertEquals(setOf(a, b), found)
    }

    /** R81 through two levels. */
    @Test
    fun parentNameFindsAGrandchildsItem() = run {
        val sewing = inventory.addTag("sewing")
        val red = inventory.addTag("red skirt", sewing)
        val hem = inventory.addTag("hem tape", red)
        val item = inventory.addItem("tape roll")
        inventory.tag(listOf(item), hem)
        inventory.addItem("pins")
        assertEquals(listOf(item), ids(SearchQuery("sewing")))
        assertEquals(listOf(item), ids(SearchQuery(tagIds = setOf(sewing))))
    }

    /** R05 in the data layer: tag a few items with a new tag, then find them by it. */
    @Test
    fun projectFromATag() = run {
        val sewing = inventory.addTag("sewing")
        val items = List(4) { inventory.addItem("item $it") }
        inventory.tag(items, sewing)
        val red = inventory.addTag("red skirt")
        inventory.tag(items.take(2), red)
        assertEquals(items.take(2).toSet(), ids(SearchQuery("red skirt")).toSet())
    }

    /** The rows' tags line in one read: each asked item's accepted tags by name, a suggestion left out. */
    @Test
    fun tagsOfItemsReadsAcceptedTagsPerItem() = run {
        val sewing = inventory.addTag("sewing")
        val red = inventory.addTag("red skirt", sewing)
        val garden = inventory.addTag("garden")
        val pins = inventory.addItem("pins")
        val zip = inventory.addItem("zip")
        val rake = inventory.addItem("rake")
        val bare = inventory.addItem("buttons")
        inventory.tag(listOf(pins), sewing)
        inventory.tag(listOf(pins, zip), red)
        inventory.tag(listOf(rake), garden)
        inventory.suggestTag(zip, "garden")

        val found = inventory.tagsOfItems(listOf(pins, zip, bare, "no such item"))

        assertEquals(setOf(pins, zip, bare, "no such item"), found.keys)
        assertEquals(listOf("red skirt", "sewing"), found.getValue(pins).map { it.name })
        assertEquals(listOf(red), found.getValue(zip).map { it.id }, "the suggested garden is not on the row")
        assertEquals(sewing, found.getValue(zip).single().parentId)
        assertEquals(emptyList(), found.getValue(bare))
        assertEquals(emptyList(), found.getValue("no such item"))
        assertFalse(rake in found)
    }

    /** More items than one read takes: every item still gets its tags, each tag read as the app reads it. */
    @Test
    fun tagsOfItemsReadsPastOneChunk() = run {
        val sewing = inventory.addTag("sewing")
        val red = inventory.addTag("red skirt", sewing)
        val items = (1..520).map { inventory.addItem("item $it") }
        inventory.tag(items.take(500), red)
        inventory.tag(items.drop(10), sewing)

        val found = inventory.tagsOfItems(items.reversed() + items.first())

        assertEquals(items.toSet(), found.keys)
        assertEquals(listOf("red skirt"), found.getValue(items[0]).map { it.name })
        assertEquals(listOf("red skirt", "sewing"), found.getValue(items[10]).map { it.name })
        assertEquals(listOf("sewing"), found.getValue(items[519]).map { it.name })
        assertEquals(sewing, found.getValue(items[499]).first().parentId)
    }

    /** Accents are ignored, as in Search itself: "caffe" suggests "caffè", first when it starts with what is typed. */
    @Test
    fun matchingTagsIgnoresAccents() = run {
        val corner = inventory.addTag("angolo caffè")
        val coffee = inventory.addTag("caffè")
        assertEquals(listOf(coffee, corner), inventory.matchingTags("caffe").map { it.id })
        assertEquals(listOf(coffee, corner), inventory.matchingTags("CAFFÈ").map { it.id })
    }
}
