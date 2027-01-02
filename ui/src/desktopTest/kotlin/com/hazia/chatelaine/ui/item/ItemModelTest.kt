package com.hazia.chatelaine.ui.item

import com.hazia.chatelaine.data.EarlierValue
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.Presets
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.bytesInput
import com.hazia.chatelaine.data.sync.DirectorySyncFolder
import com.hazia.chatelaine.ui.FailingApp
import com.hazia.chatelaine.ui.FailingFields
import com.hazia.chatelaine.ui.GatedApp
import com.hazia.chatelaine.ui.HookedApp
import com.hazia.chatelaine.ui.SlowFields
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.testApp
import com.hazia.chatelaine.ui.testDir
import com.hazia.chatelaine.ui.withApp
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

/** The Item page's model (docs/design/item.md) over a real database. */
class ItemModelTest {

    /** Waits until the page has read its item. */
    private suspend fun ItemModel.loaded() = state.await { !it.loading }

    /** A model over [app]'s item [id], with a short undo time for the bar's end. */
    private suspend fun page(app: com.hazia.chatelaine.data.app.AppData, id: String, scope: CoroutineScope, undoMillis: Long = 10_000) =
        ItemModel(app, id, scope, { undoMillis }).also { it.loaded() }

    @Test
    fun renameSaves() = withApp { app, scope ->
        val id = app.inventory.addItem("Pins")
        val m = page(app, id, scope)
        m.editName("Glass head pins")
        assertTrue(m.commitName())
        assertEquals("Glass head pins", app.inventory.getItem(id)?.name)
        m.state.await { it.item?.name == "Glass head pins" && it.draftName == "Glass head pins" }
        // A local rename keeps the name it replaced, as this device's own earlier value (R52).
        assertEquals(listOf("Pins"), m.earlier(ItemGroup.NAME).map { it.values["name"] })
        m.state.await { ItemGroup.NAME in it.hasEarlier }
    }

    @Test
    fun blankNameIsRefusedAndTheOldNameStays() = withApp { app, scope ->
        val id = app.inventory.addItem("Pins")
        val m = page(app, id, scope)
        m.editName("   ")
        assertFalse(m.commitName())
        assertEquals("Pins", app.inventory.getItem(id)?.name)
        val s = m.state.value
        assertTrue(s.nameRefused)
        assertEquals("Pins", s.draftName)
        // Typing again takes the message away.
        m.editName("P")
        assertFalse(m.state.value.nameRefused)
    }

    /** R26: about N. */
    @Test
    fun quantityAboutN() = withApp { app, scope ->
        val id = app.inventory.addItem("Pins")
        val m = page(app, id, scope)
        m.setQuantity(5, true)
        val s = m.state.await { it.item?.count == 5L }
        assertTrue(s.item!!.approx)
        // About needs a number above 0: at 0 it goes off.
        m.setQuantity(0, true)
        val zero = m.state.await { it.item?.count == 0L }
        assertFalse(zero.item!!.approx)
        m.setQuantity(null, true)
        val none = m.state.await { it.item?.count == null }
        assertFalse(none.item!!.approx)
    }

    /** R28. */
    @Test
    fun splitThreeIntoThree() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addItem("Pins")
        val sewing = inv.addTag("sewing")
        inv.tag(listOf(id), sewing)
        inv.setQuantity(id, 3, approx = false)
        val m = page(app, id, scope)
        m.state.await { it.item?.count == 3L }
        assertTrue(m.state.value.canSplit)
        assertTrue(m.state.value.splitsIntoCount)

        val ids = m.split(3)

        assertEquals(3, ids.size)
        assertEquals(id, ids.first())
        ids.forEach { assertEquals(1L, inv.getItem(it)?.count) }
        assertEquals(3, inv.itemsWith(sewing).size)
        val after = m.state.await { it.item?.count == 1L }
        // A count of 1 has nothing to split; the undo bar offers to take it back.
        assertFalse(after.canSplit)
        val undo = after.undo as ItemUndo.Split
        assertEquals(3, undo.parts)
        assertEquals("Pins", undo.name)
    }

    /** R28: what is typed and not left yet is saved before the sheet opens, so every item has it; not saved, it stays shut. */
    @Test
    fun aSplitSavesWhatIsTypedFirst() = withApp { real, scope ->
        val app = FailingFields(real)
        val id = real.inventory.addItem("Pins")
        val length = real.fields.define("Length", FieldType.NUMBER, itemId = id)
        real.inventory.setQuantity(id, 3, approx = false)
        val m = page(app, id, scope)
        m.state.await { it.fields.size == 1 }
        m.editCount("4")
        m.editName("Glass head pins")
        m.editNotes("In the tin")
        m.editField(length, "30")

        app.failing = true
        m.openSplit()
        assertNull(m.state.value.sheet)
        assertTrue(m.state.value.saveFailed)
        assertEquals("30", m.state.value.fieldDrafts[length])

        app.failing = false
        m.openSplit()
        assertEquals(ItemSheet.Split, m.state.value.sheet)
        // The sheet offers the count just typed.
        assertEquals(4L, m.state.value.item?.count)
        val ids = m.split(4)
        assertEquals(4, ids.size)
        for (part in ids) {
            val item = assertNotNull(real.inventory.getItem(part))
            assertEquals("Glass head pins", item.name)
            assertEquals("In the tin", item.notes)
            assertEquals(FieldInput.Number(30.0, null), real.fields.get(part, length))
        }
        // The line names the item as it was just saved.
        assertEquals("Glass head pins", (m.state.value.undo as ItemUndo.Split).name)
    }

    /** A typed count of 1 leaves nothing to split: the sheet stays shut. */
    @Test
    fun aTypedCountOfOneOpensNoSplit() = withApp { app, scope ->
        val id = app.inventory.addItem("Pins")
        app.inventory.setQuantity(id, 3, approx = false)
        val m = page(app, id, scope)
        m.editCount("1")
        m.openSplit()
        assertNull(m.state.value.sheet)
        assertEquals(1L, app.inventory.getItem(id)?.count)
    }

    /** Task 13: an "about" count splits into a picked number, and Undo takes the split back in one write. */
    @Test
    fun anAboutCountSplitsIntoAPickedNumberAndUndoTakesItBack() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addItem("Pins")
        inv.setQuantity(id, 20, approx = true)
        val m = page(app, id, scope)
        m.state.await { it.item?.count == 20L }
        assertTrue(m.state.value.canSplit)
        assertFalse(m.state.value.splitsIntoCount)

        val ids = m.split(4)

        assertEquals(4, ids.size)
        assertEquals(4, inv.items().size)
        m.state.await { it.item?.count == 1L && it.undo != null }

        m.undo()

        assertEquals(listOf(id), inv.items().map { it.id })
        val back = m.state.await { it.item?.count == 20L }
        assertTrue(back.item!!.approx)
        assertNull(back.undo)
    }

    /** A count changed after a split ends its undo, which would otherwise write the count from before the split over it. */
    @Test
    fun aNewCountEndsTheSplitsUndo() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addItem("Pins")
        inv.setQuantity(id, 5, approx = true)
        val m = page(app, id, scope)
        m.state.await { it.item?.count == 5L }
        m.split(5)
        m.state.await { it.item?.count == 1L && it.undo != null }

        assertTrue(m.stepCount(+1))
        assertNull(m.state.value.undo)
        m.undo()
        assertEquals(2L, inv.getItem(id)?.count)
        assertEquals(5, inv.items().size)

        // About on, or a typed count, ends it too.
        val other = inv.addItem("Buttons")
        inv.setQuantity(other, 4, approx = false)
        val n = page(app, other, scope)
        n.state.await { it.item?.count == 4L }
        n.split(4)
        n.state.await { it.item?.count == 1L && it.undo != null }
        assertTrue(n.setAbout(true))
        assertNull(n.state.value.undo)
        assertTrue(n.setQuantity(3, approx = false))
        n.split(3)
        n.state.await { it.item?.count == 1L && it.undo != null }
        n.editCount("7")
        assertTrue(n.commitCount())
        assertNull(n.state.value.undo)
    }

    /** Typing a count, before it is saved, ends a split's undo too. */
    @Test
    fun typingACountEndsTheSplitsUndo() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addItem("Pins")
        inv.setQuantity(id, 3, approx = false)
        val m = page(app, id, scope)
        m.state.await { it.item?.count == 3L }
        m.split(3)
        m.state.await { it.item?.count == 1L && it.undo != null }

        m.editCount("5")

        assertNull(m.state.value.undo)
    }

    /** Going to the background saves the drafts, the page staying open; a name being retyped (blank) is left alone. */
    @Test
    fun saveDraftsKeepsThePageAndLeavesABlankName() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addItem("Pins")
        val m = page(app, id, scope)
        m.editNotes("In the tin")
        m.editName("")

        m.saveDrafts()

        assertEquals("In the tin", inv.getItem(id)?.notes)
        assertEquals("Pins", inv.getItem(id)?.name)
        val s = m.state.value
        assertEquals("", s.draftName)
        assertFalse(s.nameRefused)
    }

    /** A count emptied to be retyped is left as it is when the app goes to the background: About stays on. */
    @Test
    fun saveDraftsLeavesACountBeingRetyped() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addItem("Pins")
        inv.setQuantity(id, 12, approx = true)
        val m = page(app, id, scope)
        m.state.await { it.item?.count == 12L }
        m.editCount("")

        m.saveDrafts()

        assertEquals(12L, inv.getItem(id)?.count)
        assertTrue(inv.getItem(id)?.approx == true)
        assertEquals("", m.state.value.draftCount)
        assertTrue(m.state.value.countEdit.dirty)
    }

    /** An Undo that fails is offered again for its own full time, not ended by the first offer's timer. */
    @Test
    fun aFailedUndoIsOfferedForItsFullTime() = withApp { real, scope ->
        val app = FailingApp(real)
        val id = real.inventory.addItem("Pins")
        val red = real.inventory.addTag("red")
        real.inventory.tag(listOf(id), red)
        val m = page(app, id, scope, undoMillis = 4_000)
        m.state.await { it.tags.size == 1 }
        m.removeTag(red)
        delay(3_000)
        app.failing = true
        m.undo()
        app.failing = false
        assertNotNull(m.state.value.undo, "offered again")
        delay(2_500) // a second and a half past the first offer's end (4 s), and before the second's (7 s)
        assertNotNull(m.state.value.undo, "the first offer's timer leaves the second alone")
    }

    /** Undo of a removed tag deleted meanwhile: nothing to put back, so the bar ends with no failure line (as Search's). */
    @Test
    fun undoOfARemovedTagThatWasDeletedEndsQuietly() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addItem("Pins")
        val red = inv.addTag("red")
        inv.tag(listOf(id), red)
        val m = page(app, id, scope)
        m.state.await { it.tags.size == 1 }
        m.removeTag(red)
        m.state.await { it.undo is ItemUndo.TagRemoved }
        inv.deleteTag(red)

        m.undo()

        val s = m.state.value
        assertNull(s.failure)
        assertNull(s.undo)
        assertTrue(inv.tags().none { it.id == red })
    }

    @Test
    fun italianFailureLineForOneMoreItem() {
        val it = com.hazia.chatelaine.ui.i18n.ItStrings
        assertEquals("Non è stato possibile salvare le modifiche a «Pins» e a un altro oggetto.", it.itemSaveFailedMore("Pins", 1))
        assertEquals("Non è stato possibile salvare le modifiche a «Pins» e ad altri 2 oggetti.", it.itemSaveFailedMore("Pins", 2))
        // An item is masculine, a tag (etichetta) feminine.
        assertEquals("Tienilo", it.keepIt)
        assertEquals("Tienila", it.keepTag)
    }

    /** R54 (plan change 1): a real clash through a sync folder; the loser can be restored. */
    @Test
    fun overwrittenNameCanBeRestored() = twoDevices { a, b, folder, scope ->
        val id = a.inventory.addItem("Pins")
        a.sync(folder)
        b.sync(folder)
        val m = page(a, id, scope)
        m.editName("Glass head pins")
        assertTrue(m.commitName())
        // B renames later, not having seen A's rename: a clash, which the later edit wins.
        Thread.sleep(20)
        b.inventory.rename(id, "Dressmaker pins")
        a.sync(folder)
        b.sync(folder)
        a.sync(folder)
        val clashed = m.state.await { it.item?.name == "Dressmaker pins" && ItemGroup.NAME in it.hasEarlier }
        assertEquals(setOf(ItemGroup.NAME), clashed.hasEarlier)

        val lost = m.earlier(ItemGroup.NAME).single { it.kind == EarlierValue.Kind.OVERWRITTEN }
        assertEquals("Glass head pins", lost.values["name"])
        assertTrue(m.restore(lost))

        m.state.await { it.item?.name == "Glass head pins" && it.draftName == "Glass head pins" }
        // The value the restore replaced is kept in turn; the restored one is no longer listed. A's own "Pins" stays.
        assertEquals(
            listOf(EarlierValue.Kind.OWN to "Pins", EarlierValue.Kind.OVERWRITTEN to "Dressmaker pins"),
            m.earlier(ItemGroup.NAME).map { it.kind to it.values["name"] },
        )
        // Restored already: refused, with no crash.
        assertFalse(m.restore(lost))
    }

    @Test
    fun tagAndUntagFromThePage() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addItem("Pins")
        val sewing = inv.addTag("sewing")
        val skirt = inv.addTag("red skirt", parentId = sewing)
        val m = page(app, id, scope)

        m.addTag(sewing)
        m.addNewTag("haberdashery")
        m.addTag(skirt)
        val tagged = m.state.await { it.tags.size == 3 }
        assertEquals(listOf("haberdashery", "sewing", "sewing › red skirt"), tagged.tagLabels)

        m.removeTag(skirt)
        val removed = m.state.await { it.tags.size == 2 }
        assertEquals(ItemUndo.TagRemoved(skirt, "sewing › red skirt"), removed.undo)
        m.undo()
        val back = m.state.await { it.tags.size == 3 }
        assertNull(back.undo)
        assertTrue(inv.tagsOf(id).any { it.id == skirt })
    }

    /** P12, R152: at once, with no question, and to the trash. */
    @Test
    fun deleteActsAtOnce() = withApp { app, scope ->
        val id = app.inventory.addItem("Pins")
        var heard: ItemPageState? = null
        val m = ItemModel(app, id, scope) { heard = it }
        m.loaded()
        m.delete()

        val s = m.state.value
        assertTrue(s.gone)
        assertTrue(s.deletedHere)
        assertNull(app.inventory.getItem(id))
        assertEquals(listOf(id), app.inventory.trash().map { it.item.id })
        assertEquals("Pins", heard?.item?.name)
    }

    /** P12: what was typed and not saved yet goes with the item, so Undo brings that back too; the line has the new name. */
    @Test
    fun aDeleteSavesWhatWasTypedFirst() = withApp { app, scope ->
        val id = app.inventory.addItem("Pins")
        val shop = app.fields.define("Shop", FieldType.TEXT)
        app.fields.attachToItem(shop, id)
        var heard: ItemPageState? = null
        val m = ItemModel(app, id, scope) { heard = it }
        m.state.await { it.fields.isNotEmpty() }
        m.editName("Glass head pins")
        m.editNotes("In the tin")
        m.editCount("12")
        m.editField(shop, "Rossi")
        m.delete()

        assertEquals("Glass head pins", heard?.item?.name)
        app.inventory.restoreFromTrash(id)
        val back = assertNotNull(app.inventory.getItem(id))
        assertEquals("Glass head pins", back.name)
        assertEquals("In the tin", back.notes)
        assertEquals(12L, back.count)
        assertEquals("Rossi", page(app, id, scope).state.value.fields.single().shown(EnStrings))
    }

    /** What cannot be saved would be lost with the item: it stays, and so does the page, with its bar. */
    @Test
    fun aDraftThatCannotBeSavedKeepsTheItem() = withApp { real, scope ->
        val app = FailingApp(real)
        val id = real.inventory.addItem("Pins")
        val m = page(app, id, scope)
        m.editNotes("In the tin")
        app.failing = true
        m.delete()
        app.failing = false

        val s = m.state.value
        assertFalse(s.gone)
        assertEquals(ItemFailure.Change, s.failure)
        assertEquals("In the tin", s.draftNotes)
        assertNotNull(real.inventory.getItem(id))
        // Pressed again, it all goes.
        m.delete()
        assertTrue(m.state.value.gone)
        assertEquals(listOf("In the tin"), real.inventory.trash().map { it.item.notes })
    }

    /** The Delete key right after an arrow (Windows): nothing goes before the page has read what it would delete. */
    @Test
    fun nothingIsDeletedBeforeThePageHasIt() = withApp { real, scope ->
        val gated = GatedApp(real)
        val id = real.inventory.addItem("Pins")
        val gate = GatedApp.Gate(fail = false)
        gated.gate = gate
        val m = ItemModel(gated, id, scope)
        withContext(Dispatchers.IO) { gate.awaitEntered() }
        val pressed = scope.launch { m.delete() }
        withTimeoutOrNull(1_000) { pressed.join() }
        gated.gate = null
        gate.open.countDown()
        pressed.join()
        m.loaded()
        assertFalse(m.state.value.gone)
        assertNotNull(real.inventory.getItem(id))
    }

    /**
     * P10: while a field added is still being saved, the person writes on elsewhere, or opens another sheet: the cursor
     * stays with them. Left alone, or added after it, the field gets it; one that was not saved asks for none.
     */
    @Test
    fun aFieldSavedLateTakesNoCursorFromWhereOneWrites() = withApp { real, scope ->
        val slow = SlowFields(real)
        val broken = FailingFields(slow)
        val id = real.inventory.addItem("Pins")
        val brand = real.fields.define("Brand", FieldType.TEXT)
        val size = real.fields.define("Size", FieldType.TEXT)
        val m = page(broken, id, scope)
        suspend fun after(add: suspend ItemModel.() -> Unit, meanwhile: () -> Unit): String? {
            val gate = CountDownLatch(1)
            slow.gate = gate
            val adding = scope.launch { m.add() }
            val asked = withTimeoutOrNull(2_000) { m.state.first { it.cursorIn != null } }
            meanwhile()
            slow.gate = null
            gate.countDown()
            adding.join()
            assertTrue(asked != null, "asked for before the save ends, so that it can be taken back")
            return m.state.value.cursorIn
        }
        assertEquals(null, after({ addField(brand) }) { m.cursorPlaced() })
        assertEquals(null, after({ addReady(Presets.READY_MADE[0]) }) { m.cursorPlaced() })
        assertEquals(null, after({ addReady(Presets.READY_MADE[1]) }) {
            m.openSheet(ItemSheet.AddTag)
            m.closeSheet()
        })
        val last = after({ addReady(Presets.READY_MADE[2]) }) {}
        assertEquals(real.fields.allDefs().single { it.presetKey == Presets.READY_MADE[2].key }.id, last)
        assertEquals(size, after({ addField(size) }) {})
        m.state.await { it.fields.size == 5 }

        broken.failing = true
        m.addField(brand)
        assertEquals(null, m.state.value.cursorIn)
        broken.failing = false
    }

    /** A read under way as the notes and the count are saved has the old ones: they do not come back to the fields. */
    @Test
    fun aReadBegunBeforeASaveLeavesWhatWasTyped() = withApp { real, scope ->
        val held = CountDownLatch(1)
        val open = CountDownLatch(1)
        val hold = AtomicBoolean(false)
        val page = AtomicReference<ItemModel>()
        val shown = ConcurrentLinkedQueue<Pair<String, String>>()
        // The device's id is the last thing a read takes, as it puts on the page what it read.
        val app = object : AppData by real {
            override val deviceId: String
                get() {
                    page.get()?.state?.value?.let { shown += it.draftNotes to it.draftCount }
                    if (hold.compareAndSet(true, false)) {
                        held.countDown()
                        open.await(10, TimeUnit.SECONDS)
                    }
                    return real.deviceId
                }
        }
        val id = real.inventory.addItem("Pins")
        real.inventory.setNotes(id, "In the tin")
        real.inventory.setQuantity(id, 3, approx = false)
        val m = page(app, id, scope)
        m.editNotes("In the blue tin")
        m.editCount("12")
        page.set(m)
        hold.set(true)
        real.inventory.addTag("sewing")
        assertTrue(withContext(Dispatchers.IO) { held.await(5, TimeUnit.SECONDS) }, "no read was under way")
        assertTrue(m.commitNotes())
        assertTrue(m.commitCount())
        open.countDown()
        m.state.await { it.item?.notes == "In the blue tin" && it.item?.count == 12L }
        assertEquals(setOf("In the blue tin" to "12"), shown.toSet())
    }

    /** Two presses in a row are one delete: the second has nothing to do, and nothing fails. */
    @Test
    fun aSecondPressIsNotASecondDelete() = withApp { real, scope ->
        val gated = GatedApp(real)
        val id = real.inventory.addItem("Pins")
        val m = page(gated, id, scope)
        val gate = GatedApp.Gate(fail = false)
        gated.gate = gate
        val first = scope.launch { m.delete() }
        withContext(Dispatchers.IO) { gate.awaitEntered() }
        val second = scope.launch { m.delete() }
        withTimeoutOrNull(2_000) { second.join() }
        val waited = second.isActive
        val underWay = first.isActive
        gated.gate = null
        gate.open.countDown()
        first.join()
        second.join()
        assertTrue(underWay, "the first press was still under way")
        assertFalse(waited, "the second press began a delete of its own")
        assertTrue(m.state.value.gone)
        assertEquals(0, m.state.value.failures)
    }

    @Test
    fun itemDeletedElsewhereClosesThePage() = withApp { app, scope ->
        val id = app.inventory.addItem("Pins")
        // The state turns gone before the callback runs, on the model's own thread: wait for the callback itself.
        val heard = CompletableDeferred<ItemPageState>()
        val m = ItemModel(app, id, scope) { heard.complete(it) }
        m.loaded()
        app.inventory.deleteItem(id)
        val s = m.state.await { it.gone }
        assertFalse(s.deletedHere)
        assertEquals("Pins", s.item?.name)
        assertTrue(withTimeout(5_000) { heard.await() }.gone)
    }

    /**
     * [real], whose next use of the inventory, once [deleteNext] is set, deletes that item at once and is then held
     * until [release] completes: the delete is stored (and its change goes out) before the page's delete write returns.
     * [Inventory] is a final class, so the hold sits in the use that the page's `deleteItem` call starts with.
     */
    private class HeldDeleteApp(private val real: com.hazia.chatelaine.data.app.AppData) :
        com.hazia.chatelaine.data.app.AppData by real {
        @Volatile var deleteNext: String? = null
        val deleted = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()

        override val inventory: com.hazia.chatelaine.data.Inventory
            get() {
                val id = synchronized(this) { deleteNext.also { deleteNext = null } }
                if (id != null) runBlocking {
                    real.inventory.deleteItem(id)
                    deleted.complete(Unit)
                    release.await()
                }
                return real.inventory
            }
    }

    /**
     * The read that follows this page's delete may see the item gone before the delete's write returns: the page still
     * says it was deleted here, not on another device.
     */
    @Test
    fun aDeleteSeenBeforeItsWriteReturnsIsThisPagesOwn() = withApp { real, scope ->
        val app = HeldDeleteApp(real)
        val id = real.inventory.addItem("Pins")
        val m = page(app, id, scope)
        app.deleteNext = id
        val deleting = scope.launch { m.delete() }
        try {
            withTimeout(5_000) { app.deleted.await() }
            val held = m.state.await { it.gone }
            assertTrue(held.gone && held.deletedHere)
            assertFalse(deleting.isCompleted)
        } finally {
            app.release.complete(Unit)
        }
        deleting.join()
        val s = m.state.value
        assertTrue(s.gone && s.deletedHere)
        assertNull(real.inventory.getItem(id))
    }

    /** A delete that failed is no longer this page's: the item removed afterwards, by another device, says so. */
    @Test
    fun aFailedDeleteThenARemovalElsewhereIsNotThisPagesOwn() = withApp { real, scope ->
        val app = FailingApp(real)
        val id = real.inventory.addItem("Pins")
        val m = page(app, id, scope)
        app.failing = true
        m.delete()
        app.failing = false
        assertFalse(m.state.value.gone)
        assertEquals(ItemFailure.Action, m.state.value.failure)
        assertNotNull(real.inventory.getItem(id))

        real.inventory.deleteItem(id)

        val s = m.state.await { it.gone }
        assertTrue(s.gone && !s.deletedHere)
    }

    /** A sync while typing (record States): the draft stays; saving makes it the newest edit, the synced value to history. */
    @Test
    fun typingIsNotReplacedByASyncedName() = twoDevices { a, b, folder, scope ->
        val id = a.inventory.addItem("Pins")
        a.sync(folder)
        b.sync(folder)
        val m = page(a, id, scope)
        m.editName("new")
        b.inventory.rename(id, "Dressmaker pins")
        b.inventory.setNotes(id, "In the tin")
        b.sync(folder)
        a.sync(folder)
        // The other fields take the synced values at once; the name being typed keeps its draft.
        val synced = m.state.await { it.item?.name == "Dressmaker pins" && it.draftNotes == "In the tin" }
        assertEquals("new", synced.draftName)

        assertTrue(m.commitName())

        assertEquals("new", a.inventory.getItem(id)?.name)
        assertEquals(listOf("Dressmaker pins"), m.earlier(ItemGroup.NAME).map { it.values["name"] })
        a.sync(folder)
        b.sync(folder)
        assertEquals("new", b.inventory.getItem(id)?.name)
    }

    /**
     * What was saved while typing went on is no draft any more: a newer value from the other device shows, and leaving
     * the page does not write the old one over it (R54).
     */
    @Test
    fun whatWasSavedWhileTypingDoesNotReturnOverANewerOne() = twoDevices { a, b, folder, scope ->
        for (typed in listOf("Blue pins", "Blue ")) {
            val id = a.inventory.addItem("Pins")
            val weight = a.fields.define("Weight of ${typed.length}", FieldType.NUMBER, unit = "kg")
            a.fields.attachToItem(weight, id)
            a.sync(folder)
            b.sync(folder)
            val m = page(a, id, scope)
            m.state.await { it.fields.size == 1 }
            m.editName(typed)
            m.editField(weight, "1")
            m.saveDrafts()
            a.sync(folder)
            b.sync(folder)
            assertEquals(typed.trim(), b.inventory.getItem(id)?.name)
            b.inventory.rename(id, "Dressmaker pins")
            b.fields.set(id, weight, FieldInput.Number(2.0, "kg"))
            b.sync(folder)
            a.sync(folder)
            m.state.await { it.item?.name == "Dressmaker pins" && it.fields.single().value == FieldInput.Number(2.0, "kg") }
            assertEquals("Dressmaker pins", m.state.value.draftName)
            assertEquals(emptyMap(), m.state.value.fieldDrafts)
            assertTrue(m.finish())
            assertEquals("Dressmaker pins", a.inventory.getItem(id)?.name)
            assertEquals(FieldInput.Number(2.0, "kg"), a.fields.get(id, weight))
            m.close()
        }
    }

    /** Typing goes on after such a save: the draft is one again, and stays over what syncs in, as before it. */
    @Test
    fun typingOnAfterASaveIsADraftAgain() = twoDevices { a, b, folder, scope ->
        val id = a.inventory.addItem("Pins")
        a.sync(folder)
        b.sync(folder)
        val m = page(a, id, scope)
        m.editName("Blue")
        m.saveDrafts()
        m.editName("Blue pins")
        a.sync(folder)
        b.sync(folder)
        b.inventory.rename(id, "Dressmaker pins")
        b.sync(folder)
        a.sync(folder)
        assertEquals("Blue pins", m.state.await { it.item?.name == "Dressmaker pins" }.draftName)
        assertTrue(m.finish())
        assertEquals("Blue pins", a.inventory.getItem(id)?.name)
    }

    /** The page's saves outlive it: a draft is saved as the page closes. */
    @Test
    fun closingThePageSavesTheDrafts() = withApp { app, scope ->
        val id = app.inventory.addItem("Pins")
        val m = page(app, id, scope)
        m.editNotes("In the tin with the red lid.")
        m.editCount("7")
        assertTrue(m.finish())
        m.close()
        assertEquals("In the tin with the red lid.", app.inventory.getItem(id)?.notes)
        assertEquals(7L, app.inventory.getItem(id)?.count)
    }

    /** L2: a count typed past a Long's length is cut to nine digits, and saves as typed instead of erasing the count. */
    @Test
    fun aVeryLongCountIsCutToNineDigitsAndKeepsTheCount() = withApp { app, scope ->
        val id = app.inventory.addItem("Pins")
        app.inventory.setQuantity(id, 12, approx = false)
        val m = page(app, id, scope)
        m.state.await { it.item?.count == 12L }
        m.editCount("12345678901234567890123")
        assertEquals("123456789", m.state.value.draftCount)
        assertTrue(m.commitCount())
        assertEquals(123_456_789L, app.inventory.getItem(id)?.count)
        m.close()
    }

    /** Fix H1: a failed save shows the bar and keeps the draft; the same save again tries again. */
    @Test
    fun aFailedNameSaveShowsTheBarAndKeepsTheDraft() = withApp { real, scope ->
        val app = FailingApp(real)
        val id = real.inventory.addItem("Pins")
        val m = page(app, id, scope)
        m.editName("Glass head pins")
        app.failing = true
        assertFalse(m.commitName())
        val failed = m.state.value
        assertTrue(failed.saveFailed)
        assertEquals(1, failed.failures)
        assertEquals("Glass head pins", failed.draftName)
        assertTrue(failed.nameEdit.dirty)
        assertEquals("Pins", real.inventory.getItem(id)?.name)
        // A second failure is counted, so its bar is announced again.
        assertFalse(m.commitName())
        assertEquals(2, m.state.value.failures)
        app.failing = false
        assertTrue(m.commitName())
        assertFalse(m.state.value.saveFailed)
        assertEquals("Glass head pins", real.inventory.getItem(id)?.name)
    }

    /** Fix H1: a closing page whose save fails stays, with its draft; it may close once the save succeeds. */
    @Test
    fun aFailedSaveOnCloseKeepsThePage() = withApp { real, scope ->
        val app = FailingApp(real)
        val id = real.inventory.addItem("Pins")
        val m = page(app, id, scope)
        m.editNotes("In the tin")
        app.failing = true
        assertFalse(m.finish())
        assertEquals("In the tin", m.state.value.draftNotes)
        assertTrue(m.state.value.saveFailed)
        app.failing = false
        assertTrue(m.finish())
        assertEquals("In the tin", real.inventory.getItem(id)?.notes)
    }

    /** Fix M1: a keystroke made while a save is under way survives it, and is saved next. */
    @Test
    fun aKeystrokeDuringAnInFlightCommitSurvives() = withApp { real, scope ->
        val app = GatedApp(real)
        val id = real.inventory.addItem("Pins")
        val m = page(app, id, scope)
        m.editName("Pins one")
        // The save is held at its write, the draft "Pins one" read; a keystroke comes meanwhile.
        val gate = GatedApp.Gate(fail = false).also { app.gate = it }
        val saving = scope.launch { m.commitName() }
        gate.awaitEntered()
        app.gate = null
        m.editName("Pins two")
        gate.open.countDown()
        saving.join()
        assertEquals("Pins one", real.inventory.getItem(id)?.name)
        val s = m.state.value
        assertEquals("Pins two", s.draftName)
        assertTrue(s.nameEdit.dirty)
        assertTrue(m.commitName())
        assertEquals("Pins two", real.inventory.getItem(id)?.name)
    }

    /** Esc while the save it comes too late for is being written: the page shows the name that was stored. */
    @Test
    fun escDuringASaveShowsWhatWasSaved() = withApp { real, scope ->
        val app = GatedApp(real)
        val id = real.inventory.addItem("Pins")
        val m = page(app, id, scope)
        m.editName("Blue pins")
        val gate = GatedApp.Gate(fail = false).also { app.gate = it }
        val saving = scope.launch { m.commitName() }
        gate.awaitEntered()
        app.gate = null
        m.revertName()
        gate.open.countDown()
        saving.join()
        assertEquals("Blue pins", m.state.await { it.item?.name == "Blue pins" }.draftName)
    }

    /** Fix N4: − and + step from the field's value; a failed step keeps the attempted count in the field, to retry. */
    @Test
    fun stepsCountFromTheFieldAndAFailedStepIsKept() = withApp { real, scope ->
        val app = GatedApp(real)
        val id = real.inventory.addItem("Pins")
        real.inventory.setQuantity(id, 3, approx = false)
        val m = page(app, id, scope)
        m.state.await { it.item?.count == 3L }
        // + after typing 7 saves 8.
        m.editCount("7")
        assertTrue(m.stepCount(1))
        assertEquals(8L, real.inventory.getItem(id)?.count)
        m.state.await { it.item?.count == 8L && !it.countEdit.dirty }
        // A failed −: the field shows 7, still to be saved; the bar says it is still there.
        app.failing = true
        assertFalse(m.stepCount(-1))
        val failed = m.state.value
        assertEquals("7", failed.draftCount)
        assertTrue(failed.countEdit.dirty)
        assertEquals(ItemFailure.Change, failed.failure)
        assertEquals(8L, real.inventory.getItem(id)?.count)
        app.failing = false
        assertTrue(m.commitCount())
        assertEquals(7L, real.inventory.getItem(id)?.count)
        assertNull(m.state.value.failure)
        // A one-off action that fails says so with its own words: nothing is kept to retry.
        app.failing = true
        assertFalse(m.setAbout(true))
        assertEquals(ItemFailure.Action, m.state.value.failure)
        app.failing = false
    }

    /** Fix M2: typing How many while a synced count arrives: the typed count wins, the synced one goes to history. */
    @Test
    fun typedCountWinsOverASyncedOne() = twoDevices { a, b, folder, scope ->
        val id = a.inventory.addItem("Pins")
        a.inventory.setQuantity(id, 3, approx = false)
        a.sync(folder)
        b.sync(folder)
        val m = page(a, id, scope)
        m.editCount("12")
        b.inventory.setQuantity(id, 20, approx = false)
        b.sync(folder)
        a.sync(folder)
        val synced = m.state.await { it.item?.count == 20L }
        assertEquals("12", synced.draftCount)

        assertTrue(m.commitCount())

        assertEquals(12L, a.inventory.getItem(id)?.count)
        assertTrue(m.earlier(ItemGroup.QUANTITY).any { it.values["count"] == 20L })
        m.state.await { ItemGroup.QUANTITY in it.hasEarlier }
    }

    /** Two devices on one sync folder, and a real scope; everything closed afterwards. */
    private fun twoDevices(block: suspend (LocalAppData, LocalAppData, DirectorySyncFolder, CoroutineScope) -> Unit) = runBlocking {
        val dirA = testDir()
        val dirB = testDir()
        val shared = testDir()
        val a = testApp(dirA)
        val b = testApp(dirB)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            block(a, b, DirectorySyncFolder(File(shared, "sync").also { it.mkdirs() }.toPath()), scope)
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
            a.close()
            b.close()
            listOf(dirA, dirB, shared).forEach { it.deleteRecursively() }
        }
    }

    /**
     * R26: each quick tap counts. The page's reads are stopped, as a tap comes before the page has read the last one:
     * the next step starts from what is stored, not from what the page last read, and keeps About.
     */
    @Test
    fun quickStepsEachCount() = withApp { app, scope ->
        val inv = app.inventory
        val id = inv.addItem("Pins")
        inv.setQuantity(id, 3, approx = false)
        val m = page(app, id, scope)
        m.state.await { it.item?.count == 3L }
        m.close()

        assertTrue(m.stepCount(+1))
        assertTrue(m.stepCount(+1))
        assertEquals(5L, inv.getItem(id)?.count)
        assertTrue(m.stepCount(-1))
        assertEquals(4L, inv.getItem(id)?.count)

        assertTrue(m.setAbout(true))
        assertTrue(m.stepCount(+1))
        assertEquals(5L to true, inv.getItem(id)?.let { it.count to it.approx }, "About stays on")
        assertTrue(m.setAbout(false))
        assertEquals(5L to false, inv.getItem(id)?.let { it.count to it.approx })
        assertTrue(m.setQuantity(3, approx = false))
        assertEquals(3L, inv.getItem(id)?.count, "back to the count the page last read")
        assertEquals("3", m.state.value.draftCount)
    }

    /** R31: a photo already marked outdated is not asked about again: its line, with its own Still right, says it. */
    @Test
    fun noPhotoQuestionWhileThePhotoIsOutdated() = withApp { app, scope ->
        val id = app.inventory.addItem("Lamp")
        app.photos.add(id, null, ByteSource { bytesInput(ByteArray(3000) { (it * 7).toByte() }) })
        app.inventory.setPhotoOutdated(id, true)
        val m = page(app, id, scope)
        m.state.await { it.photos.size == 1 && it.item?.photoOutdated == true }
        assertTrue(m.setQuantity(2, approx = false))
        assertFalse(m.state.value.askPhoto)
    }

    /** R44: a date, or a number, emptied and left is empty; half-way through, or never filled in, nothing is written. */
    @Test
    fun aValueIsEmptied() = withApp { app, scope ->
        val id = app.inventory.addItem("Milk")
        val expiry = app.fields.define("Best before", FieldType.DATE, itemId = id)
        val weight = app.fields.define("Weight", FieldType.NUMBER, unit = "kg", itemId = id)
        app.fields.set(id, expiry, FieldInput.Date(2027, 3, 31))
        app.fields.set(id, weight, FieldInput.Number(5.0, "kg"))
        val m = page(app, id, scope)
        m.state.await { it.fields.size == 2 }
        fun value(def: String) = m.state.value.fields.single { it.def.id == def }
        m.editField(expiry, "")
        // Left for a moment: what is being typed is not over yet.
        m.saveDrafts()
        assertEquals(FieldInput.Date(2027, 3, 31), app.fields.get(id, expiry))
        assertTrue(m.commitField(expiry))
        m.state.await { value(expiry).shown(EnStrings).isEmpty() }
        assertEquals(FieldInput.EMPTIED, app.fields.get(id, expiry))
        assertEquals(emptyMap(), m.state.value.fieldDrafts)

        // A number's digits taken out, and its unit left there.
        m.editField(weight, " kg")
        m.saveDrafts()
        assertEquals(FieldInput.Number(5.0, "kg"), app.fields.get(id, weight))
        assertTrue(m.commitField(weight))
        assertEquals(FieldInput.EMPTIED, app.fields.get(id, weight))
        m.state.await { value(weight).shown(EnStrings).isEmpty() }
        // What does not read as a number is still put back.
        m.editField(weight, "some")
        assertFalse(m.commitField(weight))
        assertEquals(FieldInput.EMPTIED, app.fields.get(id, weight))

        // A field never filled in stays so.
        app.fields.define("Width", FieldType.NUMBER, itemId = id).let { width ->
            m.state.await { it.fields.size == 3 }
            m.editField(width, " ")
            assertTrue(m.commitField(width))
            assertNull(app.fields.get(id, width))
            assertEquals(emptyMap(), m.state.value.fieldDrafts)
        }
        val manual = app.fields.define("Manual", FieldType.WEB_LINK, itemId = id)
        app.fields.set(id, manual, FieldInput.Web("https://example.org"))
        m.state.await { s -> s.fields.any { it.def.id == manual && it.shown(EnStrings).isNotEmpty() } }
        m.editField(manual, "")
        assertTrue(m.commitField(manual))
        assertEquals(FieldInput.EMPTIED, app.fields.get(id, manual))
        m.close()
    }

    /** R46: ✕ takes a field added here off, with what is typed in it saved; Undo brings both back. */
    @Test
    fun aFieldTakenOffComesBackWithItsValue() = withApp { real, scope ->
        val app = FailingFields(real)
        val id = real.inventory.addItem("Milk")
        val brand = real.fields.define("Brand", FieldType.TEXT, itemId = id)
        val m = page(app, id, scope)
        m.state.await { it.fields.singleOrNull()?.alone == true }
        m.editField(brand, "Acme")
        // Not saved: the field stays with its text, though it could be taken off.
        app.failNext()
        assertFalse(m.removeField(brand))
        assertEquals("Acme", m.state.value.fieldDrafts[brand])
        assertNull(m.state.value.undo)
        assertTrue(m.removeField(brand))
        m.state.await { it.fields.isEmpty() }
        assertEquals("Brand", (m.state.value.undo as ItemUndo.FieldRemoved).def.name)
        assertFalse(m.removeField(brand))
        m.undo()
        assertEquals("Acme", m.state.await { it.fields.size == 1 }.fields.single().shown(EnStrings))
        assertNull(m.state.value.undo)

        // Added again from Add field, there is nothing to take back; deleted meanwhile, nothing to bring back.
        assertTrue(m.removeField(brand))
        m.state.await { it.fields.isEmpty() }
        m.addField(brand)
        assertNull(m.state.value.undo)
        m.state.await { it.fields.size == 1 }
        assertTrue(m.removeField(brand))
        real.fields.delete(brand)
        m.undo()
        assertNull(m.state.value.undo)
        assertFalse(m.state.value.failure != null)
        m.close()
    }

    /**
     * Leaving the app half-way through a date (to look it up in another one) keeps what is typed as it is: it does not
     * read as a date yet, and saving would throw it away. One cleared to be typed again is not saved as empty either.
     */
    @Test
    fun saveDraftsLeavesAFieldBeingTyped() = withApp { app, scope ->
        val id = app.inventory.addItem("Milk")
        val opened = app.fields.define("Bought", FieldType.DATE)
        val brand = app.fields.define("Brand", FieldType.TEXT)
        listOf(opened, brand).forEach { app.fields.attachToItem(it, id) }
        app.fields.set(id, brand, FieldInput.Text("Acme"))
        val m = page(app, id, scope)
        m.state.await { it.fields.size == 2 }
        m.editField(opened, "2026-")
        m.editField(brand, "")
        m.saveDrafts()
        assertEquals(mapOf(opened to "2026-", brand to ""), m.state.value.fieldDrafts)
        assertEquals(FieldInput.Text("Acme"), app.fields.get(id, brand))
    }

    /** A year typed half-way reads as 20xx: leaving the app keeps it typed and the old date saved; leaving the field saves it. */
    @Test
    fun saveDraftsLeavesAYearBeingTyped() = withApp { app, scope ->
        val id = app.inventory.addItem("Milk")
        val expiry = app.fields.define("Expiry", FieldType.DATE, itemId = id)
        app.fields.set(id, expiry, FieldInput.Date(2026, 6, 15))
        val m = page(app, id, scope)
        m.state.await { it.fields.size == 1 }
        for (half in listOf("31/3/20", "mar 31 20")) {
            m.editField(expiry, half)
            m.saveDrafts()
            assertEquals(mapOf(expiry to half), m.state.value.fieldDrafts)
            assertEquals(FieldInput.Date(2026, 6, 15), app.fields.get(id, expiry))
        }
        m.editField(expiry, "31/3/27")
        assertTrue(m.commitField(expiry))
        assertEquals(FieldInput.Date(2027, 3, 31), app.fields.get(id, expiry))
    }

    /** Typing in the move picker filters the places read as it opened: no keystroke asks the database again. */
    @Test
    fun typingInTheMovePickerReadsNothing() = withApp { app, scope ->
        val inv = app.inventory
        val cellar = inv.addPlace("Cellar")
        inv.addPlace("Garage")
        val pins = inv.addItem("Pins")
        val hooked = HookedApp(app)
        val m = page(hooked, pins, scope)
        m.openMove()
        m.state.await { it.moveRows.size == 2 }
        delay(300)
        val read = hooked.uses.get()

        m.setMoveText("cel")
        m.state.await { s -> s.moveRows.map { it.place.id } == listOf(cellar) }
        delay(100)
        assertEquals(read, hooked.uses.get(), "reads while typing")

        // A place that comes in meanwhile (a sync) is listed as it lands.
        m.setMoveText("")
        inv.addPlace("Attic")
        m.state.await { it.moveRows.size == 3 }
    }

    /**
     * Saved while the person is still typing (another window, the phone's app in the background), what is typed stays as
     * typed: no space is taken off a name, and half a number does not turn into "1 kg" under the caret.
     */
    @Test
    fun saveDraftsLeavesTheTypedTextAsItIs() = withApp { app, scope ->
        val id = app.inventory.addItem("Pins")
        val weight = app.fields.define("Weight", FieldType.NUMBER, unit = "kg")
        app.fields.attachToItem(weight, id)
        val m = page(app, id, scope)
        m.state.await { it.fields.size == 1 }
        m.editName("Blue ")
        m.editField(weight, "1")
        m.saveDrafts()
        assertEquals("Blue", app.inventory.getItem(id)?.name)
        assertEquals(FieldInput.Number(1.0, "kg"), app.fields.get(id, weight))
        m.state.await { it.item?.name == "Blue" && it.fields.single().value != null }
        assertEquals("Blue ", m.state.value.draftName)
        assertEquals("1", m.state.value.fieldDrafts[weight])

        // Typed on, saved again, then left: the whole of it is there, and the fields read as saved.
        m.editName("Blue pins")
        m.editField(weight, "1.5")
        m.saveDrafts()
        assertTrue(m.finish())
        assertEquals("Blue pins", app.inventory.getItem(id)?.name)
        assertEquals(FieldInput.Number(1.5, "kg"), app.fields.get(id, weight))
        assertEquals(emptyMap(), m.state.value.fieldDrafts)
        assertFalse(m.state.value.edited)
    }

    /** A save that waits for the person (the gallery picker over the page) does not hold back the drafts. */
    @Test
    fun saveDraftsDoesNotWaitForAPicker() = withApp { app, scope ->
        val id = app.inventory.addItem("Pins")
        val m = page(app, id, scope)
        val picked = CompletableDeferred<Unit>()
        m.save { picked.await() }
        m.editNotes("In the tin")
        withTimeoutOrNull(2_000) { m.saveDrafts() }
        assertEquals("In the tin", app.inventory.getItem(id)?.notes)
        picked.complete(Unit)
    }
}
