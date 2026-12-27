package com.hazia.chatelaine.data

import com.hazia.chatelaine.core.sync.Group
import com.hazia.chatelaine.core.sync.HybridClock
import com.hazia.chatelaine.core.sync.Row
import com.hazia.chatelaine.core.sync.Stamp
import com.hazia.chatelaine.data.EarlierValue.Kind.OVERWRITTEN
import com.hazia.chatelaine.data.EarlierValue.Kind.OWN
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** R52: the values this device's own edits replaced, kept per field, local only. */
class OwnHistoryTest {

    private val dir: File = Files.createTempDirectory("chatelaine-own-history").toFile().also { it.deleteOnExit() }
    private val db = openChatelaineDatabase(File(dir, DATABASE_NAME)).database
    private var now = 1_000L
    private val clock = HybridClock("device-a", { now++ })
    private val writes = LocalWrites(db, clock)
    private val inventory = Inventory(db, writes)
    private val fields = Fields(db, writes)
    private val history = History(db, writes)

    @AfterTest
    fun close() = db.close()

    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }

    private suspend fun own(group: String, id: String, table: String = ITEM) =
        history.earlier(table, id, group).filter { it.kind == OWN }

    /** One write is one entry, however often it changes the field; three saves are three. */
    @Test
    fun oneSaveIsOneEntry() = run {
        val id = inventory.addItem("pin")
        writes.write(mapOf(ITEM to listOf(id))) { store ->
            for (name in listOf("pins", "hat pins", "hatpins")) {
                store.put(requireNotNull(store.row(id)).edit(NAME, clock.tick(), mapOf("name" to name)))
            }
        }
        assertEquals(listOf("pin"), own(NAME, id).map { it.values["name"] })

        inventory.rename(id, "a")
        inventory.rename(id, "b")
        inventory.rename(id, "c")
        assertEquals(listOf("pin", "hatpins", "a", "b"), own(NAME, id).map { it.values["name"] })
        assertTrue(own(NOTES, id).isEmpty(), "a field not edited keeps nothing")
    }

    /** 60 saves of the notes keep the newest 50 earlier values; the oldest go first. */
    @Test
    fun fiftyEntriesPerField() = run {
        val id = inventory.addItem("thread")
        for (n in 1..60) inventory.setNotes(id, "note $n")
        val kept = own(NOTES, id).map { it.values["notes"] }
        assertEquals(OWN_HISTORY_CAP, kept.size)
        assertEquals("note 10", kept.first())
        assertEquals("note 59", kept.last())
    }

    /** Adding a tag and taking one off each keep the tags the item had; restoring gives them back in one edit. */
    @Test
    fun tagsAreRecorded() = run {
        val id = inventory.addItem("scissors")
        val sewing = inventory.addTag("sewing")
        val sharp = inventory.addTag("sharp")
        inventory.tag(listOf(id), sewing)
        inventory.tag(listOf(id), sharp)
        inventory.untag(listOf(id), sewing)

        // The first tag has nothing earlier: no tags is a blank value, not kept.
        val entries = own(TAGS, id)
        assertEquals(listOf(setOf(sewing), setOf(sewing, sharp)), entries.map { it.tagIds })

        history.restore(entries.last())

        assertEquals(setOf(sewing, sharp), inventory.tagsOf(id).map { it.id }.toSet())
        assertEquals(listOf(setOf(sewing), setOf(sharp)), own(TAGS, id).map { it.tagIds })
    }

    /** A field's first fill keeps nothing: there was no earlier value to go back to. */
    @Test
    fun firstFillKeepsNothing() = run {
        val id = inventory.addItem("buttons")
        inventory.setNotes(id, "brass")
        assertTrue(own(NOTES, id).isEmpty())
        inventory.setNotes(id, "brass, six")
        assertEquals(listOf("brass"), own(NOTES, id).map { it.values["notes"] })
    }

    /** A field value's earlier values are kept; its first value has none. */
    @Test
    fun fieldValueIsRecorded() = run {
        val id = inventory.addItem("jar")
        val def = fields.define("contents", FieldType.TEXT)
        fields.attachToItem(def, id)
        fields.set(id, def, FieldInput.Text("buttons"))
        val value = valueId(id, def)
        assertTrue(own(VALUE, value, FIELD_VALUE).isEmpty())

        fields.set(id, def, FieldInput.Text("snaps"))

        val entry = own(VALUE, value, FIELD_VALUE).single()
        assertEquals(encodeInput(FieldInput.Text("buttons")), entry.values["json"])
    }

    /** A link taken off and put back leaves the link among the earlier values, not the moment without one. */
    @Test
    fun anEmptiedFieldValueIsNotKept() = run {
        val id = inventory.addItem("jar")
        val lid = inventory.addItem("lid")
        val def = fields.define("goes with", FieldType.LINK, multi = true)
        fields.attachToItem(def, id)
        fields.addLink(id, def, lid)
        fields.undoLinks(fields.removeLink(id, def, lid))
        assertEquals(FieldInput.Link(listOf(lid)), fields.get(id, def))
        val kept = own(VALUE, valueId(id, def), FIELD_VALUE).map { it.values["json"] }
        assertEquals(listOf<Any?>(encodeInput(FieldInput.Link(listOf(lid)))), kept)
    }

    /** A restore is an edit of its own: it is kept in turn, the restored entry leaves the list, and it cannot run twice. */
    @Test
    fun restoringOwnHistoryIsAnEdit() = run {
        val id = inventory.addItem("needle")
        inventory.rename(id, "needles")
        val first = own(NAME, id).single()

        history.restore(first)

        assertEquals("needle", inventory.getItem(id)?.name)
        assertEquals(listOf("needles"), own(NAME, id).map { it.values["name"] })
        assertFailsWith<IllegalArgumentException>("restored already") { history.restore(first) }
        Unit
    }

    /** R54's entries are listed with the own ones, marked as overwritten, and restore as before. */
    @Test
    fun mergeLossesStillListed() = run {
        val id = inventory.addItem("start")
        inventory.rename(id, "clip")
        val theirs = Row(ITEM, id, mapOf(NAME to Group(Stamp(5_000, "device-b"), mapOf("name" to "hair clip"))))
        writes.write(mapOf(ITEM to listOf(id))) { store -> writes.merger.import(store, listOf(theirs), emptyMap()) }

        val earlier = history.earlier(ITEM, id, NAME)
        assertEquals(listOf(OWN to "start", OVERWRITTEN to "clip"), earlier.map { it.kind to it.values["name"] })
        assertEquals(setOf(NAME), history.groupsWithEarlier(ITEM, id))

        history.restore(earlier.last())

        assertEquals("clip", inventory.getItem(id)?.name)
        assertEquals(listOf("hair clip"), history.overwritten(ITEM, id, NAME).map { it.values["name"] })
    }

    /** An item that goes for good takes its own history with it. */
    @Test
    fun purgedItemLeavesNoHistory() = run {
        val id = inventory.addItem("lint")
        inventory.rename(id, "fluff")
        inventory.trashItem(id)
        inventory.emptyTrash(setOf(id), System.currentTimeMillis())
        assertTrue(db.syncDao().ownGroups(ITEM, id).isEmpty())
    }
}
