package com.hazia.chatelaine.ui.quickadd

import com.hazia.chatelaine.data.SearchQuery
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.FailingApp
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.testDir
import com.hazia.chatelaine.ui.withApp
import kotlinx.coroutines.withTimeout
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class QuickAddModelTest {

    /** R25, R29, R30: a name is enough; the item has no place, so it is in the inbox, and Search finds it. */
    @Test
    fun addByNameOnlyIsUnplaced() = withApp { app, scope ->
        val model = QuickAddModel(app, scope)
        val id = assertNotNull(model.add("scale remover"))
        val item = assertNotNull(app.inventory.getItem(id))
        assertEquals("scale remover", item.name)
        assertNull(item.placeId)
        assertEquals(listOf(id), app.inventory.search(SearchQuery("scale")).map { it.id })
        assertEquals(listOf(id), app.inventory.search(SearchQuery(unplacedOnly = true)).map { it.id })
        assertEquals(listOf(id), model.state.value.added.map { it.id })
    }

    /**
     * Decision 5: opening the last add's item ends its undo, so Undo never deletes an item edited since; opening
     * another row leaves the undo as it is.
     */
    @Test
    fun openingTheLastAddsItemEndsItsUndo() = withApp { app, scope ->
        val model = QuickAddModel(app, scope)
        val pins = assertNotNull(model.add("Pins"))
        val thimble = assertNotNull(model.add("Thimble"))
        model.opening(pins)
        assertEquals(thimble, model.state.value.lastAdd?.id)
        model.opening(thimble)
        assertNull(model.state.value.lastAdd)
        app.inventory.rename(thimble, "Brass thimble")
        model.undoLast()
        assertEquals("Brass thimble", app.inventory.getItem(thimble)?.name)
    }

    @Test
    fun blankNameAddsNothing() = withApp { app, scope ->
        val model = QuickAddModel(app, scope)
        assertNull(model.add(""))
        assertNull(model.add("   "))
        assertEquals(emptyList(), app.inventory.items())
        assertEquals(emptyList(), model.state.value.added)
        assertNull(model.state.value.lastAdd)
    }

    @Test
    fun spacesAreTrimmed() = withApp { app, scope ->
        val model = QuickAddModel(app, scope)
        val id = assertNotNull(model.add("  pins  "))
        assertEquals("pins", app.inventory.getItem(id)!!.name)
    }

    /** R28: identical things may be separate items. */
    @Test
    fun sameNameTwiceMakesTwoItems() = withApp { app, scope ->
        val model = QuickAddModel(app, scope)
        val first = assertNotNull(model.add("Pins"))
        val second = assertNotNull(model.add("Pins"))
        assertNotEquals(first, second)
        assertEquals(2, app.inventory.items().size)
        // Newest first, and both say another item has their name.
        assertEquals(listOf(second, first), model.state.value.added.map { it.id })
        assertEquals(setOf(first, second), model.state.value.sameName)
    }

    /** Decision 4: names compare as Search does, ignoring case and outer spaces. */
    @Test
    fun sameNameIgnoresCaseAndSpaces() = withApp { app, scope ->
        app.inventory.addItem("Pins")
        val model = QuickAddModel(app, scope)
        val pins = assertNotNull(model.add("pins "))
        val thimble = assertNotNull(model.add("thimble"))
        assertEquals(setOf(pins), model.state.value.sameName)
        assertTrue(thimble !in model.state.value.sameName)
    }

    @Test
    fun enterClearsTheFieldAfterAnAdd() = withApp { app, scope ->
        val model = QuickAddModel(app, scope)
        model.setText("Thimble")
        assertNotNull(model.add())
        assertEquals("", model.state.value.text)
        assertEquals("Thimble", model.state.value.lastAdd?.name)
    }

    /** Decision 5: Undo deletes the item and drops its row. */
    @Test
    fun undoDeletesTheItemAndItsRow() = withApp { app, scope ->
        val model = QuickAddModel(app, scope)
        val pins = assertNotNull(model.add("Pins"))
        val thimble = assertNotNull(model.add("Thimble"))
        assertEquals(thimble, model.state.value.lastAdd?.id)
        model.undoLast()
        assertNull(app.inventory.getItem(thimble))
        assertNotNull(app.inventory.getItem(pins))
        assertEquals(listOf(pins), model.state.value.added.map { it.id })
        assertNull(model.state.value.lastAdd)
        // One undo per add: nothing more to take back.
        model.undoLast()
        assertNotNull(app.inventory.getItem(pins))
    }

    @Test
    fun undoEndsOnTimeOrWithTheNextAdd() = withApp { app, scope ->
        val model = QuickAddModel(app, scope, undoMillis = { 300 })
        val pins = assertNotNull(model.add("Pins"))
        assertEquals(pins, model.state.value.lastAdd?.id)
        val thimble = assertNotNull(model.add("Thimble"))
        // The next add brings its own.
        assertEquals(thimble, model.state.value.lastAdd?.id)
        model.state.await { it.lastAdd == null }
        assertEquals(2, model.state.value.added.size)
    }

    /** Decision 12: a failed save keeps the name in the field and reports it; Add tries again. */
    @Test
    fun aFailedSaveKeepsTheTextAndReportsTheName() = withApp { real, scope ->
        val app = FailingApp(real)
        val model = QuickAddModel(app, scope)
        model.setText("Thimble")
        app.failing = true
        assertNull(model.add())
        assertEquals("Thimble", model.state.value.text)
        assertEquals("Thimble", model.state.value.failedName)
        assertNull(model.state.value.lastAdd)

        model.drawn(model.state.value)

        app.failing = false
        val id = assertNotNull(model.add())
        assertNull(model.state.value.failedName)
        assertEquals("", model.state.value.text)
        assertEquals(listOf(id), model.state.value.added.map { it.id })
    }

    // ---- Fix round 1 ----

    /** F1: the field empties as Enter is pressed, so what is typed next is not prefixed by the old name. */
    @Test
    fun typingRightAfterEnterIsNotPrefixed() = withApp { app, scope ->
        val model = QuickAddModel(app, scope)
        model.setText("Pins")
        model.submit()
        assertEquals("", model.state.value.text)
        model.setText("Thimble")
        model.state.await { s -> s.added.map { it.name } == listOf("Pins") }
        assertEquals("Thimble", model.state.value.text)
    }

    /** F1: a double Enter, or a held one, adds once. */
    @Test
    fun doubleEnterAddsOnce() = withApp { app, scope ->
        val model = QuickAddModel(app, scope)
        model.setText("Pins")
        repeat(3) { model.submit() }
        model.state.await { it.added.isNotEmpty() }
        kotlinx.coroutines.delay(300)
        assertEquals(listOf("Pins"), app.inventory.items().map { it.name })
    }

    /** F1: a failed submit puts the name back, but not over a name typed since. */
    @Test
    fun aFailedSubmitPutsTheNameBackOnlyIntoAnEmptyField() = withApp { real, scope ->
        val app = FailingApp(real)
        val model = QuickAddModel(app, scope)
        app.failing = true
        model.setText("Thimble")
        model.submit()
        model.state.await { it.failedName == "Thimble" }
        assertEquals("Thimble", model.state.value.text)

        model.setText("Pins")
        model.submit()
        model.setText("Chalk")
        model.state.await { it.failedName == "Pins" }
        assertEquals("Chalk", model.state.value.text)
    }

    /** F2: ending the visit right after Add still saves the item. */
    @Test
    fun closeDuringSaveKeepsTheItem() = withApp { app, scope ->
        repeat(20) { i ->
            val model = QuickAddModel(app, scope)
            model.setText("Pins $i")
            model.submit()
            model.close()
        }
        withTimeout(5_000) { while (app.inventory.items().size < 20) kotlinx.coroutines.delay(20) }
        assertEquals(20, app.inventory.items().size)
    }

    /** F7: each failed attempt counts, so the bar is announced again. */
    @Test
    fun eachFailedAttemptCounts() = withApp { real, scope ->
        val app = FailingApp(real)
        val model = QuickAddModel(app, scope)
        app.failing = true
        assertNull(model.add("Thimble"))
        val first = model.state.value.failures
        assertNull(model.add("Thimble"))
        assertEquals(first + 1, model.state.value.failures)
    }

    /** F6: ending an old visit by its model leaves a newer visit open. */
    @Test
    fun endingAnOldVisitKeepsTheNewOne() = withApp { app, scope ->
        val dir = testDir()
        val session = AppSession(app, FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json")), scope, deviceTag = "en-GB")
        val old = session.quickAdd()
        session.endQuickAdd()
        val now = session.quickAdd()
        session.endQuickAdd(old)
        assertSame(now, session.quickAddOpen.value)
        session.endQuickAdd(now)
        assertNull(session.quickAddOpen.value)
        dir.deleteRecursively()
    }

    /** N1: ending the visit waits for a pending save; one that fails then keeps the visit open, the name back. */
    @Test
    fun endingTheVisitWaitsForAPendingSave() = withApp { real, scope ->
        val app = FailingApp(real)
        val dir = testDir()
        val session = AppSession(app, FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json")), scope, deviceTag = "en-GB")
        try {
            val failed = session.quickAdd()
            failed.setText("Thimble")
            app.delayMillis = 400
            app.failing = true
            failed.submit()
            session.endQuickAdd()
            failed.state.await { it.failedName == "Thimble" }
            kotlinx.coroutines.delay(100)
            assertSame(failed, session.quickAddOpen.value, "the visit stays open")
            assertEquals("Thimble", failed.state.value.text)

            app.failing = false
            failed.setText("Pins")
            failed.submit()
            session.endQuickAdd()
            session.quickAddOpen.await { it == null }
            assertTrue(real.inventory.items().any { it.name == "Pins" })
        } finally {
            app.delayMillis = 0
            dir.deleteRecursively()
        }
    }

    /**
     * A save that failed as the screen was left, before the screen drew it, counts as one that failed after: Quick add
     * shows again with the name (quick-add.md, "For the refinement pass"). Left once more, the visit ends.
     */
    @Test
    fun aFailureNotDrawnBringsQuickAddBackOnce() = withApp { real, scope ->
        val app = FailingApp(real)
        val dir = testDir()
        val session = AppSession(app, FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json")), scope, deviceTag = "en-GB")
        try {
            val m = session.quickAdd()
            m.setText("Thimble")
            app.failing = true
            m.submit()
            m.awaitSaves()
            assertEquals("Thimble", m.state.value.failedName)
            session.endQuickAdd(m, reopen = true)
            session.nav.stack.await { it.last() == com.hazia.chatelaine.ui.nav.Route.QuickAdd }
            assertSame(m, session.quickAddOpen.value)
            assertEquals("Thimble", m.state.value.text)

            session.nav.back()
            session.endQuickAdd(m, reopen = true)
            assertNull(session.quickAddOpen.value)
            assertEquals(listOf<com.hazia.chatelaine.ui.nav.Route>(com.hazia.chatelaine.ui.nav.Route.Search), session.nav.stack.value)
        } finally {
            dir.deleteRecursively()
        }
    }

    /** An end called off has no say in what was seen: the failure it waited for, never drawn, brings the screen back. */
    @Test
    fun aCalledOffEndLeavesItsFailureToBeSeen() = withApp { real, scope ->
        val app = FailingApp(real)
        val dir = testDir()
        val session = AppSession(app, FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json")), scope, deviceTag = "en-GB")
        val gate = java.util.concurrent.CountDownLatch(1)
        try {
            session.search.state.await { !it.loading } // else its first read could take the gate
            val m = session.quickAdd()
            m.setText("Thimble")
            app.nextUseGate = gate
            app.failing = true
            m.submit()
            session.endQuickAdd(m, reopen = true) // back
            assertSame(m, session.quickAdd()) // taken up again
            gate.countDown()
            m.awaitSaves()
            kotlinx.coroutines.delay(200) // the end called off has run too
            session.endQuickAdd(m, reopen = true) // back again, before the screen has drawn the failure
            assertSame(m, session.quickAddOpen.value, "the name is not lost")
            assertEquals(com.hazia.chatelaine.ui.nav.Route.QuickAdd, session.nav.stack.value.last())
        } finally {
            gate.countDown()
            dir.deleteRecursively()
        }
    }

    /** A name not saved keeps its bar until the screen has drawn it, though the next name is saved at once. */
    @Test
    fun theNextSaveDoesNotHideAFailureNotYetSeen() = withApp { real, scope ->
        val app = FailingApp(real)
        val model = QuickAddModel(app, scope)
        model.setText("Glue")
        app.failing = true
        assertNull(model.add("Pins"))
        app.failing = false
        assertNotNull(model.add("Tape"))
        assertEquals("Pins", model.state.value.failedName)
        model.drawn(model.state.value)
        assertNotNull(model.add("Tacks"))
        assertNull(model.state.value.failedName)
        assertEquals("Glue", model.state.value.text)
    }

    /** Round 4, scenario A by explicit steps: the newest end decides, and a late failure shows Quick add again. */
    @Test
    fun theNewestEndDecidesAndALateFailureReopens() = withApp { real, scope ->
        val app = FailingApp(real)
        val dir = testDir()
        val session = AppSession(app, FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json")), scope, deviceTag = "en-GB")
        try {
            val m = session.quickAdd()
            m.setText("Thimble")
            app.delayMillis = 800
            app.failing = true
            m.submit()
            session.endQuickAdd(m, reopen = true) // back
            session.endQuickAdd() // New item...
            assertSame(m, session.quickAdd()) // ...takes the visit up again
            session.endQuickAdd(m, reopen = true) // back again
            session.nav.stack.await { it.last() == com.hazia.chatelaine.ui.nav.Route.QuickAdd }
            assertEquals("Thimble", m.state.value.failedName)
            assertEquals("Thimble", m.state.value.text)
            assertSame(m, session.quickAddOpen.value)
        } finally {
            app.delayMillis = 0
            dir.deleteRecursively()
        }
    }

    /**
     * Round 4, A by explicit steps and no timing: back (an end that would show Quick add again), the visit taken up
     * again (that end called off), then an end that would not (Windows' Esc). When the gated save fails, only the
     * current end acts: the visit is kept and nothing reopens.
     */
    @Test
    fun aCalledOffEndDoesNotComeBackToLife() = withApp { real, scope ->
        val app = FailingApp(real)
        val dir = testDir()
        val session = AppSession(app, FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json")), scope, deviceTag = "en-GB")
        try {
            session.search.state.await { !it.loading }
            val m = session.quickAdd()
            m.setText("Thimble")
            app.failing = true
            val gate = java.util.concurrent.CountDownLatch(1)
            // The save's write is the next use of the inventory: it waits for the gate.
            app.nextUseGate = gate
            m.submit()
            assertTrue(m.savePending)
            session.endQuickAdd(m, reopen = true) // back: its waiter waits for the save
            assertSame(m, session.quickAdd()) // taken up again: that end is called off
            session.endQuickAdd(m) // Esc, which does not reopen: its waiter waits too
            assertTrue(m.savePending, "both ends were asked for while the save was pending")
            gate.countDown()
            // Each waited for on its own: the failure shows in the state a moment before the save stops being pending,
            // and a wait on the state alone would not look again once it had (it timed out on CI).
            m.state.await { it.failedName == "Thimble" }
            withTimeout(5_000) { m.awaitSaves() }
            // The current end has acted once its token is gone (no timing). The called-off waiter cannot act; the short
            // pause only gives it the chance to, so the test would see it if it did.
            withTimeout(5_000) { while (session.quickAddEnding) kotlinx.coroutines.delay(10) }
            kotlinx.coroutines.delay(300)
            assertSame(m, session.quickAddOpen.value, "the visit is kept")
            assertEquals(listOf<com.hazia.chatelaine.ui.nav.Route>(com.hazia.chatelaine.ui.nav.Route.Search), session.nav.stack.value)
        } finally {
            dir.deleteRecursively()
        }
    }

    /** Round 4, a stale count: an end asked for before a failure seen on screen does not reopen after a later save. */
    @Test
    fun anEndCalledOffBeforeAFailureDoesNotReopenLater() = withApp { real, scope ->
        val app = FailingApp(real)
        val dir = testDir()
        val session = AppSession(app, FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json")), scope, deviceTag = "en-GB")
        try {
            val m = session.quickAdd()
            m.setText("Thimble")
            app.delayMillis = 500
            app.failing = true
            m.submit()
            session.endQuickAdd(m, reopen = true) // back
            assertSame(m, session.quickAdd()) // taken up again
            m.drawn(m.state.await { it.failedName == "Thimble" })
            app.failing = false
            m.submit() // a slow save that succeeds
            session.endQuickAdd(m, reopen = true) // back
            session.quickAddOpen.await { it == null }
            kotlinx.coroutines.delay(1_200)
            assertEquals(listOf<com.hazia.chatelaine.ui.nav.Route>(com.hazia.chatelaine.ui.nav.Route.Search), session.nav.stack.value)
            assertTrue(real.inventory.items().any { it.name == "Thimble" })
        } finally {
            app.delayMillis = 0
            dir.deleteRecursively()
        }
    }

    @Test
    fun anItemDeletedElsewhereLeavesTheList() = withApp { app, scope ->
        val model = QuickAddModel(app, scope)
        val pins = assertNotNull(model.add("Pins"))
        val thimble = assertNotNull(model.add("Thimble"))
        app.inventory.deleteItem(pins)
        model.state.await { s -> s.added.map { it.id } == listOf(thimble) }
    }

    /**
     * Two of the same name, the first not saved, the second saved, and the screen left meanwhile: the bar for the first
     * stays, Quick add comes back once with it, and the next end ends the visit.
     */
    @Test
    fun theSameNameSavedByAnotherAddDoesNotHideTheFailure() = withApp { real, scope ->
        val app = FailingApp(real)
        val dir = testDir()
        val session = AppSession(app, FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json")), scope, deviceTag = "en-GB")
        val gate = java.util.concurrent.CountDownLatch(1)
        try {
            session.search.state.await { !it.loading } // else its first read could take the gate
            val m = session.quickAdd()
            app.nextUseGate = gate
            m.setText("Pins")
            m.submit() // waits at the gate, then is saved
            while (app.nextUseGate != null) kotlinx.coroutines.delay(5)
            app.failing = true
            m.setText("Pins")
            m.submit() // fails
            m.state.await { it.failures == 1 }
            app.failing = false
            session.endQuickAdd(m, reopen = true)
            gate.countDown()
            m.awaitSaves()
            kotlinx.coroutines.delay(200) // the end has run too
            assertSame(m, session.quickAddOpen.value, "one of the two was not saved")
            assertEquals("Pins", m.state.value.failedName)
            session.endQuickAdd(m, reopen = true)
            session.quickAddOpen.await { it == null }
        } finally {
            gate.countDown()
            dir.deleteRecursively()
        }
    }

    /** The same name added again after its save failed is that name's second try: the failure is over, drawn or not. */
    @Test
    fun aSecondTryThatSavesEndsAFailureNotDrawn() = withApp { real, scope ->
        val app = FailingApp(real)
        val dir = testDir()
        val session = AppSession(app, FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json")), scope, deviceTag = "en-GB")
        try {
            val m = session.quickAdd()
            app.failing = true
            m.setText("Pins")
            m.submit()
            m.state.await { it.failedName == "Pins" }
            app.failing = false
            m.submit()
            m.awaitSaves()
            assertNull(m.state.value.failedName)
            session.endQuickAdd(m, reopen = true)
            session.quickAddOpen.await { it == null }
        } finally {
            dir.deleteRecursively()
        }
    }
}
