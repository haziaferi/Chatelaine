package com.hazia.chatelaine.ui.item

import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.GatedApp
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.search.SearchNotice
import com.hazia.chatelaine.ui.testApp
import com.hazia.chatelaine.ui.testDir
import com.hazia.chatelaine.ui.withApp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * The session's Item pages (fix round 2: one state machine for opening, ending and holding pages), driven through
 * [AppSession] over a database whose writes fail or wait on demand ([GatedApp]). On Windows a page that comes back goes
 * to Search's pane.
 */
class ItemPagesTest {

    private class Fixture(val real: LocalAppData, val app: GatedApp, val session: AppSession)

    private fun withSession(block: suspend Fixture.() -> Unit) = withApp { real, scope ->
        val app = GatedApp(real)
        val settings = FileSettingsStore(File(testDir(), "$LOCAL_DIR/settings.json"))
        Fixture(real, app, AppSession(app, settings, scope, deviceTag = "en-GB")).block()
    }

    /** Polls [p] (a state several flows share) for up to five seconds. */
    private fun waitUntil(what: String, p: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!p()) {
            check(System.currentTimeMillis() < end) { "timed out: $what" }
            Thread.sleep(10)
        }
    }

    private suspend fun ItemModel.loaded() = state.await { !it.loading }

    /** [name]'s page, open and read. */
    private suspend fun Fixture.open(id: String): ItemModel = session.itemPage(id).also { it.loaded() }

    private fun Fixture.notes(id: String) = kotlinx.coroutines.runBlocking { real.inventory.getItem(id) }?.notes

    private fun Fixture.unsaved() = session.unsavedItems.value.map { it.itemId }

    /**
     * Opens [id]'s page while writes fail, so the page it ends fails to save and is settled; then writes work again,
     * and a change lets the new page read.
     */
    private suspend fun Fixture.openWhileFailing(id: String, ending: String): ItemModel {
        app.failing = true
        val page = session.itemPage(id)
        waitUntil("$ending settled") { !session.itemPageClosing(ending) }
        app.failing = false
        real.inventory.addTag("poke ${System.nanoTime()}")
        page.loaded()
        return page
    }

    /**
     * Item.md P12: an item brought back by Undo opens a live page, though the deleted one is still held by a save of its
     * own (a large photo being stored).
     */
    @Test
    fun anItemBroughtBackOpensALivePage() = withSession {
        val id = real.inventory.addItem("Pins")
        val first = open(id)
        val storing = CompletableDeferred<Unit>()
        first.save { storing.await() }
        first.delete()
        session.closeItemPage(id)
        session.search.undoDelete()
        waitUntil("Pins back") { kotlinx.coroutines.runBlocking { real.inventory.getItem(id) } != null }
        val again = session.itemPage(id)
        val live = again !== first
        storing.complete(Unit)
        assertTrue(live, "the deleted page came back")
        again.loaded()
        assertFalse(again.state.value.gone)
        again.editNotes("In the tin")
        session.closeItemPage(id)
        waitUntil("the notes saved") { notes(id) == "In the tin" }
    }

    /** The same for a page open under another screen while its item goes and comes back, here by a sync. */
    @Test
    fun anItemBroughtBackUnderAnotherScreenOpensALivePage() = withSession {
        val id = real.inventory.addItem("Pins")
        val first = open(id)
        session.nav.open(Route.Settings)
        real.inventory.trashItem(id)
        first.state.await { it.gone }
        waitUntil("its page ended") { session.openItemPage == null }
        real.inventory.restoreFromTrash(id)
        val again = open(id)
        assertFalse(again.state.value.gone)
        again.editNotes("In the tin")
        session.closeItemPage(id)
        waitUntil("the notes saved") { notes(id) == "In the tin" }
    }

    /** Item.md P12: a page left while its delete is under way still gets the line, and its Undo. */
    @Test
    fun aDeleteThatEndsAfterItsPageIsLeftHasUndo() = withSession {
        val id = real.inventory.addItem("Pins")
        val page = open(id)
        val gate = GatedApp.Gate(fail = false)
        app.gate = gate
        page.save { delete() }
        gate.awaitEntered()
        session.closeItemPage(id)
        val before = session.search.notice.value
        app.gate = null
        gate.open.countDown()
        waitUntil("the line") { session.search.notice.value == SearchNotice.Deleted(id, "Pins") }
        assertEquals(null, before)
        session.search.undoDelete()
        waitUntil("Pins back") { runBlocking { real.inventory.getItem(id) } != null }
    }

    /** Opened again from a list not read again yet, an item deleted here is not called deleted elsewhere: Undo stays. */
    @Test
    fun openingAnItemJustDeletedKeepsItsUndo() = withSession {
        val id = real.inventory.addItem("Pins")
        open(id).delete()
        session.closeItemPage(id)
        session.search.showInPane(id)
        session.itemPage(id).state.await { it.gone }
        waitUntil("the pane empty") { session.search.pane.value.openId == null }
        assertEquals(SearchNotice.Deleted(id, "Pins"), session.search.notice.value)
    }

    /** Item.md P12: the trash's "Pins is back" ends with the line of a newer delete, which it would contradict. */
    @Test
    fun aDeleteEndsTheTrashsNotice() = withSession {
        val id = real.inventory.addItem("Pins")
        real.inventory.trashItem(id)
        session.trash.restore(id)
        assertEquals(id, session.trash.state.value.restored?.itemId)
        open(id).delete()
        assertEquals(SearchNotice.Deleted(id, "Pins"), session.search.notice.value)
        assertEquals(null, session.trash.state.value.restored)
    }

    /** N1: two pages whose saves keep failing do not hand the pane to each other; the earlier one waits on Search. */
    @Test
    fun twoFailingPagesDoNotPingPong() = withSession {
        val a = real.inventory.addItem("Pins")
        val b = real.inventory.addItem("Thimble")
        val pageA = open(a)
        pageA.editNotes("In the tin")
        val pageB = openWhileFailing(b, ending = a) // opening B ends A, whose save fails
        waitUntil("A on Search's bar") { session.unsavedItems.value == listOf(UnsavedItem(a, "Pins")) }
        assertSame(pageB, session.openItemPage)
        // B fails too as it ends: nothing is open now, so B comes back, and A stays held: no ping-pong.
        pageB.editNotes("On the shelf")
        app.failing = true
        session.closeItemPage(b)
        // The page is taken up first, shown in the pane next.
        waitUntil("B back") { session.openItemPage === pageB && session.search.pane.value.openId != null }
        assertEquals(b, session.search.pane.value.openId)
        assertEquals(listOf(a), unsaved())
        assertEquals("On the shelf", pageB.state.value.draftNotes)
        assertTrue(pageB.state.value.saveFailed)
        // Both ends have settled, and nothing is being ended: no further reopen can come.
        waitUntil("two ends settled") { session.itemPageSettles.value == 2 }
        assertTrue(!session.itemPageClosing(a) && !session.itemPageClosing(b))
        assertSame(pageB, session.openItemPage)
        assertEquals(listOf(a), unsaved())

        // "Open" on Search's bar takes A up again, its draft kept; once writes work, it saves and B ends saved.
        app.failing = false
        session.openUnsaved(a)
        assertEquals(a, session.search.pane.value.openId)
        assertSame(pageA, session.itemPage(a))
        assertEquals("In the tin", pageA.state.value.draftNotes)
        waitUntil("B ended, saved") { notes(b) == "On the shelf" && !session.itemPageClosing(b) }
        session.closeItemPage(a)
        waitUntil("A saved") { notes(a) == "In the tin" && !session.itemPageClosing(a) && unsaved().isEmpty() }
    }

    /** N2: a page taken up again while its end waits, then ended again: only the newest end decides, and its failure shows. */
    @Test
    fun onlyTheNewestEndDecides() = withSession {
        val a = real.inventory.addItem("Pins")
        val page = open(a)
        page.editNotes("one")
        val first = GatedApp.Gate(fail = false).also { app.gate = it }
        session.closeItemPage(a) // end #1: held at its write of "one"
        first.awaitEntered()
        // Nothing else uses the store meanwhile: what waits at the gate is #1's write alone.
        assertEquals(1, first.entries.get())
        assertSame(page, session.itemPage(a)) // taken up again
        page.editNotes("two")
        session.closeItemPage(a) // end #2: waits for #1's save, then saves "two"
        val second = GatedApp.Gate(fail = true).also { app.gate = it }
        first.open.countDown() // #1 saves "one"; it no longer decides
        waitUntil("#1 saved") { notes(a) == "one" }
        second.open.countDown() // #2's write fails (as does any read after #1's save)
        waitUntil("the page back with its bar") {
            session.openItemPage === page && page.state.value.saveFailed && session.search.pane.value.openId != null
        }
        app.gate = null
        assertEquals("one", notes(a))
        assertEquals("two", page.state.value.draftNotes)
        assertTrue(page.state.value.notesEdit.dirty)
        assertEquals(a, session.search.pane.value.openId)
        // Retrying saves it.
        assertTrue(page.commitNotes())
        assertEquals("two", notes(a))
    }

    /**
     * Fix round 3 (B): held unsaved pages stay, however many, drafts and all; Search names the newest, "Open" takes it up
     * again, and once it is saved the next one is named.
     */
    @Test
    fun heldPagesStayUntilSaved() = withSession {
        val ids = (1..5).map { real.inventory.addItem("Box $it") }
        var page = open(ids[0])
        for (i in 1 until ids.size) {
            page.editNotes("notes $i")
            // Opening the next ends this one, whose save fails while another page is open: it is held.
            page = openWhileFailing(ids[i], ending = ids[i - 1])
        }
        waitUntil("four held") { unsaved() == ids.dropLast(1) }
        val newest = ids[3]
        session.openUnsaved(newest)
        val taken = session.itemPage(newest)
        assertEquals("notes 4", taken.state.value.draftNotes)
        session.closeItemPage(newest)
        waitUntil("the newest saved, the next named") { notes(newest) == "notes 4" && unsaved() == ids.take(3) }
        assertEquals("", notes(ids[0]))
        assertEquals("notes 1", session.itemPage(ids[0]).state.value.draftNotes)
    }

    /** Fix round 3 (A): leaving twice while saves keep failing: the page comes back once, then waits on Search's bar. */
    @Test
    fun leavingTwiceWhileFailingEndsWithTheBar() = withSession {
        val a = real.inventory.addItem("Pins")
        val page = open(a)
        page.editNotes("In the tin")
        app.failing = true
        session.search.closePane()
        session.closeItemPage(a) // ✕: the end fails, and the page comes back
        waitUntil("back once") { session.openItemPage === page && session.search.pane.value.openId == a }
        session.search.closePane()
        session.closeItemPage(a) // ✕ again: it fails again, and waits on Search's bar
        waitUntil("held") { unsaved() == listOf(a) && session.itemPageSettles.value == 2 }
        assertEquals(null, session.openItemPage)
        assertEquals(null, session.search.pane.value.openId)
        app.failing = false
    }

    /**
     * A one-off action that failed as the page was left, before the page drew it: no draft keeps it, so the page comes
     * back with its bar, though its notes were saved since (item.md, "A save that fails"). Left once more, it ends.
     */
    @Test
    fun anActionThatFailedUnseenBringsThePageBackOnce() = withSession {
        val a = real.inventory.addItem("Pins")
        val page = open(a)
        app.failing = true
        page.clearOutdated()
        app.failing = false
        page.editNotes("In the tin")
        session.closeItemPage(a)
        waitUntil("the page back") { session.itemPageSettles.value == 1 && session.openItemPage === page }
        assertEquals(a, session.search.pane.value.openId)
        assertEquals("In the tin", notes(a))
        assertEquals(ItemFailure.Action, page.state.value.failure, "its bar says why")
        page.drawn(page.state.value)
        session.search.closePane()
        session.closeItemPage(a)
        waitUntil("ended") { session.itemPageSettles.value == 2 }
        assertEquals(null, session.openItemPage)
        assertTrue(unsaved().isEmpty())
    }

    /**
     * The same with its notes not saved either: the notes are still in their field, the action is nowhere, so the bar is
     * the action's, never the drafts' "It's not lost".
     */
    @Test
    fun aLostActionIsSaidThoughADraftFailsToo() = withSession {
        val a = real.inventory.addItem("Pins")
        val page = open(a)
        app.failing = true
        page.clearOutdated()
        page.editNotes("In the tin")
        session.closeItemPage(a)
        waitUntil("the page back") { session.itemPageSettles.value == 1 && session.openItemPage === page }
        assertEquals(ItemFailure.Action, page.state.value.failure)
        assertEquals("In the tin", page.state.value.draftNotes)
        app.failing = false
        page.drawn(page.state.value)
        session.search.closePane()
        session.closeItemPage(a)
        waitUntil("ended") { session.itemPageSettles.value == 2 }
        assertEquals("In the tin", notes(a))
        assertEquals(null, session.openItemPage)
    }

    /** Notes saved right after an action failed do not take its bar away before the page has drawn it. */
    @Test
    fun aSavedDraftDoesNotHideAnActionNotYetSeen() = withSession {
        val a = real.inventory.addItem("Pins")
        val page = open(a)
        app.failing = true
        page.clearOutdated()
        app.failing = false
        page.editNotes("In the tin")
        assertTrue(page.commitNotes())
        assertEquals(ItemFailure.Action, page.state.value.failure)
        page.drawn(page.state.value)
        page.editNotes("In the box")
        assertTrue(page.commitNotes())
        assertEquals(null, page.state.value.failure)
    }

    /** A save under way that fails as the page is left, and goes through as the page ends, lost nothing: it ends. */
    @Test
    fun aDraftSavedAtTheSecondTryEndsThePage() = withSession {
        val a = real.inventory.addItem("Pins")
        val page = open(a)
        page.editNotes("In the tin")
        val failing = GatedApp.Gate(fail = true).also { app.gate = it }
        page.save { commitNotes() }
        failing.awaitEntered()
        session.closeItemPage(a)
        app.gate = null
        failing.open.countDown()
        waitUntil("ended") { session.itemPageSettles.value == 1 }
        assertEquals(1, page.state.value.failures)
        assertEquals("In the tin", notes(a))
        assertEquals(null, session.openItemPage)
        assertTrue(unsaved().isEmpty())
    }

    /** Fix round 3 (C): a click on another item while a failing end settles: that item shows, the failed one waits. */
    @Test
    fun aClickDuringAFailingEndWins() = withSession {
        val a = real.inventory.addItem("Pins")
        val b = real.inventory.addItem("Thimble")
        val page = open(a)
        page.editNotes("In the tin")
        val gate = GatedApp.Gate(fail = true).also { app.gate = it }
        session.search.closePane()
        session.closeItemPage(a) // its save waits at the gate
        gate.awaitEntered()
        session.search.showInPane(b, focusName = true) // the click; the pane takes its page a frame later
        gate.open.countDown() // A's save fails
        waitUntil("A held") { unsaved() == listOf(a) }
        app.gate = null
        val pageB = session.itemPage(b)
        assertSame(pageB, session.openItemPage)
        assertEquals(b, session.search.pane.value.openId)
        assertEquals(listOf(a), unsaved())
    }

    /** Moving quickly through several items with their saves under way: each saves, none is held, the last is open. */
    @Test
    fun movingQuicklyThroughItemsSavesEach() = withSession {
        val ids = (1..4).map { real.inventory.addItem("Box $it") }
        val first = open(ids[0])
        first.editNotes("first")
        session.itemPage(ids[1])
        session.itemPage(ids[2])
        val last = session.itemPage(ids[3])
        waitUntil("all ended") { ids.dropLast(1).none { session.itemPageClosing(it) } }
        assertSame(last, session.openItemPage)
        assertEquals("first", notes(ids[0]))
        assertTrue(unsaved().isEmpty())
    }

    /** Two ends in a row, the page taken up between them: the second draft is what is saved. */
    @Test
    fun twoClosesInARow() = withSession {
        val a = real.inventory.addItem("Pins")
        val page = open(a)
        page.editNotes("one")
        // The first end's save waits at the gate, so the page is still held when it is taken up again.
        val gate = GatedApp.Gate(fail = false).also { app.gate = it }
        session.closeItemPage(a)
        session.closeItemPage(a) // nothing open: nothing to do
        assertSame(page, session.itemPage(a))
        app.gate = null
        gate.open.countDown()
        waitUntil("the first end saved") { notes(a) == "one" }
        page.editNotes("two")
        session.closeItemPage(a)
        waitUntil("saved") { notes(a) == "two" && !session.itemPageClosing(a) }
        assertTrue(unsaved().isEmpty())
        assertEquals(null, session.openItemPage)
    }

    /**
     * M2: Windows' window closes with notes typed in the pane and a held page unsaved. [AppSession.flush], called before
     * the scope stops, saves both: the app opened again reads them.
     */
    @Test
    fun closingTheAppSavesThePaneAndTheHeldPages() = runBlocking {
        val dir = testDir()
        val real = testApp(dir)
        val app = GatedApp(real)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val session = AppSession(app, FileSettingsStore(File(testDir(), "$LOCAL_DIR/settings.json")), scope, deviceTag = "en-GB")
        val a = real.inventory.addItem("Pins")
        val b = real.inventory.addItem("Thimble")
        // A is held unsaved: its end failed while B opened.
        val pageA = session.itemPage(a).also { it.state.await { s -> !s.loading } }
        pageA.editNotes("In the tin")
        app.failing = true
        val pageB = session.itemPage(b)
        waitUntil("A held") { session.unsavedItems.value.map { it.itemId } == listOf(a) }
        app.failing = false
        real.inventory.addTag("poke")
        pageB.state.await { !it.loading }
        // Notes typed in the pane, never committed; then the window closes.
        pageB.editNotes("On the shelf")
        pageB.editName("Brass thimble")
        withTimeout(3_000) { session.flush() }
        scope.coroutineContext.job.cancelAndJoin()
        real.close()

        val again = testApp(dir)
        try {
            assertEquals("In the tin", again.inventory.getItem(a)?.notes)
            assertEquals("On the shelf", again.inventory.getItem(b)?.notes)
            assertEquals("Brass thimble", again.inventory.getItem(b)?.name)
        } finally {
            again.close()
            dir.deleteRecursively()
        }
    }

    /** What is typed on a Place page is saved too as the window closes, and one just left is waited for. */
    @Test
    fun closingTheAppSavesThePlacePage() = runBlocking {
        val dir = testDir()
        val real = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val session = AppSession(real, FileSettingsStore(File(testDir(), "$LOCAL_DIR/settings.json")), scope, deviceTag = "en-GB")
        val hall = real.inventory.addPlace("Hall")
        val attic = real.inventory.addPlace("Attic")
        val left = session.placePage(hall).also { it.state.await { s -> !s.loading } }
        left.editNotes("the coats")
        session.closePlacePage(left)
        val open = session.placePage(attic).also { it.state.await { s -> !s.loading } }
        open.editNotes("the boxes")
        withTimeout(3_000) { session.flush() }
        scope.coroutineContext.job.cancelAndJoin()
        real.close()

        val again = testApp(dir)
        try {
            assertEquals("the coats", again.inventory.getPlace(hall)?.notes)
            assertEquals("the boxes", again.inventory.getPlace(attic)?.notes)
        } finally {
            again.close()
            dir.deleteRecursively()
        }
    }

    /** The phone's app going to the background saves the Place page's drafts; a blank name is left as it is. */
    @Test
    fun theBackgroundSavesThePlacePage() = runBlocking {
        val dir = testDir()
        val real = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val session = AppSession(real, FileSettingsStore(File(testDir(), "$LOCAL_DIR/settings.json")), scope, deviceTag = "en-GB")
        try {
            val hall = real.inventory.addPlace("Hall")
            val page = session.placePage(hall).also { it.state.await { s -> !s.loading } }
            page.editName("")
            page.editNotes("the coats")
            session.saveDrafts()
            waitUntil("the notes saved") { runBlocking { real.inventory.getPlace(hall)?.notes } == "the coats" }
            assertEquals("", page.state.value.draftName)
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
            real.close()
            dir.deleteRecursively()
        }
    }
}
