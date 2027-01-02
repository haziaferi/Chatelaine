package com.hazia.chatelaine.ui.place

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.io.bytesSource
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.photo.PhotoFakeFiles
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
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Marking items on a place's photo on Windows (docs/design/camera.md decisions 6, 7, 10; R41; R29's settled-area
 * path): Mark items in the pane's command row, the marking screen in the window's main area, the mouse drawing frames.
 */
@OptIn(ExperimentalTestApi::class)
class RegionsWindowsTest {

    private class Fixture(val app: LocalAppData, val session: AppSession, val files: PhotoFakeFiles) {
        val place: String get() = runBlocking { app.inventory.places() }.single { it.name == "Cabinet under the sink" }.id
        val photo: String get() = runBlocking { app.photos.of(place) }.single().id
        fun item(name: String) = runBlocking { app.inventory.items() }.single { it.name == name }.id
    }

    private fun withSession(seed: suspend (LocalAppData) -> Unit, check: suspend ComposeUiTest.(Fixture) -> Unit) {
        val dir = testDir()
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            runBlocking { seed(app) }
            val files = PhotoFakeFiles()
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val session = AppSession(app, settings, scope, deviceTag = "en-GB", files = files)
            runComposeUiTest {
                setContent { ChatelaineApp(session) }
                check(Fixture(app, session, files))
            }
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            app.close()
            dir.deleteRecursively()
        }
    }

    /** "Cabinet under the sink" with a photo, Bleach and Rubber gloves in it; [marked] puts a mark on Bleach. */
    private fun cabinet(marked: Boolean = false, outdated: Boolean = false): suspend (LocalAppData) -> Unit = { app ->
        val inv = app.inventory
        val place = inv.addPlace("Cabinet under the sink")
        val bleach = inv.addItem("Bleach", place)
        inv.addItem("Rubber gloves", place)
        val photo = app.photos.add(null, place, bytesSource(ByteArray(3000) { (it * 7).toByte() }))
        if (marked) inv.addRegion(photo, 0.3, 0.3, 0.4, 0.4, bleach)
        if (outdated) inv.setPhotoOutdated(place, true)
    }

    private fun ComposeUiTest.exists(tag: String) = onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.waitFor(tag: String) = waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun ComposeUiTest.waitGone(tag: String) = waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun ComposeUiTest.waitText(tag: String, text: String) = waitUntil(timeoutMillis = 5_000) {
        exists(tag) && runCatching { onNodeWithTag(tag).assertTextEquals(text) }.isSuccess
    }
    private fun ComposeUiTest.press(key: Key) = onNodeWithTag("regions-screen").performKeyInput { pressKey(key) }

    private fun ComposeUiTest.openCabinet() {
        waitFor("nav-places")
        onNodeWithTag("nav-places").performClick()
        waitFor("place-row-cabinet-under-the-sink")
        onNodeWithTag("place-row-cabinet-under-the-sink").performClick()
        waitFor("place-photo")
    }

    private fun ComposeUiTest.openMarking() {
        openCabinet()
        onNodeWithTag("place-photo-mark").assertTextContains("Mark items", substring = true).performClick()
        waitFor("regions-screen")
        // The place's name comes with its read, a moment after the screen.
        waitText("regions-title", "Mark items · Cabinet under the sink")
    }

    /** A drag with the mouse on the photo from one point to another, as fractions of its box. */
    private fun ComposeUiTest.drag(from: Offset, to: Offset) {
        onNodeWithTag("regions-photo").performMouseInput {
            moveTo(Offset(width * from.x, height * from.y))
            press()
            for (step in 1..10) {
                val t = step / 10f
                moveTo(Offset(width * (from.x + (to.x - from.x) * t), height * (from.y + (to.y - from.y) * t)))
            }
            release()
        }
    }

    /** R41: a frame dragged with the mouse and an item picked saves a region, named on the photo and in Marked. */
    @Test
    fun aFrameDrawnAndAnItemPickedSavesARegion() = withSession(cabinet()) { f ->
        openMarking()
        onNodeWithTag("regions-hint").assertTextContains("double-click to open its item", substring = true)
        onNodeWithTag("marked-label").assertTextEquals("Marked (0)")
        onNodeWithTag("marked-unmarked").assertTextEquals("Not marked yet: Bleach, Rubber gloves.")

        drag(Offset(0.3f, 0.3f), Offset(0.7f, 0.7f))
        waitFor("sheet-title")
        onNodeWithTag("sheet-title").assertTextEquals("Which item is this?")
        onNodeWithTag("region-confirm").assertTextContains("Mark it", substring = true).assertIsNotEnabled()
        onNodeWithTag("region-item-0").assertTextContains("Bleach", substring = true).performClick()
        onNodeWithTag("region-confirm").assertIsEnabled().performClick()

        waitGone("sheet-title")
        waitText("region-0-name", "Bleach")
        onNodeWithTag("marked-label").assertTextEquals("Marked (1)")
        onNodeWithTag("marked-unmarked").assertTextEquals("Not marked yet: Rubber gloves.")
        val region = runBlocking { f.app.inventory.regions(f.photo) }.single()
        assertEquals(f.item("Bleach"), region.itemId)
        assertEquals(0.3, region.x, 0.02)
        assertEquals(0.4, region.w, 0.02)
        assertEquals(f.item("Bleach"), runBlocking { f.app.inventory.itemAt(f.photo, 0.5, 0.5) })
    }

    /** The cabinet, and Drain cleaner in the Hall, which has a photo; the item marked on the cabinet's photo, so moved here. */
    private fun markedFromTheHall(check: suspend ComposeUiTest.(Fixture) -> Unit) = withSession({ app ->
        cabinet()(app)
        val hall = app.inventory.addPlace("Hall")
        app.inventory.addItem("Drain cleaner", hall)
        app.photos.add(null, hall, bytesSource(ByteArray(3000) { (it * 5).toByte() }))
    }) { f ->
        openMarking()
        drag(Offset(0.3f, 0.3f), Offset(0.7f, 0.7f))
        waitFor("sheet-title")
        val marking = f.session.regions(f.place)
        marking.setFind("Drain cleaner")
        marking.pick(f.item("Drain cleaner"))
        waitUntil(timeoutMillis = 5_000) { runCatching { onNodeWithTag("region-confirm").assertIsEnabled() }.isSuccess }
        onNodeWithTag("region-confirm").performClick()
        waitGone("sheet-title")
        waitFor("region-removed-text") // saved: its Undo shows
        check(f)
    }

    /** Decision 9, R31: back on the place's pane, the question is about the photo of the place the item left. */
    @Test
    fun backFromMarkingAsksAboutThePlaceLeft() = markedFromTheHall { _ ->
        press(Key.Escape)
        waitText("outdated-text", "Does the photo of Hall still show what’s in it?")
        waitFor("place-photo")
    }

    /** The same when the marked item is opened instead: that leaves for Search, which asks. */
    @Test
    fun anItemOpenedFromTheMarksAsksInSearch() = markedFromTheHall { f ->
        waitFor("region-0")
        onNodeWithTag("region-0").performMouseInput { doubleClick() }
        waitText("item-name", "Drain cleaner")
        waitText("outdated-text", "Does the photo of Hall still show what’s in it?")
        assertEquals(Route.Search, f.session.nav.stack.value.last())
    }

    /** Decision 6: on the Place pane the mark is a frame; a click inside it opens its item (itemAt). */
    @Test
    fun aClickInsideAMarkOpensItsItem() = withSession(cabinet(marked = true)) { f ->
        openCabinet()
        waitFor("place-region-0")
        onNodeWithTag("place-region-0").performClick()
        // Windows opens an item in Search's pane.
        waitText("item-name", "Bleach")
        assertEquals(Route.Search, f.session.nav.stack.value.last())
    }

    /** Decision 6: a click outside the marks opens the photo full size, which names them. */
    @Test
    fun aClickOutsideTheMarksOpensThePhoto() = withSession(cabinet(marked = true)) { _ ->
        openCabinet()
        onNodeWithTag("place-photo").performMouseInput { click(Offset(width * 0.05f, height * 0.5f)) }
        waitFor("photo-dialog")
        waitText("photo-region-0-name", "Bleach")
    }

    /** Decision 8: ✕ removes the mark, with "Mark on Bleach removed · Undo"; Undo brings it back. */
    @Test
    fun removeAMarkWithUndo() = withSession(cabinet(marked = true)) { f ->
        openMarking()
        waitFor("marked-0")
        onNodeWithTag("marked-0-remove").performClick()
        waitText("region-removed-text", "Mark on Bleach removed")
        waitGone("marked-0")
        assertTrue(runBlocking { f.app.inventory.regions(f.photo) }.isEmpty())
        onNodeWithTag("region-undo").performClick()
        waitFor("marked-0")
        assertEquals(f.item("Bleach"), runBlocking { f.app.inventory.regions(f.photo) }.single().itemId)
    }

    /** Decision 10: a click selects a mark (its bar at the panel's foot); Delete removes it; a double-click opens. */
    @Test
    fun clickSelectsDeleteRemovesDoubleClickOpens() = withSession(cabinet(marked = true)) { f ->
        openMarking()
        waitFor("region-0")
        onNodeWithTag("region-0").performClick()
        waitText("region-selected-name", "Bleach")
        onNodeWithTag("region-open").assertTextContains("Open", substring = true)
        onNodeWithTag("region-remove").assertTextContains("Remove mark", substring = true)
        press(Key.Delete)
        waitText("region-removed-text", "Mark on Bleach removed")
        waitGone("region-selected")
        onNodeWithTag("region-undo").performClick()
        waitFor("region-0")

        onNodeWithTag("region-0").performMouseInput { doubleClick() }
        waitText("item-name", "Bleach")
        assertEquals(Route.Search, f.session.nav.stack.value.last())
    }

    /** Decision 10: Esc closes the picker (its frame goes), then leaves the screen. */
    @Test
    fun escClosesThePickerThenLeaves() = withSession(cabinet()) { f ->
        openMarking()
        drag(Offset(0.2f, 0.2f), Offset(0.5f, 0.5f))
        waitFor("sheet-title")
        assertTrue(exists("region-0"), "the frame being named shows")
        press(Key.Escape)
        waitGone("sheet-title")
        assertTrue(!exists("region-0"))
        press(Key.Escape)
        waitGone("regions-screen")
        assertEquals(Route.Places, f.session.nav.stack.value.last())
        assertTrue(runBlocking { f.app.inventory.regions(f.photo) }.isEmpty())
    }

    /** R29's third path: a name no item has, "Make and mark it": the item is saved in this place with its region. */
    @Test
    fun makeAndMarkIt() = withSession(cabinet()) { f ->
        openMarking()
        drag(Offset(0.5f, 0.5f), Offset(0.8f, 0.9f))
        waitFor("region-find")
        onNodeWithTag("region-find").performTextInput("Drain cleaner")
        waitText("region-new-heading", "No item called “Drain cleaner”")
        onNodeWithTag("region-new").assertTextContains("New item “Drain cleaner”", substring = true)
            .assertTextContains("Made here, in Cabinet under the sink", substring = true)
            .performClick()
        onNodeWithTag("region-confirm").assertTextContains("Make and mark it", substring = true).performClick()
        waitGone("sheet-title")
        waitText("region-0-name", "Drain cleaner")
        val drain = runBlocking { f.app.inventory.getItem(f.item("Drain cleaner")) }!!
        assertEquals(f.place, drain.placeId)
        assertEquals(drain.id, runBlocking { f.app.inventory.regions(f.photo) }.single().itemId)
    }

    /** Decision 9: Enter in the field does what the button says: nothing with nothing picked, then one new item for two. */
    @Test
    fun enterDoesWhatTheButtonSays() = withSession(cabinet()) { f ->
        openMarking()
        drag(Offset(0.5f, 0.5f), Offset(0.8f, 0.9f))
        waitFor("region-find")
        onNodeWithTag("region-find").performTextInput("Blea")
        waitFor("region-new")
        onNodeWithTag("region-confirm").assertIsNotEnabled()
        onNodeWithTag("region-find").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertTrue(exists("sheet-title"), "Bleach matches, and nothing is picked")

        onNodeWithTag("region-find").performTextReplacement("Drain cleaner")
        waitUntil(timeoutMillis = 5_000) { runCatching { onNodeWithTag("region-new").assertIsSelected() }.isSuccess }
        onNodeWithTag("region-confirm").assertIsEnabled().assertTextContains("Make and mark it", substring = true)
        onNodeWithTag("region-find").performKeyInput {
            pressKey(Key.Enter)
            pressKey(Key.Enter)
        }
        waitGone("sheet-title")
        waitText("region-0-name", "Drain cleaner")
        waitForIdle()
        assertEquals(1, runBlocking { f.app.inventory.items() }.count { it.name == "Drain cleaner" })
        assertEquals(f.item("Drain cleaner"), runBlocking { f.app.inventory.regions(f.photo) }.single().itemId)
    }

    /** Decision 9: with the keys alone, Enter on a row picks its item, and Enter again marks it. */
    @Test
    fun enterMarksTheItemPicked() = withSession(cabinet()) { f ->
        openMarking()
        drag(Offset(0.3f, 0.3f), Offset(0.7f, 0.7f))
        waitFor("region-item-0")
        onNodeWithTag("region-item-0").requestFocus()
        onNodeWithTag("region-item-0").performKeyInput { pressKey(Key.Enter) }
        onNodeWithTag("region-confirm").assertIsEnabled()
        onNodeWithTag("region-item-0").performKeyInput { pressKey(Key.Enter) }
        waitGone("sheet-title")
        waitText("region-0-name", "Bleach")
        assertEquals(f.item("Bleach"), runBlocking { f.app.inventory.regions(f.photo) }.single().itemId)
    }

    /** Decision 8: neither a selected frame nor a new one has handles, which would promise that it can be resized. */
    @Test
    fun aFrameHasNoHandles() = withSession(cabinet(marked = true)) { _ ->
        /** The photo just outside [tag]'s top left corner, where a handle would reach, is as it is well away from it. */
        fun assertBare(tag: String) {
            val photo = onNodeWithTag("regions-photo")
            val frame = onNodeWithTag(tag).getUnclippedBoundsInRoot()
            val box = photo.getUnclippedBoundsInRoot()
            val picture = photo.captureToImage().toPixelMap()
            fun at(away: Dp) = with(density) { picture[(frame.left - box.left - away).roundToPx(), (frame.top - box.top - away).roundToPx()] }
            assertEquals(at(20.dp), at(3.dp), tag)
        }
        openMarking()
        waitFor("region-0")
        onNodeWithTag("region-0").performClick()
        waitFor("region-selected")
        assertBare("region-0")
        drag(Offset(0.78f, 0.78f), Offset(0.95f, 0.95f))
        waitFor("sheet-title")
        assertBare("region-1")
    }

    /**
     * As drawn (`regions-*`): the names of the Marked list and of the bar in type `name`, its two buttons
     * `size-target` high with their words in `action`, and Remove mark with a ✕.
     */
    @Test
    fun theListAndTheBarAreAsDrawn() = withSession(cabinet(marked = true)) { _ ->
        fun weightIn(tag: String, words: String = "Bleach"): FontWeight? {
            val results = mutableListOf<TextLayoutResult>()
            onNode(hasText(words) and (hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))), useUnmergedTree = true)
                .fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(results)
            return results.single().layoutInput.style.fontWeight
        }
        openMarking()
        waitFor("region-0")
        assertEquals(Tokens.type.getValue("name").weight, weightIn("marked-0"))
        onNodeWithTag("region-0").performClick()
        waitFor("region-selected")
        assertEquals(Tokens.type.getValue("name").weight, weightIn("region-selected-name"))
        for ((tag, words) in listOf("region-open" to "Open", "region-remove" to "Remove mark")) {
            assertEquals(Tokens.size.getValue("target"), onNodeWithTag(tag).getUnclippedBoundsInRoot().height, tag)
            assertEquals(Tokens.type.getValue("action").weight, weightIn(tag, words))
        }
        fun box(tag: String) = onNodeWithTag(tag).getUnclippedBoundsInRoot()
        assertEquals(Tokens.space.getValue("l"), box("region-selected").bottom - box("region-remove").bottom)
        val afterTheCross = Tokens.space.getValue("m") + Tokens.size.getValue("icon") + Tokens.space.getValue("s")
        assertEquals(afterTheCross, box("marked-0").right - box("marked-0-remove").right)
        // A ✕ crosses in the middle, where a bin is empty.
        val button = onNodeWithTag("region-remove").captureToImage().toPixelMap()
        val middle = with(density) { (Tokens.space.getValue("m") + Tokens.size.getValue("icon") / 2).roundToPx() }
        assertNotEquals(button[button.width / 2, 2], button[middle, button.height / 2])
    }

    /** Decision 9: an item from another place, found by name, moves here when marked; Undo moves it back. */
    @Test
    fun markingAnItemFromElsewhereMovesIt() = withSession({ app ->
        cabinet()(app)
        app.inventory.addItem("Sponges", app.inventory.addPlace("Hall"))
    }) { f ->
        openMarking()
        drag(Offset(0.1f, 0.1f), Offset(0.4f, 0.4f))
        waitFor("region-other-hint")
        onNodeWithTag("region-find").performTextInput("Spon")
        waitUntil(timeoutMillis = 5_000) { exists("region-item-0") && !exists("region-other-hint") }
        onNodeWithTag("region-item-0").assertTextContains("Sponges", substring = true).performClick()
        onNodeWithTag("region-confirm").performClick()
        waitText("region-removed-text", "Moved Sponges here")
        assertEquals(f.place, runBlocking { f.app.inventory.getItem(f.item("Sponges")) }?.placeId)
        onNodeWithTag("region-undo").performClick()
        waitGone("region-0")
        // The mark goes first, then the item goes back.
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.getItem(f.item("Sponges")) }?.placeId != f.place }
    }

    /** camera.md "For the build": Replace… on a photo with marks asks first; Keep it keeps it, Replace photo picks a file. */
    @Test
    fun replacingAMarkedPhotoAsksFirst() = withSession(cabinet(marked = true, outdated = true)) { f ->
        openCabinet()
        waitFor("place-flag-new")
        onNodeWithTag("place-flag-new").performScrollTo().performClick()
        waitFor("replace-dialog")
        onNodeWithTag("replace-title").assertTextEquals("Replace this photo?")
        onNodeWithTag("replace-body").assertTextEquals("Its mark goes with it; mark the item again on the new one.")
        onNodeWithTag("replace-keep").assertTextContains("Keep it", substring = true).performClick()
        waitGone("replace-dialog")
        assertEquals(0, f.files.picks)

        onNodeWithTag("place-flag-new").performClick()
        waitFor("replace-dialog")
        onNodeWithTag("replace-confirm").assertTextContains("Replace photo", substring = true).performClick()
        waitUntil(timeoutMillis = 5_000) { f.files.picks == 1 }
    }

    /** Ctrl+Z takes back what the marking screen's undo bar shows, as on every other undo bar. */
    @Test
    fun ctrlZUndoesTheMarkRemoved() = withSession(cabinet(marked = true)) { f ->
        openMarking()
        waitFor("marked-0")
        onNodeWithTag("marked-0-remove").performClick()
        waitText("region-removed-text", "Mark on Bleach removed")
        waitGone("marked-0")
        onNodeWithTag("regions-screen").performKeyInput {
            keyDown(Key.CtrlLeft)
            pressKey(Key.Z)
            keyUp(Key.CtrlLeft)
        }
        waitFor("marked-0")
        assertEquals(1, runBlocking { f.app.inventory.regions(f.photo) }.size)
    }
}
