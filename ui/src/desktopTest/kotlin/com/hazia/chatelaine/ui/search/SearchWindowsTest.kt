package com.hazia.chatelaine.ui.search

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performMultiModalInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.v2.runComposeUiTest
import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.UNOPENABLE_SUFFIX
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.io.bytesSource
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
import com.hazia.chatelaine.ui.FailingApp
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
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
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Search and results, the Windows layout (docs/design/search.md, decisions 7 to 10), in the app over a real database. */
@OptIn(ExperimentalTestApi::class)
class SearchWindowsTest {

    private val target = Tokens.size.getValue("target")
    private val targetMin = Tokens.size.getValue("target-min")

    private class Fixture(val app: LocalAppData, val session: AppSession, val dir: File, val failing: FailingApp)

    /**
     * The app over a fresh database, seeded by [seed] before the window shows; everything is closed afterwards. The
     * session's data fails on demand ([Fixture.failing]).
     */
    private fun withSession(
        seed: suspend (LocalAppData) -> Unit = {},
        undoMillis: Long = UNDO_MILLIS,
        before: (File) -> Unit = {},
        check: suspend ComposeUiTest.(Fixture) -> Unit,
    ) {
        val dir = testDir()
        before(dir)
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            runBlocking { seed(app) }
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val failing = FailingApp(app)
            val session = AppSession(failing, settings, scope, deviceTag = "en-GB", undoMillis = { undoMillis })
            this.session = session
            runComposeUiTest {
                setContent { ChatelaineApp(session) }
                check(Fixture(app, session, dir, failing))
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

    private fun ComposeUiTest.waitFor(tag: String) = waitUntil(timeoutMillis = 5_000) {
        onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun ComposeUiTest.waitGone(tag: String) = waitUntil(timeoutMillis = 5_000) {
        onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isEmpty()
    }

    /** Waits until exactly [n] result rows show. */
    private fun ComposeUiTest.focused(tag: String) =
        onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().any { it.config.getOrElse(SemanticsProperties.Focused) { false } }

    private fun ComposeUiTest.waitRows(n: Int) = waitUntil(timeoutMillis = 5_000) {
        rowCount() == n
    }

    private fun ComposeUiTest.rowCount(): Int {
        var n = 0
        while (onAllNodes(hasTestTag("row-$n")).fetchSemanticsNodes().isNotEmpty()) n++
        return n
    }

    private fun ComposeUiTest.keys(block: androidx.compose.ui.test.KeyInjectionScope.() -> Unit) =
        onNodeWithTag("search-screen").performKeyInput(block)

    /** A mouse click on [tag] with [modifier] held, in one gesture: the pointer event carries the modifier. */
    private fun ComposeUiTest.modifiedClick(tag: String, modifier: Key) =
        onNodeWithTag(tag).performMultiModalInput {
            key { keyDown(modifier) }
            mouse { click(center) }
            key { keyUp(modifier) }
        }

    private fun ComposeUiTest.selected() = session.search.selection.state.value.selected

    private lateinit var session: AppSession

    private fun SemanticsNodeInteraction.isTarget() = assertHeightIsEqualTo(target)
    private fun SemanticsNodeInteraction.isSquareTarget() = assertHeightIsEqualTo(target).assertWidthIsEqualTo(target)

    /** R156: "scale" typed, the row says where the scale remover is, its item not opened. */
    @Test
    fun findByName() = withSession({ app ->
        val inv = app.inventory
        val bathroom = inv.addPlace("Bathroom", inv.addPlace("Home", isSite = true))
        inv.addItem("Scale remover", inv.addPlace("Cabinet under the sink", bathroom))
        inv.addItem("Bleach", bathroom)
    }) {
        waitRows(2)
        onNodeWithTag("search-field").performTextInput("scale")
        waitRows(1)
        onNodeWithTag("row-0").assertTextContains("Scale remover", substring = true)
        onNodeWithTag("row-0").assertTextContains("Bathroom › Cabinet under the sink", substring = true)
    }

    @Test
    fun opensOnSearch() = withSession { f ->
        // R84: until the homepage exists, the app opens on Search.
        assertEquals(listOf<Route>(Route.Search), f.session.nav.stack.value)
        waitFor("top-title")
        onNodeWithTag("top-title").assertTextEquals("Search")
        onNodeWithTag("search-field").assertExists()
        onNodeWithTag("quick-add").assertExists()
        onNodeWithTag("nav-tags").assertExists()
        onNodeWithTag("nav-settings").assertExists()
    }

    @Test
    fun projectFromATag() = withSession(::sewingSet) { f ->
        // R05: a project made from a tag, on several items at once.
        waitRows(6)
        onNodeWithTag("search-field").performTextInput("sewing")
        waitRows(4)

        // Ctrl-click the first row (the click carries the modifier), then tick the second's box, now on every row.
        modifiedClick("row-0", Key.CtrlLeft)
        waitFor("sel-count")
        onNodeWithTag("sel-count").assertTextEquals("1 selected")
        onNodeWithTag("row-1-select").performClick()
        waitUntil(timeoutMillis = 5_000) { f.session.search.selection.state.value.selected.size == 2 }
        onNodeWithTag("sel-count").assertTextEquals("2 selected")
        val picked = f.session.search.selection.state.value.selected
        val names = runBlocking { picked.map { f.app.inventory.getItem(it)!!.name } }.toSet()

        onNodeWithTag("tag-add").performClick()
        waitFor("pop-field")
        onNodeWithTag("pop-title").assertTextEquals("Add a tag to 2 items")
        onNodeWithTag("pop-field").performTextInput("red skirt")
        waitFor("pick-new")
        // Enter in the field does what a click on that row does (decision 10).
        onNodeWithTag("pop-field").performKeyInput { pressKey(Key.Enter) }
        waitGone("pop-field")

        onNodeWithTag("search-field").performTextReplacement("red skirt")
        waitRows(2)
        val shown = (0..1).map { i -> names.first { onNodeWithTag("row-$i").rowHas(it) } }.toSet()
        assertEquals(names, shown)
    }

    private fun SemanticsNodeInteraction.rowHas(name: String): Boolean = try {
        assertTextContains(name, substring = false)
        true
    } catch (_: AssertionError) {
        false
    }

    @Test
    fun unplacedFilterShowsTheInbox() = withSession({ app ->
        val inv = app.inventory
        val shelf = inv.addPlace("Shelf")
        inv.placeItem(inv.addItem("Fabric scissors"), shelf)
        inv.addItem("Pins")
        inv.addItem("Thread spool")
    }) {
        waitRows(3)
        onNodeWithTag("filter-not-placed").assertTextEquals("Not placed · 2")
        onNodeWithTag("filter-not-placed").performClick()
        waitRows(2)
        onNodeWithTag("filter-not-placed").assertIsOn()
        onNodeWithTag("result-count").assertTextEquals("2 items")
        assertTrue((0..1).all { i -> !onNodeWithTag("row-$i").rowHas("Fabric scissors") })
    }

    @Test
    fun sizesMatchTheDesign() = withSession(::sewingSet) {
        val tokens = Tokens.size
        waitRows(6)
        onNodeWithTag("nav-tags").isTarget()
        onNodeWithTag("nav-settings").isTarget()
        onNodeWithTag("search-field").isTarget()
        onNodeWithTag("quick-add").isTarget()
        onNodeWithTag("filter-not-placed").assertHeightIsEqualTo(targetMin)
        onNodeWithTag("item-pane").assertWidthIsEqualTo(tokens.getValue("pane"))
        assertTrue(onNodeWithTag("find-row").fetchSemanticsNode().size.width <= tokens.getValue("content").value * density.density)

        // Typing: the tag suggestions in a panel under the field.
        onNodeWithTag("search-field").performTextInput("sew")
        waitFor("suggest-tag-0")
        onNodeWithTag("suggest-tag-0").isTarget()
        onNodeWithTag("suggest-panel").assertWidthIsEqualTo(tokens.getValue("panel-wide"))
        onNodeWithTag("suggest-tag-0").performClick()
        waitFor("filter-tag")
        onNodeWithTag("filter-tag").assertHeightIsEqualTo(targetMin)

        // Opening a row shows its Item page beside the results (item.md W1).
        waitRows(4)
        onNodeWithTag("row-0").performClick()
        waitFor("item-name")
        onNodeWithTag("item-pane").assertWidthIsEqualTo(tokens.getValue("pane"))
        onNodeWithTag("item-close").isSquareTarget()

        // Selecting: the box, the toolbar and the add-tag panel.
        onNodeWithTag("row-0").performTouchInput { longClick() }
        waitFor("sel-count")
        onNodeWithTag("row-0-select").isSquareTarget()
        onNodeWithTag("row-1-select").isSquareTarget()
        onNodeWithTag("select-all").isTarget()
        onNodeWithTag("select-clear").isSquareTarget()
        onNodeWithTag("tag-remove").isTarget()
        // search.md S1: Move…, Add tag, Remove tag, three equal outlined buttons.
        onNodeWithTag("search-move").isTarget()
        onNodeWithTag("tag-add").isTarget()
        onNodeWithTag("tag-add").performClick()
        waitFor("pop-field")
        onNodeWithTag("tag-panel").assertWidthIsEqualTo(tokens.getValue("panel"))
        onNodeWithTag("pop-field").isTarget()
        onNodeWithTag("pop-close").isSquareTarget()
        onNodeWithTag("pop-field").performTextInput("sew")
        waitFor("pick-0")
        onNodeWithTag("pick-0").isTarget()
    }

    @Test
    fun languageSwitchesWithoutRestart() = withSession { f ->
        waitFor("search-field")
        onNodeWithText("Find items, places…", useUnmergedTree = true).assertExists()
        // The placeholder is short, to fit; a screen reader hears it all.
        onNodeWithTag("search-field").assertContentDescriptionEquals("Find items, tags or places")
        runBlocking { f.session.settings.update { it.copy(language = "it") } }
        // The record's Italian text, at once and without a restart.
        waitUntil(timeoutMillis = 5_000) {
            onAllNodes(hasText("Cerca oggetti, posti…"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag("search-field").assertContentDescriptionEquals("Cerca oggetti, etichette o posti")
        onNodeWithTag("top-title").assertTextEquals("Cerca")
    }

    /** R18: the menu of a right click in a text field is the app's, in its language, also after a change of it. */
    @Test
    fun theFieldsMenuIsInTheAppsLanguage() = withSession { f ->
        waitFor("search-field")
        fun menu(vararg words: String) {
            onNodeWithTag("search-field").performMouseInput { rightClick(center) }
            waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(words.last())).fetchSemanticsNodes().isNotEmpty() }
            for (word in words) onNodeWithText(word).assertExists()
            onNodeWithText(words.last()).performClick()
            waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(words.last())).fetchSemanticsNodes().isEmpty() }
        }
        f.session.search.setText("pins")
        waitForIdle()
        menu("Select all")
        menu("Cut", "Copy")
        runBlocking { f.session.settings.update { it.copy(language = "it") } }
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("Cerca")).fetchSemanticsNodes().isNotEmpty() }
        // Another text, with nothing selected in it.
        f.session.search.setText("aghi")
        waitForIdle()
        menu("Seleziona tutto")
        menu("Taglia", "Copia")
    }

    @Test
    fun ctrlASelectsAllAndEscClears() = withSession(::sewingSet) { f ->
        // Decisions 8 and 9: Ctrl+A selects every result, Esc clears the selection, and only then goes back.
        waitRows(6)
        keys {
            keyDown(Key.CtrlLeft)
            pressKey(Key.A)
            keyUp(Key.CtrlLeft)
        }
        waitFor("sel-count")
        onNodeWithTag("sel-count").assertTextEquals("6 selected")
        keys { pressKey(Key.Escape) }
        waitGone("sel-count")
        assertEquals(listOf<Route>(Route.Search), f.session.nav.stack.value)
    }

    @Test
    fun escClosesTheAddTagPanel() = withSession(::sewingSet) {
        waitRows(6)
        onNodeWithTag("row-0").performTouchInput { longClick() }
        waitFor("tag-add")
        onNodeWithTag("tag-add").performClick()
        waitFor("pop-field")
        onNodeWithTag("pop-field").performKeyInput { pressKey(Key.Escape) }
        waitGone("pop-field")
        // The selection stays: Esc closed the panel only.
        onNodeWithTag("sel-count").assertTextEquals("1 selected")
    }

    /** Search decision 9 from the field: Ctrl+F, then Down moves into the results and Enter opens the item. */
    @Test
    fun downFromTheEmptyFieldMovesIntoTheResults() = withSession(::sewingSet) { f ->
        waitRows(6)
        keys { keyDown(Key.CtrlLeft); pressKey(Key.F); keyUp(Key.CtrlLeft) }
        waitUntil(timeoutMillis = 5_000) {
            focused("search-field")
        }
        onNodeWithTag("search-field").performKeyInput { pressKey(Key.DirectionDown) }
        waitFor("item-name")
        assertEquals(f.session.search.state.value.results[0].id, f.session.search.pane.value.openId)
        onNodeWithTag("search-field").performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = 5_000) {
            focused("item-name")
        }
    }

    @Test
    fun arrowsMoveSpaceSelectsEnterOpens() = withSession(::sewingSet) { f ->
        waitRows(6)
        keys { pressKey(Key.DirectionDown) }
        waitFor("item-name")
        keys { pressKey(Key.DirectionDown) }
        keys { pressKey(Key.Spacebar) }
        waitFor("sel-count")
        onNodeWithTag("sel-count").assertTextEquals("1 selected")
        onNodeWithTag("row-1").assertIsSelected()
        // Enter opens the item in the pane, the cursor in its Name (item.md W1, W3): Windows has no Item screen.
        keys { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = 5_000) {
            focused("item-name")
        }
        assertEquals(f.session.search.state.value.results[1].id, f.session.search.pane.value.openId)
        assertEquals(listOf<Route>(Route.Search), f.session.nav.stack.value)
    }

    @Test
    fun escOnAnotherScreenGoesBack() = withSession { f ->
        waitFor("nav-tags")
        onNodeWithTag("nav-tags").performClick()
        waitFor("tags-title")
        assertEquals(Route.Tags, f.session.nav.stack.value.last())
        onNodeWithTag("tags-screen").performKeyInput { pressKey(Key.Escape) }
        waitFor("search-field")
        assertEquals(listOf<Route>(Route.Search), f.session.nav.stack.value)
    }

    /** A database file that will not open: the app makes a new one, keeps the old, and holds backups (R50). */
    private fun damaged(dir: File) = File(dir, DATABASE_NAME).writeBytes(Random(7).nextBytes(4096))

    @Test
    fun emptyStatesAndTheRecoveryPointer() = withSession(before = ::damaged) { f ->
        // No items yet.
        waitFor("empty-title")
        onNodeWithTag("empty-title").assertTextEquals("No items yet")
        // With nothing to filter, the "Not placed" filter is left out (as drawn).
        assertTrue(onAllNodes(hasTestTag("filter-not-placed")).fetchSemanticsNodes().isEmpty())
        // Backups wait for a recovery: the pointer to Settings shows (settings.md decision 9).
        waitFor("recovery-note")
        onNodeWithText("Your data file was replaced after damage. Details are in Settings.").assertExists()
        runBlocking { f.app.inventory.addItem("Pins") }
        waitFor("filter-not-placed")
        // Nothing matching, and Clear search.
        onNodeWithTag("search-field").performTextInput("zzz")
        waitUntil(timeoutMillis = 5_000) {
            onAllNodes(hasText("Nothing matches “zzz”")).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag("clear-search").performClick()
        waitRows(1)
        onNodeWithTag("recovery-settings").performClick()
        waitUntil(timeoutMillis = 5_000) { f.session.nav.stack.value.last() == Route.Settings }
    }

    /** Decision 9: the pointer goes once backups go on (here by Start backups), while Settings' note stays. */
    @Test
    fun thePointerGoesOnceBackupsGoOn() = withSession(before = ::damaged) { f ->
        waitFor("recovery-note")
        runBlocking { f.session.settingsScreen.startBackups() }
        waitGone("recovery-note")
        assertTrue(f.session.settingsScreen.state.value.notice != null, "the note itself stays until hidden")
    }

    /** A kept file beside a database whose backups go on (one left from stage 1): no pointer. */
    @Test
    fun aKeptFileWithBackupsGoingOnShowsNoPointer() = withSession { f ->
        File(f.dir, "$DATABASE_NAME$UNOPENABLE_SUFFIX-1").writeText("x")
        runBlocking { f.app.inventory.addItem("Pins") }
        waitRows(1)
        assertTrue(onAllNodes(hasTestTag("recovery-note")).fetchSemanticsNodes().isEmpty())
    }

    // ---- Fix round 1 ----

    @Test
    fun keysGoToTheFocusedControl() = withSession(::sewingSet) { f ->
        waitRows(6)
        keys { pressKey(Key.DirectionDown) }
        waitFor("item-name")
        val openId = session.search.pane.value.openId
        keys { pressKey(Key.Spacebar) }
        waitUntil(timeoutMillis = 5_000) { selected().size == 1 }
        val first = selected().single()

        // Space on a focused check box ticks that box; the open row stays as it was.
        onNodeWithTag("row-1-select").requestFocus()
        onNodeWithTag("row-1-select").performKeyInput { pressKey(Key.Spacebar) }
        waitUntil(timeoutMillis = 5_000) { selected().size == 2 }
        assertTrue(first in selected())

        // Enter on a focused "Select all" selects all; it opens no item page.
        onNodeWithTag("select-all").requestFocus()
        onNodeWithTag("select-all").performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = 5_000) { selected().size == 6 }
        assertEquals(listOf<Route>(Route.Search), f.session.nav.stack.value)
        assertEquals(openId, session.search.pane.value.openId)
    }

    @Test
    fun shiftClickSelectsARange() = withSession(::sewingSet) {
        waitRows(6)
        modifiedClick("row-1", Key.CtrlLeft)
        waitUntil(timeoutMillis = 5_000) { selected().size == 1 }
        modifiedClick("row-4", Key.ShiftLeft)
        // Rows 1 to 4, from the last one clicked.
        waitUntil(timeoutMillis = 5_000) { selected().size == 4 }
        onNodeWithTag("row-0").assertIsNotSelected()
        onNodeWithTag("row-5").assertIsNotSelected()
        // A plain click while selecting shows the row beside the results and changes nothing else.
        onNodeWithTag("row-0").performClick()
        waitFor("item-name")
        assertEquals(4, selected().size)
    }

    /** Narrows to the four sewing things, selects the first two and removes "sewing" from them. */
    private fun ComposeUiTest.removeSewingFromTwo() {
        waitRows(6)
        onNodeWithTag("search-field").performTextInput("sewing")
        waitRows(4)
        modifiedClick("row-0", Key.CtrlLeft)
        modifiedClick("row-1", Key.CtrlLeft)
        waitUntil(timeoutMillis = 5_000) { selected().size == 2 }
        onNodeWithTag("tag-remove").performClick()
        waitFor("remove-0")
        onNodeWithTag("remove-0").performClick()
        waitFor("undo-text")
    }

    @Test
    fun undoBarAfterARemovalAndItsUndo() = withSession(::sewingSet) {
        val picked = run { removeSewingFromTwo(); selected().toList() }
        onNodeWithTag("undo-text").assertTextEquals("Removed “sewing” from 2 items")
        onNodeWithTag("undo").performClick()
        waitGone("undo-text")
        waitUntil(timeoutMillis = 5_000) {
            runBlocking { session.app.inventory.tagsOfItems(picked).values.all { tags -> tags.any { it.name == "sewing" } } }
        }
    }

    /** search.md S7: a tag put on several items leaves the same bar, counting those that did not have it; Ctrl+Z undoes it. */
    @Test
    fun undoBarAfterAddingATagAndItsUndo() = withSession(::sewingSet) { f ->
        fun carriers() = runBlocking {
            val tag = f.app.inventory.tags().single { it.name == "sewing" }.id
            f.app.inventory.itemsWith(tag).map { it.name }.toSet()
        }
        fun ComposeUiTest.addSewingToAll() {
            onNodeWithTag("tag-add").performClick()
            waitFor("pop-field")
            onNodeWithTag("pop-field").performTextInput("sewing")
            onNodeWithTag("pop-field").performKeyInput { pressKey(Key.Enter) }
            waitGone("pop-field")
            waitFor("undo-text")
            onNodeWithTag("undo-text").assertTextEquals("Added “sewing” to 2 items")
            assertEquals(6, carriers().size)
        }
        val before = carriers()
        waitRows(6)
        keys {
            keyDown(Key.CtrlLeft)
            pressKey(Key.A)
            keyUp(Key.CtrlLeft)
        }
        waitUntil(timeoutMillis = 5_000) { selected().size == 6 }

        addSewingToAll()
        onNodeWithTag("undo").performClick()
        waitGone("undo-text")
        waitUntil(timeoutMillis = 5_000) { carriers() == before }

        addSewingToAll()
        keys {
            keyDown(Key.CtrlLeft)
            pressKey(Key.Z)
            keyUp(Key.CtrlLeft)
        }
        waitGone("undo-text")
        waitUntil(timeoutMillis = 5_000) { carriers() == before }
    }

    @Test
    fun undoBarKeepsItsNameAcrossNavigationAndEndsOnTime() = withSession(::sewingSet, undoMillis = 3_000) { f ->
        removeSewingFromTwo()
        // Away and back within the time: the same bar, with the tag's name.
        onNodeWithTag("nav-tags").performClick()
        waitFor("tags-screen")
        onNodeWithTag("tags-screen").performKeyInput { pressKey(Key.Escape) }
        waitFor("undo-text")
        onNodeWithTag("undo-text").assertTextEquals("Removed “sewing” from 2 items")
        // Away past the time: gone when Search shows again.
        onNodeWithTag("nav-tags").performClick()
        waitFor("tags-screen")
        Thread.sleep(3_500)
        f.session.nav.back()
        waitFor("search-field")
        waitRows(2)
        assertTrue(onAllNodes(hasTestTag("undo-text")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun undoBarEndsOnTheNextAction() = withSession(::sewingSet) {
        removeSewingFromTwo()
        waitRows(2)
        onNodeWithTag("row-0-select").performClick()
        waitGone("undo-text")
    }

    @Test
    fun tagPanelTakesTheFocusAndGivesItBack() = withSession(::sewingSet) {
        waitRows(6)
        modifiedClick("row-0", Key.CtrlLeft)
        waitFor("tag-add")
        onNodeWithTag("tag-add").performClick()
        waitFor("pop-field")
        // The panel's field has the focus: typed keys land in it.
        waitUntil(timeoutMillis = 5_000) {
            focused("pop-field")
        }
        onNodeWithTag("pop-field").assertIsFocused()
        keys { pressKey(Key.Escape) }
        waitGone("pop-field")
        // The keys come back to the screen: Ctrl+A selects every result.
        keys {
            keyDown(Key.CtrlLeft)
            pressKey(Key.A)
            keyUp(Key.CtrlLeft)
        }
        waitUntil(timeoutMillis = 5_000) { selected().size == 6 }
    }

    @Test
    fun typeAheadByKeyboard() = withSession(::sewingSet) {
        waitRows(6)
        onNodeWithTag("search-field").performTextInput("sew")
        waitFor("suggest-tag-0")
        // Esc closes the type-ahead and keeps the text.
        onNodeWithTag("search-field").performKeyInput { pressKey(Key.Escape) }
        waitGone("suggest-panel")
        onNodeWithTag("search-field").assertTextContains("sew")
        // More text brings it back; Down from the field moves into the matching tags; Enter picks.
        onNodeWithTag("search-field").performTextInput("i")
        waitFor("suggest-tag-0")
        onNodeWithTag("search-field").performKeyInput { pressKey(Key.DirectionDown) }
        waitUntil(timeoutMillis = 5_000) {
            focused("suggest-tag-0")
        }
        onNodeWithTag("suggest-tag-0").performKeyInput { pressKey(Key.Enter) }
        waitFor("filter-tag")
    }

    @Test
    fun tooltipShowsOnKeyboardFocus() = withSession(::sewingSet) {
        waitRows(6)
        modifiedClick("row-0", Key.CtrlLeft)
        waitFor("select-all")
        onNodeWithTag("select-all").requestFocus()
        // One tip, and only that one.
        waitUntil(timeoutMillis = 5_000) {
            onAllNodes(hasText("Ctrl+A"), useUnmergedTree = true).fetchSemanticsNodes().size == 1
        }
        assertTrue(onAllNodes(hasText("Ctrl+F"), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun noTooltipOnTheFieldWhileTyping() = withSession(::sewingSet) {
        waitRows(6)
        onNodeWithTag("search-field").requestFocus()
        onNodeWithTag("search-field").performTextInput("sew")
        waitFor("suggest-tag-0")
        waitForIdle()
        // The field's key is in its hover tip only; a focus tip would cover the type-ahead's heading.
        assertTrue(onAllNodes(hasText("Ctrl+F"), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun aRowActivatedByKeyboardOpens() = withSession(::sewingSet) {
        waitRows(6)
        modifiedClick("row-0", Key.CtrlLeft)
        waitUntil(timeoutMillis = 5_000) { selected().size == 1 }
        // Enter on a focused row opens it beside the results; the last mouse press's Ctrl is not reused.
        onNodeWithTag("row-2").requestFocus()
        onNodeWithTag("row-2").performKeyInput { pressKey(Key.Enter) }
        val name = session.search.state.value.results[2].name
        waitUntil(timeoutMillis = 5_000) {
            onAllNodes(hasTestTag("item-name") and hasText(name)).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, selected().size)
    }

    @Test
    fun theRemovePanelFocusesItsFirstRow() = withSession(::sewingSet) {
        waitRows(6)
        onNodeWithTag("search-field").performTextInput("sewing")
        waitRows(4)
        modifiedClick("row-0", Key.CtrlLeft)
        waitFor("tag-remove")
        onNodeWithTag("tag-remove").performClick()
        waitFor("remove-0")
        waitUntil(timeoutMillis = 5_000) {
            focused("remove-0")
        }
    }

    @Test
    fun pickerClosesWhenTheSelectionEmpties() = withSession(::sewingSet) {
        waitRows(6)
        modifiedClick("row-0", Key.CtrlLeft)
        waitFor("tag-add")
        onNodeWithTag("tag-add").performClick()
        waitFor("pop-field")
        session.search.selection.clear()
        waitGone("pop-field")
        // The keys come back to the screen: Ctrl+A selects every result, and the old panel does not come back.
        keys {
            keyDown(Key.CtrlLeft)
            pressKey(Key.A)
            keyUp(Key.CtrlLeft)
        }
        waitUntil(timeoutMillis = 5_000) { selected().size == 6 }
        waitFor("sel-count")
        assertTrue(onAllNodes(hasTestTag("pop-field")).fetchSemanticsNodes().isEmpty())
    }

    /**
     * A name a tag has already offers no new tag, at once: before the matches catch up with the typing (150 ms), and
     * after, when the tag is listed. Case and outer spaces do not make another name.
     */
    @Test
    fun aTakenNameOffersNoNewTag() = withSession(::sewingSet) { f ->
        waitRows(6)
        // Hammer, which has no tag.
        modifiedClick("row-1", Key.CtrlLeft)
        waitFor("tag-add")
        onNodeWithTag("tag-add").performClick()
        waitFor("pop-field")
        onNodeWithTag("pop-field").performTextInput(" Sewing ")
        assertTrue(onAllNodes(hasTestTag("pick-new")).fetchSemanticsNodes().isEmpty(), "no new tag before the matches")
        waitFor("pick-0")
        onNodeWithTag("pick-0").assertTextContains("sewing", substring = true)
        assertTrue(onAllNodes(hasTestTag("pick-new")).fetchSemanticsNodes().isEmpty(), "no new tag with the match listed")
        onNodeWithTag("pick-0").performClick()
        waitGone("pop-field")
        val hammer = runBlocking { f.app.inventory.items() }.first { it.name == "Hammer" }.id
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.tagsOf(hammer) }.map { it.name } == listOf("sewing") }
        assertEquals(1, runBlocking { f.app.inventory.tags() }.size)
    }

    /** A tag write that fails: the panel closes, and the failure bar says so where the undo bar sits. */
    @Test
    fun aFailedTagWriteShowsTheFailureBar() = withSession(::sewingSet) { f ->
        waitRows(6)
        modifiedClick("row-0", Key.CtrlLeft)
        waitFor("tag-add")
        onNodeWithTag("tag-add").performClick()
        waitFor("pop-field")
        onNodeWithTag("pop-field").performTextInput("red skirt")
        waitFor("pick-new")
        f.failing.failing = true
        onNodeWithTag("pick-new").performClick()
        waitGone("pop-field")
        waitFor("search-failed-text")
        onNodeWithTag("search-failed-text").assertTextEquals("Couldn’t save this change. Try again.")
        onNodeWithTag("search-failed-icon").assertExists()
        assertTrue(onAllNodes(hasTestTag("undo")).fetchSemanticsNodes().isEmpty())
        f.failing.failing = false
        assertTrue(runBlocking { f.app.inventory.tags() }.none { it.name == "red skirt" })
        // The next write takes the bar away.
        onNodeWithTag("tag-add").performClick()
        waitFor("pop-field")
        onNodeWithTag("pop-field").performTextInput("sew")
        waitFor("pick-0")
        onNodeWithTag("pick-0").performClick()
        waitGone("search-failed-text")
    }

    /**
     * The bar after a failed tag write does not hide an Item page closed unsaved: Search's foot shows the unsaved
     * page, with Open, as soon as there is one.
     */
    @Test
    fun anUnsavedPageShowsOverAFailedTagWrite() = withSession(::sewingSet) { f ->
        waitRows(6)
        modifiedClick("row-1", Key.CtrlLeft)
        waitFor("tag-add")
        onNodeWithTag("tag-add").performClick()
        waitFor("pop-field")
        onNodeWithTag("pop-field").performTextInput("red skirt")
        waitFor("pick-new")
        f.failing.failing = true
        onNodeWithTag("pick-new").performClick()
        waitFor("search-failed-text")
        f.failing.failing = false
        // Pins: its page in the pane, a note typed, then closed twice while saves fail.
        onNodeWithTag("row-2").performClick()
        waitFor("item-notes")
        onNodeWithTag("item-notes").requestFocus()
        onNodeWithTag("item-notes").performTextReplacement("In the blue tin")
        f.failing.failing = true
        onNodeWithTag("item-close").performClick()
        waitFor("save-failed-text")
        val pins = runBlocking { f.app.inventory.items() }.first { it.name == "Pins" }.id
        waitUntil(timeoutMillis = 5_000) { f.session.search.pane.value.openId == pins && !f.session.itemPageClosing(pins) }
        onNodeWithTag("item-close").performClick()
        waitFor("unsaved-open")
        assertTrue(onAllNodes(hasTestTag("search-failed-text")).fetchSemanticsNodes().isEmpty())
        f.failing.failing = false
    }

    /**
     * A sub-tag in the add picker shows its path, as Search's rows write it: "sewing › buttons". A name is its own
     * under its parent, and the picker makes a top-level tag, so "Add “buttons” as a new tag" is offered beside it.
     */
    @Test
    fun thePickerShowsASubTagsPathAndOffersATopLevelTag() = withSession({ app ->
        sewingSet(app)
        val sewing = app.inventory.tags().first { it.name == "sewing" }.id
        app.inventory.addTag("buttons", parentId = sewing)
    }) { f ->
        waitRows(6)
        modifiedClick("row-1", Key.CtrlLeft)
        waitFor("tag-add")
        onNodeWithTag("tag-add").performClick()
        waitFor("pop-field")
        onNodeWithTag("pop-field").performTextInput("buttons")
        // Wait for the typing to narrow the list: the open picker listed every tag first, so pick-0 exists before the
        // match does (the full list before typing is SelectionModelTest.anOpenPickerListsEveryTagBeforeTyping's).
        waitUntil(timeoutMillis = 5_000) {
            runCatching { onNodeWithTag("pick-0").assertTextContains("sewing › buttons", substring = true) }.isSuccess
        }
        waitFor("pick-new")
        onNodeWithTag("pick-new").assertTextContains("Add “buttons” as a new tag", substring = true)
        onNodeWithTag("pick-new").performClick()
        waitGone("pop-field")
        waitUntil(timeoutMillis = 5_000) {
            runBlocking { f.app.inventory.tags() }.count { it.name == "buttons" && it.parentId == null } == 1
        }
        assertEquals(3, runBlocking { f.app.inventory.tags() }.size)
    }

    /** The Remove picker's rows show a sub-tag's path too. */
    @Test
    fun theRemovePickerShowsPaths() = withSession({ app ->
        sewingSet(app)
        val sewing = app.inventory.tags().first { it.name == "sewing" }.id
        val buttons = app.inventory.addTag("buttons", parentId = sewing)
        app.inventory.tag(listOf(app.inventory.items().first { it.name == "Hammer" }.id), buttons)
    }) {
        waitRows(6)
        modifiedClick("row-1", Key.CtrlLeft)
        waitFor("tag-remove")
        onNodeWithTag("tag-remove").performClick()
        waitFor("remove-0")
        waitUntil(timeoutMillis = 5_000) {
            runCatching { onNodeWithTag("remove-0").assertTextContains("sewing › buttons", substring = true) }.isSuccess
        }
    }

    /**
     * Two sub-tags named "red" under different parents: the type-ahead shows each one's path, and the filter chip of
     * the one picked shows its path too.
     */
    @Test
    fun theTypeAheadAndTheFilterChipShowPaths() = withSession({ app ->
        sewingSet(app)
        val fabric = app.inventory.addTag("fabric")
        val paint = app.inventory.addTag("paint")
        app.inventory.addTag("red", parentId = fabric)
        app.inventory.addTag("red", parentId = paint)
    }) {
        waitRows(6)
        onNodeWithTag("search-field").performTextInput("red")
        waitFor("suggest-tag-1")
        val shown = (0..1).map { i -> onNodeWithTag("suggest-tag-$i").fetchSemanticsNode().config }
            .map { c -> c.getOrElse(SemanticsProperties.Text) { emptyList() }.joinToString(" ") }
        assertTrue(shown.any { "fabric › red" in it } && shown.any { "paint › red" in it }, "$shown")
        val paintAt = shown.indexOfFirst { "paint › red" in it }
        onNodeWithTag("suggest-tag-$paintAt").performClick()
        waitFor("filter-tag")
        onNodeWithTag("filter-tag").assert(hasContentDescription("Remove filter paint › red"))
    }

    @Test
    fun settingsOpensAndGoesBack() = withSession {
        // Settings is built (docs/design/settings.md): its back arrow reads "Back to Search".
        waitFor("nav-settings")
        onNodeWithTag("nav-settings").performClick()
        waitFor("settings-back")
        onNodeWithTag("settings-back").assert(hasContentDescription("Back to Search"))
        onNodeWithTag("settings-back").performClick()
        waitFor("search-field")
    }

    /**
     * search.md S2, S5: selecting closes the open item's pane; Move… opens the picker in its place; Move here moves the
     * selection, shows each row's place in the Place column and leaves the undo bar.
     */
    @Test
    fun moveSeveralItemsFromThePane() = withSession({ app ->
        sewingSet(app)
        app.inventory.addPlace("Sewing box")
    }) { f ->
        waitRows(6)
        onNodeWithTag("row-2").performClick()
        waitFor("item-name")
        modifiedClick("row-0", Key.CtrlLeft)
        modifiedClick("row-1", Key.CtrlLeft)
        waitUntil(timeoutMillis = 5_000) { selected().size == 2 }
        waitGone("item-name")
        onNodeWithTag("search-move").performClick()
        waitFor("move-title")
        onNodeWithTag("move-title").assertTextEquals("Move 2 items to…")
        waitFor("move-0")
        onNodeWithTag("move-0").performClick()
        onNodeWithTag("move-confirm").performClick()
        waitFor("undo-text")
        onNodeWithTag("undo-text").assertTextContains("Moved 2 items to Sewing box", substring = true)
        val box = runBlocking { f.app.inventory.places() }.single().id
        val ids = f.session.search.state.value.results.take(2).map { it.id }
        ids.forEach { id -> assertEquals(box, runBlocking { f.app.inventory.getItem(id) }?.placeId) }
        waitUntil(timeoutMillis = 5_000) {
            onAllNodes(hasTestTag("result-0-place") and hasText("Sewing box"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(onAllNodes(hasText("Place"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    }

    /** The photo question after a bulk move waits for its answer (S3), so a failed write shows over it, then it is back. */
    @Test
    fun aFailedWriteShowsOverThePhotoQuestion() = withSession(
        seed = { app ->
            sewingSet(app)
            app.photos.add(null, app.inventory.addPlace("Shelf"), bytesSource(ByteArray(3000) { (it * 7).toByte() }))
        },
        undoMillis = 1_500,
    ) { f ->
        waitRows(6)
        val inv = f.app.inventory
        val (pins, other) = runBlocking { inv.items() }.map { it.id }
        val selection = f.session.search.selection
        runBlocking {
            selection.toggle(pins)
            selection.moveTo(inv.places().single { it.name == "Shelf" }.id)
        }
        selection.toggle(other) // the next action ends Undo, and the question shows
        waitFor("outdated-text")

        f.failing.failing = true
        selection.write { addNewTag("red") }
        waitFor("search-failed-text")
        f.failing.failing = false
        waitGone("search-failed-text")
        waitFor("outdated-text")

        // S3: ✕ closes it without an answer.
        onNodeWithTag("outdated-close").performClick()
        waitGone("outdated-text")
        assertTrue(runBlocking { inv.places() }.none { it.photoOutdated })
    }

    /** search.md S2: in the pane too, Move here stays at the foot, under the places that scroll. */
    @Test
    fun bulkMoveHereStaysInViewWithManyPlaces() = withSession(seed = { app ->
        sewingSet(app)
        for (n in 1..40) app.inventory.addPlace("Place %02d".format(n))
    }) {
        waitRows(6)
        modifiedClick("row-0", Key.CtrlLeft)
        waitFor("search-move")
        onNodeWithTag("search-move").performClick()
        waitFor("move-0")
        onNodeWithTag("move-confirm").assertIsDisplayed()
        onNodeWithTag("move-39").performScrollTo().performClick()
        onNodeWithTag("move-confirm").assertIsDisplayed().performClick()
        waitFor("undo-text")
        onNodeWithTag("undo-text").assertTextContains("Place 40", substring = true)
    }

    /** Ctrl+Z takes back what the undo bar shows, as on the Item, Tags and Quick add bars: a bulk move, then a removal. */
    @Test
    fun ctrlZUndoesTheSelectionsBar() = withSession(seed = { app ->
        sewingSet(app)
        app.inventory.addPlace("Sewing box")
    }) { f ->
        fun placed() = runBlocking { f.app.inventory.items() }.count { it.placeId != null }
        fun ComposeUiTest.ctrlZ() = keys {
            keyDown(Key.CtrlLeft)
            pressKey(Key.Z)
            keyUp(Key.CtrlLeft)
        }
        waitRows(6)
        modifiedClick("row-0", Key.CtrlLeft)
        modifiedClick("row-1", Key.CtrlLeft)
        waitFor("search-move")
        onNodeWithTag("search-move").performClick()
        waitFor("move-0")
        onNodeWithTag("move-0").performClick()
        onNodeWithTag("move-confirm").performClick()
        waitFor("undo-text")
        assertEquals(2, placed())
        ctrlZ()
        waitGone("undo-text")
        waitUntil(timeoutMillis = 5_000) { placed() == 0 }

        // Esc clears a selection with the same bar.
        modifiedClick("row-0", Key.CtrlLeft)
        waitUntil(timeoutMillis = 5_000) { f.session.search.selection.state.value.selected.size == 1 }
        keys { pressKey(Key.Escape) }
        waitFor("undo-text")
        ctrlZ()
        waitUntil(timeoutMillis = 5_000) { f.session.search.selection.state.value.selected.size == 1 }
    }

    /** In Italian the question after a move to one place with a photo speaks of "la foto", and so does its answer. */
    @Test
    fun thePhotoQuestionAboutOnePlaceAgrees() = withSession(
        seed = { app ->
            app.inventory.addItem("Forbici")
            app.photos.add(null, app.inventory.addPlace("Scaffale"), bytesSource(ByteArray(3000) { (it * 7).toByte() }))
        },
        undoMillis = 200,
    ) { f ->
        f.session.settings.update { it.copy(language = "it") }
        waitFor("row-0")
        val item = f.app.inventory.items().single().id
        f.session.search.selection.toggle(item)
        f.session.search.selection.moveTo(f.app.inventory.places().single().id)
        waitFor("outdated-keep")
        onNodeWithTag("outdated-text").assertTextEquals("La foto di Scaffale è ancora giusta?")
        onNodeWithTag("outdated-keep").assertTextEquals("È ancora giusta")
        onNodeWithTag("outdated-raise").assertTextEquals("Da aggiornare")
    }

    /** Another search starts at its first result, not at the one the last search showed; an open item's row still shows. */
    @Test
    fun anotherSearchStartsAtItsTop() {
        var late = ""
        withSession(seed = { app ->
            val ids = (10..69).map { app.inventory.addItem("Box $it") }
            late = app.inventory.addTag("late")
            app.inventory.tag(listOf(ids[50]), late)
        }) { f ->
            val search = f.session.search
            fun results(n: Int, row: String = "row-0") {
                waitUntil(timeoutMillis = 5_000) { search.state.value.results.size == n }
                waitForIdle()
                onNodeWithTag(row).assertIsDisplayed()
            }
            results(60)
            search.addTagFilter(late)
            results(1)
            search.removeTagFilter(late)
            results(60)
            search.setText("Box 60")
            results(1)
            search.setText("")
            results(60)
            search.addTagFilter(late)
            results(1)
            onNodeWithTag("row-0").performClick()
            waitFor("item-name")
            search.removeTagFilter(late)
            results(60, "row-50")
        }
    }

    /** Back to Search with an item open: the results are where they were left, not scrolled to the open item's row. */
    @Test
    fun backKeepsTheListWhereItWasWithAnItemOpen() = withSession(
        seed = { app -> for (n in 1..80) app.inventory.addItem("Item %02d".format(n)) },
    ) { f ->
        waitFor("row-0")
        onNodeWithTag("row-0").performClick()
        waitFor("item-name")
        onNode(hasScrollToIndexAction()).performScrollToIndex(60)
        waitFor("row-60")
        f.session.nav.open(Route.Settings)
        waitFor("settings-screen")
        f.session.nav.back()
        waitFor("search-screen")
        waitFor("row-60")
        waitForIdle()
        onNodeWithTag("row-60").assertIsDisplayed()

        // An item opened from elsewhere still comes into view.
        f.session.search.showInPane(f.session.search.state.value.results[2].id)
        waitFor("row-2")
    }

    /** search.md S2: the picker has the last places used on this device, and makes a place of the name typed. */
    @Test
    fun recentAndNewPlacesInTheBulkMove() = withSession(seed = { app ->
        sewingSet(app)
        val inv = app.inventory
        inv.addPlace("Cellar")
        inv.placeItem(inv.addItem("Lamp"), inv.addPlace("Sewing box"))
    }) { f ->
        waitRows(7)
        modifiedClick("row-0", Key.CtrlLeft)
        waitFor("search-move")
        onNodeWithTag("search-move").performClick()
        waitFor("move-earlier-0")
        onNodeWithTag("move-earlier-heading").assertTextEquals("Recent places")
        onNodeWithTag("move-earlier-0").assertTextContains("Sewing box")
        onNodeWithTag("move-all-heading").assertExists()
        onNodeWithTag("move-field").performTextInput("Attic")
        waitFor("move-new")
        onNodeWithTag("move-new").assertTextContains("New place “Attic”").performScrollTo().performClick()
        waitGone("move-new")
        waitFor("move-0")
        onNodeWithTag("move-confirm").assertIsEnabled().performClick()
        waitFor("undo-text")
        onNodeWithTag("undo-text").assertTextContains("Attic", substring = true)
        val attic = runBlocking { f.app.inventory.places() }.single { it.name == "Attic" }
        assertEquals(1, runBlocking { f.app.inventory.items() }.count { it.placeId == attic.id })
    }

    /** place.md decision 7: with no place at all the picker says so. */
    @Test
    fun theBulkMoveSaysThereIsNoPlace() = withSession(seed = ::sewingSet) {
        waitRows(6)
        modifiedClick("row-0", Key.CtrlLeft)
        waitFor("search-move")
        onNodeWithTag("search-move").performClick()
        waitFor("move-none")
        onNodeWithTag("move-none").assertTextEquals("No places yet")
        onNodeWithTag("move-all-heading").assertDoesNotExist()
    }
}
