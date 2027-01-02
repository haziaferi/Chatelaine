package com.hazia.chatelaine.ui.place

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.MutableState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.Presets
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.bytesInput
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
import com.hazia.chatelaine.ui.FailingApp
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.testApp
import com.hazia.chatelaine.ui.testDir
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

/** The Place page in Places' pane on Windows (docs/design/place.md decisions 13 and 14), over a real database. */
@OptIn(ExperimentalTestApi::class)
class PlaceWindowsTest {

    /** [opened] the web addresses sent to the browser. */
    private class Fixture(val app: LocalAppData, val session: AppSession, val opened: MutableList<String>, val failing: FailingApp, val height: MutableState<Dp>)

    /** Home (a site) › Bathroom › Cabinet; Plasters in the Cabinet, Towel in the Bathroom; Bathroom is opened. */
    private fun withBathroom(check: suspend ComposeUiTest.(Fixture) -> Unit) {
        val dir = testDir()
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            runBlocking {
                val inv = app.inventory
                val home = inv.addPlace("Home", isSite = true)
                val bathroom = inv.addPlace("Bathroom", home)
                val cabinet = inv.addPlace("Cabinet", bathroom)
                inv.addItem("Plasters", cabinet)
                inv.addItem("Towel", bathroom)
            }
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val failing = FailingApp(app)
            val session = AppSession(failing, settings, scope, deviceTag = "en-GB")
            runComposeUiTest {
                val opened = mutableListOf<String>()
                val browser = object : UriHandler {
                    override fun openUri(uri: String) { opened += uri }
                }
                val height = mutableStateOf(768.dp)
                setContent {
                    CompositionLocalProvider(LocalUriHandler provides browser) { Box(Modifier.height(height.value)) { ChatelaineApp(session) } }
                }
                waitFor("nav-places")
                onNodeWithTag("nav-places").performClick()
                waitFor("place-row-home")
                onNodeWithTag("place-row-home").performClick()
                waitFor("place-child-bathroom")
                onNodeWithTag("place-child-bathroom").performClick()
                waitText("place-path-0", "Home")
                check(Fixture(app, session, opened, failing, height))
            }
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            app.close()
            dir.deleteRecursively()
        }
    }

    private fun ComposeUiTest.exists(tag: String) = onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.waitFor(tag: String) = waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun ComposeUiTest.waitGone(tag: String) = waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun ComposeUiTest.waitText(tag: String, text: String) = waitUntil(timeoutMillis = 5_000) {
        exists(tag) && runCatching { onNodeWithTag(tag).assertTextEquals(text) }.isSuccess
    }

    /** The move picker's row for [name]. */
    private fun ComposeUiTest.moveRow(name: String): String {
        var i = 0
        while (exists("move-$i")) {
            if (runCatching { onNodeWithTag("move-$i").assertTextContains(name, substring = true) }.isSuccess) return "move-$i"
            i++
        }
        error("no move row for $name")
    }

    private fun ComposeUiTest.press(key: Key) = onNodeWithTag("places-screen").performKeyInput { pressKey(key) }

    /** Decision 2: the sections in order, what the place holds, and no Mark items on Windows (Add photo comes with its sources, Task 17). */
    @Test
    fun thePaneShowsThePlace() = withBathroom {
        onNodeWithTag("place-title").assertTextEquals("Place")
        onNodeWithTag("place-name").assertTextContains("Bathroom", substring = true)
        onNodeWithTag("place-child-cabinet").assertTextContains("1 item", substring = true)
        onNodeWithTag("place-item-0").assertTextContains("Towel", substring = true)
        onNodeWithTag("place-delete").assertTextContains("Delete…", substring = true)
        onNodeWithTag("tags-label").assertTextEquals("Tags")
        onNodeWithTag("notes-label").assertTextEquals("Notes")
        assertTrue(!exists("place-photo"))
        assertTrue(!exists("place-photo-mark"))

        // A part of the path opens that place in the pane.
        onNodeWithTag("place-path-0").performClick()
        waitText("place-path", "A site")
    }

    /** item.md W3: an item opened by a click here too has the cursor in Name. */
    @Test
    fun anItemOpenedFromAPlaceHasTheCursorInItsName() = withBathroom {
        onNodeWithTag("place-item-0").performClick()
        waitText("item-name", "Towel")
        waitForIdle()
        onNodeWithTag("item-name").assertIsFocused()
    }

    /**
     * search.md decision 11: with items selected in Search, the open item's pane stays closed after a visit to another
     * screen, and an item opened from there shows at once.
     */
    @Test
    fun anItemOpenedFromAPlaceShowsWhileSelecting() = withBathroom { f ->
        fun toSearch() { runOnIdle { f.session.nav.back() }; waitFor("row-1") }
        toSearch()
        onNodeWithTag("row-0").performClick()
        waitFor("item-name")
        f.session.search.selection.selectAll(f.app.inventory.items().map { it.id })
        waitGone("item-name")
        onNodeWithTag("nav-places").performClick()
        waitFor("place-item-0")
        toSearch()
        waitForIdle()
        assertTrue(!exists("item-name"))
        onNodeWithTag("nav-places").performClick()
        waitFor("place-item-0")
        onNodeWithTag("place-item-0").performClick()
        waitText("item-name", "Towel")
        waitForIdle()
        onNodeWithTag("item-name").assertIsFocused()
        assertEquals(2, f.session.search.selection.state.value.selected.size)
    }

    /** Emptied right after a rename, before the place is read again, the name said to be kept is the one put back. */
    @Test
    fun aNameEmptiedAfterARenameKeepsTheNewOne() = withBathroom { f ->
        f.failing.changesHeld = true
        onNodeWithTag("place-name").performTextReplacement("Washroom")
        onNodeWithTag("place-name").performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.places() }.any { it.name == "Washroom" } }
        onNodeWithTag("place-name").performTextReplacement("")
        onNodeWithTag("place-name").performKeyInput { pressKey(Key.Enter) }
        waitFor("name-error")
        onNodeWithTag("place-name").assertTextEquals("Washroom")
        onNodeWithTag("name-error-text").assertTextEquals("A place needs a name. “Washroom” is kept.")
    }

    /** Decision 7: Move place… greys the place's own subtree; Move here waits for a pick; the path follows. */
    @Test
    fun aMoveRefusesItsOwnSubtree() = withBathroom {
        onNodeWithTag("place-move").performClick()
        waitFor("move-field")
        onNodeWithTag("place-panel").assertExists()
        onNodeWithTag("move-confirm").assertIsNotEnabled()
        onNodeWithTag(moveRow("Bathroom")).assertIsNotEnabled()
        onNodeWithTag(moveRow("Cabinet")).assertIsNotEnabled()
        // Its parent now: shown, not offered.
        onNodeWithTag(moveRow("Home")).assertTextContains("now", substring = true).assertIsNotEnabled()
        onNodeWithTag("move-top").performClick()
        onNodeWithTag("move-confirm").assertIsEnabled()
        onNodeWithTag("move-confirm").performClick()
        waitGone("place-panel")
        waitText("place-path", "Top level")
    }

    /** Decisions 8, 9 and 14: Delete asks; Delete place waits for the typed word; the items move up; the pane closes. */
    @Test
    fun theDeleteWaitsForTheWord() = withBathroom { f ->
        press(Key.Delete)
        waitFor("delete-dialog")
        onNodeWithTag("delete-title").assertTextEquals("Delete “Bathroom”?")
        onNodeWithTag("delete-body").assertTextContains("move up to Home", substring = true)
        onNodeWithTag("delete-type").assertIsFocused()
        onNodeWithTag("delete-confirm").assertIsNotEnabled()
        onNodeWithTag("delete-type").performKeyInput { pressKey(Key.Enter) }
        assertTrue(exists("delete-dialog"))

        // Esc keeps.
        press(Key.Escape)
        waitGone("delete-dialog")
        assertTrue(exists("place-pane"))

        onNodeWithTag("place-delete").performClick()
        waitFor("delete-type")
        onNodeWithTag("delete-type").performTextInput("delete")
        onNodeWithTag("delete-confirm").assertIsEnabled()
        onNodeWithTag("delete-confirm").performClick()
        waitGone("delete-dialog")
        waitGone("place-pane")
        assertNull(f.session.places.state.value.openId)
        assertTrue(!exists("place-deleted"))
        val inv = f.app.inventory
        val cabinet = runBlocking { inv.sites().single().let { inv.childrenOfPlace(it.id) } }.single()
        assertEquals("Cabinet", cabinet.name)
        assertEquals(listOf<Route>(Route.Search, Route.Places), f.session.nav.stack.value)
    }

    /**
     * Decision 9: an empty place gets the plain question, Keep it focused, so Enter keeps. Something put in it meanwhile,
     * Delete place brings the question back asking for the word.
     */
    @Test
    fun anEmptyPlaceIsDeletedWithoutTheWord() = withBathroom { f ->
        val inv = f.app.inventory
        val box = runBlocking { inv.addPlace("Box", inv.sites().single().id) }
        f.session.places.open(box)
        waitUntil(timeoutMillis = 5_000) { runCatching { onNodeWithTag("place-name").assertTextContains("Box") }.isSuccess }
        onNodeWithTag("place-delete").performClick()
        waitFor("delete-dialog")
        onNodeWithTag("delete-title").assertTextEquals("Delete “Box”?")
        onNodeWithTag("delete-body").assertTextEquals("This can’t be undone.")
        assertFalse(exists("delete-type"))
        assertFalse(exists("delete-type-label"))
        onNodeWithTag("delete-confirm").assertIsEnabled()
        onNodeWithTag("delete-keep").assertIsFocused().performKeyInput { pressKey(Key.Enter) }
        waitGone("delete-dialog")
        assertTrue(runBlocking { inv.getPlace(box) } != null)

        onNodeWithTag("place-delete").performClick()
        waitFor("delete-dialog")
        val lid = runBlocking { inv.addItem("Lid", box) }
        onNodeWithTag("delete-confirm").performClick()
        waitFor("delete-type")
        onNodeWithTag("delete-type").assertIsFocused()
        onNodeWithTag("delete-body").assertTextContains("Its 1 item", substring = true)
        onNodeWithTag("delete-confirm").assertIsNotEnabled()
        press(Key.Escape)
        waitGone("delete-dialog")

        runBlocking { inv.trashItem(lid) }
        onNodeWithTag("place-delete").performClick()
        waitFor("delete-dialog")
        onNodeWithTag("delete-body").assertTextEquals("This can’t be undone.")
        onNodeWithTag("delete-confirm").performClick()
        waitGone("place-pane")
        assertNull(runBlocking { inv.getPlace(box) })
    }

    /**
     * Decision 6: Place here adds places inside this one, Item here items; each panel's Add waits for a name, and stays
     * open for the next one, the cursor in the empty field and Add where it was.
     */
    @Test
    fun placeHereAndItemHere() = withBathroom {
        onNodeWithTag("place-child-add").performScrollTo().performClick()
        waitFor("new-here-field")
        onNodeWithTag("new-here-add").assertIsNotEnabled()
        onNodeWithTag("new-here-field").performTextInput("Shelf")
        val add = onNodeWithTag("new-here-add").getUnclippedBoundsInRoot()
        onNodeWithTag("new-here-add").performClick()
        waitText("added-text", "Added “Shelf”")
        waitFor("place-child-shelf")
        onNodeWithTag("new-here-field").assertIsFocused().assertTextContains("")
        onNodeWithTag("new-here-add").assertIsNotEnabled()
        assertEquals(add, onNodeWithTag("new-here-add").getUnclippedBoundsInRoot())
        // A double press on Add does not reach Undo.
        assertTrue(onNodeWithTag("added-undo").getUnclippedBoundsInRoot().bottom <= add.top)
        onNodeWithTag("new-here-field").performTextInput("Hook")
        onNodeWithTag("new-here-field").performKeyInput { pressKey(Key.Enter) }
        waitText("added-text", "Added “Hook”")
        onNodeWithTag("added-undo").performClick()
        waitGone("added-text")
        waitGone("place-child-hook")
        onNodeWithTag("new-here-field").assertIsFocused()
        onNodeWithTag("new-here-field").performKeyInput { pressKey(Key.Escape) }
        waitGone("place-panel")

        onNodeWithTag("place-item-add").performScrollTo().performClick()
        waitFor("new-here-field")
        onNodeWithTag("new-here-field").performTextInput("Soap")
        onNodeWithTag("new-here-field").performKeyInput { pressKey(Key.Enter) }
        waitText("added-text", "Added “Soap”")
        onNodeWithTag("new-here-field").performTextInput("Sope")
        onNodeWithTag("new-here-field").performKeyInput { pressKey(Key.Enter) }
        waitText("added-text", "Added “Sope”")
        // As in Quick add, Ctrl+Z in the empty field takes the last one back; with a name typed it is the field's own.
        fun undoKey() = onNodeWithTag("new-here-field").performKeyInput { keyDown(Key.CtrlLeft); pressKey(Key.Z); keyUp(Key.CtrlLeft) }
        onNodeWithTag("new-here-field").performTextInput("x")
        undoKey()
        waitForIdle()
        assertTrue(exists("added-text"))
        onNodeWithTag("new-here-field").performTextClearance()
        undoKey()
        waitGone("added-text")
        waitUntil(timeoutMillis = 5_000) {
            exists("place-item-1") && runCatching { onNodeWithTag("place-item-1").assertTextContains("Soap", substring = true) }.isSuccess ||
                exists("place-item-0") && runCatching { onNodeWithTag("place-item-0").assertTextContains("Soap", substring = true) }.isSuccess
        }
    }

    /** The panel just fits under its button until "Added …" makes it taller: it stays there, under the pointer on Add. */
    @Test
    fun thePanelStaysOnItsSideOfTheButton() = withBathroom {
        val item = onNodeWithTag("place-item-add")
        item.performScrollTo().performClick()
        waitFor("place-panel")
        val high = with(onNodeWithTag("place-panel").getUnclippedBoundsInRoot()) { bottom - top }
        press(Key.Escape)
        waitGone("place-panel")
        val foot = onNodeWithTag("places-screen").getUnclippedBoundsInRoot().bottom - spaceToken("gutter")
        val wanted = foot - high - spaceToken("xs") - 20.dp
        val by = with(density) { (item.getUnclippedBoundsInRoot().bottom - wanted).toPx() }
        onNode(hasScrollAction() and hasAnyDescendant(hasTestTag("place-item-add")) and hasAnyAncestor(hasTestTag("place-pane")))
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, by) }
        waitForIdle()
        val button = item.getUnclippedBoundsInRoot()
        assertEquals(wanted.value, button.bottom.value, 1f)
        item.performClick()
        waitFor("new-here-field")
        val opened = onNodeWithTag("place-panel").getUnclippedBoundsInRoot()
        assertTrue(opened.top >= button.bottom)
        val add = onNodeWithTag("new-here-add").getUnclippedBoundsInRoot()
        onNodeWithTag("new-here-field").performTextInput("Soap")
        onNodeWithTag("new-here-add").performClick()
        waitText("added-text", "Added “Soap”")
        val now = onNodeWithTag("place-panel").getUnclippedBoundsInRoot()
        assertTrue(now.top <= add.top && now.bottom >= add.bottom, "Add was at $add, the panel is at $now")
        assertTrue(now.bottom <= foot + 1.dp)
        assertTrue(now.top > button.top)
    }

    /** Names added push the button out of view; the window made lower then keeps the panel over the pane. */
    @Test
    fun aLowerWindowKeepsThePanelOverThePane() = withBathroom { f ->
        onNodeWithTag("place-item-add").performScrollTo().performClick()
        waitFor("new-here-field")
        for (n in 1..12) {
            onNodeWithTag("new-here-field").performTextInput("Soap $n")
            onNodeWithTag("new-here-field").performKeyInput { pressKey(Key.Enter) }
            waitText("added-text", "Added “Soap $n”")
        }
        waitFor("place-item-12")
        onNodeWithTag("place-item-add").assertIsNotDisplayed()
        f.height.value = 700.dp
        waitForIdle()
        val panel = onNodeWithTag("place-panel").getUnclippedBoundsInRoot()
        val pane = onNodeWithTag("place-pane").getUnclippedBoundsInRoot()
        assertTrue(panel.right > pane.left && panel.bottom <= 700.dp && panel.top > pane.top, "the panel is at $panel, the pane at $pane")
        assertTrue(panel.bottom >= 600.dp, "the button is below the window, the panel at $panel")
    }

    /** Decision 6: an Undo that failed says so in the panel, with Undo to try again. */
    @Test
    fun anUndoThatFailedCanBeTriedAgain() = withBathroom { f ->
        onNodeWithTag("place-item-add").performScrollTo().performClick()
        waitFor("new-here-field")
        onNodeWithTag("new-here-field").performTextInput("Soap")
        onNodeWithTag("new-here-field").performKeyInput { pressKey(Key.Enter) }
        waitText("added-text", "Added “Soap”")
        f.failing.failing = true
        onNodeWithTag("added-undo").performClick()
        waitFor("sheet-failed-text")
        f.failing.failing = false
        onNodeWithTag("added-undo").performClick()
        waitGone("sheet-failed-text")
        waitGone("added-undo")
        assertTrue(runBlocking { f.app.inventory.items() }.none { it.name == "Soap" })
    }

    /** Decision 6: a name not saved is said in the panel and is back in its field; the page's foot says nothing twice. */
    @Test
    fun aNameNotSavedIsSaidInThePanel() = withBathroom { f ->
        onNodeWithTag("place-item-add").performScrollTo().performClick()
        waitFor("new-here-field")
        f.failing.failing = true
        onNodeWithTag("new-here-field").performTextInput("Soap")
        onNodeWithTag("new-here-field").performKeyInput { pressKey(Key.Enter) }
        waitText("sheet-failed-text", "Couldn’t save “Soap”. Press Enter to try again.")
        f.failing.failing = false
        assertTrue(!exists("place-failed-text"))
        onNodeWithTag("new-here-field").assertTextContains("Soap").performKeyInput { pressKey(Key.Enter) }
        waitText("added-text", "Added “Soap”")
        assertTrue(!exists("sheet-failed-text"))
        assertEquals(1, runBlocking { f.app.inventory.items() }.count { it.name == "Soap" })
    }

    /** Decision 14, as the Item pane's W2: Esc first puts back the name being edited, then a second Esc closes the pane. */
    @Test
    fun escPutsBackTheNameBeforeClosing() = withBathroom { f ->
        onNodeWithTag("place-name").performClick()
        onNodeWithTag("place-name").performTextInput(" upstairs")
        onNodeWithTag("place-name").performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = 5_000) {
            runCatching { onNodeWithTag("place-name").assertTextContains("Bathroom", substring = false) }.isSuccess
        }
        assertTrue(exists("place-pane"))
        assertTrue(runBlocking { f.app.inventory.places().any { it.name == "Bathroom" } })
        press(Key.Escape)
        waitGone("place-pane")
        assertFalse(runBlocking { f.app.inventory.places().any { it.name.contains("upstairs") } })
    }

    /** Settings and back, Bathroom still open in the pane: a new visit. */
    private fun ComposeUiTest.leaveAndReturn(f: Fixture) {
        f.session.nav.open(Route.Settings)
        waitGone("places-screen")
        f.session.nav.back()
        waitFor("place-photo")
    }

    /** Decisions 4 and 10, R31: the photo shows; an item added asks about it once; ✕ closes it; It's outdated is stored. */
    @Test
    fun thePhotoQuestionAfterAChange() = withBathroom { f ->
        val inv = f.app.inventory
        val bathroom = runBlocking { inv.places().single { it.name == "Bathroom" }.id }
        runBlocking { f.app.photos.add(null, bathroom, ByteSource { bytesInput(ByteArray(3000) { (it * 7).toByte() }) }) }
        waitFor("place-photo")
        leaveAndReturn(f) // a photo added in the visit is not asked about
        assertTrue(!exists("outdated"))
        val page = f.session.placePage(bathroom)
        runBlocking { page.addItemHere("Towel") }
        waitFor("outdated")
        onNodeWithTag("outdated-text").assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        onNodeWithTag("outdated-close").assertContentDescriptionEquals("Close").performClick()
        waitGone("outdated")
        assertFalse(runBlocking { inv.getPlace(bathroom)!!.photoOutdated })

        // The next visit asks again.
        leaveAndReturn(f)
        runBlocking { f.session.placePage(bathroom).addItemHere("Soap") }
        waitFor("outdated")
        onNodeWithTag("outdated-text").assertTextContains("Bathroom", substring = true)
        onNodeWithTag("outdated-keep").assertExists()
        onNodeWithTag("outdated-raise").performClick()
        waitGone("outdated")
        waitUntil(timeoutMillis = 5_000) { runBlocking { inv.getPlace(bathroom)?.photoOutdated == true } }
    }

    /** R44: a checkbox is ticked and a choice picked on a place, as on an item. */
    @Test
    fun aCheckboxAndAChoiceAreFilledIn() = withBathroom { f ->
        val bathroom = runBlocking { f.app.inventory.places() }.first { it.name == "Bathroom" }.id
        val fields = f.app.fields
        val (damp, floor) = runBlocking {
            val damp = fields.define("Damp", FieldType.CHECKBOX)
            val floor = fields.define("Floor", FieldType.CHOICE, options = listOf("Tiles", "Wood"))
            listOf(damp, floor).forEach { fields.attachToPlace(it, bathroom) }
            damp to floor
        }
        waitFor("field-1-option-1")
        onNodeWithTag("field-0").performScrollTo().performClick()
        waitUntil(timeoutMillis = 5_000) { runBlocking { fields.get(bathroom, damp) } == FieldInput.Check(true) }
        val (tiles, wood) = runBlocking { fields.options(floor) }.map { it.id }
        onNodeWithTag("field-1-option-0").performScrollTo().performClick()
        waitUntil(timeoutMillis = 5_000) { runBlocking { fields.get(bathroom, floor) } == FieldInput.Choice(listOf(tiles)) }
        onNodeWithTag("field-1-option-1").performScrollTo().performClick()
        waitUntil(timeoutMillis = 5_000) { runBlocking { fields.get(bathroom, floor) } == FieldInput.Choice(listOf(wood)) }
    }

    /** Decision 14: after the photo view closes by Esc, Esc still closes the pane. */
    @Test
    fun escAfterThePhotoViewClosesThePane() = withBathroom { f ->
        val bathroom = runBlocking { f.app.inventory.places() }.first { it.name == "Bathroom" }.id
        runBlocking { f.app.photos.add(null, bathroom, ByteSource { bytesInput(ByteArray(3000) { (it * 7).toByte() }) }) }
        waitFor("place-photo")
        runOnIdle { f.session.placePage(bathroom).openPhoto() }
        waitFor("photo-dialog")
        onNodeWithTag("photo-dialog").performKeyInput { pressKey(Key.Escape) }
        waitGone("photo-dialog")
        waitForIdle()
        onNode(isFocused()).performKeyInput { pressKey(Key.Escape) }
        waitGone("place-pane")
    }

    /** Decision 7's page: Move here stays at the panel's foot, under the places that scroll, however many there are. */
    @Test
    fun moveHereStaysInViewWithManyPlaces() = withBathroom { f ->
        runBlocking { for (n in 1..40) f.app.inventory.addPlace("Place %02d".format(n)) }
        onNodeWithTag("place-move").performClick()
        waitFor("move-42")
        onNodeWithTag("move-confirm").assertIsDisplayed().assertIsNotEnabled()
        onNodeWithTag("move-42").performScrollTo().performClick()
        onNodeWithTag("move-confirm").assertIsDisplayed().performClick()
        waitText("place-path-0", "Place 40")
    }

    /** A tag taken off the place offers Undo at the pane's foot, and Ctrl+Z does it, as on the Item pane. */
    @Test
    fun aTagTakenOffIsUndoneWithCtrlZ() = withBathroom { f ->
        val bathroom = runBlocking { f.app.inventory.places() }.single { it.name == "Bathroom" }.id
        runBlocking { f.app.inventory.tagPlace(bathroom, f.app.inventory.addTag("damp")) }
        waitFor("tag-0-remove")
        onNodeWithTag("tag-0-remove").performScrollTo().performClick()
        waitText("undo-text", "Removed “damp”")
        waitGone("tag-0-remove")
        onNodeWithTag("places-screen").performKeyInput {
            keyDown(Key.CtrlLeft)
            pressKey(Key.Z)
            keyUp(Key.CtrlLeft)
        }
        waitFor("tag-0-remove")
        waitGone("undo-text")
        assertEquals(listOf("damp"), runBlocking { f.app.inventory.tagsOfPlace(bathroom) }.map { it.name })
    }

    /** Add tag finds a tag whatever its accents, as Search does. */
    @Test
    fun addTagIgnoresAccents() = withBathroom { f ->
        runBlocking { f.app.inventory.addTag("caffè") }
        onNodeWithTag("tag-add").performScrollTo().performClick()
        waitFor("pop-field")
        onNodeWithTag("pop-field").performTextInput("caffe")
        waitFor("pick-0")
        onNodeWithTag("pick-0").assertTextContains("caffè", substring = true)
    }

    /** R44: a saved web address has Open beside it, which opens the browser; one being typed, or no web page, has none. */
    @Test
    fun aWebLinkOpensInTheBrowser() = withBathroom { f ->
        val bathroom = runBlocking { f.app.inventory.places() }.first { it.name == "Bathroom" }.id
        val manual = runBlocking {
            f.app.fields.define("Manual", FieldType.WEB_LINK).also {
                f.app.fields.attachToPlace(it, bathroom)
                f.app.fields.set(bathroom, it, FieldInput.Web("example.org/manual"))
            }
        }
        waitFor("field-0-open")
        onNodeWithTag("field-0-open").performScrollTo().assertContentDescriptionEquals("Open Manual")
        onNodeWithTag("field-0-open").performClick()
        waitForIdle()
        assertEquals(listOf("https://example.org/manual"), f.opened)

        onNodeWithTag("field-0").performTextInput("x")
        waitGone("field-0-open")
        runBlocking { f.app.fields.set(bathroom, manual, FieldInput.Web("file:///C:/notes.txt")) }
        onNodeWithTag("field-0").performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("file:///C:/notes.txt")).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(!exists("field-0-open"))
        assertEquals(1, f.opened.size)
    }

    /** Fields decision 4 and item.md P10: "New field…" made for the place comes back to it, the cursor in the field. */
    @Test
    fun aFieldMadeForThePlaceHasTheCursor() = withBathroom {
        onNodeWithTag("field-add").performScrollTo().performClick()
        waitFor("field-new-more")
        onNodeWithTag("field-new-more").performScrollTo().performClick()
        waitText("field-on-item", "On Bathroom")
        onNodeWithTag("field-name").performTextInput("Size")
        onNodeWithTag("field-type-0").performScrollTo().performClick()
        onNodeWithTag("field-add-confirm").performScrollTo().performClick()
        waitText("field-0-label", "Size")
        waitUntil(timeoutMillis = 5_000) { runCatching { onNodeWithTag("field-0").assertIsFocused().assertIsDisplayed() }.isSuccess }
    }

    /** Search's decision 10, on a place: Enter in Add tag makes the tag once, however often it comes, and puts it on. */
    @Test
    fun enterInAddTagPutsItOn() = withBathroom { f ->
        val bathroom = runBlocking { f.app.inventory.places() }.single { it.name == "Bathroom" }.id
        onNodeWithTag("tag-add").performScrollTo().performClick()
        waitFor("pop-field")
        onNodeWithTag("pop-field").performTextInput("damp")
        onNodeWithTag("pop-field").performKeyInput { pressKey(Key.Enter); pressKey(Key.Enter) }
        waitFor("tag-0")
        waitForIdle()
        assertTrue(!exists("sheet-failed-text"))
        assertEquals(listOf("damp"), runBlocking { f.app.inventory.tagsOfPlace(bathroom) }.map { it.name })
        // The panel stays for the next one, its field empty and with the cursor.
        onNodeWithTag("pop-field").assertIsFocused().assertTextContains("")

        // On the place already: nothing to put on.
        onNodeWithTag("pop-field").performTextInput("Damp")
        onNodeWithTag("pop-field").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertTrue(exists("pop-field"))
        assertEquals(listOf("damp"), runBlocking { f.app.inventory.tags() }.map { it.name })
    }

    /** R45: Add field on a place offers the ready-made fields too, and an empty date says how one is typed. */
    @Test
    fun aReadyMadeFieldGoesOnAPlace() = withBathroom { f ->
        onNodeWithTag("field-add").performScrollTo().performClick()
        waitFor("field-add-ready")
        onNode(hasText("Purchase date")).performScrollTo().performClick()
        waitFor("field-0")
        // The cursor is in it, as on an item's page (item.md P10).
        waitUntil(timeoutMillis = 5_000) { runCatching { onNodeWithTag("field-0").assertIsFocused().assertIsDisplayed() }.isSuccess }
        onNodeWithTag("field-0").assertTextContains("dd/mm/yyyy", substring = true)
        val made = runBlocking { f.app.fields.allDefs() }.single { it.presetModule == Presets.READY }
        assertEquals("purchase_date", made.presetKey)
    }

    /** Decision 7: "Top level" picked is lit and read as the rows are; a row that is no target says nothing of picking. */
    @Test
    fun topLevelPickedIsSelected() = withBathroom {
        onNodeWithTag("place-move").performClick()
        waitFor("move-top")
        onNodeWithTag("move-top").assertIsNotSelected().performClick()
        waitForIdle()
        onNodeWithTag("move-top").assertIsSelected()
        onNodeWithTag("move-top-check", useUnmergedTree = true).assertExists()
    }

    /** With two tags, the other tag's row moves up under the ✕ just clicked, which keeps the focus: Ctrl+Z works all the same. */
    @Test
    fun ctrlZWorksWithAButtonFocused() = withBathroom { f ->
        val inv = f.app.inventory
        val bathroom = runBlocking { inv.places() }.single { it.name == "Bathroom" }.id
        runBlocking { for (tag in listOf("damp", "tiles")) inv.tagPlace(bathroom, inv.addTag(tag)) }
        waitFor("tag-1-remove")
        onNodeWithTag("tag-0-remove").performScrollTo().performClick()
        waitText("undo-text", "Removed “damp”")
        waitGone("tag-1-remove")
        onNodeWithTag("places-screen").performKeyInput {
            keyDown(Key.CtrlLeft)
            pressKey(Key.Z)
            keyUp(Key.CtrlLeft)
        }
        waitFor("tag-1-remove")
        assertEquals(setOf("damp", "tiles"), runBlocking { inv.tagsOfPlace(bathroom) }.map { it.name }.toSet())
    }

    /** Decision 3: a top-level place's and a site's page has the box "A separate site"; ticked or not, what is inside stays. */
    @Test
    fun aSiteIsMadeATopLevelPlaceAndBack() = withBathroom { f ->
        assertTrue(!exists("place-site"), "a place inside another has no box")
        onNodeWithTag("place-path-0").performClick()
        waitText("place-path", "A site")
        onNodeWithTag("place-site").assertTextContains("A separate site (another house, a garden, an allotment)").assertIsOn().performClick()
        waitText("place-path", "Top level")
        onNodeWithTag("place-site").assertIsOff()
        waitFor("place-move")
        waitFor("place-child-bathroom")
        waitFor("places-heading")
        assertTrue(runBlocking { f.app.inventory.sites() }.isEmpty())

        onNodeWithTag("place-site").performClick()
        waitText("place-path", "A site")
        onNodeWithTag("place-site").assertIsOn()
        waitGone("place-move")
        waitFor("place-child-bathroom")
        waitFor("sites-heading")
    }

    /** Decision 7: the last row makes a top-level place of the name typed and picks it. */
    @Test
    fun aNewPlaceFromThePickerIsPicked() = withBathroom { f ->
        onNodeWithTag("place-move").performClick()
        waitFor("move-field")
        waitFor("move-0")
        assertTrue(!exists("move-new"), "nothing typed, no row")
        onNodeWithTag("move-field").performTextInput(" attic ")
        waitText("move-new", "New place “attic”")
        onNodeWithTag("move-new").performClick()
        waitGone("move-new")
        waitFor("move-0")
        onNodeWithTag("move-0").assertTextContains("attic").assertIsSelected()
        onNodeWithTag("move-confirm").assertIsEnabled().performClick()
        waitText("place-path-0", "attic")
        assertEquals(1, runBlocking { f.app.inventory.topLevelPlaces() }.count { it.name == "attic" })
    }

    /** The row goes as its place is made: the second press of a double one, on the row now there, picks nothing. */
    @Test
    fun aDoublePressOnANewPlacePicksNoOther() = withBathroom { f ->
        val inv = f.app.inventory
        runBlocking { inv.addPlace("Attic stairs") }
        fun row(name: String) = (0..1).map { onNodeWithTag("move-$it") }.single { runCatching { it.assertTextEquals(name) }.isSuccess }
        onNodeWithTag("place-move").performClick()
        waitFor("move-field")
        onNodeWithTag("move-field").performTextInput("attic")
        waitFor("move-new")
        waitGone("move-1")
        mainClock.autoAdvance = false
        onNodeWithTag("move-new").performClick()
        val until = System.currentTimeMillis() + 5_000
        // Saved first, in real time: only then a frame or two of the clock the double press is measured by.
        while (runBlocking { inv.places() }.none { it.name == "attic" }) {
            check(System.currentTimeMillis() < until) { "attic is not made" }
            Thread.sleep(20)
        }
        while (!exists("move-1")) {
            check(System.currentTimeMillis() < until) { "attic is not listed" }
            Thread.sleep(50)
            mainClock.advanceTimeByFrame()
        }
        row("Attic stairs").performClick()
        mainClock.autoAdvance = true
        waitForIdle()
        row("attic").assertIsSelected()
        // Later, a press is a press like any other.
        mainClock.advanceTimeBy(1_000)
        row("Attic stairs").performClick().assertIsSelected()
    }

    /** A new place not saved is said in the panel, which keeps the name and its row, to be tried again. */
    @Test
    fun aNewPlaceNotSavedIsSaidInThePicker() = withBathroom { f ->
        onNodeWithTag("place-move").performClick()
        waitFor("move-0")
        onNodeWithTag("move-field").performTextInput("Attic")
        waitFor("move-new")
        f.failing.failing = true
        onNodeWithTag("move-new").performClick()
        waitFor("sheet-failed-text")
        f.failing.failing = false
        assertTrue(!exists("place-failed-text"))
        onNodeWithTag("move-confirm").assertIsNotEnabled()
        onNodeWithTag("move-new").performClick()
        waitGone("sheet-failed-text")
        waitFor("move-0")
        onNodeWithTag("move-confirm").assertIsEnabled()
    }
}
