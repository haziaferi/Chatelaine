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

class FieldsTest {

    private val dir: File = Files.createTempDirectory("chatelaine-fields").toFile().also { it.deleteOnExit() }
    private val open = openChatelaineDatabase(File(dir, DATABASE_NAME))
    private val db = open.database
    private var now = 1_000L
    private val clock = HybridClock("device-a", { now++ })
    private val writes = LocalWrites(db, clock)
    private val inventory = Inventory(db, writes)
    private val fields = Fields(db, writes)
    private val history = History(db, writes)

    @AfterTest
    fun close() = db.close()

    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }

    /** R44: a field of each type, on an item and on a place, is set and read back equal. */
    @Test
    fun eachTypeSurvivesItsRoundTrip() = run {
        val item = inventory.addItem("jar")
        val place = inventory.addPlace("shelf")
        val other = inventory.addItem("lid")
        for (owner in listOf(item, place)) {
            // Each field once by name: the place's set is named apart from the item's.
            val of = if (owner == item) "" else " (place)"
            val text = fields.define("note$of", FieldType.TEXT)
            val number = fields.define("weight$of", FieldType.NUMBER, unit = "kg")
            val date = fields.define("bought$of", FieldType.DATE)
            val choice = fields.define("colour$of", FieldType.CHOICE, multi = true, options = listOf("red", "blue"))
            val check = fields.define("fragile$of", FieldType.CHECKBOX)
            val link = fields.define("pairs with$of", FieldType.LINK, multi = true)
            val web = fields.define("manual$of", FieldType.WEB_LINK)

            val inputs = mapOf(
                text to FieldInput.Text("blue lid"),
                number to FieldInput.Number(2.5, "kg"),
                date to FieldInput.Date(2027, 4, 9),
                choice to FieldInput.Choice(fields.options(choice).map { it.id }),
                check to FieldInput.Check(true),
                link to FieldInput.Link(listOf(other, place)),
                web to FieldInput.Web("https://example.org/manual"),
            )
            for ((def, input) in inputs) {
                if (owner == item) fields.attachToItem(def, owner) else fields.attachToPlace(def, owner)
                fields.set(owner, def, input)
            }
            for ((def, input) in inputs) assertEquals(input, fields.get(owner, def))
            assertEquals(FieldType.entries.toSet(), inputs.keys.map { fields.getDef(it)!!.type }.toSet())
        }
    }

    /** R28: every item of a split has the fields and their values, each its own to change; the split's Undo leaves none. */
    @Test
    fun everyItemOfASplitKeepsTheFieldsAndTheirValues() = run {
        val cream = inventory.addItem("face cream")
        val shelf = inventory.addPlace("shelf")
        val cosmetics = inventory.addTag("cosmetics")
        inventory.tag(listOf(cream), cosmetics)
        inventory.setQuantity(cream, 3, approx = false)
        val inputs = linkedMapOf(
            fields.define("expires", FieldType.DATE, itemId = cream) to FieldInput.Date(2027, 4, 9),
            fields.define("shade", FieldType.TEXT, tagIds = listOf(cosmetics)) to FieldInput.Text("ivory"),
            fields.define("volume", FieldType.NUMBER, unit = "ml", itemId = cream) to FieldInput.Number(50.0, "ml"),
            fields.define("sealed", FieldType.CHECKBOX, itemId = cream) to FieldInput.Check(true),
            fields.define("goes with", FieldType.LINK, itemId = cream) to FieldInput.Link(listOf(shelf)),
            fields.define("page", FieldType.WEB_LINK, itemId = cream) to FieldInput.Web("https://example.org/cream"),
        )
        val skin = fields.define("skin", FieldType.CHOICE, options = listOf("dry", "oily"), itemId = cream)
        inputs[skin] = FieldInput.Choice(listOf(fields.options(skin).first().id))
        val empty = fields.define("opened on", FieldType.DATE, itemId = cream)
        for ((def, input) in inputs) fields.set(cream, def, input)
        val on = fields.fieldsFor(cream)
        val stored = db.fieldValueDao().allValues().size to db.fieldAttachDao().allAttaches().size

        val parts = inventory.splitItem(cream, 3)

        for (part in parts) {
            assertEquals(on, fields.fieldsFor(part), "fields of $part")
            assertEquals(fields.addedAlone(cream), fields.addedAlone(part))
            for ((def, input) in inputs) assertEquals(input, fields.get(part, def))
            assertNull(fields.get(part, empty))
        }
        val expires = inputs.keys.first()
        fields.set(parts[1], expires, FieldInput.Date(2028, 1, null))
        fields.detachFromItem(empty, parts[1])
        for (part in listOf(cream, parts[2])) {
            assertEquals(FieldInput.Date(2027, 4, 9), fields.get(part, expires))
            assertTrue(fields.fieldsFor(part).any { it.id == empty })
        }

        inventory.undoSplit(cream, parts.drop(1), 3, approx = false)

        assertEquals(stored, db.fieldValueDao().allValues().size to db.fieldAttachDao().allAttaches().size)
        assertEquals(on, fields.fieldsFor(cream))
        for ((def, input) in inputs) assertEquals(input, fields.get(cream, def))
    }

    /** R28: what the item keeps out of sight goes along: a value whose field is off it, a link to an item in the trash. */
    @Test
    fun aSplitCopiesWhatTheItemKeepsStored() = run {
        val cream = inventory.addItem("face cream")
        val box = inventory.addItem("box")
        val expires = fields.define("expires", FieldType.DATE, itemId = cream)
        val kept = fields.define("kept in", FieldType.LINK, itemId = cream)
        fields.set(cream, expires, FieldInput.Date(2027, 4, 9))
        fields.set(cream, kept, FieldInput.Link(listOf(box)))
        fields.detachFromItem(expires, cream)
        inventory.trashItem(box)

        val copy = inventory.splitItem(cream, 2).last()

        assertEquals(listOf(kept), fields.fieldsFor(copy).map { it.id })
        assertEquals(FieldInput.Link(emptyList()), fields.get(copy, kept))
        inventory.restoreFromTrash(box)
        fields.attachToItem(expires, copy)
        assertEquals(FieldInput.Link(listOf(box)), fields.get(copy, kept))
        assertEquals(FieldInput.Date(2027, 4, 9), fields.get(copy, expires))
    }

    /** R46: a field is made and put on its tags and its item or place in one write; one of them gone, none is made. */
    @Test
    fun aFieldIsMadeWhereItGoesOrNotAtAll() = run {
        val item = inventory.addItem("shirt")
        val place = inventory.addPlace("shelf")
        val clothes = inventory.addTag("clothes")
        val sized = fields.define("size", FieldType.TEXT, tagIds = listOf(clothes), itemId = item)
        val height = fields.define("height", FieldType.NUMBER, unit = "cm", placeId = place)
        assertEquals(listOf(sized), fields.fieldsFor(item).map { it.id })
        assertEquals(listOf(height), fields.fieldsForPlace(place).map { it.id })
        val other = inventory.addItem("jacket").also { inventory.tag(listOf(it), clothes) }
        assertEquals(listOf(sized), fields.fieldsFor(other).map { it.id })

        assertFailsWith<IllegalArgumentException> {
            fields.define("colour", FieldType.CHOICE, options = listOf("red"), tagIds = listOf(clothes), itemId = "gone")
        }
        assertNull(fields.named("colour"))
        assertEquals(listOf(sized), fields.fieldsFor(other).map { it.id })
    }

    /** R44: a month and year only stays a month and year. */
    @Test
    fun monthOnlyDateStaysMonthOnly() = run {
        val item = inventory.addItem("cheese")
        val def = fields.define("best before", FieldType.DATE)
        fields.attachToItem(def, item)
        fields.set(item, def, FieldInput.Date(2027, 4, null))
        val back = fields.get(item, def) as FieldInput.Date
        assertEquals(2027, back.year)
        assertEquals(4, back.month)
        assertNull(back.day)
        assertTrue("\"2027-04\"" in db.fieldValueDao().allValues().single().json)

        assertFailsWith<IllegalArgumentException> { FieldInput.Date(2027, 13, null) }
        assertFailsWith<IllegalArgumentException> { FieldInput.Date(2027, 0, null) }
        assertFailsWith<IllegalArgumentException> { FieldInput.Date(2027, 4, 31) }
        assertFailsWith<IllegalArgumentException> { FieldInput.Date(2027, 2, 29) }
        assertEquals(29, FieldInput.Date(2028, 2, 29).day)
    }

    /** R44, R122: renaming a choice changes its name and leaves its id, so a stored value still names it. */
    @Test
    fun renamedChoiceKeepsItsId() = run {
        val item = inventory.addItem("shirt")
        val def = fields.define("season", FieldType.CHOICE, multi = true, options = listOf("spring", "summer"))
        val summer = fields.options(def).first { it.name == "summer" }
        fields.attachToItem(def, item)
        fields.set(item, def, FieldInput.Choice(listOf(summer.id)))

        fields.renameOption(def, summer.id, "hot months")

        val after = fields.options(def)
        assertEquals(listOf("spring", "hot months"), after.map { it.name })
        assertEquals(summer.id, after.first { it.name == "hot months" }.id)
        assertFailsWith<IllegalArgumentException> { fields.renameOption(def, "no-such-option", "x") }
        assertFailsWith<IllegalArgumentException> { fields.set(item, def, FieldInput.Choice(listOf("no-such-option"))) }
        assertEquals(FieldInput.Choice(listOf(summer.id)), fields.get(item, def))
    }

    /** R45: the Inventory module's fields exist from the start, and none shows on an item until added to it. */
    @Test
    fun inventoryPresetsAreAddedToSingleItems() = run {
        fields.ensureInventoryPresets()
        fields.ensureInventoryPresets()
        val presets = fields.allDefs()
        assertEquals(listOf("expiry date", "months after opening", "opened on"), presets.map { it.name })
        val jar = inventory.addItem("jar")
        val lid = inventory.addItem("lid")
        assertTrue(fields.fieldsFor(jar).isEmpty())
        val expiry = presets.single { it.name == "expiry date" }.id
        fields.attachToItem(expiry, jar)
        assertEquals(listOf(expiry), fields.fieldsFor(jar).map { it.id })
        assertTrue(fields.fieldsFor(lid).isEmpty())
    }

    /** R46: a field on a tag is on every place carrying it or a sub-tag. */
    @Test
    fun tagFieldReachesTaggedPlaces() = run {
        val storage = inventory.addTag("storage")
        val cold = inventory.addTag("cold", parentId = storage)
        val fridge = inventory.addPlace("fridge")
        val shelf = inventory.addPlace("shelf")
        inventory.tagPlace(fridge, cold)
        val temperature = fields.define("temperature", FieldType.NUMBER, unit = "°C")
        fields.attachToTag(temperature, storage)
        assertEquals(listOf(temperature), fields.fieldsForPlace(fridge).map { it.id })
        assertTrue(fields.fieldsForPlace(shelf).isEmpty())
        fields.set(fridge, temperature, FieldInput.Number(4.0, "°C"))
        assertEquals(FieldInput.Number(4.0, "°C"), fields.get(fridge, temperature))
    }

    /** R46: a field added to one place is on that place only, and never on an item. */
    @Test
    fun fieldAddedToOnePlaceIsOnlyThere() = run {
        val attic = inventory.addPlace("attic")
        val cellar = inventory.addPlace("cellar")
        val jar = inventory.addItem("jar")
        val def = fields.define("key holder", FieldType.TEXT)
        fields.attachToPlace(def, attic)
        fields.attachToPlace(def, attic)
        assertEquals(1, db.fieldAttachDao().allAttaches().size)
        assertEquals(listOf(def), fields.fieldsForPlace(attic).map { it.id })
        assertTrue(fields.fieldsForPlace(cellar).isEmpty())
        assertTrue(fields.fieldsFor(jar).isEmpty())
        assertFailsWith<IllegalArgumentException> { fields.attachToPlace(def, "no-place") }
        Unit
    }

    /** A value goes only where its field is: on an item or a place the field is not on, it is refused. */
    @Test
    fun valueOnAFieldThatDoesNotApplyIsRefused() = run {
        val jar = inventory.addItem("jar")
        val shelf = inventory.addPlace("shelf")
        val def = fields.define("note", FieldType.TEXT)
        assertFailsWith<IllegalArgumentException> { fields.set(jar, def, FieldInput.Text("x")) }
        assertFailsWith<IllegalArgumentException> { fields.set(shelf, def, FieldInput.Text("x")) }
        fields.attachToItem(def, jar)
        assertFailsWith<IllegalArgumentException> { fields.set(shelf, def, FieldInput.Text("x")) }
        fields.set(jar, def, FieldInput.Text("x"))
        assertTrue(db.fieldValueDao().allValues().size == 1)
    }

    /** A link names items and places that exist: one that names nothing is refused, and nothing is stored. */
    @Test
    fun linkToAMissingRecordIsRefused() = run {
        val jar = inventory.addItem("jar")
        val lid = inventory.addItem("lid")
        val def = fields.define("pairs with", FieldType.LINK, multi = true)
        fields.attachToItem(def, jar)
        assertFailsWith<IllegalArgumentException> { fields.set(jar, def, FieldInput.Link(listOf(lid, "no-such-record"))) }
        assertNull(fields.get(jar, def))
        fields.set(jar, def, FieldInput.Link(listOf(lid)))
        assertEquals(FieldInput.Link(listOf(lid)), fields.get(jar, def))
    }

    /** An item in the trash is not a link target (R152). */
    @Test
    fun linkToATrashedItemIsRefused() = run {
        val jar = inventory.addItem("jar")
        val lid = inventory.addItem("lid")
        val def = fields.define("pairs with", FieldType.LINK)
        fields.attachToItem(def, jar)
        inventory.trashItem(lid)
        assertFailsWith<IllegalArgumentException> { fields.set(jar, def, FieldInput.Link(listOf(lid))) }
        inventory.restoreFromTrash(lid)
        fields.set(jar, def, FieldInput.Link(listOf(lid)))
        assertEquals(FieldInput.Link(listOf(lid)), fields.get(jar, def))
    }

    /** R152: a link to an item in the trash is not shown, and is still there when the item comes back. */
    @Test
    fun changingLinksKeepsOneToATrashedItem() = run {
        val jar = inventory.addItem("jar")
        val (lid, spoon, shelf) = Triple(inventory.addItem("lid"), inventory.addItem("spoon"), inventory.addPlace("shelf"))
        val def = fields.define("goes with", FieldType.LINK, multi = true)
        fields.attachToItem(def, jar)
        fields.addLink(jar, def, lid)
        fields.addLink(jar, def, spoon)
        inventory.trashItem(lid)

        assertEquals(LinkChange(jar, def, emptyList(), shelf, kept = listOf(lid, spoon)), fields.addLink(jar, def, shelf))
        assertEquals(FieldInput.Link(listOf(spoon, shelf)), fields.get(jar, def))
        inventory.restoreFromTrash(lid)
        assertEquals(FieldInput.Link(listOf(lid, spoon, shelf)), fields.get(jar, def))
        // One linked already stays once.
        assertEquals(LinkChange(jar, def, emptyList(), null, kept = listOf(lid, spoon, shelf)), fields.addLink(jar, def, spoon))
        assertEquals(FieldInput.Link(listOf(lid, spoon, shelf)), fields.get(jar, def))
    }

    /** Undo puts a link back where it was; one made since then stays. */
    @Test
    fun undoingARemovedLink() = run {
        val jar = inventory.addItem("jar")
        val (a, b, c) = Triple(inventory.addItem("a"), inventory.addItem("b"), inventory.addItem("c"))
        val def = fields.define("goes with", FieldType.LINK, multi = true)
        fields.attachToItem(def, jar)
        fields.set(jar, def, FieldInput.Link(listOf(a, b)))

        val change = fields.removeLink(jar, def, a)
        assertEquals(listOf(IndexedValue(0, a)), change.removed)
        fields.addLink(jar, def, c)
        fields.undoLinks(change)
        assertEquals(FieldInput.Link(listOf(a, b, c)), fields.get(jar, def))
    }

    /** A field of one pick: the new link takes the old one's place, and undoing puts the old one back. */
    @Test
    fun oneLinkIsReplaced() = run {
        val shelf = inventory.addPlace("shelf")
        val (a, b) = inventory.addItem("a") to inventory.addItem("b")
        val def = fields.define("refill", FieldType.LINK)
        fields.attachToPlace(def, shelf)
        assertEquals(LinkChange(shelf, def, emptyList(), a), fields.addLink(shelf, def, a))
        val change = fields.addLink(shelf, def, b)
        assertEquals(FieldInput.Link(listOf(b)), fields.get(shelf, def))
        fields.undoLinks(change)
        assertEquals(FieldInput.Link(listOf(a)), fields.get(shelf, def))

        // Another link made before Undo (an earlier value put back, the other device's) stays, alone.
        val c = inventory.addItem("c")
        val again = fields.addLink(shelf, def, b)
        fields.set(shelf, def, FieldInput.Link(listOf(c)))
        fields.undoLinks(again)
        assertEquals(FieldInput.Link(listOf(c)), fields.get(shelf, def))
        val off = fields.removeLink(shelf, def, c)
        fields.set(shelf, def, FieldInput.Link(listOf(a)))
        fields.undoLinks(off)
        assertEquals(FieldInput.Link(listOf(a)), fields.get(shelf, def))
    }

    /** A field changed from several links to one: the new link takes the place of all, and undoing puts them all back. */
    @Test
    fun severalLinksReplacedByOneComeBack() = run {
        val jar = inventory.addItem("jar")
        val ids = listOf("a", "b", "c").map { inventory.addItem(it) }
        val def = fields.define("goes with", FieldType.LINK, multi = true)
        fields.attachToItem(def, jar)
        fields.set(jar, def, FieldInput.Link(ids))
        fields.setMulti(def, false)
        val change = fields.addLink(jar, def, inventory.addItem("d"))
        assertEquals(1, (fields.get(jar, def) as FieldInput.Link).ids.size)
        fields.undoLinks(change)
        assertEquals(FieldInput.Link(ids), fields.get(jar, def))
    }

    /** What deleting a field takes away: nothing for one emptied, or whose link is gone for good. */
    @Test
    fun anEmptiedValueIsNotCounted() = run {
        val jar = inventory.addItem("jar")
        val lid = inventory.addItem("lid")
        val shelf = inventory.addPlace("shelf")
        val links = fields.define("goes with", FieldType.LINK, multi = true)
        val note = fields.define("note", FieldType.TEXT)
        fields.attachToItem(links, jar)
        fields.attachToItem(note, jar)
        fields.set(jar, note, FieldInput.Text("brass"))
        assertEquals(1, fields.valueCount(note))
        fields.set(jar, note, FieldInput.Text(""))
        assertEquals(0, fields.valueCount(note))

        fields.addLink(jar, links, lid)
        assertEquals(1, fields.valueCount(links))
        fields.removeLink(jar, links, lid)
        assertEquals(0, fields.valueCount(links))
        fields.addLink(jar, links, lid)
        inventory.trashItem(lid)
        assertEquals(1, fields.valueCount(links), "it comes back with the item")
        assertEquals(mapOf(lid to "lid", jar to "jar"), inventory.itemNames(listOf(lid, jar)))
        now = inventory.trash().single().trashedAt + 30 * DAY_MILLIS
        assertEquals(0, fields.valueCount(links), "its days are over, though a sync folder keeps it a week more")
        assertEquals(mapOf(jar to "jar"), inventory.itemNames(listOf(lid, jar)))
        fields.removeLink(jar, links, lid)
        fields.addLink(jar, links, shelf)
        inventory.deletePlace(shelf)
        assertEquals(0, fields.valueCount(links))
    }

    /**
     * fields.md `deleteFieldBodyTrash`: a value only an item in the trash holds is known, though not counted; not one
     * emptied, nor that of an item no restore can bring back any more.
     */
    @Test
    fun aValueOfAnItemInTheTrashIsKnown() = run {
        val note = fields.define("note", FieldType.TEXT)
        val shelf = fields.define("shelf", FieldType.CHOICE, options = listOf("top"))
        val top = fields.options(shelf).single().id
        val jar = inventory.addItem("jar")
        listOf(note, shelf).forEach { fields.attachToItem(it, jar) }
        fields.set(jar, note, FieldInput.Text("brass"))
        fields.set(jar, shelf, FieldInput.Choice(listOf(top)))
        assertFalse(fields.trashHoldsValues(note, now), "not in the trash")

        inventory.trashItem(jar)
        val at = inventory.trash().single().trashedAt
        assertEquals(0, fields.valueCount(note))
        assertTrue(fields.trashHoldsValues(note, at))
        assertTrue(fields.trashHoldsValues(note, at + 30 * DAY_MILLIS - 1))
        assertFalse(fields.trashHoldsValues(note, at + 30 * DAY_MILLIS), "its days are over")
        assertEquals(setOf(top), fields.choicesInUse(shelf, at))
        assertEquals(emptySet(), fields.choicesInUse(shelf, at + 30 * DAY_MILLIS))

        inventory.restoreFromTrash(jar)
        fields.set(jar, note, FieldInput.Text(""))
        inventory.trashItem(jar)
        assertFalse(fields.trashHoldsValues(note, inventory.trash().single().trashedAt), "emptied")
    }

    /** R44: a number, a date and a web link can be emptied; the other types take no empty text. */
    @Test
    fun aValueIsEmptied() = run {
        val jar = inventory.addItem("jar")
        val held = mapOf(
            FieldType.NUMBER to FieldInput.Number(5.0, "kg"), FieldType.DATE to FieldInput.Date(2027, 3, 31),
            FieldType.WEB_LINK to FieldInput.Web("https://example.org"),
        )
        for ((type, value) in held) {
            val def = fields.define("a ${type.name}", type).also { fields.attachToItem(it, jar) }
            fields.set(jar, def, value)
            fields.set(jar, def, FieldInput.EMPTIED)
            assertEquals(FieldInput.EMPTIED, fields.get(jar, def))
            assertEquals(0, fields.valueCount(def))
            assertFailsWith<IllegalArgumentException> { fields.set(jar, def, FieldInput.Text("soon")) }
            // Among its earlier values the one before is there to be put back.
            history.restore(history.earlierFieldValues(jar, def).single())
            assertEquals(value, fields.get(jar, def))
        }
        for (type in listOf(FieldType.CHOICE, FieldType.CHECKBOX, FieldType.LINK)) {
            val def = fields.define("a ${type.name}", type).also { fields.attachToItem(it, jar) }
            assertFailsWith<IllegalArgumentException> { fields.set(jar, def, FieldInput.EMPTIED) }
        }
    }

    /** R46: what can be taken off is what only this item or place has; off and on again, it holds what it held. */
    @Test
    fun aFieldAddedAloneComesOffWithItsValueKept() = run {
        val wearable = inventory.addTag("wearable")
        val coat = inventory.addItem("coat")
        val shelf = inventory.addPlace("shelf")
        inventory.tag(listOf(coat), inventory.addTag("coats", wearable))
        inventory.tagPlace(shelf, wearable)
        val size = fields.define("size", FieldType.NUMBER, tagIds = listOf(wearable))
        val brand = fields.define("brand", FieldType.TEXT, itemId = coat)
        fields.attachToPlace(brand, shelf)
        assertEquals(setOf(brand), fields.addedAlone(coat))
        assertEquals(setOf(brand), fields.addedAlone(shelf))
        // Added to the item as well as to its tag: without the first it would still be there.
        fields.attachToItem(size, coat)
        assertEquals(setOf(brand), fields.addedAlone(coat))

        fields.set(coat, brand, FieldInput.Text("Acme"))
        fields.detachFromItem(brand, coat)
        assertEquals(listOf(size), fields.fieldsFor(coat).map { it.id })
        assertEquals(setOf(brand), fields.addedAlone(shelf))
        fields.attachToItem(brand, coat)
        assertEquals(FieldInput.Text("Acme"), fields.get(coat, brand))
    }

    @Test
    fun aLinkThatCannotBeIsRefused() = run {
        val jar = inventory.addItem("jar")
        val lid = inventory.addItem("lid")
        val def = fields.define("goes with", FieldType.LINK, multi = true)
        val text = fields.define("note", FieldType.TEXT)
        assertFailsWith<IllegalArgumentException>("not on the item") { fields.addLink(jar, def, lid) }
        fields.attachToItem(def, jar)
        fields.attachToItem(text, jar)
        assertFailsWith<IllegalArgumentException>("itself") { fields.addLink(jar, def, jar) }
        assertFailsWith<IllegalArgumentException>("nothing there") { fields.addLink(jar, def, "no-such-record") }
        assertFailsWith<IllegalArgumentException>("not a link field") { fields.addLink(jar, text, lid) }
        inventory.trashItem(lid)
        assertFailsWith<IllegalArgumentException>("in the trash") { fields.addLink(jar, def, lid) }
        assertNull(fields.get(jar, def))
    }

    /** R46: a field on every item is not on places. */
    @Test
    fun everyItemPresetIsNotOnPlaces() = run {
        val def = fields.define("category", FieldType.CHOICE)
        db.fieldAttachDao().putAttaches(listOf(FieldAttachEntity(
            attachId(def, "every"), def, null, null, null, true, 1L, "device-a",
        )))
        val jar = inventory.addItem("jar")
        val shelf = inventory.addPlace("shelf")
        assertEquals(listOf(def), fields.fieldsFor(jar).map { it.id })
        assertTrue(fields.fieldsForPlace(shelf).isEmpty())
        assertFailsWith<IllegalArgumentException> { fields.set(shelf, def, FieldInput.Choice(emptyList())) }
        Unit
    }

    /** R46: a field on "wearable" reaches an item tagged only with a sub-tag, however deep. */
    @Test
    fun tagFieldReachesSubTagItems() = run {
        val wearable = inventory.addTag("wearable")
        val footwear = inventory.addTag("footwear", wearable)
        val shoes = inventory.addTag("shoes", footwear)
        val size = fields.define("size", FieldType.TEXT)
        fields.attachToTag(size, wearable)
        val item = inventory.addItem("boots")
        val bare = inventory.addItem("spoon")
        assertTrue(fields.fieldsFor(item).isEmpty())

        inventory.tag(listOf(item), shoes)

        assertEquals(listOf(size), fields.fieldsFor(item).map { it.id })
        assertTrue(fields.fieldsFor(bare).isEmpty())
        // Carrying both the tag and its sub-tag gives the field once.
        inventory.tag(listOf(item), wearable)
        assertEquals(listOf(size), fields.fieldsFor(item).map { it.id })
    }

    /** R46: tag cycles from two devices must not hang the walk. */
    @Test
    fun ancestorWalkSurvivesATagCycle() = run {
        val a = inventory.addTag("a")
        val b = inventory.addTag("b", a)
        writes.edit(TAG, a, PARENT) { mapOf("parentId" to b) }
        val def = fields.define("size", FieldType.TEXT)
        fields.attachToTag(def, a)
        val item = inventory.addItem("thing")
        inventory.tag(listOf(item), b)
        assertEquals(listOf(def), fields.fieldsFor(item).map { it.id })
    }

    /** R46: a field added to one item is on that item only. */
    @Test
    fun fieldOnOneItemOnlyThere() = run {
        val a = inventory.addItem("a")
        val b = inventory.addItem("b")
        val def = fields.define("serial", FieldType.TEXT)
        fields.attachToItem(def, a)
        fields.attachToItem(def, a)
        assertEquals(listOf(def), fields.fieldsFor(a).map { it.id })
        assertTrue(fields.fieldsFor(b).isEmpty())
        assertEquals(1, db.fieldAttachDao().allAttaches().size)
    }

    /** R45: the table's fourteen rows. */
    @Test
    fun presetsMatchR45() {
        assertEquals(14, Presets.ALL.size)
        assertEquals(14, Presets.ALL.map { it.module to it.key }.toSet().size)
        assertEquals(
            mapOf("inventory" to 3, "wardrobe" to 7, "pantry" to 2, "shopping" to 2),
            Presets.ALL.groupingBy { it.module }.eachCount(),
        )
        val unit = Presets.ALL.single { it.module == "pantry" && it.key == "counting_unit" }
        assertEquals(listOf("grams", "millilitres", "pieces", "packs"), unit.choices)
        assertTrue(unit.fixedChoices)
        assertFalse(unit.multi)
        val laundry = Presets.ALL.single { it.key == "laundry" }
        assertEquals(listOf("clean", "worn", "in the wash"), laundry.choices)
        assertTrue(laundry.fixedChoices)
        assertEquals(setOf("counting_unit", "laundry"), Presets.ALL.filter { it.fixedChoices }.map { it.key }.toSet())
        val season = Presets.ALL.single { it.key == "season" }
        assertEquals(listOf("spring", "summer", "autumn", "winter"), season.choices)
        assertTrue(season.multi)
        val months = Presets.ALL.single { it.key == "months_after_opening" }
        assertEquals(FieldType.NUMBER, months.type)
        assertEquals("months", months.unit)
        assertEquals(PresetAttach.EVERY_ITEM, Presets.ALL.single { it.key == "category" }.attaches)
        assertEquals(PresetAttach.WEARABLE_TAG, Presets.ALL.single { it.key == "size" }.attaches)

        // Every row: module/key, type, unit, several picks, first choices, fixed choices, where it attaches.
        class Row9(
            val key: String, val type: FieldType, val unit: String?, val multi: Boolean,
            val choices: List<String>, val fixed: Boolean, val attaches: PresetAttach,
        )
        val s = PresetAttach.SINGLE_ITEMS
        val w = PresetAttach.WEARABLE_TAG
        val c = PresetAttach.CONSUMABLE_TAG
        val none = emptyList<String>()
        val expected = mapOf(
            "inventory/expiry_date" to Row9("expiry_date", FieldType.DATE, null, false, none, false, s),
            "inventory/opened_on" to Row9("opened_on", FieldType.DATE, null, false, none, false, s),
            "inventory/months_after_opening" to
                Row9("months_after_opening", FieldType.NUMBER, "months", false, none, false, s),
            "wardrobe/size" to Row9("size", FieldType.TEXT, null, false, none, false, w),
            "wardrobe/colour" to Row9("colour", FieldType.CHOICE, null, true, none, false, w),
            "wardrobe/material" to Row9("material", FieldType.CHOICE, null, true, none, false, w),
            "wardrobe/season" to Row9("season", FieldType.CHOICE, null, true, season.choices, false, w),
            "wardrobe/occasion" to Row9("occasion", FieldType.CHOICE, null, true, none, false, w),
            "wardrobe/last_worn" to Row9("last_worn", FieldType.DATE, null, false, none, false, w),
            "wardrobe/laundry" to Row9("laundry", FieldType.CHOICE, null, false, laundry.choices, true, w),
            "pantry/counting_unit" to Row9("counting_unit", FieldType.CHOICE, null, false, unit.choices, true, c),
            "pantry/minimum_stock" to Row9("minimum_stock", FieldType.NUMBER, null, false, none, false, c),
            "shopping/category" to
                Row9("category", FieldType.CHOICE, null, false, none, false, PresetAttach.EVERY_ITEM),
            "shopping/may_need_bag" to
                Row9("may_need_bag", FieldType.CHECKBOX, null, false, none, false, PresetAttach.SINGLE_ITEMS_AND_WISHES),
        )
        for (p in Presets.ALL) {
            val e = expected.getValue("${p.module}/${p.key}")
            assertEquals(e.type, p.type, p.key)
            assertEquals(e.unit, p.unit, p.key)
            assertEquals(e.multi, p.multi, p.key)
            assertEquals(e.choices, p.choices, p.key)
            assertEquals(e.fixed, p.fixedChoices, p.key)
            assertEquals(e.attaches, p.attaches, p.key)
        }
        assertEquals(expected.keys, Presets.ALL.map { "${it.module}/${it.key}" }.toSet())
    }

    /** A number needs no unit, and a preset made twice, here or on another device, is one field. */
    @Test
    fun numberWithoutUnitAndPresetWithOneId() = run {
        val item = inventory.addItem("flour")
        val stock = fields.define("minimum", FieldType.NUMBER)
        fields.attachToItem(stock, item)
        fields.set(item, stock, FieldInput.Number(3.0, null))
        assertEquals(FieldInput.Number(3.0, null), fields.get(item, stock))

        val preset = Presets.ALL.single { it.key == "counting_unit" }
        val first = fields.definePreset(preset)
        val second = fields.definePreset(preset)
        assertEquals(first, second)
        assertEquals(1, db.fieldDefDao().allDefs().count { it.presetKey == "counting_unit" })
        assertEquals(4, fields.options(first).size)
    }

    /** A field refuses a value of another type, several picks where it takes one, duplicate choices, unknown owners. */
    @Test
    fun refusals() = run {
        val item = inventory.addItem("hat")
        val text = fields.define("note", FieldType.TEXT)
        val one = fields.define("size", FieldType.CHOICE, options = listOf("s", "m", "l"))
        val oneLink = fields.define("twin", FieldType.LINK)
        for (def in listOf(text, one, oneLink)) fields.attachToItem(def, item)
        val ids = fields.options(one).map { it.id }
        assertFailsWith<IllegalArgumentException> { fields.set(item, text, FieldInput.Check(true)) }
        assertFailsWith<IllegalArgumentException> { fields.set(item, one, FieldInput.Choice(ids.take(2))) }
        assertFailsWith<IllegalArgumentException> { fields.set(item, oneLink, FieldInput.Link(listOf(item, item))) }
        assertFailsWith<IllegalArgumentException> { fields.set("no-owner", text, FieldInput.Text("x")) }
        assertFailsWith<IllegalArgumentException> {
            fields.define("bad", FieldType.CHOICE, options = listOf("a", " A "))
        }
        assertEquals("kg", fields.getDef(fields.define("w", FieldType.NUMBER, unit = " kg "))?.unit)
    }

    /** R46: a field attached to every item is on each, read through the attach row (nothing makes one yet). */
    @Test
    fun everyItemFieldIsOnEveryItem() = run {
        val def = fields.define("category", FieldType.CHOICE)
        db.fieldAttachDao().putAttaches(listOf(FieldAttachEntity(
            attachId(def, "every"), def, null, null, null, true, 1L, "device-a",
        )))
        val a = inventory.addItem("a")
        val b = inventory.addItem("b")
        assertEquals(listOf(def), fields.fieldsFor(a).map { it.id })
        assertEquals(listOf(def), fields.fieldsFor(b).map { it.id })
    }

    /** R152: deleting an item takes its values, and the attachments to it, with it. */
    @Test
    fun deletingAnItemPurgesItsFieldRows() = run {
        val item = inventory.addItem("lamp")
        val def = fields.define("note", FieldType.TEXT)
        fields.attachToItem(def, item)
        fields.set(item, def, FieldInput.Text("x"))
        val rows = listOf(valueId(item, def), attachId(def, "item:$item"))

        inventory.deleteItem(item)

        assertTrue(db.fieldValueDao().allValues().isEmpty())
        assertTrue(db.fieldAttachDao().allAttaches().isEmpty())
        assertTrue(db.syncDao().purges().map { it.id }.containsAll(rows))
    }

    /** R55: A adds a choice while B renames another; after the merge both changes are there. */
    @Test
    fun concurrentOptionEditsBothSurvive() = run {
        val def = fields.define("colour", FieldType.CHOICE, multi = true, options = listOf("red", "blue"))
        val red = fields.options(def).first { it.name == "red" }
        fields.addOption(def, "green")
        val row = db.syncedTables().getValue(FIELD_OPTION).load(listOf(red.id)).single()
        val theirs = row.edit(NAME, com.hazia.chatelaine.core.sync.Stamp(5_000, "device-b"), mapOf("name" to "crimson"))
        writes.write(mapOf(FIELD_OPTION to listOf(red.id))) { store ->
            writes.merger.import(store, listOf(theirs), emptyMap())
        }

        assertEquals(listOf("crimson", "blue", "green"), fields.options(def).map { it.name })
        assertEquals(red.id, fields.options(def).first().id)
    }

    /** A choice list has each name once: adding or renaming to a name it has is refused. */
    @Test
    fun choiceNamesStayUnique() = run {
        val def = fields.define("colour", FieldType.CHOICE, options = listOf("red", "blue"))
        val red = fields.options(def).first { it.name == "red" }
        assertFailsWith<IllegalArgumentException> { fields.addOption(def, " BLUE ") }
        assertFailsWith<IllegalArgumentException> { fields.renameOption(def, red.id, "Blue") }
        fields.renameOption(def, red.id, "RED")
        assertEquals(listOf("RED", "blue"), fields.options(def).map { it.name })
    }

    /** R152: deleting a place takes its values with it. */
    @Test
    fun deletingAPlacePurgesItsValues() = run {
        val place = inventory.addPlace("shelf")
        val def = fields.define("note", FieldType.TEXT)
        fields.attachToPlace(def, place)
        fields.set(place, def, FieldInput.Text("x"))

        inventory.deletePlace(place)

        assertTrue(db.fieldValueDao().allValues().isEmpty())
        assertTrue(valueId(place, def) in db.syncDao().purges().map { it.id })
        assertTrue(db.fieldAttachDao().attachesToPlace(place).isEmpty(), "the place's attachments go too")
        assertTrue(attachId(def, "place:$place") in db.syncDao().purges().map { it.id })
    }

    /** R45: the choices of the counting unit and of laundry can be renamed, not added to or removed. */
    @Test
    fun fixedChoicesCanBeRenamedNotRemoved() = run {
        val def = fields.definePreset(Presets.ALL.single { it.key == "counting_unit" })
        val grams = fields.options(def).first { it.name == "grams" }

        assertFailsWith<IllegalArgumentException> { fields.removeOption(def, grams.id) }
        assertFailsWith<IllegalArgumentException> { fields.addOption(def, "bunches") }
        fields.renameOption(def, grams.id, "g")
        assertEquals(listOf("g", "millilitres", "pieces", "packs"), fields.options(def).map { it.name })
        assertEquals(grams.id, fields.options(def).first().id)

        // A choice list that is not fixed takes both.
        val season = fields.definePreset(Presets.ALL.single { it.key == "season" })
        val extra = fields.addOption(season, "monsoon")
        fields.removeOption(season, extra)
        assertEquals(listOf("spring", "summer", "autumn", "winter"), fields.options(season).map { it.name })
    }

    /** fields.md decision 3: no two fields alike by name, case and outer spaces aside, made or renamed. */
    @Test
    fun aNameIsTakenOnce() = run {
        fields.ensureInventoryPresets()
        val brand = fields.define("Brand", FieldType.TEXT)
        assertEquals("Brand", assertFailsWith<FieldNameTaken> { fields.define("  brand ", FieldType.TEXT) }.taken)
        assertFailsWith<FieldNameTaken> { fields.define("Expiry date", FieldType.DATE) }
        val maker = fields.define("Maker", FieldType.TEXT)
        assertFailsWith<FieldNameTaken> { fields.rename(maker, "BRAND") }
        fields.rename(brand, "brand")
        assertEquals("brand", fields.getDef(brand)?.name)
        assertEquals(maker, fields.named("maker ")?.id)
    }

    /** fields.md decisions 3 and 5: a date's form and a number's unit are set when made and changed later. */
    @Test
    fun theTypeSettingsChange() = run<Unit> {
        val bought = fields.define("bought", FieldType.DATE, monthYear = true)
        assertTrue(fields.getDef(bought)!!.monthYear)
        fields.setMonthYear(bought, false)
        assertFalse(fields.getDef(bought)!!.monthYear)
        assertFailsWith<IllegalArgumentException> { fields.define("note", FieldType.TEXT, monthYear = true) }

        val weight = fields.define("weight", FieldType.NUMBER)
        fields.setUnit(weight, "kg")
        assertEquals("kg", fields.getDef(weight)?.unit)
        fields.setUnit(weight, " ")
        assertNull(fields.getDef(weight)?.unit)
        assertFailsWith<IllegalArgumentException> { fields.setUnit(bought, "kg") }

        val colour = fields.define("colour", FieldType.CHOICE, options = listOf("red"))
        fields.setMulti(colour, true)
        assertTrue(fields.getDef(colour)!!.multi)
        assertFailsWith<IllegalArgumentException> { fields.setMulti(weight, true) }
    }

    /** fields.md decisions 5 and 7: where a field goes, taken off and put back; each choice's count. */
    @Test
    fun whereAFieldGoesAndItsCounts() = run {
        val clothes = inventory.addTag("clothes")
        val hat = inventory.addItem("hat")
        val scarf = inventory.addItem("scarf")
        val box = inventory.addPlace("box")
        val colour = fields.define("colour", FieldType.CHOICE, multi = true, options = listOf("red", "blue"))
        val (red, blue) = fields.options(colour).map { it.id }
        fields.attachToTag(colour, clothes)
        fields.attachToItem(colour, hat)
        fields.attachToItem(colour, scarf)
        fields.attachToPlace(colour, box)
        assertEquals(FieldTargets(listOf(clothes), listOf(hat, scarf).sorted(), listOf(box), false),
            fields.targets(colour).let { it.copy(itemIds = it.itemIds.sorted()) })
        fields.set(hat, colour, FieldInput.Choice(listOf(red, blue)))
        fields.set(scarf, colour, FieldInput.Choice(listOf(red)))
        assertEquals(mapOf(red to 2, blue to 1), fields.choiceCounts(colour))
        assertEquals(2, fields.valueCount(colour))

        fields.detachFromTag(colour, clothes)
        fields.detachFromItem(colour, scarf)
        fields.detachFromPlace(colour, box)
        assertEquals(FieldTargets(emptyList(), listOf(hat), emptyList(), false), fields.targets(colour))
        assertEquals(FieldInput.Choice(listOf(red)), fields.get(scarf, colour), "its value stays stored")

        fields.attachToItem(colour, scarf)
        assertTrue(fields.fieldsFor(scarf).any { it.id == colour }, "put back after it was taken off")
    }

    /** fields.md decision 8: a field goes with its choices, places and values; a module's preset is kept (R45). */
    @Test
    fun aFieldIsDeletedWhole() = run<Unit> {
        fields.ensureInventoryPresets()
        val hat = inventory.addItem("hat")
        val colour = fields.define("colour", FieldType.CHOICE, options = listOf("red"))
        fields.attachToItem(colour, hat)
        fields.set(hat, colour, FieldInput.Choice(fields.options(colour).map { it.id }))

        fields.delete(colour)

        assertNull(fields.getDef(colour))
        assertTrue(fields.fieldsFor(hat).isEmpty())
        assertNull(fields.get(hat, colour))
        fields.define("colour", FieldType.TEXT)
        val expiry = fields.allDefs().single { it.presetKey == "expiry_date" }
        assertFailsWith<IllegalArgumentException> { fields.delete(expiry.id) }
    }

    /**
     * R45: a ready-made field is made when it is first picked, one field on every device, and is the person's own: it
     * can be deleted, and picked again after that.
     */
    @Test
    fun aReadyMadeFieldIsThePersonsOwn() = run {
        assertEquals(listOf("brand", "model", "purchase date"), Presets.READY_MADE.map { it.name })
        val brand = Presets.READY_MADE.first()
        val id = fields.definePreset(brand)
        assertEquals(id, fields.definePreset(brand))
        assertFalse(requireNotNull(fields.getDef(id)).ofModule)
        val hat = inventory.addItem("hat")
        fields.attachToItem(id, hat)
        fields.set(hat, id, FieldInput.Text("Acme"))

        fields.delete(id)
        assertEquals(null, fields.getDef(id))
        assertEquals(id, fields.definePreset(brand))
        fields.attachToItem(id, hat)
        assertEquals(null, fields.get(hat, id))
    }
}
