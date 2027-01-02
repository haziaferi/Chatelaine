package com.hazia.chatelaine.ui.trash

import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.Inventory
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.openChatelaineDatabase
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.HookedApp
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.testApp
import com.hazia.chatelaine.ui.testDir
import com.hazia.chatelaine.ui.withApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout

/** The trash (docs/design/trash.md, R152), through the model its screen draws. */
class TrashModelTest {

    private val day = 86_400_000L

    /** Decision 2: newest deleted first; the days left and the last two parts of the place; the warning at 3 or fewer. */
    @Test
    fun listsTheTrashNewestFirstWithDaysLeft() = withApp { app, scope ->
        val inv = app.inventory
        val home = inv.addPlace("Home")
        val bathroom = inv.addPlace("Bathroom", home)
        val cabinet = inv.addPlace("Cabinet under the sink", bathroom)
        val bleach = inv.addItem("Bleach")
        val pins = inv.addItem("Pins")
        inv.placeItem(bleach, cabinet)
        inv.trashItem(bleach)
        inv.trashItem(pins)
        val trashed = inv.trash().associate { it.item.id to it.trashedAt }

        val soon = TrashModel(app, scope, now = { trashed.getValue(pins) + 27 * day + 1 }).also { it.reads.shown() }
        val rows = soon.state.await { !it.loading }.rows
        assertEquals(listOf("Pins", "Bleach"), rows.map { it.name })
        assertEquals(listOf("Bathroom", "Cabinet under the sink"), rows[1].place)
        assertTrue(rows[0].place.isEmpty())
        assertEquals(3, rows[0].daysLeft)
        assertTrue(rows[0].soon)

        val fresh = TrashModel(app, scope, now = { trashed.getValue(pins) }).also { it.reads.shown() }
        val first = fresh.state.await { !it.loading }.rows[0]
        assertEquals(30, first.daysLeft)
        assertFalse(first.soon)

        // A stamp a little ahead of this device's clock still reads 30, never 31.
        val behind = TrashModel(app, scope, now = { trashed.getValue(pins) - 5_000 }).also { it.reads.shown() }
        assertEquals(30, behind.state.await { !it.loading }.rows[0].daysLeft)
    }

    /** Decision 3: a restore brings it back to its place, says where, and it leaves the list. */
    @Test
    fun restoreBringsItBackToItsPlace() = withApp { app, scope ->
        val inv = app.inventory
        val cabinet = inv.addPlace("Cabinet under the sink")
        val bleach = inv.addItem("Bleach")
        inv.placeItem(bleach, cabinet)
        inv.trashItem(bleach)
        val model = TrashModel(app, scope).also { it.reads.shown() }
        model.state.await { it.rows.size == 1 }

        model.restore(bleach)

        assertEquals(cabinet, inv.getItem(bleach)?.placeId)
        val state = model.state.await { it.rows.isEmpty() }
        assertEquals(Restored(bleach, "Bleach", "Cabinet under the sink", placeLost = false), state.restored)
    }

    /** Decision 3: its place deleted meanwhile, it comes back where that place's items went, or unplaced and said so. */
    @Test
    fun restoreAfterItsPlaceWentSaysWhere() = withApp { app, scope ->
        val inv = app.inventory
        val drawer = inv.addPlace("Drawer")
        val bleach = inv.addItem("Bleach")
        inv.placeItem(bleach, drawer)
        inv.trashItem(bleach)
        inv.deletePlace(drawer)
        val model = TrashModel(app, scope).also { it.reads.shown() }
        model.state.await { it.rows.size == 1 }

        model.restore(bleach)

        assertNull(inv.getItem(bleach)?.placeId)
        val restored = model.state.await { it.restored != null }.restored!!
        assertNull(restored.place)
        assertTrue(restored.placeLost)
    }

    /** Decision 4: Empty trash asks first; Keep them leaves all; Empty trash deletes all for good. */
    @Test
    fun emptyingAsksFirst() = withApp { app, scope ->
        val inv = app.inventory
        val ids = listOf("Bleach", "Pins", "Sponges").map { inv.addItem(it) }
        ids.forEach { inv.trashItem(it) }
        val model = TrashModel(app, scope).also { it.reads.shown() }
        model.state.await { it.rows.size == 3 }

        model.askEmpty()
        assertTrue(model.state.value.asking)
        model.keep()
        assertFalse(model.state.value.asking)
        assertEquals(3, inv.trash().size)

        model.askEmpty()
        model.empty()
        assertTrue(inv.trash().isEmpty())
        ids.forEach { assertNull(inv.getItem(it)) }
        assertTrue(model.state.await { it.empty }.rows.isEmpty())
    }

    /** An item restored on another device meanwhile: nothing goes, and the list shows what the trash holds now. */
    @Test
    fun emptyingRefusedWhenTheTrashChanged() = withApp { app, scope ->
        val inv = app.inventory
        val bleach = inv.addItem("Bleach")
        val pins = inv.addItem("Pins")
        inv.trashItem(bleach)
        inv.trashItem(pins)
        val model = TrashModel(app, scope).also { it.reads.shown() }
        model.state.await { it.rows.size == 2 }
        model.askEmpty()
        inv.restoreFromTrash(pins)

        model.empty()

        assertEquals(listOf(bleach), inv.trash().map { it.item.id })
        assertEquals(listOf("Bleach"), model.state.await { it.rows.size == 1 }.rows.map { it.name })
        assertFalse(model.state.value.failed)
    }

    /** Decision 5: nothing in the trash. */
    @Test
    fun anEmptyTrash() = withApp { app, scope ->
        val model = TrashModel(app, scope).also { it.reads.shown() }
        assertTrue(model.state.await { !it.loading }.empty)
        model.askEmpty()
        assertFalse(model.state.value.asking)
    }

    /** R152: an item whose 30 days are over is gone for good, never offered for a restore the data would refuse. */
    @Test
    fun anExpiredItemIsPurgedNotListed() = withApp { app, scope ->
        val inv = app.inventory
        val old = inv.addItem("Old rag")
        inv.trashItem(old)
        val at = inv.trash().single().trashedAt
        val model = TrashModel(app, scope, now = { at + 30 * day }).also { it.reads.shown() }
        assertTrue(model.state.await { !it.loading }.empty)
        assertNull(inv.getItem(old))
    }

    /** R152: with no sync folder, an item whose 30 days are over goes at the start, the trash never looked at. */
    @Test
    fun anExpiredItemIsPurgedAtTheStart() = withApp { app, scope ->
        val inv = app.inventory
        val old = inv.addItem("Old rag")
        inv.trashItem(old)
        val at = inv.trash().single().trashedAt
        TrashModel(app, scope, now = { at + 30 * day })
        withTimeout(5_000) { while (inv.trash().isNotEmpty()) delay(20) }
        assertNull(inv.getItem(old))
    }

    /** R152: with a sync folder set, what the screen reads as it starts deletes nothing: the sync's purge does. */
    @Test
    fun theSessionLeavesThePurgeToTheSync() = withApp { app, scope ->
        val inv = app.inventory
        val old = inv.addItem("Pins")
        inv.trashItem(old)
        val at = inv.trash().single().trashedAt
        val model = TrashModel(app, scope, now = { at + 31 * day }, purges = { false }).also { it.reads.shown() }
        assertTrue(model.state.await { !it.loading }.rows.isEmpty(), "past its days it is not offered")
        assertEquals(1, inv.trash().size)
    }

    /**
     * R152: the 7 more days are a sync folder's. Its folder taken away, an item past its 30 days goes the next time the
     * trash is read.
     */
    @Test
    fun aFolderTakenAwayEndsTheWait() = withApp { app, scope ->
        val inv = app.inventory
        inv.trashItem(inv.addItem("Old rag"))
        val at = inv.trash().single().trashedAt
        var folder = true
        val model = TrashModel(app, scope, now = { at + 31 * day }, purges = { !folder }).also { it.reads.shown() }
        assertTrue(model.state.await { !it.loading }.empty)
        assertEquals(1, inv.trash().size)

        folder = false
        inv.addItem("Pins") // a change, so the trash is read again
        withTimeout(5_000) { while (inv.trash().isNotEmpty()) delay(20) }
    }

    /** R152: with an old item waiting, unlisted, for the sync to purge it, Empty trash still empties what it showed. */
    @Test
    fun emptyTrashWorksWhileAnOldItemWaitsForTheSync() = withApp { app, scope ->
        val inv = app.inventory
        val old = inv.addItem("Old rag")
        inv.trashItem(old)
        val at = inv.trash().single().trashedAt
        delay(5) // the next one is trashed later, so it has not reached its 30 days
        val pins = inv.addItem("Pins")
        inv.trashItem(pins)
        val model = TrashModel(app, scope, now = { at + 30 * day }, purges = { false }).also { it.reads.shown() }
        assertEquals(listOf("Pins"), model.state.await { !it.loading }.rows.map { it.name })

        model.askEmpty()
        model.empty()

        assertEquals(listOf(old), inv.trash().map { it.item.id }, "the old one is left to the sync")
        assertTrue(model.state.await { it.empty }.rows.isEmpty())
    }

    /** [real], whose inventory can be used [left] times more; then every use fails. */
    private class UsesLeft(private val real: AppData, @Volatile var left: Int = Int.MAX_VALUE) : AppData by real {
        override val inventory: Inventory
            get() = synchronized(this) {
                check(left > 0) { "a forced failure" }
                left--
                real.inventory
            }
    }

    /** A read that fails after a restore or Empty trash did its work ends nothing: uncaught, it would end the phone's app. */
    @Test
    fun aFailedReadAfterTheWriteIsNotAFailure() = withApp { app, scope ->
        val inv = app.inventory
        val bleach = inv.addItem("Bleach")
        val pins = inv.addItem("Pins")
        listOf(bleach, pins).forEach { inv.trashItem(it) }
        val uses = UsesLeft(app)
        val model = TrashModel(uses, scope, purges = { false }).also { it.reads.shown() }
        model.state.await { it.rows.size == 2 }

        uses.left = 1
        model.restore(bleach)
        assertEquals("Bleach", inv.getItem(bleach)?.name)
        assertFalse(model.state.value.failed)

        uses.left = Int.MAX_VALUE
        inv.addItem("Sponges") // a change, so the list reads again
        model.state.await { it.rows.size == 1 }
        uses.left = 1
        model.empty()
        assertTrue(inv.trash().isEmpty())
        assertFalse(model.state.value.failed)
    }

    /** A change made while the screen is closed reads nothing here; the screen opened, it reads at once. */
    @Test
    fun readsOnlyWhileShown() = withApp { app, scope ->
        val hooked = HookedApp(app)
        val m = TrashModel(hooked, scope, purges = { false })
        app.inventory.trashItem(app.inventory.addItem("Pins"))
        delay(300)
        assertEquals(0, hooked.uses.get(), "reads while closed")
        assertEquals(0, hooked.following.value, "tables followed while closed")

        m.reads.shown()
        m.state.await { it.rows.size == 1 }
        m.reads.hidden()
        hooked.following.await { it == 0 }
        val read = hooked.uses.get()
        app.inventory.trashItem(app.inventory.addItem("Bleach"))
        delay(300)
        assertEquals(read, hooked.uses.get(), "reads once closed again")
        m.reads.shown()
        m.state.await { it.rows.size == 2 }
    }

    /** R152: the session tells the trash so: past its days, an item waits for the sync only while a sync folder is set. */
    @Test
    fun onlyASyncFolderMakesTheSessionWait() {
        assertEquals(1, leftInTheTrash(syncFolder = "a folder"))
        assertEquals(0, leftInTheTrash(syncFolder = null))
    }

    /** How many items the database still holds in the trash once a session has read it, 31 days after the deletion. */
    private fun leftInTheTrash(syncFolder: String?): Int = runBlocking {
        val dir = testDir()
        val file = File(dir, DATABASE_NAME)
        val then = System.currentTimeMillis() - 31 * day
        LocalAppData.open(file, dir, open = { openChatelaineDatabase(file) }, wallMillis = { then }).use {
            it.inventory.trashItem(it.inventory.addItem("Pins"))
        }
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            settings.update { it.copy(syncFolder = syncFolder) }
            val session = AppSession(app, settings, scope, deviceTag = "en-GB")
            session.trash.reads.shown()
            assertTrue(session.trash.state.await { !it.loading }.rows.isEmpty(), "past its days it is not offered")
            app.inventory.trash().size
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
            app.close()
            dir.deleteRecursively()
        }
    }
}
