package com.hazia.chatelaine.ui.item

import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.GatedApp
import com.hazia.chatelaine.ui.MAX_UNSAVED
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.testDir
import com.hazia.chatelaine.ui.withApp
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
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

    /** N1: two pages whose saves keep failing do not hand the pane to each other; the earlier one waits on Search. */
    @Test
    fun twoFailingPagesDoNotPingPong() = withSession {
        val a = real.inventory.addItem("Pins")
        val b = real.inventory.addItem("Thimble")
        val pageA = open(a)
        pageA.editNotes("In the tin")
        val pageB = openWhileFailing(b, ending = a) // opening B ends A, whose save fails
        assertEquals(listOf(a), unsaved())
        assertSame(pageB, session.openItemPage)
        assertEquals(listOf(UnsavedItem(a, "Pins")), session.unsavedItems.value)
        // B fails too as it ends: nothing is open now, so B comes back, and A stays held: no ping-pong.
        pageB.editNotes("On the shelf")
        app.failing = true
        session.closeItemPage(b)
        waitUntil("B back") { session.openItemPage === pageB }
        assertEquals(b, session.search.pane.value.openId)
        assertEquals(listOf(a), unsaved())
        assertEquals("On the shelf", pageB.state.value.draftNotes)
        assertTrue(pageB.state.value.saveFailed)
        Thread.sleep(200)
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
        assertSame(page, session.itemPage(a)) // taken up again
        page.editNotes("two")
        session.closeItemPage(a) // end #2: waits for #1's save, then saves "two"
        val second = GatedApp.Gate(fail = true).also { app.gate = it }
        first.open.countDown() // #1 saves "one"; it no longer decides
        second.awaitEntered()
        second.open.countDown() // #2's write fails
        waitUntil("the page back with its bar") { session.openItemPage === page && page.state.value.saveFailed }
        app.gate = null
        assertEquals("one", notes(a))
        assertEquals("two", page.state.value.draftNotes)
        assertTrue(page.state.value.notesEdit.dirty)
        assertEquals(a, session.search.pane.value.openId)
        // Retrying saves it.
        assertTrue(page.commitNotes())
        assertEquals("two", notes(a))
    }

    /** N3: held unsaved pages are kept up to [MAX_UNSAVED]; one more releases the oldest, its drafts dropped. */
    @Test
    fun heldPagesAreCapped() = withSession {
        val ids = (1..MAX_UNSAVED + 2).map { real.inventory.addItem("Box $it") }
        var page = open(ids[0])
        for (i in 1 until ids.size) {
            page.editNotes("notes $i")
            // Opening the next ends this one, whose save fails while another page is open: it is held.
            page = openWhileFailing(ids[i], ending = ids[i - 1])
        }
        val held = unsaved()
        assertEquals(MAX_UNSAVED, held.size)
        // The oldest went: the newest MAX_UNSAVED of the pages before the open one stay.
        assertEquals(ids.subList(ids.size - 1 - MAX_UNSAVED, ids.size - 1), held)
        assertEquals("", notes(ids[0]))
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
        session.closeItemPage(a)
        session.closeItemPage(a) // nothing open: nothing to do
        assertSame(page, session.itemPage(a))
        page.editNotes("two")
        session.closeItemPage(a)
        waitUntil("saved") { notes(a) == "two" && !session.itemPageClosing(a) }
        assertTrue(unsaved().isEmpty())
        assertEquals(null, session.openItemPage)
    }
}
