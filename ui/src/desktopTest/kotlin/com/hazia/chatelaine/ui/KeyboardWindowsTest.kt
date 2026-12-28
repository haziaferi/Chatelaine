package com.hazia.chatelaine.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.geometry.Size
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.ui.item.ItemSheet
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.photo.PhotoFakeFiles
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking

/** Where the keyboard is on Windows, as things open and close (R154): nothing it opens leaves it nowhere. */
@OptIn(ExperimentalTestApi::class)
class KeyboardWindowsTest {

    private fun <T> withApp(seed: suspend (LocalAppData) -> T, check: SkikoComposeUiTest.(AppSession, T) -> Unit) {
        val dir = testDir()
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val made = runBlocking { seed(app) }
            val session = AppSession(
                app, FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json")), scope, deviceTag = "en-GB", files = PhotoFakeFiles(),
            )
            runSkikoComposeUiTest(size = Size(1280f, 800f)) {
                setContent { ChatelaineApp(session, dark = false) }
                waitFor("nav-places")
                check(session, made)
            }
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            app.close()
            dir.deleteRecursively()
        }
    }

    private fun ComposeUiTest.exists(tag: String) = onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.waitFor(tag: String, there: Boolean = true) {
        waitUntil("$tag (there: $there)", timeoutMillis = 5_000) { exists(tag) == there }
        waitForIdle()
    }

    private fun ComposeUiTest.press(key: Key) {
        onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    /** The test tag of what has the focus. */
    private fun ComposeUiTest.focused(): String? =
        onAllNodes(isFocused(), useUnmergedTree = true).fetchSemanticsNodes().lastOrNull()?.config?.getOrNull(SemanticsProperties.TestTag)

    /** Tab until [tag] has the focus. */
    private fun ComposeUiTest.tabTo(tag: String) {
        repeat(80) {
            if (focused() == tag) return
            press(Key.Tab)
        }
        throw AssertionError("Tab does not reach $tag; at ${focused()}")
    }

    private suspend fun places(app: LocalAppData): List<String> =
        (1..30).map { app.inventory.addPlace("Shelf %02d".format(it)) }

    /** A panel opened with the keyboard gives it back to its button; one opened with a click, to the screen. */
    @Test
    fun aPanelGivesTheKeysBack() = withApp(::places) { session, _ ->
        runOnIdle { session.nav.open(Route.Places) }
        waitFor("place-new")
        tabTo("place-new")
        press(Key.Enter)
        waitFor("new-place-add")
        press(Key.Escape)
        waitFor("new-place-add", there = false)
        assertEquals("place-new", focused())

        onNodeWithTag("place-new").performClick()
        waitFor("new-place-add")
        press(Key.Escape)
        waitFor("new-place-add", there = false)
        assertEquals("places-screen", focused())
    }

    /** The arrows show the next place in the pane, and its row stays in view. */
    @Test
    fun theOpenRowComesIntoView() = withApp(::places) { session, places ->
        runOnIdle { session.nav.open(Route.Places) }
        waitFor("place-row-shelf-01")
        repeat(places.size) { press(Key.DirectionDown) }
        assertEquals(places.last(), session.places.state.value.openId)
        onNodeWithTag("place-row-shelf-30").assertIsDisplayed()
        repeat(places.size) { press(Key.DirectionUp) }
        waitForIdle()
        onNodeWithTag("place-row-shelf-01").assertIsDisplayed()
    }

    /** The question of a place's delete, opened with the keyboard, gives it back to Delete. */
    @Test
    fun aQuestionGivesTheKeysBack() = withApp(::places) { session, places ->
        runOnIdle {
            session.nav.open(Route.Places)
            session.places.open(places.first())
        }
        waitFor("place-delete")
        tabTo("place-delete")
        press(Key.Enter)
        waitFor("delete-confirm")
        press(Key.Escape)
        waitFor("delete-confirm", there = false)
        assertEquals("place-delete", focused())
    }

    /** On a result reached with Tab, Space selects it and the arrows move on from it. */
    @Test
    fun aResultReachedWithTabTakesTheKeys() = withApp({ app ->
        listOf("Buttons", "Needles", "Pins", "Thread").map { app.inventory.addItem(it) }
    }) { session, items ->
        waitFor("row-3")
        tabTo("row-1")
        press(Key.Spacebar)
        waitUntil { session.search.selection.state.value.selected == setOf(items[1]) }
        press(Key.Spacebar)
        waitUntil { session.search.selection.state.value.selected.isEmpty() }
        tabTo("row-1")
        press(Key.DirectionDown)
        waitUntil { session.search.pane.value.openId == items[2] }
    }

    /** New field: choosing its type puts the keyboard on Change, and Change on the first type; never nowhere. */
    @Test
    fun theNewFieldFormKeepsTheKeys() = withApp({ }) { session, _ ->
        runOnIdle { session.nav.open(Route.Fields) }
        waitFor("field-new")
        tabTo("field-new")
        press(Key.Enter)
        waitFor("field-type-0")
        tabTo("field-type-0")
        press(Key.Enter)
        waitFor("field-type-0", there = false)
        assertEquals("field-type-change", focused())
        press(Key.Enter)
        waitFor("field-type-0")
        assertEquals("field-type-0", focused())
    }

    /** The panel of a new kind, under a button low in a long list of tags, is whole inside the window. */
    @Test
    fun aPanelUnderALowButtonIsInTheWindow() = withApp({ app -> (1..30).forEach { app.inventory.addTag("Tag %02d".format(it)) } }) { session, _ ->
        runOnIdle { session.nav.open(Route.Tags) }
        waitFor("tag-row-0")
        tabTo("kind-new")
        press(Key.Enter)
        waitFor("tags-panel")
        val panel = onNodeWithTag("tags-panel").fetchSemanticsNode().boundsInRoot
        assertTrue(panel.top >= 0f && panel.bottom <= 800f && panel.height > 100f, "the panel is at $panel")
        press(Key.Escape)
        waitFor("tags-panel", there = false)
        assertEquals("kind-new", focused())
    }

    /** Take out turns into Put back under the keyboard, which stays on it. */
    @Test
    fun takeOutKeepsTheKeys() = withApp({ app ->
        app.inventory.addItem("Drill", app.inventory.addPlace("Shed"))
    }) { session, drill ->
        runOnIdle { session.nav.open(Route.Item(drill)) }
        waitFor("item-takeout")
        tabTo("item-takeout")
        press(Key.Enter)
        waitFor("item-putback")
        assertEquals("item-putback", focused())
        press(Key.Enter)
        waitFor("item-takeout")
        assertEquals("item-takeout", focused())
    }

    /** A panel opened from the button once it reads Put back gives the keys back to it. */
    @Test
    fun aPanelGivesTheKeysBackToAButtonThatChanged() = withApp({ app ->
        app.inventory.addItem("Drill", app.inventory.addPlace("Shed"))
    }) { session, drill ->
        runOnIdle { session.nav.open(Route.Item(drill)) }
        waitFor("item-takeout")
        tabTo("item-takeout")
        press(Key.Enter)
        waitFor("item-putback")
        runOnIdle { session.itemPage(drill).openSheet(ItemSheet.AddTag) }
        waitFor("item-panel")
        press(Key.Escape)
        waitFor("item-panel", there = false)
        assertEquals("item-putback", focused())
    }

    /** A result that moves down while it has the focus: Space still selects it, and in the field a space is a space. */
    @Test
    fun aResultThatMovesKeepsItsKeys() = withApp({ app ->
        listOf("Buttons", "Needles", "Pins").map { app.inventory.addItem(it) }
    }) { session, items ->
        waitFor("row-2")
        tabTo("row-1")
        runBlocking { session.app.inventory.addItem("Awl") }
        waitFor("row-3")
        assertEquals("row-2", focused())
        press(Key.Spacebar)
        waitUntil { session.search.selection.state.value.selected.isNotEmpty() }
        assertEquals(setOf(items[1]), session.search.selection.state.value.selected)
        press(Key.Spacebar)
        waitUntil { session.search.selection.state.value.selected.isEmpty() }
        onAllNodes(isRoot()).onFirst().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.F) } }
        waitForIdle()
        assertEquals("search-field", focused())
        press(Key.Spacebar)
        assertEquals(emptySet(), session.search.selection.state.value.selected)
    }

    private fun ComposeUiTest.withCtrl(key: Key) {
        onAllNodes(isRoot()).onFirst().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(key) } }
        waitForIdle()
    }

    /** The open item comes back as a selection ends, without the cursor: Ctrl+Z is still the selection's. */
    @Test
    fun theItemComesBackWithoutTheCursor() = withApp({ app ->
        app.inventory.addPlace("Shed")
        listOf("Buttons", "Needles", "Pins").map { app.inventory.addItem(it) }
    }) { session, items ->
        waitFor("row-2")
        onNodeWithTag("row-0").performClick()
        waitFor("item-name")
        assertEquals("item-name", focused())
        runOnIdle { session.search.selection.selectAll(items.drop(1)) }
        waitFor("search-move")
        waitFor("item-name", there = false)
        onNodeWithTag("search-move").performClick()
        waitFor("move-field")
        onNodeWithTag("move-0").performClick()
        onNodeWithTag("move-confirm").performClick()
        waitFor("undo-text")
        waitFor("item-name")
        assertNotEquals("item-name", focused())
        withCtrl(Key.Z)
        waitUntil { runBlocking { session.app.inventory.items().all { it.placeId == null } } }
    }

    /** One opened while selecting has had the cursor by the time a panel covers it, and does not take it back. */
    @Test
    fun anItemOpenedWhileSelectingTakesTheCursorOnce() = withApp({ app ->
        app.inventory.addPlace("Shed")
        listOf("Buttons", "Needles", "Pins").map { app.inventory.addItem(it) }
    }) { session, items ->
        waitFor("row-2")
        runOnIdle { session.search.selection.selectAll(items.drop(1)) }
        waitFor("search-move")
        onNodeWithTag("row-0").performClick()
        waitFor("item-name")
        assertEquals("item-name", focused())
        onNodeWithTag("search-move").performClick()
        waitFor("move-field")
        onNodeWithTag("move-close").performClick()
        waitFor("item-name")
        assertNotEquals("item-name", focused())
    }

    /** The same for Quick add in the pane: its own last add stays. */
    @Test
    fun quickAddComesBackWithoutTheCursor() = withApp({ app ->
        app.inventory.addPlace("Shed")
        listOf("Buttons", "Needles").map { app.inventory.addItem(it) }
    }) { session, items ->
        waitFor("row-1")
        withCtrl(Key.N)
        waitFor("quick-field")
        assertEquals("quick-field", focused())
        runOnIdle { session.search.selection.selectAll(items) }
        waitFor("search-move")
        onNodeWithTag("search-move").performClick()
        waitFor("move-field")
        onNodeWithTag("move-close").performClick()
        waitFor("quick-field")
        assertNotEquals("quick-field", focused())
        withCtrl(Key.N)
        assertEquals("quick-field", focused())
    }

    /** Ctrl+F and Ctrl+N wait while a panel of the open item has the keys. */
    @Test
    fun searchsKeysWaitForAnOpenPanel() = withApp({ app -> app.inventory.addItem("Drill") }) { session, drill ->
        runOnIdle { session.nav.open(Route.Item(drill)) }
        waitFor("item-tag-add")
        tabTo("item-tag-add")
        press(Key.Enter)
        waitFor("item-panel")
        val at = focused()
        for (key in listOf(Key.F, Key.N)) {
            withCtrl(key)
            assertEquals(at, focused())
            assertTrue(exists("item-panel") && !exists("quick-field"))
        }
    }

    /** Fewer, down to the least: the keys go on to More, not to the panel's ✕, where one more Enter would close it. */
    @Test
    fun splitKeepsTheKeysAtItsLeast() = withApp({ app -> app.inventory.addItem("Drill") }) { session, drill ->
        runOnIdle { session.nav.open(Route.Item(drill)) }
        waitFor("item-split")
        tabTo("item-split")
        press(Key.Enter)
        waitFor("split-more")
        tabTo("split-more")
        press(Key.Enter)
        tabTo("split-less")
        press(Key.Enter)
        assertEquals("split-more", focused())
    }

    /** The trash's question gives the keys back to its button. */
    @Test
    fun theTrashGivesTheKeysBack() = withApp({ app -> listOf("Drill", "Saw").forEach { app.inventory.trashItem(app.inventory.addItem(it)) } }) { session, _ ->
        runOnIdle { session.nav.open(Route.Trash) }
        waitFor("trash-row-1")
        tabTo("trash-empty")
        press(Key.Enter)
        waitFor("empty-trash-dialog")
        press(Key.Escape)
        waitFor("empty-trash-dialog", there = false)
        assertEquals("trash-empty", focused())
    }
}
