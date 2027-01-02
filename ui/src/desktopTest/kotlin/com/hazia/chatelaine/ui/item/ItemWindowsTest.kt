package com.hazia.chatelaine.ui.item

import kotlinx.coroutines.delay
import kotlin.test.assertFalse
import androidx.compose.ui.test.performMouseInput
import com.hazia.chatelaine.data.io.bytesSource
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import com.hazia.chatelaine.data.FieldType
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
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
import kotlin.test.assertNull
import kotlin.test.assertTrue
import com.hazia.chatelaine.ui.components.BUTTON_MIN

/** The Item page on Windows (docs/design/item.md, W1 to W4): in Search's item pane, in the app over a real database. */
@OptIn(ExperimentalTestApi::class)
class ItemWindowsTest {

    private val size = Tokens.size
    private val target = size.getValue("target")

    private class Fixture(val app: LocalAppData, val session: AppSession, val failing: FailingApp)

    private fun withSession(
        seed: suspend (LocalAppData) -> Unit = ::sewingSet,
        language: String? = null,
        fontScale: Float = 1f,
        height: androidx.compose.ui.unit.Dp? = null,
        check: suspend ComposeUiTest.(Fixture) -> Unit,
    ) {
        val dir = testDir()
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            runBlocking { seed(app) }
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val failing = FailingApp(app)
            if (language != null) runBlocking { settings.update { it.copy(language = language) } }
            val session = AppSession(failing as com.hazia.chatelaine.data.app.AppData, settings, scope, deviceTag = "en-GB")
            runComposeUiTest {
                setContent {
                    val d = androidx.compose.ui.platform.LocalDensity.current
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, fontScale),
                    ) {
                        if (height == null) ChatelaineApp(session)
                        else androidx.compose.foundation.layout.Box(
                            androidx.compose.ui.Modifier.requiredHeight(height),
                        ) { ChatelaineApp(session) }
                    }
                }
                check(Fixture(app, session, failing))
            }
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            app.close()
            dir.deleteRecursively()
        }
    }

    /** Pins (3, tagged sewing, with notes) among other sewing things; nothing placed. */
    private suspend fun sewingSet(app: LocalAppData) {
        val inv = app.inventory
        val sewing = inv.addTag("sewing")
        val ids = listOf("Fabric scissors", "Pins", "Thread spool").map { inv.addItem(it) }
        inv.tag(ids, sewing)
        inv.setQuantity(ids[1], 3, approx = false)
        inv.setNotes(ids[1], "In the tin with the red lid.")
        inv.addItem("Tape measure")
    }

    private fun ComposeUiTest.exists(tag: String) = onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.waitFor(tag: String) = waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun ComposeUiTest.waitGone(tag: String) = waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun ComposeUiTest.focused(tag: String) =
        exists(tag) && onNodeWithTag(tag).fetchSemanticsNode().config.getOrElse(SemanticsProperties.Focused) { false }
    private fun ComposeUiTest.waitFocused(tag: String) = waitUntil(timeoutMillis = 5_000) { focused(tag) }
    private fun ComposeUiTest.waitText(tag: String, text: String) = waitUntil(timeoutMillis = 5_000) {
        exists(tag) && runCatching { onNodeWithTag(tag).assertTextEquals(text) }.isSuccess
    }

    private fun ComposeUiTest.keys(tag: String = "search-screen", block: androidx.compose.ui.test.KeyInjectionScope.() -> Unit) =
        onNodeWithTag(tag).performKeyInput(block)

    private fun ComposeUiTest.ctrl(key: Key, tag: String, shift: Boolean = false) = keys(tag) {
        keyDown(Key.CtrlLeft)
        if (shift) keyDown(Key.ShiftLeft)
        pressKey(key)
        if (shift) keyUp(Key.ShiftLeft)
        keyUp(Key.CtrlLeft)
    }

    private fun ComposeUiTest.rowOf(name: String): String {
        waitUntil(timeoutMillis = 5_000) { exists("row-3") }
        val i = (0..3).first { runCatching { onNodeWithTag("row-$it").assertTextContains(name, substring = true) }.isSuccess }
        return "row-$i"
    }

    /** A click on Pins' row: its page in the pane, the cursor in Name (W3). */
    private fun ComposeUiTest.openPins() {
        onNodeWithTag(rowOf("Pins")).performClick()
        waitText("item-name", "Pins")
    }

    private fun ComposeUiTest.pinsId(f: Fixture) = runBlocking { f.app.inventory.items() }.first { it.name.contains("ins") }.id

    private fun SemanticsNodeInteraction.isTarget() = assertHeightIsEqualTo(target)
    private fun SemanticsNodeInteraction.isSquareTarget() = assertHeightIsEqualTo(target).assertWidthIsEqualTo(target)

    @Test
    fun editNameNotesQuantity() = withSession { f ->
        openPins()
        val id = pinsId(f)
        waitFocused("item-name")
        // Enter saves Name and stays there (W2).
        onNodeWithTag("item-name").performTextReplacement("Glass head pins")
        keys("item-name") { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.getItem(id) }?.name == "Glass head pins" }
        assertTrue(focused("item-name"))
        // The open item's name shows in its row too (W5).
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("Glass head pins", substring = true)).fetchSemanticsNodes().size >= 2 }

        // A blank name is refused, with the record's message; the stored name stays.
        onNodeWithTag("item-name").performTextReplacement("")
        keys("item-name") { pressKey(Key.Enter) }
        waitFor("name-error")
        onNodeWithTag("name-error-text").assertTextEquals("An item needs a name. “Glass head pins” is kept.")
        onNodeWithTag("item-name").assertTextEquals("Glass head pins")
        assertEquals("Glass head pins", runBlocking { f.app.inventory.getItem(id) }?.name)

        // Notes: Enter is a new line; Tab moves on and saves.
        onNodeWithTag("item-notes").requestFocus()
        onNodeWithTag("item-notes").performTextReplacement("In the tin")
        keys("item-notes") { pressKey(Key.Tab) }
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.getItem(id) }?.notes == "In the tin" }
        assertTrue(!focused("item-notes"))

        // How many: + and −, a typed number saved on Enter, and About.
        onNodeWithTag("item-quantity").assertTextEquals("3")
        onNodeWithTag("qty-more").performClick()
        waitText("item-quantity", "4")
        onNodeWithTag("qty-less").performClick()
        waitText("item-quantity", "3")
        onNodeWithTag("item-quantity").performTextReplacement("12")
        keys("item-quantity") { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.getItem(id) }?.count == 12L }
        onNodeWithTag("qty-about").performClick()
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.getItem(id) }?.approx == true }
        // Emptied, the number is "not counted", and About goes off and is not offered.
        onNodeWithTag("item-quantity").performTextReplacement("")
        keys("item-quantity") { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.getItem(id) }.let { it != null && it.count == null && !it.approx } }
        waitGone("qty-about")
    }

    /** W2: emptied right after a rename, before the item is read again, the name said to be kept is the one put back. */
    @Test
    fun aNameEmptiedAfterARenameKeepsTheNewOne() = withSession { f ->
        openPins()
        val id = pinsId(f)
        waitFocused("item-name")
        f.failing.changesHeld = true
        onNodeWithTag("item-name").performTextReplacement("Glass head pins")
        keys("item-name") { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.getItem(id) }?.name == "Glass head pins" }
        onNodeWithTag("item-name").performTextReplacement("")
        keys("item-name") { pressKey(Key.Enter) }
        waitFor("name-error")
        onNodeWithTag("item-name").assertTextEquals("Glass head pins")
        onNodeWithTag("name-error-text").assertTextEquals("An item needs a name. “Glass head pins” is kept.")
    }

    /** P12: at once; the pane empties, its foot says so, and Undo there brings the item back to the list, whole. */
    @Test
    fun deleteActsAtOnceWithUndo() = withSession { f ->
        openPins()
        val id = pinsId(f)
        onNodeWithTag("item-delete").performClick()
        waitGone("item-name")
        waitText("undo-text", "Deleted “Pins”")
        assertTrue(!exists("delete-dialog"))
        assertNull(runBlocking { f.app.inventory.getItem(id) })
        waitGone("row-3")
        assertEquals(listOf<Route>(Route.Search), f.session.nav.stack.value)

        onNodeWithTag("undo").isTarget().performClick()
        waitGone("undo-text")
        waitFor("row-3")
        assertEquals("In the tin with the red lid.", runBlocking { f.app.inventory.getItem(id) }?.notes)
        assertEquals(emptyList(), runBlocking { f.app.inventory.trash() })
        // Its page opens again as any item's.
        openPins()
        waitText("item-quantity", "3")
    }

    /**
     * Deleted from the button with something typed in Name: saved first; then Ctrl+Z, though the field that had the keys
     * has gone, brings the item back with it, and the arrows go on from the list.
     */
    @Test
    fun ctrlZBringsBackAnItemWithWhatWasTyped() = withSession { f ->
        openPins()
        waitFocused("item-name")
        onNodeWithTag("item-name").performTextReplacement("Glass head pins")
        onNodeWithTag("item-delete").performClick()
        waitText("undo-text", "Deleted “Glass head pins”")
        waitUntil(timeoutMillis = 5_000) { focused("search-screen") }
        ctrl(Key.Z, "search-screen")
        waitGone("undo-text")
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.items() }.any { it.name == "Glass head pins" } }
        waitFor("row-3")
        keys { pressKey(Key.DirectionDown) }
        waitFor("item-name")
        assertTrue(focused("search-screen"))
    }

    /** W3: tidying from the list. After a delete the arrows go on from there, not from the top; so after its Undo. */
    @Test
    fun theArrowsGoOnFromADeletedItem() = withSession { f ->
        fun names() = f.session.search.state.value.results.map { it.name }
        fun open() = f.session.search.state.value.results.firstOrNull { it.id == f.session.search.pane.value.openId }?.name
        fun press(key: Key, opens: String) {
            keys { pressKey(key) }
            waitUntil("$opens open", timeoutMillis = 5_000) { open() == opens }
            waitFor("item-name")
        }
        fun delete(left: Int) {
            keys { pressKey(Key.Delete) }
            waitUntil("deleted", timeoutMillis = 5_000) { names().size == left && !exists("item-name") }
        }
        waitFor("row-3")
        val (a, b, c, d) = names()
        for (name in listOf(a, b, c)) press(Key.DirectionDown, name)
        delete(3)
        press(Key.DirectionDown, d)
        press(Key.DirectionUp, b)
        delete(2)
        press(Key.DirectionUp, a)
        press(Key.DirectionDown, d)
        delete(1)
        ctrl(Key.Z, "search-screen")
        waitUntil("back", timeoutMillis = 5_000) { names() == listOf(a, d) }
        press(Key.DirectionDown, d)
        // The last one: the arrow stays in the list. With none left, there is nothing to open.
        delete(1)
        press(Key.DirectionDown, a)
        delete(0)
        keys { pressKey(Key.DirectionDown) }
        waitForIdle()
        assertTrue(!exists("item-name"))
    }

    /** Another item opened hides the line, and Ctrl+Z then takes nothing back unseen. */
    @Test
    fun ctrlZLeavesADeleteWhoseLineIsHidden() = withSession { f ->
        openPins()
        onNodeWithTag("item-delete").performClick()
        waitText("undo-text", "Deleted “Pins”")
        waitUntil(timeoutMillis = 5_000) { focused("search-screen") }
        keys { pressKey(Key.DirectionDown) }
        waitFor("item-name")
        waitGone("undo-text")
        ctrl(Key.Z, "search-screen")
        Thread.sleep(300)
        waitForIdle()
        assertEquals(listOf("Pins"), runBlocking { f.app.inventory.trash() }.map { it.item.name })
    }

    /** An Undo that fails is said, with Undo again; the item waits in the trash meanwhile. */
    @Test
    fun aFailedUndoOfADeleteIsOfferedAgain() = withSession { f ->
        openPins()
        onNodeWithTag("item-delete").performClick()
        waitText("undo-text", "Deleted “Pins”")
        f.failing.failing = true
        onNodeWithTag("undo").performClick()
        waitText("undo-text", "Couldn’t save this change. Try again.")
        assertEquals(1, runBlocking { f.app.inventory.trash() }.size)
        f.failing.failing = false
        onNodeWithTag("undo").performClick()
        waitGone("undo-text")
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.items() }.size == 4 }
    }

    /** Selecting puts the open item away, not the line after a delete: its Undo stays. */
    @Test
    fun selectingLeavesTheUndoOfADelete() = withSession {
        openPins()
        onNodeWithTag("item-delete").performClick()
        waitText("undo-text", "Deleted “Pins”")
        waitGone("row-3")
        ctrl(Key.A, "search-screen")
        waitFor("tag-add")
        assertTrue(exists("undo"))
    }

    @Test
    fun sizesMatchTheDesign() = withSession {
        openPins()
        onNodeWithTag("item-pane").assertWidthIsEqualTo(size.getValue("pane"))
        onNodeWithTag("item-close").isSquareTarget()
        onNodeWithTag("item-delete").isTarget()
        onNodeWithTag("item-split").isTarget()
        onNodeWithTag("item-name").isTarget()
        onNodeWithTag("qty-less").isSquareTarget()
        onNodeWithTag("qty-more").isSquareTarget()
        onNodeWithTag("item-quantity").isTarget().assertWidthIsEqualTo(QUANTITY_FIELD_WIDTH)
        onNodeWithTag("tag-0").isTarget()
        onNodeWithTag("tag-0-remove").isSquareTarget()
        onNodeWithTag("item-tag-add").isTarget()
        // Notes: three lines high, plus its padding.
        val line = Tokens.type.getValue("body").line.value
        onNodeWithTag("item-notes").assertHeightIsAtLeast(androidx.compose.ui.unit.Dp(line * 3) + Tokens.space.getValue("s") * 2)

        onNodeWithTag("qty-more").performClick()
        waitFor("qty-about")
        onNodeWithTag("qty-about").isTarget()

        // Split's panel (Search's), its confirm a primary.
        onNodeWithTag("item-split").performClick()
        waitFor("split-confirm")
        onNodeWithTag("item-panel").assertWidthIsEqualTo(size.getValue("panel"))
        onNodeWithTag("pop-close").isSquareTarget()
        onNodeWithTag("split-confirm").isTarget()
        keys("split-confirm") { pressKey(Key.Escape) }
        waitGone("item-panel")
    }

    /** In a short window the Add tag panel moves up so it stays inside the pane (found in the stage 2 Windows walk). */
    @Test
    fun theAddTagPanelStaysInsideAShortPane() = withSession(height = androidx.compose.ui.unit.Dp(560f)) {
        openPins()
        // The Place section above puts Tags below the fold of a short pane.
        onNodeWithTag("item-tag-add").performScrollTo().performClick()
        waitFor("item-panel")
        val panel = onNodeWithTag("item-panel").getUnclippedBoundsInRoot()
        val pane = onNodeWithTag("item-pane").getUnclippedBoundsInRoot()
        assertTrue(panel.bottom <= pane.bottom, "panel ends at ${panel.bottom}, the pane at ${pane.bottom}")
        val field = onNodeWithTag("pop-field").getUnclippedBoundsInRoot()
        assertTrue(field.top >= pane.top && field.bottom <= pane.bottom, "the field is at ${field.top}..${field.bottom}")
    }

    /** W1, W3: Enter on a result shows it in the pane with the cursor in Name; the arrows leave the focus in the list. */
    @Test
    fun enterOnAResultShowsTheItemInThePane() = withSession { f ->
        waitFor("row-3")
        keys { pressKey(Key.DirectionDown) }
        waitFor("item-name")
        assertTrue(!focused("item-name"))
        assertTrue(focused("search-screen"))
        val name = f.session.search.state.value.results[0].name
        onNodeWithTag("item-name").assertTextEquals(name)
        keys { pressKey(Key.Enter) }
        waitFocused("item-name")
        assertEquals(listOf<Route>(Route.Search), f.session.nav.stack.value)
    }

    /** W1: a row of Quick add's list shows its item in the pane; New item brings Quick add back with its list. */
    @Test
    fun aQuickAddRowShowsTheItemInThePane() = withSession { f ->
        waitFor("search-screen")
        ctrl(Key.N, "search-screen")
        waitFor("quick-field")
        onNodeWithTag("quick-field").performTextInput("Thimble")
        keys("quick-field") { pressKey(Key.Enter) }
        waitFor("added-0")
        onNodeWithTag("added-0").performClick()
        waitText("item-name", "Thimble")
        waitFocused("item-name")
        assertEquals(listOf<Route>(Route.Search), f.session.nav.stack.value)
        onNodeWithTag("quick-add").performClick()
        waitFor("added-0")
        onNodeWithTag("added-0").assertTextContains("Thimble", substring = true)
    }

    /** W2: Esc closes a panel first, then puts back the field being edited, then closes the item. */
    @Test
    fun escOrder() = withSession {
        openPins()
        waitFocused("item-name")
        ctrl(Key.S, "item-name", shift = true)
        waitFor("item-panel")
        keys("split-confirm") { pressKey(Key.Escape) }
        waitGone("item-panel")
        assertTrue(exists("item-name"))
        onNodeWithTag("item-name").requestFocus()
        onNodeWithTag("item-name").performTextReplacement("Pin")
        keys("item-name") { pressKey(Key.Escape) }
        waitText("item-name", "Pins")
        assertTrue(exists("item-pane") && exists("item-name"))
        keys("item-name") { pressKey(Key.Escape) }
        waitGone("item-name")
    }

    /** W2: Delete deletes the item when no text field has the focus, from the list or the pane; in Name it deletes text. */
    @Test
    fun deleteKeyWithTheFocusOutsideAField() = withSession { f ->
        fun count() = runBlocking { f.app.inventory.items() }.size
        waitFor("row-3")
        keys { pressKey(Key.DirectionDown) }
        waitFor("item-name")
        onNodeWithTag("item-name").requestFocus()
        keys("item-name") { pressKey(Key.Delete) }
        Thread.sleep(300)
        waitForIdle()
        assertTrue(exists("item-name"))
        assertEquals(4, count())
        // In the pane, on a button.
        onNodeWithTag("item-close").requestFocus()
        keys("item-close") { pressKey(Key.Delete) }
        waitFor("undo-text")
        waitUntil(timeoutMillis = 5_000) { count() == 3 && !exists("row-3") }
        // In the list, on the open row.
        waitUntil(timeoutMillis = 5_000) { focused("search-screen") }
        keys { pressKey(Key.DirectionDown) }
        waitFor("item-name")
        keys { pressKey(Key.Delete) }
        waitUntil(timeoutMillis = 5_000) { count() == 2 }
        // With no item open there is nothing to delete.
        waitGone("item-name")
        keys { pressKey(Key.Delete) }
        waitForIdle()
        assertEquals(2, count())
    }

    /** W2: Ctrl+Shift+S opens Split; the undo bar takes it back, Ctrl+Z outside a field too. */
    @Test
    fun ctrlShiftSSplitsAndCtrlZUndoes() = withSession { f ->
        openPins()
        ctrl(Key.S, "item-name", shift = true)
        waitFor("split-confirm")
        onNodeWithTag("pop-title").assertTextEquals("Split “Pins”")
        onNodeWithTag("split-makes").assertTextEquals("Makes 3 items of 1 (How many is 3).")
        onNodeWithTag("split-confirm").assertTextEquals("Make 3 items")
        onNodeWithTag("split-confirm").performClick()
        waitText("undo-text", "Split “Pins” into 3 items")
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.items() }.count { it.name == "Pins" } == 3 }
        // A count of 1: no Split.
        waitGone("item-split")
        onNodeWithTag("item-pane").requestFocus()
        ctrl(Key.Z, "item-pane")
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.items() }.count { it.name == "Pins" } == 1 }
        waitGone("undo-text")
        waitText("item-quantity", "3")
    }

    /** R28: Ctrl+Shift+S and the button from a field being typed in: the panel offers the count as typed. */
    @Test
    fun splitTakesTheCountJustTyped() = withSession { f ->
        openPins()
        onNodeWithTag("item-quantity").performTextReplacement("4")
        ctrl(Key.S, "item-quantity", shift = true)
        waitText("split-makes", "Makes 4 items of 1 (How many is 4).")
        keys("split-confirm") { pressKey(Key.Escape) }
        waitGone("split-confirm")
        // The page reads its item again late: the panel does not wait for that.
        f.failing.changesHeld = true
        onNodeWithTag("item-quantity").performTextReplacement("5")
        onNodeWithTag("item-split").performClick()
        waitText("split-makes", "Makes 5 items of 1 (How many is 5).")
        f.failing.changesHeld = false
        onNodeWithTag("split-confirm").performClick()
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.items() }.count { it.name == "Pins" } == 5 }
    }

    /** W2: from the results, where the arrows go on, Ctrl+Shift+S splits the open item, a count not saved yet taken too. */
    @Test
    fun ctrlShiftSFromTheResultsSplitsTheOpenItem() = withSession { f ->
        openPins()
        onNodeWithTag("search-screen").requestFocus()
        val page = f.session.openItemPage!!
        runOnIdle { page.editCount("4") }
        ctrl(Key.S, "search-screen", shift = true)
        waitText("split-makes", "Makes 4 items of 1 (How many is 4).")
    }

    @Test
    fun removingATagShowsTheUndoBar() = withSession { f ->
        openPins()
        val id = pinsId(f)
        onNodeWithTag("tag-0").assertTextContains("sewing", substring = true)
        onNodeWithTag("tag-0-remove").performClick()
        waitText("undo-text", "Removed “sewing”")
        waitGone("tag-0")
        onNodeWithTag("undo").performClick()
        waitFor("tag-0")
        assertTrue(runBlocking { f.app.inventory.tagsOf(id) }.any { it.name == "sewing" })
    }

    @Test
    fun addTagOpensSearchsPanelForThisItem() = withSession { f ->
        openPins()
        val id = pinsId(f)
        onNodeWithTag("item-tag-add").performClick()
        waitFor("pop-field")
        onNodeWithTag("pop-field").performTextInput("haberdashery")
        waitFor("pick-new")
        onNodeWithTag("pick-new").performClick()
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.tagsOf(id) }.any { it.name == "haberdashery" } }
        waitFor("tag-1")
        // It stays open for the next one, the field empty and with the cursor.
        waitFocused("pop-field")
        onNodeWithTag("pop-field").assertTextContains("")
        onNodeWithTag("pop-close").performClick()
        waitGone("pop-field")
    }

    /** Decision 5: a tag not saved is said in the open panel, and at the pane's foot only once the panel is closed. */
    @Test
    fun aTagNotSavedIsSaidInThePanel() = withSession { f ->
        runBlocking { f.app.inventory.addTag("linen") }
        openPins()
        onNodeWithTag("item-tag-add").performScrollTo().performClick()
        waitFor("pop-field")
        onNodeWithTag("pop-field").performTextInput("linen")
        waitFor("pick-0")
        f.failing.failing = true
        onNodeWithTag("pick-0").performClick()
        waitFor("sheet-failed-text")
        f.failing.failing = false
        assertFalse(exists("save-failed-text"))
        assertTrue(exists("pop-field"))
        onNodeWithTag("pop-close").performClick()
        waitFor("save-failed-text")
        assertFalse(exists("sheet-failed-text"))
    }

    /**
     * Decision 5: a pick puts its tag on and leaves the list, the panel staying where it is; the second press of a double
     * one does not reach the tag that has moved up under the pointer.
     */
    @Test
    fun aDoublePressInAddTagPutsOneTagOn() = withSession(seed = { app ->
        sewingSet(app)
        for (name in listOf("cotton", "linen", "wool")) app.inventory.addTag(name)
    }) { f ->
        openPins()
        val id = pinsId(f)
        fun tags() = runBlocking { f.app.inventory.tagsOf(id) }.map { it.name }.toSet()
        onNodeWithTag("item-tag-add").performScrollTo().performClick()
        waitFor("pick-2")
        val top = onNodeWithTag("item-panel").getUnclippedBoundsInRoot().top
        val linen = onNodeWithTag("pick-1").fetchSemanticsNode().id
        mainClock.autoAdvance = false
        onNodeWithTag("pick-0").performClick()
        val until = System.currentTimeMillis() + 5_000
        while (runCatching { onNodeWithTag("pick-0").assertTextContains("linen", substring = true) }.isFailure) {
            check(System.currentTimeMillis() < until) { "cotton is still listed" }
            Thread.sleep(20)
            mainClock.advanceTimeByFrame()
        }
        // Linen has its own row still, not the one cotton had: a screen reader on cotton is not on linen now.
        assertEquals(linen, onNodeWithTag("pick-0").fetchSemanticsNode().id)
        onNodeWithTag("pick-0").performClick()
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(setOf("sewing", "cotton"), tags())
        waitFocused("pop-field")
        assertEquals(top, onNodeWithTag("item-panel").getUnclippedBoundsInRoot().top)
        // Later, a press is a press like any other.
        mainClock.advanceTimeBy(1_000)
        onNodeWithTag("pick-1").performClick()
        waitUntil(timeoutMillis = 5_000) { tags() == setOf("sewing", "cotton", "wool") }
    }

    /**
     * Search's decision 10: Enter puts on the tag of exactly the name typed, without waiting for the list, or makes it; a
     * sub-tag counts too. With the tag on the item already, or two sub-tags of the name, it does nothing.
     */
    @Test
    fun enterInAddTagPutsItOn() = withSession(seed = { app ->
        sewingSet(app)
        val fabric = app.inventory.addTag("fabric")
        val paint = app.inventory.addTag("paint")
        for (parent in listOf(fabric, paint)) app.inventory.addTag("red", parent)
        app.inventory.addTag("wool", fabric)
    }) { f ->
        openPins()
        val id = pinsId(f)
        fun tags() = runBlocking { f.app.inventory.tagsOf(id) }.map { it.name }.toSet()
        fun enter(name: String) {
            if (!exists("pop-field")) onNodeWithTag("item-tag-add").performScrollTo().performClick()
            waitFocused("pop-field")
            waitUntil(timeoutMillis = 5_000) { f.session.openItemPage?.tagPicker?.value?.state?.value?.allTags != null }
            onNodeWithTag("pop-field").performTextReplacement(name)
            keys("pop-field") { pressKey(Key.Enter) }
        }
        enter(" Fabric ")
        waitUntil(timeoutMillis = 5_000) { tags() == setOf("sewing", "fabric") }
        enter("haberdashery")
        waitUntil(timeoutMillis = 5_000) { "haberdashery" in tags() }
        enter("wool")
        waitUntil(timeoutMillis = 5_000) { "wool" in tags() }
        val before = tags()
        for (name in listOf("sewing", "red", " ")) {
            enter(name)
            waitForIdle()
            assertTrue(exists("pop-field"), "still open after “$name”")
        }
        assertEquals(before, tags())
        assertEquals(7, runBlocking { f.app.inventory.tags() }.size)
    }

    /** Enter held down after a tag's name puts it on once: its repeats find the field empty. */
    @Test
    fun enterHeldInAddTagPutsItOnOnce() = withSession { f ->
        openPins()
        val id = pinsId(f)
        onNodeWithTag("item-tag-add").performScrollTo().requestFocus()
        keys("item-tag-add") { pressKey(Key.Enter) }
        waitFocused("pop-field")
        waitUntil(timeoutMillis = 5_000) { f.session.openItemPage?.tagPicker?.value?.state?.value?.allTags != null }
        onNodeWithTag("pop-field").performTextInput("haberdashery")
        keys("pop-field") {
            keyDown(Key.Enter)
            advanceEventTime(1_000)
            keyUp(Key.Enter)
        }
        waitFor("tag-1")
        waitForIdle()
        assertTrue(focused("pop-field"))
        assertEquals(setOf("sewing", "haberdashery"), runBlocking { f.app.inventory.tagsOf(id) }.map { it.name }.toSet())
        // Opened with the keyboard, it gives the keys back to its button.
        keys("pop-field") { pressKey(Key.Escape) }
        waitGone("pop-field")
        waitFocused("item-tag-add")
    }

    /** Decision 5: a name the item carries already offers nothing: not its tag, and no second tag of that name. */
    @Test
    fun aTagTheItemCarriesOffersNothing() = withSession { f ->
        openPins()
        onNodeWithTag("item-tag-add").performClick()
        waitFor("pop-field")
        onNodeWithTag("pop-field").performTextInput("Sewing ")
        assertTrue(!exists("pick-new"), "no new tag before the matches")
        // Once the matches are read (the item's own tag, left out): still nothing.
        waitUntil(timeoutMillis = 5_000) {
            f.session.openItemPage?.tagPicker?.value?.state?.value?.pickMatches?.isNotEmpty() == true
        }
        waitForIdle()
        assertTrue(!exists("pick-new") && !exists("pick-0"))
        assertEquals(1, runBlocking { f.app.inventory.tags() }.size)
    }

    /**
     * Search's notice for a page not saved is the failure bar (warning icon, ink edge), not the undo bar, with Open:
     * ✕ twice while saves fail leaves it on Search; Open shows the item again, its draft kept.
     */
    @Test
    fun theUnsavedNoticeIsAFailureBarWithOpen() = withSession { f ->
        openPins()
        val id = pinsId(f)
        onNodeWithTag("item-notes").requestFocus()
        onNodeWithTag("item-notes").performTextReplacement("In the blue tin")
        f.failing.failing = true
        onNodeWithTag("item-close").performClick()
        waitFor("save-failed-text")
        waitUntil(timeoutMillis = 5_000) { f.session.search.pane.value.openId == id && !f.session.itemPageClosing(id) }
        onNodeWithTag("item-close").performClick()
        waitFor("unsaved-text")
        onNodeWithTag("unsaved-text").assertTextEquals("Couldn’t save changes to “Pins”.")
        onNodeWithTag("unsaved-icon").assertExists()
        assertTrue(!exists("undo"))
        f.failing.failing = false
        onNodeWithTag("unsaved-open").performClick()
        waitText("item-notes", "In the blue tin")
    }

    /**
     * The language changes at once, without a restart, while the item is open; a tag's name, the person's own word, is
     * not translated.
     */
    @Test
    fun languageSwitchesTheItemPageAtOnce() = withSession { f ->
        openPins()
        onNodeWithTag("item-title").assertTextEquals("Item")
        runBlocking { f.session.settings.update { it.copy(language = "it") } }
        waitText("item-title", "Oggetto")
        onNodeWithTag("name-label").assertTextEquals("Nome")
        onNodeWithTag("quantity-label").assertTextEquals("Quantità")
        onNodeWithTag("item-tag-add").assertTextContains("Aggiungi etichetta", substring = true)
        onNodeWithTag("tag-0").assertTextContains("sewing", substring = true)
        onNodeWithTag("item-name").assertTextEquals("Pins")
        onNodeWithTag(rowOf("Pins")).assertTextContains("sewing", substring = true)
    }

    /** Decision 4 (R54): another device's later rename replaced this one's; Earlier values shows it, Restore brings it back. */
    @Test
    fun earlierValuesRestoreAReplacedName() = withSession { f ->
        val id = pinsId(f)
        val shared = testDir()
        val other = testApp(testDir())
        try {
            val folder = com.hazia.chatelaine.data.sync.DirectorySyncFolder(shared.toPath())
            runBlocking {
                f.app.sync(folder)
                other.sync(folder)
                f.app.inventory.rename(id, "Glass head pins")
                Thread.sleep(20)
                other.inventory.rename(id, "Dressmaker pins")
                f.app.sync(folder)
                other.sync(folder)
                f.app.sync(folder)
            }
        } finally {
            other.close()
        }
        onNodeWithTag(rowOf("Dressmaker pins")).performClick()
        waitFor("name-earlier")
        assertTrue(!exists("notes-earlier") && !exists("quantity-earlier"))
        onNodeWithTag("name-earlier").performClick()
        waitFor("earlier-1")
        onNodeWithTag("pop-title").assertTextEquals("Earlier names")
        onNodeWithTag("earlier-now").assertTextEquals("Now: “Dressmaker pins”")
        // This device's own earlier name comes first (R52), then the one the other device's rename replaced.
        onNodeWithTag("earlier-0").assertTextContains("Pins", substring = true)
        onNodeWithTag("earlier-1").assertTextContains("Glass head pins", substring = true)
        // Where and when it was written (P13): this PC wrote it, the other device's rename replaced it.
        onNodeWithTag("earlier-1").assertTextContains("This PC, ", substring = true)
        onNodeWithTag("earlier-1-restore").performClick()
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.getItem(id) }?.name == "Glass head pins" }
        // The list is read again: the name the restore replaced is the earlier one now.
        waitText("earlier-now", "Now: “Glass head pins”")
        waitUntil(timeoutMillis = 5_000) {
            runCatching { onNodeWithTag("earlier-1").assertTextContains("Dressmaker pins", substring = true) }.isSuccess
        }
        shared.deleteRecursively()
    }

    /**
     * Fix H1: a save that fails shows the bar where the undo bar sits and keeps the draft; ✕ waits for the saves, and
     * as one fails, the pane keeps the item. Once saving works, ✕ closes it, the notes saved.
     */
    @Test
    fun aFailedSaveOnCloseKeepsTheItemInThePane() = withSession { f ->
        openPins()
        val id = pinsId(f)
        onNodeWithTag("item-notes").requestFocus()
        onNodeWithTag("item-notes").performTextReplacement("In the blue tin")
        f.failing.failing = true
        onNodeWithTag("item-close").performClick()
        waitText("save-failed-text", "Couldn’t save this change. It’s not lost. Try again.")
        waitUntil(timeoutMillis = 5_000) { f.session.search.pane.value.openId == id && !f.session.itemPageClosing(id) }
        waitText("item-notes", "In the blue tin")
        assertTrue(exists("save-failed-icon"))
        f.failing.failing = false
        onNodeWithTag("item-close").performClick()
        waitGone("item-name")
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.getItem(id) }?.notes == "In the blue tin" }
    }

    /** A one-off action that failed, its bar seen, is no reason for the page to come back when it is closed. */
    @Test
    fun aFailedActionSeenOnThePageLetsItClose() = withSession { f ->
        openPins()
        val id = pinsId(f)
        val page = f.session.openItemPage!!
        f.failing.failing = true
        page.save { clearOutdated() }
        waitText("save-failed-text", "Couldn’t save this change. Try again.")
        f.failing.failing = false
        onNodeWithTag("item-close").performClick()
        waitUntil(timeoutMillis = 5_000) { f.session.itemPageSettles.value == 1 }
        waitForIdle()
        assertEquals(null, f.session.search.pane.value.openId)
        assertTrue(f.session.unsavedItems.value.isEmpty())
        assertTrue(!f.session.itemPageClosing(id))
    }

    /** Device walk: the text one types after opening an item by a click is added at the end of its name (W3). */
    @Test
    fun openingByAClickPutsTheCaretAtTheEnd() = withSession { f ->
        openPins()
        waitFocused("item-name")
        onNodeWithTag("item-name").performTextInput(" box")
        waitText("item-name", "Pins box")
        keys("item-name") { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.getItem(pinsId(f)) }?.name == "Pins box" }
    }

    /** The visible text [text] lays out on one line, nothing cut or ellipsized. */
    private fun ComposeUiTest.showsWhole(text: String) {
        val node = onNode(hasText(text), useUnmergedTree = true).fetchSemanticsNode()
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        node.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        assertEquals(1, layout.lineCount, "one line: $text")
        assertTrue(
            !layout.isLineEllipsized(0) && layout.getLineRight(0) <= layout.size.width + 0.5f && !layout.didOverflowHeight,
            "shown whole: $text (its line ends at ${layout.getLineRight(0)}, the text box is ${layout.size.width} wide)",
        )
    }

    /** Device walk: in Italian, at the pane's width, the header's title and commands show whole, at 1x text. */
    @Test
    fun theHeaderFitsTheItalianPane() = withSession(language = "it") { checkItalianHeader() }

    /** As above, at twice the text size. */
    @Test
    fun theHeaderFitsTheItalianPaneAtTwiceTheText() = withSession(language = "it", fontScale = 2f) { checkItalianHeader() }

    private fun ComposeUiTest.checkItalianHeader() {
        onNodeWithTag(rowOf("Pins")).performClick()
        waitFor("item-split")
        onNodeWithTag("item-pane").assertWidthIsEqualTo(size.getValue("pane"))
        showsWhole("Oggetto")
        showsWhole("Elimina…")
        showsWhole("Dividi in oggetti…")
    }

    /** Decision 10: deleted on the other device, the pane empties and says so. */
    @Test
    fun deletedElsewhereEmptiesThePane() = withSession { f ->
        openPins()
        runBlocking { f.app.inventory.deleteItem(pinsId(f)) }
        waitGone("item-name")
        waitText("undo-text", "This item was deleted on another device.")
    }

    /** Pins and the rest, a site Home with a Sewing box in it, and a Brand field nothing has yet. */
    private suspend fun withPlaces(app: LocalAppData) {
        sewingSet(app)
        val home = app.inventory.addPlace("Home", isSite = true)
        app.inventory.addPlace("Sewing box", home)
        app.fields.define("Brand", com.hazia.chatelaine.data.FieldType.TEXT)
    }

    /** P9, P15, R30: placed from the panel, taken out, put back; a part of the path opens its place. */
    @Test
    fun placeTakeOutAndPutBack() = withSession(seed = ::withPlaces) { f ->
        openPins()
        waitFor("item-place-none")
        onNodeWithTag("item-move").performScrollTo().assertTextContains("Place it…", substring = true).performClick()
        waitFor("move-1")
        onNodeWithTag("pop-title").assertTextEquals("Move “Pins” to…")
        onNodeWithTag("move-1").performScrollTo().performClick()
        // At the panel's foot, under the rows that scroll.
        onNodeWithTag("move-confirm").performClick()
        waitGone("item-panel")
        waitText("item-place-path-1", "Sewing box")
        onNodeWithTag("item-move").assertTextContains("Move…", substring = true)

        onNodeWithTag("item-takeout").performScrollTo().performClick()
        waitText("item-place-path", "Taken out · its place: Home › Sewing box")
        onNodeWithTag("item-putback").performScrollTo().performClick()
        waitText("item-place-path-0", "Home")
        assertTrue(runBlocking { f.app.inventory.getItem(pinsId(f)) }?.away == false)

        onNodeWithTag("item-place-path-0").performScrollTo().performClick()
        val home = runBlocking { f.app.inventory.places() }.single { it.name == "Home" }.id
        // In Places' pane, beside its list (places.md decision 6), never as a page of its own.
        waitText("place-path", "A site")
        onNodeWithTag("places-screen").assertExists()
        assertEquals(Route.Places, f.session.nav.stack.value.last())
        assertEquals(home, f.session.places.state.value.openId)
    }

    /** P10: Add field lists Dates, Your fields and Ready-made; the field picked shows, typed into and saved with Enter. */
    @Test
    fun addAFieldAndFillIt() = withSession(seed = ::withPlaces) { f ->
        openPins()
        onNodeWithTag("field-add").performScrollTo().performClick()
        waitFor("field-add-ready")
        assertTrue(exists("field-add-dates") && exists("field-add-own"))
        onNode(hasText("Brand") and hasTestTag("field-pick-3")).performScrollTo().performClick()
        waitText("field-0-label", "Brand")
        waitFocused("field-0")
        onNodeWithTag("field-0").assertIsDisplayed()
        onNodeWithTag("field-0").performTextInput("Acme")
        keys("field-0") { pressKey(Key.Enter) }
        val brand = runBlocking { f.app.fields.allDefs() }.single { it.name == "Brand" }.id
        waitUntil(timeoutMillis = 5_000) {
            runBlocking { f.app.fields.get(pinsId(f), brand) } == com.hazia.chatelaine.data.FieldInput.Text("Acme")
        }

        // W2 in a typed field: Delete deletes text, not the item; Esc puts the field back, then closes.
        onNodeWithTag("field-0").requestFocus()
        onNodeWithTag("field-0").performTextReplacement("Acme Ltd")
        keys("field-0") { pressKey(Key.Delete) }
        waitForIdle()
        assertTrue(exists("item-name"))
        keys("field-0") { pressKey(Key.Escape) }
        waitText("field-0", "Acme")
        assertTrue(exists("item-pane"))
        keys("field-0") { pressKey(Key.Escape) }
        waitGone("item-name")
        assertEquals(com.hazia.chatelaine.data.FieldInput.Text("Acme"), runBlocking { f.app.fields.get(pinsId(f), brand) })
    }

    /** P10: the field just added has the cursor; one that is not typed into has the focus, so its keys work at once. */
    @Test
    fun theFieldJustAddedHasTheCursor() = withSession(seed = { app ->
        sewingSet(app)
        app.fields.define("Fragile", FieldType.CHECKBOX)
        app.fields.define("Season", FieldType.CHOICE, options = listOf("Winter", "Summer"))
        app.fields.define("Spare part", FieldType.LINK)
        app.fields.define("Zipper", FieldType.TEXT)
    }) { f ->
        openPins()
        for ((name, first) in listOf("Zipper" to "field-0", "Spare part" to "link-add-0", "Season" to "field-0-option-0", "Fragile" to "field-0")) {
            onNodeWithTag("field-add").performScrollTo().requestFocus()
            keys("field-add") { pressKey(Key.Enter) }
            waitFor("field-pick-0")
            val row = onNode(hasText(name) and SemanticsMatcher("a field to add") { it.config.getOrElse(SemanticsProperties.TestTag) { "" }.startsWith("field-pick-") })
            row.performScrollTo().requestFocus()
            row.performKeyInput { pressKey(Key.Enter) }
            waitText("field-0-label", name)
            waitFocused(first)
            onNodeWithTag("field-0-label").assertIsDisplayed()
        }
        assertEquals(null, f.session.openItemPage!!.state.value.cursorIn)
    }

    /** P10: the cursor stays where the person writes on while the field just added is still on its way to the page. */
    @Test
    fun aFieldAddedLateLeavesTheCursorWhereOneWrites() = withSession(seed = ::withPlaces) { f ->
        openPins()
        onNodeWithTag("field-add").performScrollTo().performClick()
        waitFor("field-pick-0")
        f.failing.changesHeld = true
        onNodeWithTag("field-pick-0").performScrollTo().performClick()
        waitUntil(timeoutMillis = 5_000) { f.session.openItemPage!!.state.value.cursorIn != null }
        onNodeWithTag("item-notes").performScrollTo().performClick()
        waitFocused("item-notes")
        waitUntil(timeoutMillis = 5_000) { f.session.openItemPage!!.state.value.cursorIn == null }
        f.failing.changesHeld = false
        runBlocking { f.app.inventory.addTag("another change") }
        waitFor("field-0-label")
        waitForIdle()
        assertTrue(focused("item-notes"))
    }

    /** Fields decision 4 and P10: "New field…" made for the item comes back to it, the cursor in the field. */
    @Test
    fun aFieldMadeForTheItemHasTheCursor() = withSession {
        openPins()
        onNodeWithTag("field-add").performScrollTo().performClick()
        waitFor("field-new-more")
        onNodeWithTag("field-new-more").performScrollTo().performClick()
        waitText("field-on-item", "On Pins")
        onNodeWithTag("field-name").performTextInput("Size")
        onNodeWithTag("field-type-0").performScrollTo().performClick()
        onNodeWithTag("field-add-confirm").performScrollTo().performClick()
        waitText("field-0-label", "Size")
        waitFocused("field-0")
        onNodeWithTag("field-0").assertIsDisplayed()
    }

    /** Add field is the pane's last button: its panel moves up until its first heading and three rows show. */
    @Test
    fun theAddFieldPanelShowsThreeRows() = withSession(seed = ::withPlaces) {
        openPins()
        onNodeWithTag("field-add").performScrollTo().performClick()
        waitFor("field-pick-2")
        val panel = onNodeWithTag("item-panel").getUnclippedBoundsInRoot()
        val pane = onNodeWithTag("item-pane").getUnclippedBoundsInRoot()
        val third = onNodeWithTag("field-pick-2").getUnclippedBoundsInRoot()
        assertTrue(panel.top >= pane.top && panel.bottom <= pane.bottom, "the panel is at ${panel.top}..${panel.bottom}")
        assertTrue(third.bottom <= panel.bottom, "the third row ends at ${third.bottom}, the panel at ${panel.bottom}")
    }

    /** A panel opened low in the pane stays where it is while what is typed in it changes its list. */
    @Test
    fun aPanelStaysPutWhileYouType() = withSession(seed = { app ->
        withPlaces(app)
        for (n in listOf("kitchen", "paper", "tools", "winter")) app.inventory.addTag(n)
        for (n in 1..4) app.inventory.addPlace("Shelf $n")
    }, height = androidx.compose.ui.unit.Dp(560f)) {
        openPins()
        for ((button, field, rows) in listOf(
            Triple("item-move", "move-field", "move-3"), Triple("item-tag-add", "pop-field", "pick-3"),
        )) {
            onNodeWithTag(button).performScrollTo().performClick()
            waitFor(rows)
            waitForIdle()
            val top = onNodeWithTag("item-panel").getUnclippedBoundsInRoot().top
            onNodeWithTag(field).performTextInput("zzz")
            waitGone(rows)
            waitForIdle()
            assertEquals(top, onNodeWithTag("item-panel").getUnclippedBoundsInRoot().top, button)
            onNodeWithTag("pop-close").performClick()
            waitGone("item-panel")
        }
    }

    /** Esc in Search's field closes the open panel and leaves the cursor in the field. */
    @Test
    fun escInSearchsFieldKeepsTheCursorThere() = withSession {
        openPins()
        onNodeWithTag("item-tag-add").performScrollTo().performClick()
        waitFocused("pop-field")
        onNodeWithTag("search-field").performClick()
        waitFocused("search-field")
        keys("search-field") { pressKey(Key.Escape) }
        waitGone("item-panel")
        waitForIdle()
        assertTrue(focused("search-field"))
    }

    /** W1: a pick that closes its panel gives the keys back to the pane, as ✕ does, not to the whole window. */
    @Test
    fun aPickGivesTheKeysBackToThePane() = withSession(seed = ::withPlaces) {
        openPins()
        onNodeWithTag("field-add").performScrollTo().performClick()
        waitFor("field-pick-0")
        onNodeWithTag("field-pick-0").performScrollTo().performClick()
        // A field just added takes them itself (P10).
        waitFocused("field-0")

        onNodeWithTag("item-move").performScrollTo().performClick()
        waitFor("move-0")
        onNodeWithTag("move-0").performScrollTo().performClick()
        onNodeWithTag("move-confirm").performClick()
        waitGone("item-panel")
        waitForIdle()
        assertTrue(focused("item-pane"))
    }

    /** A row with no tags and no count has nothing there for a screen reader: no pause for an empty text. */
    @Test
    fun aRowWithoutTagsReadsNoEmptyText() = withSession {
        val row = onNodeWithTag(rowOf("Tape measure")).fetchSemanticsNode()
        assertEquals(listOf("Tape measure", "Not placed"), row.config[SemanticsProperties.Text].map { it.text })
    }

    /** P15's page: Move here stays at the panel's foot, under the places that scroll, however many there are. */
    @Test
    fun moveHereStaysInViewWithManyPlaces() = withSession(seed = { app ->
        sewingSet(app)
        for (n in 1..40) app.inventory.addPlace("Place %02d".format(n))
    }) {
        openPins()
        onNodeWithTag("item-move").performScrollTo().performClick()
        waitFor("move-0")
        onNodeWithTag("move-confirm").assertIsDisplayed().assertIsNotEnabled()
        onNodeWithTag("move-39").performScrollTo().performClick()
        onNodeWithTag("move-confirm").assertIsDisplayed().performClick()
        waitText("item-place-path-0", "Place 40")
    }

    /** P15: the picked place is lit with a check and read as selected; the others are not. */
    @Test
    fun thePickedPlaceIsSelected() = withSession(seed = ::withPlaces) {
        openPins()
        onNodeWithTag("item-move").performScrollTo().performClick()
        waitFor("move-1")
        onNodeWithTag("move-1").performScrollTo().assertIsNotSelected().performClick()
        waitForIdle()
        onNodeWithTag("move-1").assertIsSelected()
        onNodeWithTag("move-0").assertIsNotSelected()
        onNodeWithTag("move-1-check", useUnmergedTree = true).assertExists()
        onNodeWithTag("move-0-check", useUnmergedTree = true).assertDoesNotExist()
    }

    /** A field that comes by sync above the one being typed in: the cursor stays in its field, and so does the text. */
    @Test
    fun aFieldArrivingAboveLeavesTheCursorInItsField() = withSession { f ->
        val brand = runBlocking { f.app.fields.define("Brand", com.hazia.chatelaine.data.FieldType.TEXT, itemId = pinsId(f)) }
        openPins()
        waitText("field-0-label", "Brand")
        onNodeWithTag("field-0").performScrollTo().performTextInput("Ac")
        val author = runBlocking { f.app.fields.define("Author", com.hazia.chatelaine.data.FieldType.TEXT, itemId = pinsId(f)) }
        waitText("field-1-label", "Brand")
        waitForIdle()
        onNode(isFocused()).performTextInput("me")
        keys("field-1") { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = 5_000) {
            runBlocking { f.app.fields.get(pinsId(f), brand) } == com.hazia.chatelaine.data.FieldInput.Text("Acme")
        }
        assertNull(runBlocking { f.app.fields.get(pinsId(f), author) })
    }

    /**
     * P14, R31: ✕ takes the focus as it is pressed, which saves the count typed; the page closes as it is let go, its
     * question unseen. That does not use up the visit's question: the next count asks.
     */
    @Test
    fun aCountSavedByPressingCloseLeavesTheQuestion() = withSession(seed = { app ->
        sewingSet(app)
        app.photos.add(app.inventory.items().first { it.name.contains("ins") }.id, null, bytesSource(ByteArray(3000) { (it * 7).toByte() }))
    }) { f ->
        openPins()
        waitFor("item-photo-0")
        val id = pinsId(f)
        onNodeWithTag("item-quantity").performScrollTo().performClick()
        onNodeWithTag("item-quantity").performTextReplacement("8")
        onNodeWithTag("item-close").performMouseInput {
            moveTo(center)
            press()
        }
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.getItem(id) }?.count == 8L }
        runBlocking { delay(200) }
        waitForIdle()
        assertFalse(exists("outdated"))
        onNodeWithTag("item-close").performMouseInput { release() }
        waitGone("item-close")

        openPins()
        waitFor("item-photo-0")
        onNodeWithTag("item-quantity").performScrollTo().performTextReplacement("9")
        keys("item-quantity") { pressKey(Key.Enter) }
        waitFor("outdated")
    }

    /** P15: the last places items were put in on this device head the picker, under "Recent places". */
    @Test
    fun recentPlacesHeadThePicker() = withSession(seed = { app ->
        withPlaces(app)
        val inv = app.inventory
        inv.placeItem(inv.addItem("Lamp"), inv.places().first { it.name == "Sewing box" }.id)
    }) {
        openPins()
        onNodeWithTag("item-move").performScrollTo().performClick()
        waitFor("move-earlier-0")
        onNodeWithTag("move-earlier-heading").assertTextEquals("Recent places")
        onNodeWithTag("move-earlier-0").assertTextContains("Home › Sewing box")
        onNodeWithTag("move-all-heading").assertTextEquals("All places")
        assertTrue(!exists("move-earlier-1"))
        onNodeWithTag("move-earlier-0").performClick()
        onNodeWithTag("move-confirm").performClick()
        waitText("item-place-path-1", "Sewing box")
    }

    /** place.md decision 7: with no place at all the picker says so, and makes the first of the name typed. */
    @Test
    fun theFirstPlaceIsMadeInThePicker() = withSession(seed = ::sewingSet) {
        openPins()
        onNodeWithTag("item-move").performScrollTo().performClick()
        waitText("move-none", "No places yet")
        onNodeWithTag("move-field").performTextInput("Attic")
        waitText("move-new", "New place “Attic”")
        onNodeWithTag("move-new").performClick()
        waitFor("move-0")
        waitGone("move-none")
        waitUntil(timeoutMillis = 5_000) { focused("move-field") }
        onNodeWithTag("move-0").assertIsSelected()
        onNodeWithTag("move-confirm").performClick()
        waitText("item-place-path-0", "Attic")
    }
}
