package com.hazia.chatelaine.ui.quickadd

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.performMultiModalInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
import com.hazia.chatelaine.ui.FailingApp
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.testApp
import com.hazia.chatelaine.ui.testDir
import com.hazia.chatelaine.ui.theme.Tokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Quick add on Windows (docs/design/quick-add.md, decision 9): in Search's item pane, in the app over a real database. */
@OptIn(ExperimentalTestApi::class)
class QuickAddWindowsTest {

    private val size = Tokens.size
    private val target = size.getValue("target")

    private class Fixture(val app: LocalAppData, val session: AppSession, val failing: FailingApp)

    /** The app over a fresh database (through a [FailingApp]), seeded by [seed]; everything is closed afterwards. */
    private fun withSession(seed: suspend (LocalAppData) -> Unit = {}, check: suspend ComposeUiTest.(Fixture) -> Unit) {
        val dir = testDir()
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            runBlocking { seed(app) }
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val failing = FailingApp(app)
            val session = AppSession(failing as AppData, settings, scope, deviceTag = "en-GB")
            runComposeUiTest {
                setContent { ChatelaineApp(session) }
                check(Fixture(app, session, failing))
            }
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            app.close()
            dir.deleteRecursively()
        }
    }

    /** Four sewing things and two others, none placed. */
    private suspend fun sewingSet(app: LocalAppData) {
        val inv = app.inventory
        val sewing = inv.addTag("sewing")
        val ids = listOf("Fabric scissors", "Pins", "Thread spool", "Zip").map { inv.addItem(it) }
        inv.tag(ids, sewing)
        inv.addItem("Tape measure")
        inv.addItem("Hammer")
    }

    private fun ComposeUiTest.exists(tag: String) = onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.waitFor(tag: String) = waitUntil(timeoutMillis = 5_000) { exists(tag) }

    private fun ComposeUiTest.waitGone(tag: String) = waitUntil(timeoutMillis = 5_000) { !exists(tag) }

    private fun ComposeUiTest.ctrl(key: Key, tag: String = "search-screen") = onNodeWithTag(tag).performKeyInput {
        keyDown(Key.CtrlLeft)
        pressKey(key)
        keyUp(Key.CtrlLeft)
    }

    /** Ctrl+N from Search, and waits for the field. */
    private fun ComposeUiTest.openQuickAdd() {
        waitFor("search-screen")
        ctrl(Key.N)
        waitFor("quick-field")
    }

    /** Waits until Search has read its [n] results: Ctrl+A before that finds nothing to select. */
    private fun ComposeUiTest.waitResults(f: Fixture, n: Int) =
        waitUntil(timeoutMillis = 5_000) { f.session.search.state.value.results.size == n }

    /** Types [name] in the field and presses Enter; waits for its row. */
    private fun ComposeUiTest.addByEnter(name: String) {
        onNodeWithTag("quick-field").performTextInput(name)
        onNodeWithTag("quick-field").performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = 5_000) {
            exists("added-0") && runCatching { onNodeWithTag("added-0").assertTextContains(name.trim(), substring = true) }.isSuccess
        }
    }

    private fun ComposeUiTest.focused(tag: String) =
        exists(tag) && onNodeWithTag(tag).fetchSemanticsNode().config.getOrElse(SemanticsProperties.Focused) { false }

    private fun SemanticsNodeInteraction.isTarget() = assertHeightIsEqualTo(target)

    private fun SemanticsNodeInteraction.isOn(on: Boolean) =
        assert(androidx.compose.ui.test.SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState(on)))

    @Test
    fun threeNamesInARow() = withSession { f ->
        openQuickAdd()
        onNodeWithTag("quick-empty-body")
            .assertTextEquals("Press Enter after each name. New items go to Not placed until they have a place.")
        listOf("Seam ripper", "Pins", "Chalk pencil").forEach { addByEnter(it) }
        waitFor("added-2")
        onNodeWithTag("added-count").assertTextEquals("Added just now · 3")
        // Newest first, each "not placed".
        onNodeWithTag("added-0").assertTextContains("Chalk pencil", substring = true)
        onNodeWithTag("added-2").assertTextContains("Seam ripper", substring = true)
        (0..2).forEach { onNodeWithTag("added-$it").assertTextContains("not placed", substring = true) }
        // The field is empty again and keeps the focus.
        assertEquals("", f.session.quickAddOpen.value!!.state.value.text)
        assertTrue(focused("quick-field"))
        // Search's inbox, beside the pane, counts them.
        waitUntil(timeoutMillis = 5_000) {
            exists("filter-not-placed") &&
                runCatching { onNodeWithTag("filter-not-placed").assertTextEquals("Not placed · 3") }.isSuccess
        }
        assertEquals(3, f.session.search.state.value.unplacedCount)
    }

    /** Decision 4: a name another item has gets its own item, and its row says so. */
    @Test
    fun aSecondPinsSaysAnotherItemHasThisName() = withSession(::sewingSet) {
        openQuickAdd()
        addByEnter("pins ")
        onNodeWithTag("added-0").assertTextContains("not placed · another item has this name", substring = true)
        addByEnter("Thimble")
        onNodeWithTag("added-0").assertTextContains("not placed", substring = true)
        assertTrue(runCatching {
            onNodeWithTag("added-0").assertTextContains("another item has this name", substring = true)
        }.isFailure)
    }

    @Test
    fun sizesMatchTheDesign() = withSession(::sewingSet) {
        openQuickAdd()
        onNodeWithTag("quick-pane").assertWidthIsEqualTo(size.getValue("pane"))
        onNodeWithTag("quick-close").isTarget().assertWidthIsEqualTo(target)
        onNodeWithTag("quick-field").isTarget()
        onNodeWithTag("quick-add-item").isTarget().assertWidthIsAtLeast(QUICK_ADD_MIN_WIDTH_PANE).assertIsNotEnabled()
        onNodeWithTag("quick-add").isTarget().isOn(true)
        addByEnter("Thimble")
        // The rows are the pane's width (the record's size exception).
        onNodeWithTag("added-0").assertWidthIsEqualTo(size.getValue("pane"))
        onNodeWithTag("undo").isTarget()
        onNodeWithTag("undo-text").assertTextEquals("Added “Thimble”")
    }

    @Test
    fun theFieldIsNamedByTheTitleAndFocusedOnOpen() = withSession {
        waitFor("quick-add")
        onNodeWithTag("quick-add").isOn(false)
        onNodeWithTag("quick-add").performClick()
        waitFor("quick-field")
        onNodeWithTag("quick-title").assertTextEquals("New item")
        onNodeWithTag("quick-field").assert(hasContentDescription("New item"))
        waitUntil(timeoutMillis = 5_000) { focused("quick-field") }
        onNodeWithTag("quick-field").assertIsFocused()
        onNodeWithTag("quick-field").performTextInput("Thimble")
        onNodeWithTag("quick-add-item").assertIsEnabled()
        onNodeWithTag("quick-add-item").performClick()
        waitFor("added-0")
    }

    @Test
    fun aResultClickAndBackKeepsTheList() = withSession(::sewingSet) { f ->
        openQuickAdd()
        addByEnter("Thimble")
        // A plain click on a result shows it in the pane; the results, the text and the filters stay.
        waitFor("row-0")
        onNodeWithTag("row-0").performClick()
        waitFor("item-name")
        assertTrue(!exists("quick-field"))
        onNodeWithTag("quick-add").isOn(false)
        assertNotNull(f.session.quickAddOpen.value, "the visit goes on")
        // New item brings Quick add back with this visit's list.
        onNodeWithTag("quick-add").performClick()
        waitFor("added-0")
        onNodeWithTag("added-0").assertTextContains("Thimble", substring = true)
        onNodeWithTag("quick-add").isOn(true)
        // So does Ctrl+N after another result.
        onNodeWithTag("row-1").performClick()
        waitGone("quick-field")
        ctrl(Key.N)
        waitFor("added-0")
        waitUntil(timeoutMillis = 5_000) { focused("quick-field") }
    }

    @Test
    fun escClearsTheFieldThenCloses() = withSession { f ->
        openQuickAdd()
        onNodeWithTag("quick-field").performTextInput("Thimb")
        onNodeWithTag("quick-field").performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = 5_000) { f.session.quickAddOpen.value?.state?.value?.text == "" }
        assertTrue(exists("quick-field"), "the first Esc keeps the pane")
        onNodeWithTag("quick-field").performKeyInput { pressKey(Key.Escape) }
        waitGone("quick-field")
        assertNull(f.session.quickAddOpen.value)
        assertEquals(listOf<Route>(Route.Search), f.session.nav.stack.value)
        // A new visit starts with an empty list.
        ctrl(Key.N)
        waitFor("quick-empty-body")
    }

    @Test
    fun closeEndsTheVisit() = withSession { f ->
        openQuickAdd()
        addByEnter("Thimble")
        onNodeWithTag("quick-close").performClick()
        waitGone("quick-field")
        assertNull(f.session.quickAddOpen.value)
        onNodeWithTag("quick-add").performClick()
        waitFor("quick-empty-body")
    }

    @Test
    fun ctrlZTakesBackTheLastAddOnlyWithAnEmptyField() = withSession { f ->
        openQuickAdd()
        addByEnter("Pins")
        addByEnter("Thimble")
        // With text in the field, Ctrl+Z belongs to the field: the typing is undone, the add stays.
        val model = f.session.quickAddOpen.value!!
        onNodeWithTag("quick-field").performTextInput("ab")
        waitUntil(timeoutMillis = 5_000) { model.state.value.text == "ab" }
        ctrl(Key.Z, "quick-field")
        // Back to its earlier text: empty, as the add left it.
        waitUntil(timeoutMillis = 5_000) { model.state.value.text == "" }
        assertEquals(
            "",
            onNodeWithTag("quick-field").fetchSemanticsNode().config[SemanticsProperties.EditableText].text,
        )
        waitFor("undo-text")
        assertTrue(runBlocking { f.app.inventory.items() }.any { it.name == "Thimble" })
        // With the field empty, it takes back the last add.
        ctrl(Key.Z, "quick-field")
        waitGone("undo-text")
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.items() }.none { it.name == "Thimble" } }
        waitUntil(timeoutMillis = 5_000) { !exists("added-1") }
        onNodeWithTag("added-0").assertTextContains("Pins", substring = true)
    }

    @Test
    fun undoDeletesTheItemAndItsRow() = withSession { f ->
        openQuickAdd()
        addByEnter("Thimble")
        onNodeWithTag("undo").performClick()
        waitGone("added-0")
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.items() }.isEmpty() }
    }

    @Test
    fun aFailedSaveKeepsTheTextAndShowsTheBar() = withSession { f ->
        openQuickAdd()
        onNodeWithTag("quick-field").performTextInput("Thimble")
        f.failing.failing = true
        onNodeWithTag("quick-field").performKeyInput { pressKey(Key.Enter) }
        waitFor("save-failed-text")
        onNodeWithTag("save-failed-text").assertTextEquals("Couldn’t save “Thimble”. Press Enter to try again.")
        onNodeWithTag("quick-field").assertTextContains("Thimble")
        assertTrue(!exists("undo"), "the bar has no button")
        // Enter tries again.
        f.failing.failing = false
        onNodeWithTag("quick-field").performKeyInput { pressKey(Key.Enter) }
        waitFor("added-0")
        waitGone("save-failed-text")
        waitFor("undo-text")
    }

    // ---- Fix round 1 ----

    private fun ComposeUiTest.text(f: Fixture) = f.session.quickAddOpen.value?.state?.value?.text

    @Test
    fun doubleEnterAddsOnce() = withSession { f ->
        openQuickAdd()
        onNodeWithTag("quick-field").performTextInput("Thimble")
        onNodeWithTag("quick-field").performKeyInput {
            pressKey(Key.Enter)
            pressKey(Key.Enter)
            pressKey(Key.Enter)
        }
        waitFor("added-0")
        waitForIdle()
        Thread.sleep(300)
        assertEquals(listOf("Thimble"), runBlocking { f.app.inventory.items() }.map { it.name })
        assertTrue(!exists("added-1"))
    }

    @Test
    fun typingRightAfterEnterIsNotPrefixed() = withSession { f ->
        openQuickAdd()
        onNodeWithTag("quick-field").performTextInput("Pins")
        onNodeWithTag("quick-field").performKeyInput { pressKey(Key.Enter) }
        onNodeWithTag("quick-field").performTextInput("Thimble")
        waitFor("added-0")
        waitForIdle()
        assertEquals("Thimble", text(f))
        onNodeWithTag("quick-field").assertTextEquals("Thimble")
        assertEquals(listOf("Pins"), runBlocking { f.app.inventory.items() }.map { it.name })
    }

    /** Enter, Esc, Esc at once: the visit ends, and the item is saved all the same. */
    @Test
    fun closeDuringSaveKeepsTheItem() = withSession { f ->
        openQuickAdd()
        onNodeWithTag("quick-field").performTextInput("Thimble")
        onNodeWithTag("quick-field").performKeyInput {
            pressKey(Key.Enter)
            pressKey(Key.Escape)
            pressKey(Key.Escape)
        }
        waitGone("quick-field")
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.items() }.any { it.name == "Thimble" } }
    }

    // ---- Fix round 2 ----

    /** N1: Enter then Esc on a slow save that fails: the visit stays open with the bar, the name back in the field. */
    @Test
    fun aSlowFailedSaveKeepsTheVisitOpen() = withSession { f ->
        openQuickAdd()
        onNodeWithTag("quick-field").performTextInput("Thimble")
        f.failing.delayMillis = 600
        f.failing.failing = true
        onNodeWithTag("quick-field").performKeyInput {
            pressKey(Key.Enter)
            pressKey(Key.Escape)
        }
        waitUntil(timeoutMillis = 10_000) { exists("save-failed-text") }
        onNodeWithTag("save-failed-text").assertTextEquals("Couldn’t save “Thimble”. Press Enter to try again.")
        assertNotNull(f.session.quickAddOpen.value, "the visit stays open")
        assertEquals("Thimble", text(f))
        f.failing.delayMillis = 0
        f.failing.failing = false
    }

    // ---- Fix round 3 ----

    /** After Esc during a pending save that then fails, the field has the focus again, so Enter retries there. */
    @Test
    fun aLateFailureGivesTheFieldTheFocus() = withSession { f ->
        openQuickAdd()
        onNodeWithTag("quick-field").performTextInput("Thimble")
        f.failing.delayMillis = 600
        f.failing.failing = true
        onNodeWithTag("quick-field").performKeyInput {
            pressKey(Key.Enter)
            pressKey(Key.Escape)
        }
        waitUntil(timeoutMillis = 10_000) { exists("save-failed-text") }
        f.failing.delayMillis = 0
        waitUntil(timeoutMillis = 5_000) { focused("quick-field") }
        f.failing.failing = false
    }

    /** The phone's way (Quick add as a route, in the common app): a late failure after back shows Quick add again. */
    @Test
    fun aLateFailureAfterBackShowsQuickAddAgain() = withSession { f ->
        waitFor("search-screen")
        f.session.nav.open(Route.QuickAdd)
        waitFor("quick-field")
        onNodeWithTag("quick-field").performTextInput("Thimble")
        f.failing.delayMillis = 600
        f.failing.failing = true
        onNodeWithTag("quick-field").performKeyInput { pressKey(Key.Enter) }
        f.session.nav.back()
        waitFor("search-screen")
        waitUntil(timeoutMillis = 10_000) { f.session.nav.stack.value.last() == Route.QuickAdd }
        f.failing.delayMillis = 0
        waitFor("save-failed-text")
        assertEquals("Thimble", text(f))
        f.failing.failing = false
    }

    /**
     * Finding 1's sequence on the phone's way: Enter, back, New item within the save's time. The visit is taken up
     * again (kept, with its list), and after the save it is still the live one: open, and fed by outside changes.
     */
    @Test
    fun newItemDuringAPendingSaveKeepsTheShownVisitAlive() = withSession { f ->
        waitFor("search-screen")
        f.session.nav.open(Route.QuickAdd)
        waitFor("quick-field")
        onNodeWithTag("quick-field").performTextInput("Thimble")
        f.failing.delayMillis = 600
        onNodeWithTag("quick-field").performKeyInput { pressKey(Key.Enter) }
        f.session.nav.back()
        waitFor("search-screen")
        // What the phone's New item does.
        f.session.endQuickAdd()
        f.session.nav.open(Route.QuickAdd)
        waitFor("quick-field")
        val shown = assertNotNull(f.session.quickAddOpen.value)
        waitUntil(timeoutMillis = 10_000) { runBlocking { f.app.inventory.items() }.any { it.name == "Thimble" } }
        f.failing.delayMillis = 0
        // The save has ended and no end of the visit is current (New item's quickAdd() called it off). A waiter that
        // has not run yet may still run, but with its token no longer current it can neither close nor reopen.
        waitUntil(timeoutMillis = 10_000) { !shown.savePending && !f.session.quickAddEnding }
        waitForIdle()
        kotlin.test.assertSame(shown, f.session.quickAddOpen.value, "the visit on screen is still the open one")
        // (waitUntil, not await: the test's coroutines run on virtual time.)
        waitUntil(timeoutMillis = 5_000) { shown.state.value.added.any { it.name == "Thimble" } }
        // An outside change still reaches it.
        val id = runBlocking { f.app.inventory.items() }.first { it.name == "Thimble" }.id
        runBlocking { f.app.inventory.deleteItem(id) }
        waitUntil(timeoutMillis = 5_000) { shown.state.value.added.isEmpty() }
    }

    // ---- Device walk ----

    /**
     * Decision 1: after each add the newest row is fully in view, under the heading, also once the list is longer
     * than the pane; and after Undo the list is at the top again.
     */
    @Test
    fun theNewestRowStaysInViewUnderTheHeading() = withSession { f ->
        openQuickAdd()
        val model = f.session.quickAddOpen.value!!
        fun newestInView(name: String) {
            waitUntil(timeoutMillis = 5_000) { model.state.value.added.firstOrNull()?.name == name }
            waitForIdle()
            assertTrue(exists("added-0"), "$name: the newest row is composed")
            onNodeWithTag("added-0").assertIsDisplayed().assertTextContains(name, substring = true)
            val heading = onNodeWithTag("added-count").getUnclippedBoundsInRoot()
            val row = onNodeWithTag("added-0").getUnclippedBoundsInRoot()
            val pane = onNodeWithTag("quick-pane").getUnclippedBoundsInRoot()
            assertTrue(row.top >= heading.bottom, "$name: the row starts under the heading ($row, $heading)")
            assertTrue(row.bottom <= pane.bottom, "$name: the row ends inside the pane")
            assertTrue(row.bottom - row.top >= target, "$name: the whole row shows (at least size-target tall)")
        }
        (1..14).forEach { i ->
            onNodeWithTag("quick-field").performTextInput("A$i")
            onNodeWithTag("quick-field").performKeyInput { pressKey(Key.Enter) }
            newestInView("A$i")
        }
        onNodeWithTag("undo").performClick()
        newestInView("A13")
    }

    // ---- Fix round 4 ----

    /**
     * Scenario A: Enter (a slow save that will fail), back, New item, back again, then the save fails: Quick add is on
     * top again, with the bar and the name, whatever the ends called off in between asked for.
     */
    @Test
    fun aLateFailureAfterNewItemAndBackAgainShowsQuickAdd() = withSession { f ->
        waitFor("search-screen")
        f.session.nav.open(Route.QuickAdd)
        waitFor("quick-field")
        onNodeWithTag("quick-field").performTextInput("Thimble")
        f.failing.delayMillis = 2_000
        f.failing.failing = true
        onNodeWithTag("quick-field").performKeyInput { pressKey(Key.Enter) }
        f.session.nav.back()
        waitFor("search-screen")
        // New item, as the phone does it.
        f.session.endQuickAdd()
        f.session.nav.open(Route.QuickAdd)
        waitFor("quick-field")
        // Back again, the save still pending.
        f.session.nav.back()
        waitFor("search-screen")
        assertTrue(f.session.quickAddOpen.value!!.savePending, "the steps ran within the save's time")
        waitUntil(timeoutMillis = 10_000) { f.session.nav.stack.value.last() == Route.QuickAdd }
        f.failing.delayMillis = 0
        waitFor("save-failed-text")
        assertEquals("Thimble", text(f))
        f.failing.failing = false
    }

    /** A stale count: after a failure seen on screen, a slow save that succeeds, then back, ends the visit. */
    @Test
    fun aSaveAfterAFailureSeenOnScreenEndsTheVisitOnBack() = withSession { f ->
        waitFor("search-screen")
        f.session.nav.open(Route.QuickAdd)
        waitFor("quick-field")
        onNodeWithTag("quick-field").performTextInput("Thimble")
        // A slow failure, back, New item: the failure is then seen on screen.
        f.failing.delayMillis = 1_000
        f.failing.failing = true
        onNodeWithTag("quick-field").performKeyInput { pressKey(Key.Enter) }
        f.session.nav.back()
        waitFor("search-screen")
        f.session.endQuickAdd()
        f.session.nav.open(Route.QuickAdd)
        waitUntil(timeoutMillis = 10_000) { exists("save-failed-text") }
        assertEquals("Thimble", text(f))
        // Now a slow save that succeeds, and back.
        f.failing.failing = false
        onNodeWithTag("quick-field").performKeyInput { pressKey(Key.Enter) }
        f.session.nav.back()
        waitFor("search-screen")
        waitUntil(timeoutMillis = 10_000) { runBlocking { f.app.inventory.items() }.any { it.name == "Thimble" } }
        f.failing.delayMillis = 0
        waitUntil(timeoutMillis = 10_000) { f.session.quickAddOpen.value == null }
        waitForIdle()
        assertEquals(listOf<Route>(Route.Search), f.session.nav.stack.value, "no reopen after a save that succeeded")
    }

    /** The phone's way: a failure seen on screen is no reason to come back; back ends the visit. */
    @Test
    fun aFailureSeenOnScreenDoesNotBringQuickAddBack() = withSession { f ->
        waitFor("search-screen")
        f.session.nav.open(Route.QuickAdd)
        waitFor("quick-field")
        onNodeWithTag("quick-field").performTextInput("Thimble")
        f.failing.failing = true
        onNodeWithTag("quick-field").performKeyInput { pressKey(Key.Enter) }
        waitFor("save-failed-text")
        f.session.nav.back()
        waitFor("search-screen")
        waitUntil(timeoutMillis = 5_000) { f.session.quickAddOpen.value == null }
        waitForIdle()
        assertEquals(listOf<Route>(Route.Search), f.session.nav.stack.value)
        f.failing.failing = false
    }

    /** N1: Enter then Esc on a slow save that succeeds: the item is kept, and the visit closes. */
    @Test
    fun aSlowSaveThenEscKeepsTheItemAndCloses() = withSession { f ->
        openQuickAdd()
        onNodeWithTag("quick-field").performTextInput("Thimble")
        f.failing.delayMillis = 600
        onNodeWithTag("quick-field").performKeyInput {
            pressKey(Key.Enter)
            pressKey(Key.Escape)
        }
        waitUntil(timeoutMillis = 10_000) { runBlocking { f.app.inventory.items() }.any { it.name == "Thimble" } }
        f.failing.delayMillis = 0
        waitUntil(timeoutMillis = 10_000) { f.session.quickAddOpen.value == null }
        waitGone("quick-field")
    }

    /** N2: back from another screen, Shift-click selects the run from the item the pane shows. */
    @Test
    fun shiftClickAfterAnotherScreenSelectsFromThePanesItem() = withSession(::sewingSet) { f ->
        waitFor("row-1")
        onNodeWithTag("row-1").performClick()
        waitFor("item-name")
        onNodeWithTag("nav-tags").performClick()
        waitFor("tags-title")
        f.session.nav.back()
        waitFor("row-4")
        onNodeWithTag("row-4").performMultiModalInput {
            key { keyDown(Key.ShiftLeft) }
            mouse { click(center) }
            key { keyUp(Key.ShiftLeft) }
        }
        waitUntil(timeoutMillis = 5_000) { f.session.search.selection.state.value.selected.size == 4 }
    }

    @Test
    fun ctrlFWorksFromQuickAdd() = withSession {
        openQuickAdd()
        waitUntil(timeoutMillis = 5_000) { focused("quick-field") }
        ctrl(Key.F, "quick-field")
        waitUntil(timeoutMillis = 5_000) { focused("search-field") }
        // The visit stays in the pane.
        assertTrue(exists("quick-field"))
    }

    @Test
    fun ctrlAFromQuickAddsCloseSelectsTheResults() = withSession(::sewingSet) { f ->
        openQuickAdd()
        waitResults(f, 6)
        onNodeWithTag("quick-close").requestFocus()
        ctrl(Key.A, "quick-close")
        waitUntil(timeoutMillis = 5_000) { f.session.search.selection.state.value.selected.size == 6 }
    }

    @Test
    fun ctrlAInQuickAddsFieldSelectsNoResults() = withSession(::sewingSet) { f ->
        openQuickAdd()
        waitResults(f, 6)
        onNodeWithTag("quick-field").performTextInput("Thimble")
        ctrl(Key.A, "quick-field")
        waitForIdle()
        assertEquals(0, f.session.search.selection.state.value.selected.size)
    }

    /** Decision 3: Esc with the focus outside the pane clears the typed name, then ends the visit. */
    @Test
    fun escOutsideThePaneClearsThenCloses() = withSession { f ->
        openQuickAdd()
        onNodeWithTag("quick-field").performTextInput("Thimb")
        onNodeWithTag("search-field").requestFocus()
        waitUntil(timeoutMillis = 5_000) { focused("search-field") }
        onNodeWithTag("search-field").performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = 5_000) { text(f) == "" }
        assertTrue(exists("quick-field"), "the first Esc keeps the pane")
        onNodeWithTag("search-field").performKeyInput { pressKey(Key.Escape) }
        waitGone("quick-field")
        assertNull(f.session.quickAddOpen.value)
    }

    /** Decision 9: the arrows in Search, like a click, show the row's item in the pane. */
    @Test
    fun arrowsInSearchHandThePaneToTheRow() = withSession(::sewingSet) { f ->
        openQuickAdd()
        waitFor("row-0")
        onNodeWithTag("search-field").requestFocus()
        waitUntil(timeoutMillis = 5_000) { focused("search-field") }
        onNodeWithTag("search-field").performKeyInput { pressKey(Key.DirectionDown) }
        waitFor("item-name")
        waitGone("quick-field")
        onNodeWithTag("quick-add").isOn(false)
        assertNotNull(f.session.quickAddOpen.value, "the visit goes on")
    }

    /** F5: a visit to another screen comes back to the pane as it was left. */
    @Test
    fun anotherScreenKeepsThePanesChoice() = withSession(::sewingSet) { f ->
        openQuickAdd()
        addByEnter("Thimble")
        waitFor("row-1")
        onNodeWithTag("row-1").performClick()
        waitFor("item-name")
        val name = f.session.search.state.value.results[1].name
        onNodeWithTag("item-name").assertTextEquals(name)
        onNodeWithTag("nav-tags").performClick()
        // Tags shows, so Search leaves the screen.
        waitFor("tags-title")
        f.session.nav.back()
        waitFor("item-name")
        onNodeWithTag("item-name").assertTextEquals(name)
        assertTrue(!exists("quick-field"))
    }

    /** F6: going back from a Quick add route ends that visit by its model only. */
    @Test
    fun theRoutesVisitEndsWithTheRoute() = withSession { f ->
        waitFor("search-screen")
        f.session.nav.open(Route.QuickAdd)
        waitFor("quick-field")
        val first = assertNotNull(f.session.quickAddOpen.value)
        f.session.nav.back()
        waitFor("search-screen")
        waitUntil(timeoutMillis = 5_000) { f.session.quickAddOpen.value == null }
        f.session.nav.open(Route.QuickAdd)
        waitFor("quick-field")
        val second = assertNotNull(f.session.quickAddOpen.value)
        assertTrue(first !== second)
        waitForIdle()
        kotlin.test.assertSame(second, f.session.quickAddOpen.value)
    }

    /**
     * Decision 9: ✕ or Esc on an item shown over the visit (a result clicked) gives the pane back to Quick add, with
     * its list, not an empty pane over a visit still open.
     */
    @Test
    fun closingAnItemShownOverTheVisitBringsQuickAddBack() = withSession(::sewingSet) { f ->
        openQuickAdd()
        addByEnter("Thimble")
        waitFor("row-0")
        onNodeWithTag("row-0").performClick()
        waitFor("item-close")
        assertTrue(!exists("quick-field"))
        onNodeWithTag("item-close").performClick()
        waitFor("quick-field")
        onNodeWithTag("added-0").assertTextContains("Thimble", substring = true)
        assertTrue(!exists("item-name"))
        // Esc on the item does the same.
        onNodeWithTag("row-0").performClick()
        waitFor("item-name")
        waitUntil(timeoutMillis = 5_000) { focused("item-name") }
        onNodeWithTag("item-name").performKeyInput { pressKey(Key.Escape) }
        waitFor("quick-field")
        onNodeWithTag("added-0").assertTextContains("Thimble", substring = true)
        assertNotNull(f.session.quickAddOpen.value)
    }

    /** Decision 5: opening the last add's item from the list ends its undo bar; Undo cannot delete it after an edit. */
    @Test
    fun openingTheAddedItemEndsItsUndo() = withSession { f ->
        openQuickAdd()
        addByEnter("Thimble")
        waitFor("undo")
        onNodeWithTag("added-0").performClick()
        waitFor("item-name")
        onNodeWithTag("item-close").performClick()
        waitFor("quick-field")
        assertTrue(!exists("undo") && !exists("undo-text"))
        // No add is left to take back, so Ctrl+Z in the empty field has nothing to delete.
        assertNull(assertNotNull(f.session.quickAddOpen.value).state.value.lastAdd)
        assertEquals(listOf("Thimble"), runBlocking { f.app.inventory.items() }.map { it.name })
    }

    /** Decision 5 on Windows: the added item opened from Search's results (not the list) ends its undo too. */
    @Test
    fun openingTheAddedItemFromTheResultsEndsItsUndo() = withSession(::sewingSet) { f ->
        openQuickAdd()
        addByEnter("Thimble")
        waitFor("undo")
        var row: Int? = null
        waitUntil(timeoutMillis = 5_000) {
            row = (0..6).firstOrNull { i -> runCatching { onNodeWithTag("row-$i").assertTextContains("Thimble", substring = true) }.isSuccess }
            row != null
        }
        onNodeWithTag("row-$row").performClick()
        waitFor("item-close")
        onNodeWithTag("item-close").performClick()
        waitFor("quick-field")
        assertTrue(!exists("undo") && !exists("undo-text"))
        assertNull(assertNotNull(f.session.quickAddOpen.value).state.value.lastAdd)
    }

    /**
     * Decision 9: an item shown over the visit and deleted gives the pane back to Quick add, with its list, which says
     * "Deleted “Pins”" where its undo bar sits.
     */
    @Test
    fun deletingAnItemShownOverTheVisitBringsQuickAddBack() = withSession(::sewingSet) { f ->
        openQuickAdd()
        waitFor("row-2")
        onNodeWithTag("row-2").performClick()
        waitFor("item-delete")
        onNodeWithTag("item-delete").performClick()
        waitFor("quick-field")
        waitUntil(timeoutMillis = 5_000) {
            exists("undo-text") && runCatching { onNodeWithTag("undo-text").assertTextEquals("Deleted “Pins”") }.isSuccess
        }
        assertTrue(!exists("item-name"))
        assertNotNull(f.session.quickAddOpen.value)
        // Undo there brings it back (item.md P12).
        onNodeWithTag("undo").performClick()
        waitGone("undo-text")
        waitFor("row-2")
        assertEquals(emptyList(), runBlocking { f.app.inventory.trash() })
    }

    /**
     * Item.md P12: Ctrl+Z takes back the delete the line shows, in the empty field and from the list, and never the add
     * before it; the row of an item of this visit comes back too.
     */
    @Test
    fun ctrlZTakesBackTheDeleteQuickAddShows() = withSession { f ->
        openQuickAdd()
        addByEnter("Pins")
        addByEnter("Thimble")
        for (tag in listOf("quick-field", "search-screen")) {
            onNodeWithTag("added-1").assertTextContains("Pins", substring = true).performClick()
            waitFor("item-delete")
            onNodeWithTag("item-delete").performClick()
            waitUntil(timeoutMillis = 5_000) {
                exists("undo-text") && runCatching { onNodeWithTag("undo-text").assertTextEquals("Deleted “Pins”") }.isSuccess
            }
            waitGone("added-1")
            onNodeWithTag(tag).requestFocus()
            ctrl(Key.Z, tag)
            waitGone("undo-text")
            waitFor("added-1")
            assertEquals(setOf("Pins", "Thimble"), runBlocking { f.app.inventory.items() }.map { it.name }.toSet())
        }
    }

    /**
     * Decision 5: the most recent event wins the foot bar. Add Pins, add Thimble, open Pins from the list and delete
     * it: back on Quick add, "Deleted “Pins”" shows, not Thimble's older undo bar; the next add shows its own.
     */
    @Test
    fun aDeleteAfterAnAddShowsItsLineNotTheOlderUndo() = withSession { f ->
        openQuickAdd()
        addByEnter("Pins")
        addByEnter("Thimble")
        waitFor("undo")
        onNodeWithTag("added-1").assertTextContains("Pins", substring = true)
        onNodeWithTag("added-1").performClick()
        waitFor("item-delete")
        onNodeWithTag("item-delete").performClick()
        waitFor("quick-field")
        waitUntil(timeoutMillis = 5_000) {
            exists("undo-text") && runCatching { onNodeWithTag("undo-text").assertTextEquals("Deleted “Pins”") }.isSuccess
        }
        assertNull(assertNotNull(f.session.quickAddOpen.value).state.value.lastAdd)
        assertEquals(listOf("Thimble"), runBlocking { f.app.inventory.items() }.map { it.name })

        addByEnter("Chalk pencil")
        waitUntil(timeoutMillis = 5_000) {
            runCatching { onNodeWithTag("undo-text").assertTextEquals("Added “Chalk pencil”") }.isSuccess
        }
        assertTrue(exists("undo"))
    }

    /** The language changes at once, without a restart, while Quick add is open; an item's name is not translated. */
    @Test
    fun languageSwitchesQuickAddAtOnce() = withSession { f ->
        openQuickAdd()
        addByEnter("Thimble")
        onNodeWithTag("quick-title").assertTextEquals("New item")
        runBlocking { f.session.settings.update { it.copy(language = "it") } }
        waitUntil(timeoutMillis = 5_000) { runCatching { onNodeWithTag("quick-title").assertTextEquals("Nuovo oggetto") }.isSuccess }
        onNodeWithTag("undo-text").assertTextEquals("Aggiunto «Thimble»")
        onNodeWithTag("added-count").assertTextEquals("Aggiunti ora · 1")
        onNodeWithTag("added-0").assertTextContains("Thimble", substring = true)
        onNodeWithTag("added-0").assertTextContains("senza posto", substring = true)
    }

    /** The line after a delete shows only in a Quick add pane that came back from that item, not in one opened later. */
    @Test
    fun aDeleteLineDoesNotFollowIntoALaterQuickAdd() = withSession(::sewingSet) { f ->
        waitFor("row-2")
        onNodeWithTag("row-2").performClick()
        waitFor("item-delete")
        onNodeWithTag("item-delete").performClick()
        waitUntil(timeoutMillis = 5_000) { f.session.search.notice.value != null }
        onNodeWithTag("quick-add").performClick()
        waitFor("quick-field")
        waitForIdle()
        assertTrue(!exists("undo-text"))
    }

    /** A row shows its item in the pane (item.md W1: Windows has no Item screen); New item brings the visit back. */
    @Test
    fun aRowShowsItsItemInThePane() = withSession { f ->
        openQuickAdd()
        addByEnter("Thimble")
        onNodeWithTag("added-0").performClick()
        waitFor("item-name")
        onNodeWithTag("item-name").assertTextEquals("Thimble")
        assertEquals(listOf<Route>(Route.Search), f.session.nav.stack.value)
        onNodeWithTag("quick-add").performClick()
        waitFor("added-0")
    }

    /** The undo bar's Ctrl+Z works too when the focus has left the pane, which still shows the bar. */
    @Test
    fun ctrlZTakesBackTheLastAddFromTheList() = withSession(::sewingSet) { f ->
        openQuickAdd()
        addByEnter("Thimble")
        onNodeWithTag("search-screen").requestFocus()
        waitUntil(timeoutMillis = 5_000) { !focused("quick-field") }
        assertTrue(exists("undo-text"))
        ctrl(Key.Z)
        waitGone("undo-text")
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.items() }.none { it.name == "Thimble" } }
    }
}
