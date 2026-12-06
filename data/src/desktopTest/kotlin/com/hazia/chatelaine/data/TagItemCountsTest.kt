package com.hazia.chatelaine.data

import androidx.room.useWriterConnection
import com.hazia.chatelaine.core.sync.HybridClock
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The counts Tags and Search show, counted in the database (Task 18): a tag's own items, and its sub-tree's. */
class TagItemCountsTest {

    private val dir: File = Files.createTempDirectory("chatelaine-counts").toFile().also { it.deleteOnExit() }
    private val db = openChatelaineDatabase(File(dir, DATABASE_NAME)).database
    private var now = 1_000L
    private val inventory = Inventory(db, LocalWrites(db, HybridClock("device-a", { now++ })))

    @AfterTest
    fun close() = db.close()

    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }

    @Test
    fun ownCountsLeaveOutSuggestionsAndSubTags() = run {
        val sewing = inventory.addTag("sewing")
        val red = inventory.addTag("red skirt", sewing)
        val garden = inventory.addTag("garden")
        inventory.addTag("empty")
        val pins = inventory.addItem("pins")
        val zip = inventory.addItem("zip")
        val rake = inventory.addItem("rake")
        inventory.tag(listOf(pins, zip), sewing)
        inventory.tag(listOf(pins), red)
        inventory.tag(listOf(rake), garden)
        inventory.suggestTag(zip, "garden")

        assertEquals(mapOf(sewing to 2, red to 1, garden to 1), inventory.tagItemCounts())
    }

    @Test
    fun subTreeCountsAnItemOnceThroughEveryLevel() = run {
        val sewing = inventory.addTag("sewing")
        val red = inventory.addTag("red skirt", sewing)
        val hem = inventory.addTag("hem", red)
        val garden = inventory.addTag("garden")
        val empty = inventory.addTag("empty")
        val pins = inventory.addItem("pins")
        val zip = inventory.addItem("zip")
        val tape = inventory.addItem("tape")
        val rake = inventory.addItem("rake")
        inventory.tag(listOf(pins), sewing)
        inventory.tag(listOf(pins, zip), red) // pins carries two tags of sewing's sub-tree: counted once
        inventory.tag(listOf(pins, tape), hem) // and a third, a level down
        inventory.tag(listOf(rake), garden)
        inventory.suggestTag(rake, "sewing") // a suggestion does not count

        assertEquals(
            mapOf(sewing to 3, red to 3, hem to 2, garden to 1),
            inventory.subTreeItemCounts(listOf(sewing, red, hem, garden, empty, "no such tag")),
        )
        assertEquals(mapOf(red to 3), inventory.subTreeItemCounts(listOf(red)))
        assertEquals(emptyMap(), inventory.subTreeItemCounts(emptyList()))
    }

    /**
     * The count queries join neither item nor tag: they rely on the foreign keys holding on the connection that writes.
     * Opened as the app opens it, after a read, a raw delete of an item on the writer takes its links with it.
     */
    @Test
    fun writerEnforcesForeignKeysSoCountsNeedNoJoin() = run {
        val sewing = inventory.addTag("sewing")
        val pins = inventory.addItem("pins")
        val zip = inventory.addItem("zip")
        inventory.tag(listOf(pins, zip), sewing)
        assertEquals(mapOf(sewing to 2), inventory.tagItemCounts()) // a read first, as the app does

        val (enforced, links) = db.useWriterConnection { c ->
            val on = c.usePrepared("PRAGMA foreign_keys") { st -> st.step(); st.getLong(0) }
            c.usePrepared("DELETE FROM item WHERE id = ?") { st -> st.bindText(1, pins); st.step() }
            on to c.usePrepared("SELECT COUNT(*) FROM item_tag WHERE item_id = ?") { st ->
                st.bindText(1, pins); st.step(); st.getLong(0)
            }
        }

        assertEquals(1L, enforced, "PRAGMA foreign_keys on the writer")
        assertEquals(0L, links, "the deleted item's links went with it")
        assertEquals(mapOf(sewing to 1), inventory.tagItemCounts())
        assertEquals(mapOf(sewing to 1), inventory.subTreeItemCounts(listOf(sewing)))
    }

    @Test
    fun subTreeCountStopsOnACycle() = run {
        val a = inventory.addTag("a")
        val b = inventory.addTag("b", a)
        db.tagDao().putTags(db.tagDao().tags(listOf(a)).map { it.copy(parentId = b) })
        val pins = inventory.addItem("pins")
        val zip = inventory.addItem("zip")
        inventory.tag(listOf(pins, zip), a)
        inventory.tag(listOf(pins), b)

        assertEquals(mapOf(a to 2, b to 2), inventory.subTreeItemCounts(listOf(a, b)))
    }

    @Test
    fun subTreeCountsPastOneChunkOfTags() = run {
        val top = inventory.addTag("top")
        val subs = (1..510).map { inventory.addTag("sub $it", top) }
        val pins = inventory.addItem("pins")
        inventory.tag(listOf(pins), subs.last())

        val counts = inventory.subTreeItemCounts(subs + top)

        assertEquals(mapOf(subs.last() to 1, top to 1), counts)
    }
}
