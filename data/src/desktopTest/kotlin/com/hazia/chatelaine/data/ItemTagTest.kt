package com.hazia.chatelaine.data

import com.hazia.chatelaine.core.sync.Group
import com.hazia.chatelaine.core.sync.HybridClock
import com.hazia.chatelaine.core.sync.Row
import com.hazia.chatelaine.core.sync.Stamp
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ItemTagTest {

    private val dir: File = Files.createTempDirectory("chatelaine-items").toFile().also { it.deleteOnExit() }
    private val open = openChatelaineDatabase(File(dir, DATABASE_NAME))
    private val db = open.database
    private var now = 1_000L
    private val clock = HybridClock("device-a", { now++ })
    private val inventory = Inventory(db, LocalWrites(db, clock))

    @AfterTest
    fun close() = db.close()

    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }

    /** R25, R29, R30: a name is all an item needs, and without a place it is unplaced. */
    @Test
    fun itemExistsWithNameOnlyAndIsUnplaced() = run {
        val id = inventory.addItem("scale remover")
        val item = assertNotNull(inventory.getItem(id))
        assertEquals("scale remover", item.name)
        assertEquals("", item.notes)
        assertNull(item.count)
        assertNull(item.placeId)
        assertEquals(ItemState.UNPLACED, inventory.state(id))
    }

    /**
     * A tag's name is its own among its siblings (owner, 2026-12-02): a new tag named as a tag with the same parent
     * (case and outer spaces ignored, as Search compares names, accented letters included) is refused, top level
     * included, and nothing is written. Under another parent the same name is a tag of its own ("fabric › red" and
     * "paint › red").
     */
    @Test
    fun aNewTagIsRefusedOnlyAmongItsSiblings() = run {
        val fabric = inventory.addTag("fabric")
        val paint = inventory.addTag("paint")
        inventory.addTag("Èlica")
        assertFailsWith<IllegalArgumentException> { inventory.addTag(" Fabric ") }
        assertFailsWith<IllegalArgumentException> { inventory.addTag("èlica") }
        val red = inventory.addTag("red", parentId = fabric)
        assertFailsWith<IllegalArgumentException> { inventory.addTag("RED", parentId = fabric) }
        val red2 = inventory.addTag("red", parentId = paint)
        // A top-level "red" has no sibling of that name either.
        val red3 = inventory.addTag("red")
        assertEquals(3, setOf(red, red2, red3).size)
        assertEquals(6, inventory.tags().size)
    }

    /** A rename that would match a sibling's name is refused; one matching a tag elsewhere is not. */
    @Test
    fun aRenameIsRefusedOnlyAmongItsSiblings() = run {
        val fabric = inventory.addTag("fabric")
        val paint = inventory.addTag("paint")
        val red = inventory.addTag("red", parentId = fabric)
        val blue = inventory.addTag("blue", parentId = fabric)
        val green = inventory.addTag("green", parentId = paint)
        assertFailsWith<IllegalArgumentException> { inventory.renameTag(blue, " Red") }
        assertFailsWith<IllegalArgumentException> { inventory.renameTag(paint, "FABRIC") }
        assertEquals("blue", inventory.getTag(blue)?.name)
        inventory.renameTag(green, "red")
        assertEquals("red", inventory.getTag(green)?.name)
        // Its own name, written otherwise, is not a sibling's.
        inventory.renameTag(red, "Red")
        assertEquals("Red", inventory.getTag(red)?.name)
    }

    /** R28: three identical headphones become three items of one. */
    @Test
    fun splitThreeHeadphonesIntoThree() = run {
        val drawer = inventory.addPlace("drawer")
        val id = inventory.addItem("headphones", drawer)
        inventory.setNotes(id, "wired")
        inventory.setQuantity(id, 3, approx = false)
        val tag = inventory.addTag("audio")
        inventory.tag(listOf(id), tag)

        val parts = inventory.splitItem(id, 3)

        assertEquals(3, parts.size)
        assertEquals(3, parts.toSet().size)
        for (part in parts) {
            val item = assertNotNull(inventory.getItem(part))
            assertEquals("headphones", item.name)
            assertEquals("wired", item.notes)
            assertEquals(drawer, item.placeId)
            assertEquals(1L, item.count)
            assertEquals(listOf(tag), inventory.tagsOf(part).map { it.id })
        }
    }

    /** R28, Task 13: an "about" count splits into any number of parts, each an exact count of 1; an exact count does not. */
    @Test
    fun anAboutCountSplitsIntoAPickedNumber() = run {
        val id = inventory.addItem("pins")
        inventory.setQuantity(id, 20, approx = true)

        val parts = inventory.splitItem(id, 3)

        assertEquals(3, parts.size)
        for (part in parts) {
            val item = assertNotNull(inventory.getItem(part))
            assertEquals(1L, item.count)
            assertFalse(item.approx)
        }
        val exact = inventory.addItem("thimble")
        inventory.setQuantity(exact, 4, approx = false)
        assertFailsWith<IllegalArgumentException> { inventory.splitItem(exact, 3) }
        assertEquals(4L, inventory.getItem(exact)?.count)
    }

    /** Task 13: undoing a split deletes the copies, with their tags, and gives the item back its count and About. */
    @Test
    fun undoSplitDeletesTheCopiesAndRestoresTheCount() = run {
        val id = inventory.addItem("pins")
        val tag = inventory.addTag("sewing")
        inventory.tag(listOf(id), tag)
        inventory.setQuantity(id, 20, approx = true)
        val parts = inventory.splitItem(id, 3)
        val copies = parts.drop(1)
        // One copy deleted meanwhile: the undo takes back the rest.
        inventory.deleteItem(copies[0])

        inventory.undoSplit(id, copies, 20, approx = true)

        assertEquals(listOf(id), inventory.items().map { it.id })
        val item = assertNotNull(inventory.getItem(id))
        assertEquals(20L, item.count)
        assertTrue(item.approx)
        assertEquals(listOf(id), inventory.itemsWith(tag).map { it.id })
    }

    /** R35: one parent, no cycles. */
    @Test
    fun tagHasOneParentAndNoCycles() = run {
        val a = inventory.addTag("a")
        val b = inventory.addTag("b")
        inventory.setParent(a, b)
        assertEquals(b, inventory.getTag(a)?.parentId)
        assertFailsWith<IllegalArgumentException> { inventory.setParent(b, a) }
        assertFailsWith<IllegalArgumentException> { inventory.setParent(a, a) }
        assertNull(inventory.getTag(b)?.parentId)
    }

    /** R05: many items at once. */
    @Test
    fun bulkTagAndUntagInOneCall() = run {
        val ids = listOf("skirt one", "skirt two", "skirt three").map { inventory.addItem(it) }
        val redSkirt = inventory.addTag("red skirt")

        inventory.tag(ids, redSkirt)
        inventory.tag(ids, redSkirt) // again: still one link each
        for (id in ids) assertEquals(listOf(redSkirt), inventory.tagsOf(id).map { it.id })
        assertEquals(3, db.itemTagDao().allLinks().size)

        inventory.untag(ids, redSkirt)
        for (id in ids) assertTrue(inventory.tagsOf(id).isEmpty())
        assertEquals(0, db.itemTagDao().allLinks().size)
    }

    /** What an Undo takes back: the items that did not have the tag as it was put on; a suggestion of it is not having it. */
    @Test
    fun taggingSaysWhichItemsGotTheTag() = run {
        val (had, offered, none) = listOf("skirt", "scarf", "coat").map { inventory.addItem(it) }
        val red = inventory.addTag("red")
        assertEquals(listOf(had), inventory.tag(listOf(had), red))
        inventory.suggestTag(offered, "red")

        assertEquals(setOf(offered, none), inventory.tag(listOf(had, offered, none, none), red).toSet())
        assertEquals(emptyList(), inventory.tag(listOf(had, offered, none), red))
    }

    /**
     * A tag page's "Add items…" saves its picks in one write (owner, 2026-12-06): the tag goes on some items and off
     * others; the parent an item also carries stays, since only this tag's links change.
     */
    @Test
    fun retagAddsAndRemovesInOneWrite() = run {
        val (thread, pins, zip) = listOf("Red thread", "Pins", "Zip").map { inventory.addItem(it) }
        val sewing = inventory.addTag("sewing")
        val redSkirt = inventory.addTag("red skirt", parentId = sewing)
        inventory.tag(listOf(thread), sewing)
        inventory.tag(listOf(thread, pins), redSkirt)

        inventory.retag(redSkirt, add = listOf(zip, pins), remove = listOf(thread))

        assertEquals(listOf(sewing), inventory.tagsOf(thread).map { it.id })
        assertEquals(listOf(redSkirt), inventory.tagsOf(pins).map { it.id })
        assertEquals(listOf(redSkirt), inventory.tagsOf(zip).map { it.id })
    }

    /** Nothing half done: an item gone before the save refuses the whole write, removals included. */
    @Test
    fun retagWithAMissingItemChangesNothing() = run {
        val (thread, pins) = listOf("Red thread", "Pins").map { inventory.addItem(it) }
        val redSkirt = inventory.addTag("red skirt")
        inventory.tag(listOf(thread), redSkirt)

        assertFailsWith<IllegalArgumentException> { inventory.retag(redSkirt, add = listOf(pins, "gone"), remove = listOf(thread)) }

        assertEquals(listOf(redSkirt), inventory.tagsOf(thread).map { it.id })
        assertTrue(inventory.tagsOf(pins).isEmpty())
    }

    /** R152: sub-tags move to the parent; items lose only that tag. */
    @Test
    fun deletingTagMovesSubTagsUp() = run {
        val crafts = inventory.addTag("crafts")
        val sewing = inventory.addTag("sewing", crafts)
        val redSkirt = inventory.addTag("red skirt", sewing)
        val season = inventory.addTag("summer")
        val item = inventory.addItem("skirt")
        inventory.tag(listOf(item), sewing)
        inventory.tag(listOf(item), redSkirt)
        inventory.tag(listOf(item), season)

        inventory.deleteTag(sewing)

        assertNull(inventory.getTag(sewing))
        assertEquals(crafts, inventory.getTag(redSkirt)?.parentId)
        assertEquals(setOf(redSkirt, season), inventory.tagsOf(item).map { it.id }.toSet())
        assertTrue(sewing in db.syncDao().purges().map { it.id })

        // A top-level tag's sub-tags become top-level.
        inventory.deleteTag(crafts)
        assertNull(inventory.getTag(redSkirt)?.parentId)
    }

    /**
     * R152, R151. Deleting a module's tag purges the tag and its links and nothing else: a value set through a
     * field attached to that tag stays in `field_value`, and reads as hidden, since the item no longer reaches the field.
     */
    @Test
    fun deletingModuleTagHidesNotDeletesValues() = run {
        val pantry = inventory.addModuleTag("pantry", "pantry")
        assertEquals("pantry", inventory.getTag(pantry)?.moduleKey)
        val other = inventory.addTag("kitchen")
        val item = inventory.addItem("rice")
        inventory.tag(listOf(item), pantry)
        inventory.tag(listOf(item), other)
        val fields = Fields(db, LocalWrites(db, clock))
        val shelf = fields.define("shelf life", FieldType.TEXT)
        fields.attachToTag(shelf, pantry)
        fields.set(item, shelf, FieldInput.Text("two years"))
        assertEquals(listOf(shelf), fields.fieldsFor(item).map { it.id })
        val linkIds = db.itemTagDao().linksOfItem(item).map { it.id }.toSet()
        val before = db.syncDao().purges().map { it.id }.toSet()
        val attachment = db.fieldAttachDao().allAttaches().single().id

        inventory.deleteTag(pantry)

        val kept = db.fieldValueDao().allValues().single()
        assertEquals(item, kept.ownerId)
        assertEquals(shelf, kept.defId)
        assertTrue(fields.fieldsFor(item).isEmpty(), "the field is hidden once its tag is gone")
        assertEquals(FieldInput.Text("two years"), fields.get(item, shelf))

        val purged = db.syncDao().purges().map { it.id }.toSet() - before
        val remaining = db.itemTagDao().linksOfItem(item).single().id
        assertEquals(2, linkIds.size)
        // The tag's attachment goes with it, on every device; the values stay.
        assertEquals(setOf(pantry, attachment) + (linkIds - remaining), purged)
        assertNotNull(inventory.getItem(item))
        assertEquals(listOf(other), inventory.tagsOf(item).map { it.id })
    }

    @Test
    fun deletedItemIsPurged() = run {
        val tag = inventory.addTag("tools")
        val id = inventory.addItem("drill")
        inventory.tag(listOf(id), tag)
        val link = db.itemTagDao().linksOfItem(id).single().id

        inventory.deleteItem(id)

        assertNull(inventory.getItem(id))
        val purged = db.syncDao().purges().map { it.id }
        assertTrue(id in purged)
        assertTrue(link in purged)
        assertNotNull(inventory.getTag(tag))
        assertTrue(db.itemTagDao().linksOfItem(id).isEmpty())
    }

    /** R38, R47. */
    @Test
    fun newDatabaseHasTheFiveDefaultKinds() = run {
        val kinds = inventory.kinds()
        assertEquals(listOf("function", "project", "season", "place-like", "other"), kinds.map { it.name })

        inventory.renameKind(kinds[0].id, "purpose")
        val extra = inventory.addKind("colour")
        inventory.deleteKind(kinds[4].id)
        assertEquals(listOf("purpose", "project", "season", "place-like", "colour"), inventory.kinds().map { it.name })

        // A tag of a deleted kind keeps no kind.
        val tag = inventory.addTag("blue")
        inventory.setKind(tag, extra)
        inventory.deleteKind(extra)
        assertNull(inventory.getTag(tag)?.kind)
        assertTrue(inventory.kinds().none { it.id == extra })
    }

    /** R39, R06: a suggestion belongs to one item's link; accepting it makes the link like one the person added. */
    @Test
    fun acceptedSuggestionLooksLikeAUserTag() = run {
        val item = inventory.addItem("laptop")
        val suggested = inventory.suggestTag(item, "PC")
        assertTrue(inventory.isSuggested(item, suggested))
        assertEquals(listOf(suggested), inventory.tagsOf(item).map { it.id })

        inventory.acceptSuggestion(item, suggested)

        val other = inventory.addItem("desktop")
        val own = inventory.addTag("own")
        inventory.tag(listOf(other), own)
        assertFalse(inventory.isSuggested(item, suggested))
        assertFalse(inventory.isSuggested(other, own))
        assertEquals(listOf(suggested), inventory.tagsOf(item).map { it.id })
    }

    @Test
    fun suggestingAnExistingTagNameRecordsASuggestionAndAcceptingStaysPerItem() = run {
        val pc = inventory.addTag("PC")
        val a = inventory.addItem("laptop")
        val b = inventory.addItem("tower")

        assertEquals(pc, inventory.suggestTag(a, "pc"))
        assertEquals(pc, inventory.suggestTag(b, "PC"))
        assertTrue(inventory.isSuggested(a, pc))
        assertTrue(inventory.isSuggested(b, pc))
        assertEquals(1, inventory.tags().size)

        inventory.acceptSuggestion(a, pc)

        assertFalse(inventory.isSuggested(a, pc))
        assertTrue(inventory.isSuggested(b, pc))
    }

    @Test
    fun untaggingASuggestedLinkLeavesNothingBehind() = run {
        val item = inventory.addItem("laptop")
        val pc = inventory.suggestTag(item, "PC")
        inventory.untag(listOf(item), pc)
        assertTrue(inventory.tagsOf(item).isEmpty())
        assertFalse(inventory.isSuggested(item, pc))
        assertEquals(0, db.itemTagDao().allLinks().size)
    }

    /** One row per pair, on every device and after an untag: the link's id comes from the pair. */
    @Test
    fun oneLinkRowPerPairEvenAfterUntagAndTagAgain() = run {
        val item = inventory.addItem("kettle")
        val tag = inventory.addTag("kitchen")
        inventory.tag(listOf(item), tag)
        val id = db.itemTagDao().linksOfItem(item).single().id
        assertEquals(id, linkId(item, tag)) // what another device computes for the same pair

        inventory.untag(listOf(item), tag)
        assertTrue(id in db.syncDao().purges().map { it.id })
        inventory.tag(listOf(item), tag)
        inventory.tag(listOf(item), tag)

        assertEquals(listOf(id), db.itemTagDao().allLinks().map { it.id })
        assertFalse(id in db.syncDao().purges().map { it.id }, "the purge of the earlier link must go")
    }

    @Test
    fun nameBasedIdMatchesTheKnownVersion5Value() {
        // RFC 4122 namespace DNS, name "python.org".
        assertEquals("886313e1-3b8a-5372-9b90-0c9aee199e5d", uuidV5("6ba7b810-9dad-11d1-80b4-00c04fd430c8", "python.org"))
    }

    /** A peer's first edit of a default kind is no clash: nothing is kept as lost. */
    @Test
    fun peerRenameOfADefaultKindMergesWithoutALostVersion() = run {
        val theirs = Row(TAG_KIND, "kind-function", mapOf(
            NAME to Group(Stamp(5_000, "device-b"), mapOf("name" to "purpose")),
            ORDER to Group(NEVER_WRITTEN, mapOf("position" to 0L)),
        ))
        val writes = LocalWrites(db, clock)
        writes.write(mapOf(TAG_KIND to listOf("kind-function"))) { store ->
            writes.merger.import(store, listOf(theirs), emptyMap())
        }
        assertEquals("purpose", inventory.kinds().first().name)
        assertTrue(db.syncDao().lost().isEmpty())
    }

    @Test
    fun readsMapAMissingParentOrKindToNull() = run {
        val tag = inventory.addTag("blue")
        val writes = LocalWrites(db, clock)
        writes.edit(TAG, tag, PARENT) { mapOf("parentId" to "no-such-tag") }
        writes.edit(TAG, tag, KIND) { mapOf("kind" to "no-such-kind") }

        assertNull(inventory.getTag(tag)?.parentId)
        assertNull(inventory.getTag(tag)?.kind)
        assertNull(inventory.tags().single().parentId)
    }

    @Test
    fun keptTogetherAndHomeAreGroupsOfTheirOwn() = run {
        val tag = inventory.addTag("tools")
        val row = db.syncedTables().getValue(TAG).load(listOf(tag)).single()
        assertEquals(setOf(NAME, PARENT, KIND, KEPT_TOGETHER, HOME, MODULE), row.groups.keys)
        assertEquals(setOf("kept"), row.groups.getValue(KEPT_TOGETHER).values.keys)
        assertEquals(setOf("homePlaceId"), row.groups.getValue(HOME).values.keys)
        assertTrue(HOME in KEEP_LOSER_GROUPS && KEPT_TOGETHER in KEEP_LOSER_GROUPS)
    }

    @Test
    fun tagNamesAreTrimmed() = run {
        val tag = inventory.addTag("  sewing  ")
        assertEquals("sewing", inventory.getTag(tag)?.name)
    }

    /**
     * tags.md decision 2, the sibling rule: a tag is not moved next to a sibling of its name (case and outer spaces
     * ignored), at the top level included; nothing is written. Moving it where it is now is no clash with itself.
     */
    @Test
    fun aMoveNextToASiblingOfTheSameNameIsRefused() = run {
        val fabric = inventory.addTag("fabric")
        val paint = inventory.addTag("paint")
        val red = inventory.addTag("red", fabric)
        inventory.addTag(" Red", paint)
        inventory.addTag("RED")
        assertFailsWith<IllegalArgumentException> { inventory.setParent(red, null) }
        assertFailsWith<IllegalArgumentException> { inventory.setParent(red, paint) }
        assertEquals(fabric, inventory.getTag(red)?.parentId)
        inventory.setParent(red, fabric)
        val blue = inventory.addTag("blue", fabric)
        inventory.setParent(blue, paint)
        assertEquals(paint, inventory.getTag(blue)?.parentId)
    }

    /**
     * R152, tags.md decision 5: what a delete would do, read before asking. The sub-tags move to the tag's parent;
     * the count is the items that carry the tag itself (a sub-tag's items and suggestions are not counted).
     */
    @Test
    fun deletePreviewSaysWhatMovesAndWhoLosesTheTag() = run {
        val crafts = inventory.addTag("crafts")
        val sewing = inventory.addTag("sewing", crafts)
        val skirt = inventory.addTag("red skirt", sewing)
        val kit = inventory.addTag("hand sewing kit", sewing)
        val items = List(5) { inventory.addItem("thing $it") }
        inventory.tag(items.take(4), sewing)
        inventory.tag(items.drop(3), skirt)
        inventory.suggestTag(items[4], "sewing")

        val preview = inventory.deletePreview(sewing)

        assertEquals(sewing, preview.tag.id)
        assertEquals(crafts, preview.parent?.id)
        assertEquals(listOf(kit, skirt), preview.moving.map { it.tag.id })
        assertTrue(preview.moving.all { it.newName == null && it.clash == null })
        assertEquals(4, preview.items)
        // Asking writes nothing.
        assertEquals(sewing, inventory.getTag(skirt)?.parentId)
    }

    /**
     * tags.md decision 4: a sub-tag that a delete would put next to a sibling of its name is renamed "red (fabric)",
     * the preview and the delete agreeing; a name taken that way too gets a number, and one sub-tag moving up beside
     * another of its name (two siblings of one name after a sync) is renamed as well.
     */
    @Test
    fun deleteRenamesASubTagThatWouldClash() = run {
        val fabric = inventory.addTag("fabric")
        val red = inventory.addTag("red", fabric)
        val blue = inventory.addTag("blue", fabric)
        val topRed = inventory.addTag("Red")
        val item = inventory.addItem("ribbon")
        inventory.tag(listOf(item), red)

        val preview = inventory.deletePreview(fabric)
        val moved = preview.moving.single { it.tag.id == red }
        assertEquals("red (fabric)", moved.newName)
        assertEquals("Red", moved.clash)
        assertNull(preview.moving.single { it.tag.id == blue }.newName)
        assertNull(preview.parent)

        inventory.deleteTag(fabric)

        assertEquals("red (fabric)", inventory.getTag(red)?.name)
        assertNull(inventory.getTag(red)?.parentId)
        assertEquals("blue", inventory.getTag(blue)?.name)
        assertEquals("Red", inventory.getTag(topRed)?.name)
        assertEquals(listOf(red), inventory.tagsOf(item).map { it.id })

        // Taken that way too: a number.
        val paint = inventory.addTag("paint")
        val red2 = inventory.addTag("red", paint)
        inventory.addTag("RED (paint)")
        assertEquals("red (paint) 2", inventory.deletePreview(paint).moving.single().newName)
        inventory.deleteTag(paint)
        assertEquals("red (paint) 2", inventory.getTag(red2)?.name)

        // Two sub-tags of one name (a sync brought them together) moving up at once.
        val wool = inventory.addTag("wool")
        val a = inventory.addTag("grey", wool)
        val b = inventory.addTag("black", wool)
        LocalWrites(db, clock).edit(TAG, b, NAME) { mapOf("name" to "Grey") }
        inventory.deleteTag(wool)
        val names = listOf(a, b).map { inventory.getTag(it)?.name }.toSet()
        assertEquals(2, names.size)
        assertTrue(names.any { it == "grey" || it == "Grey" })
        assertTrue(names.any { it == "grey (wool)" || it == "Grey (wool)" })
    }

    /**
     * tags.md decision 4: the delete question says what happens before it acts. A delete given the preview the person
     * saw is refused, changing nothing, when the renames or moves differ now (a clashing top-level tag synced in since);
     * the refusal carries the preview as it is now, and a delete with that one goes ahead. A changed item count alone
     * does not refuse it.
     */
    @Test
    fun aDeleteWithAStalePreviewIsRefused() = run {
        val fabric = inventory.addTag("fabric")
        val red = inventory.addTag("red", fabric)
        val item = inventory.addItem("ribbon")
        inventory.tag(listOf(item), fabric)
        val shown = inventory.deletePreview(fabric)
        assertNull(shown.moving.single().newName)

        val topRed = inventory.addTag("Red")
        val refused = assertFailsWith<DeletePreviewChanged> { inventory.deleteTag(fabric, shown) }
        assertEquals("red (fabric)", refused.now.moving.single().newName)
        assertNotNull(inventory.getTag(fabric))
        assertEquals(fabric, inventory.getTag(red)?.parentId)
        assertEquals("red", inventory.getTag(red)?.name)
        assertEquals(listOf(fabric), inventory.tagsOf(item).map { it.id })

        // A new sub-tag moving up, or one moved away, is a change too.
        val now = inventory.deletePreview(fabric)
        val blue = inventory.addTag("blue", fabric)
        assertFailsWith<DeletePreviewChanged> { inventory.deleteTag(fabric, now) }
        inventory.setParent(blue, topRed)

        // Only the item count changed: the delete goes ahead.
        inventory.tag(listOf(inventory.addItem("lace")), fabric)
        inventory.deleteTag(fabric, refused.now)
        assertNull(inventory.getTag(fabric))
        assertEquals("red (fabric)", inventory.getTag(red)?.name)
        assertNull(inventory.getTag(red)?.parentId)
    }

    /**
     * tags.md decision 5, R152: a tag is on nothing only with no item, place, field or sub-tag; an item in the trash is
     * not counted, a hidden field is. Asked about as one on nothing, it is not deleted once a sync has put it on an item.
     */
    @Test
    fun aTagIsOnNothingOnlyWithNothingThatUsesIt() = run {
        val fields = Fields(db, LocalWrites(db, clock))
        val crafts = inventory.addTag("crafts")
        fields.define("Technique", FieldType.TEXT, tagIds = listOf(crafts))
        val using = listOf<Pair<String, suspend (String) -> Unit>>(
            "an item" to { inventory.tag(listOf(inventory.addItem("pins")), it) },
            "a place" to { inventory.tagPlace(inventory.addPlace("box"), it) },
            "a field" to { fields.define("Size", FieldType.TEXT, tagIds = listOf(it)) },
            "a hidden field" to { fields.setHidden(fields.define("Colour", FieldType.TEXT, tagIds = listOf(it)), true) },
            "a sub-tag" to { inventory.addTag("red", it) },
        )
        for ((what, put) in using) {
            val tag = inventory.addTag("with $what", crafts)
            assertTrue(inventory.deletePreview(tag).empty, "before $what")
            put(tag)
            assertFalse(inventory.deletePreview(tag).empty, what)
        }

        val lace = inventory.addTag("lace")
        val old = inventory.addItem("old lace")
        inventory.tag(listOf(old), lace)
        inventory.trashItem(old)
        val asked = inventory.deletePreview(lace)
        assertTrue(asked.empty, "only an item in the trash")

        inventory.tag(listOf(inventory.addItem("ribbon")), lace)
        val refused = assertFailsWith<DeletePreviewChanged> { inventory.deleteTag(lace, asked) }
        assertFalse(refused.now.empty)
        assertNotNull(inventory.getTag(lace))
        inventory.deleteTag(lace, refused.now)
        assertNull(inventory.getTag(lace))
    }

    /** The question named the sub-tag "red"; renamed "crimson" since (a sync), the delete is refused all the same. */
    @Test
    fun aDeleteAfterASubTagWasRenamedIsRefused() = run {
        val fabric = inventory.addTag("fabric")
        val red = inventory.addTag("red", fabric)
        val shown = inventory.deletePreview(fabric)
        inventory.renameTag(red, "crimson")
        val refused = assertFailsWith<DeletePreviewChanged> { inventory.deleteTag(fabric, shown) }
        assertEquals("crimson", refused.now.moving.single().tag.name)
        assertNotNull(inventory.getTag(fabric))
        assertEquals(fabric, inventory.getTag(red)?.parentId)
        inventory.deleteTag(fabric, refused.now)
        assertNull(inventory.getTag(fabric))
    }

    /**
     * tags.md decision 4: two sub-tags of one name moving up together; the one renamed says it is because the other
     * moves up too ([MovingSubTag.alongside]), not because one is already there.
     */
    @Test
    fun aRenameBecauseOfASiblingMovingUpTooIsMarked() = run {
        val wool = inventory.addTag("wool")
        val a = inventory.addTag("grey", wool)
        val b = inventory.addTag("black", wool)
        LocalWrites(db, clock).edit(TAG, b, NAME) { mapOf("name" to "Grey") }
        val moving = inventory.deletePreview(wool).moving
        val renamed = moving.single { it.newName != null }
        val kept = moving.single { it.newName == null }
        assertTrue(renamed.alongside)
        assertEquals(kept.tag.name, renamed.clash)
        assertFalse(kept.alongside)
        assertTrue(setOf(a, b) == moving.map { it.tag.id }.toSet())

        // A top-level "grey" there already: both are renamed because of it.
        inventory.addTag("GREY")
        val both = inventory.deletePreview(wool).moving
        assertTrue(both.all { it.newName != null && !it.alongside && it.clash == "GREY" })
    }

    /**
     * tags.md decision 6: a kind removed with the count the person saw (0: no question) is refused, changing nothing,
     * when the count differs now; the refusal carries the count now.
     */
    @Test
    fun aKindRemovalWithAStaleCountIsRefused() = run {
        val kind = inventory.addKind("colour")
        val a = inventory.addTag("a")
        inventory.setKind(a, kind)
        val refused = assertFailsWith<KindTagCountChanged> { inventory.deleteKind(kind, expectedTags = 0) }
        assertEquals(1, refused.now)
        assertTrue(inventory.kinds().any { it.id == kind })
        assertEquals(kind, inventory.getTag(a)?.kind)
        inventory.deleteKind(kind, expectedTags = 1)
        assertTrue(inventory.kinds().none { it.id == kind })
        assertNull(inventory.getTag(a)?.kind)
    }

    /** R47, tags.md decision 9: a kind's name is trimmed, never blank, and its own among the kinds. */
    @Test
    fun kindNamesAreTrimmedAndTheirOwn() = run {
        val colour = inventory.addKind("  colour ")
        assertEquals("colour", inventory.kinds().single { it.id == colour }.name)
        assertFailsWith<IllegalArgumentException> { inventory.addKind("Colour") }
        assertFailsWith<IllegalArgumentException> { inventory.addKind("   ") }
        assertFailsWith<IllegalArgumentException> { inventory.renameKind(colour, " PROJECT ") }
        assertFailsWith<IllegalArgumentException> { inventory.renameKind(colour, "") }
        inventory.renameKind(colour, " Colour ")
        assertEquals("Colour", inventory.kinds().single { it.id == colour }.name)
        assertEquals(6, inventory.kinds().size)
    }

    /** The remove-kind question counts the tags of the kind (tags.md decision 6). */
    @Test
    fun aKindCountsItsTags() = run {
        val kind = inventory.kinds().first().id
        assertEquals(0, inventory.kindTagCount(kind))
        val a = inventory.addTag("a")
        inventory.addTag("b")
        inventory.setKind(a, kind)
        assertEquals(1, inventory.kindTagCount(kind))
    }

    /** tags.md decision 7: a new sub-tag can be made with its parent's kind, in one write. */
    @Test
    fun aNewTagCanTakeAKind() = run {
        val kind = inventory.kinds()[1].id
        val sewing = inventory.addTag("sewing", kindId = kind)
        assertEquals(kind, inventory.getTag(sewing)?.kind)
        assertFailsWith<IllegalArgumentException> { inventory.addTag("hem", sewing, kindId = "no-such-kind") }
        assertTrue(inventory.childrenOf(sewing).isEmpty())
    }

    @Test
    fun approximateQuantityNeedsACount() = run {
        val id = inventory.addItem("screws")
        assertFailsWith<IllegalArgumentException> { inventory.setQuantity(id, null, approx = true) }
        inventory.setQuantity(id, 50, approx = true)
        assertEquals(50L, inventory.getItem(id)?.count)
        assertTrue(inventory.getItem(id)?.approx == true)
    }
}
