package com.hazia.chatelaine.ui.photo

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.io.bytesSource
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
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

/**
 * Photos on Windows (docs/design/camera.md decisions 4 and 5, item.md P11, place.md decision 12, R21): files only,
 * never a camera; the photo full size over the window; the outdated line.
 */
@OptIn(ExperimentalTestApi::class)
class PhotoWindowsTest {

    private class Fixture(val app: LocalAppData, val session: AppSession, val files: PhotoFakeFiles)

    private fun picture(seed: Int) = ByteArray(3000) { (it * seed).toByte() }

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

    /** Pins, with [photos] photos (none: no photo), and Tape measure. */
    private fun pins(photos: Int, outdated: Boolean = false): suspend (LocalAppData) -> Unit = { app ->
        val inv = app.inventory
        val pins = inv.addItem("Pins")
        inv.addItem("Tape measure")
        repeat(photos) { app.photos.add(pins, null, bytesSource(picture(it + 3))) }
        if (outdated) inv.setPhotoOutdated(pins, true)
    }

    private fun ComposeUiTest.exists(tag: String) = onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.waitFor(tag: String) = waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun ComposeUiTest.waitGone(tag: String) = waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun ComposeUiTest.waitText(tag: String, text: String) = waitUntil(timeoutMillis = 5_000) {
        exists(tag) && runCatching { onNodeWithTag(tag).assertTextEquals(text) }.isSuccess
    }
    private fun ComposeUiTest.press(key: Key) = onNodeWithTag("search-screen").performKeyInput { pressKey(key) }

    private fun ComposeUiTest.openPins() {
        waitUntil(timeoutMillis = 5_000) { exists("row-1") }
        val row = (0..1).first { runCatching { onNodeWithTag("row-$it").assertTextContains("Pins", substring = true) }.isSuccess }
        onNodeWithTag("row-$row").performClick()
        waitText("item-name", "Pins")
    }

    private fun pinsId(f: Fixture) = runBlocking { f.app.inventory.items() }.first { it.name == "Pins" }.id

    /** R21: Windows never takes a photo. Add photo opens the file picker at once: no sheet, no camera route. */
    @Test
    fun noCameraOnWindows() = withSession(pins(photos = 0)) { f ->
        openPins()
        onNodeWithTag("item-photo-add").performScrollTo().assertTextContains("Add photo", substring = true)
        onNodeWithTag("item-photo-add").performClick()
        waitUntil(timeoutMillis = 5_000) { f.files.picks == 1 }
        assertFalse(exists("camera-screen"))
        assertTrue(f.session.nav.stack.value.none { it is Route.Camera })
    }

    /** P11: Add photo… picks a file; it goes through the shrink and its thumbnail appears. */
    @Test
    fun addPhotoCallsThePickerAndTheThumbnailAppears() = withSession(pins(photos = 0)) { f ->
        openPins()
        assertFalse(exists("item-photo-0"))
        f.files.next = picture(5)
        onNodeWithTag("item-photo-add").performClick()
        waitFor("item-photo-0")
        assertEquals(1, f.files.shrunk.size)
        assertEquals(1, runBlocking { f.app.photos.of(pinsId(f)) }.size)
    }

    /** A file that is not a picture adds nothing and says so. */
    @Test
    fun aFileThatIsNotAPictureSaysSo() = withSession(pins(photos = 0)) { f ->
        openPins()
        f.files.next = "text, not a picture".toByteArray()
        onNodeWithTag("item-photo-add").performClick()
        waitFor("photo-notice")
        onNodeWithTag("photo-notice-text").assertTextEquals("That file isn’t a picture, so nothing was added.")
        assertTrue(runBlocking { f.app.photos.of(pinsId(f)) }.isEmpty())
    }

    /** Decision 5, R31: the outdated line on the page; Still right takes the mark off without a new photo. */
    @Test
    fun stillRightClearsTheFlag() = withSession(pins(photos = 2, outdated = true)) { f ->
        openPins()
        waitFor("item-flag")
        onNodeWithTag("item-flag-text").assertTextEquals("Photos marked outdated. Add a new one from a file when you can.")
        onNodeWithTag("item-flag-new").assertTextContains("Add a photo…", substring = true)
        onNodeWithTag("item-flag-clear").assertTextContains("Still right", substring = true)
        onNodeWithTag("item-flag-clear").performClick()
        waitGone("item-flag")
        assertFalse(runBlocking { f.app.inventory.getItem(pinsId(f))!!.photoOutdated })
    }

    /** Decision 4: a thumbnail opens the photo over the window; ← → go through them; Esc closes; Delete asks, then deletes. */
    @Test
    fun thePhotoViewOpensFromAThumbnail() = withSession(pins(photos = 2)) { f ->
        openPins()
        waitFor("item-photo-1")
        onNodeWithTag("item-photo-0").performClick()
        waitFor("photo-dialog")
        onNodeWithTag("photo-title").assertTextEquals("Pins · 1 of 2")
        assertTrue(exists("photo-close"))
        assertFalse(exists("photo-back"))
        press(Key.DirectionRight)
        waitText("photo-title", "Pins · 2 of 2")
        press(Key.DirectionRight)
        waitText("photo-title", "Pins · 2 of 2")
        press(Key.Escape)
        waitGone("photo-dialog")
        assertTrue(exists("item-pane"), "Esc closes the view, not the item")

        onNodeWithTag("item-photo-1").performClick()
        waitText("photo-title", "Pins · 2 of 2")
        press(Key.Delete)
        waitFor("photo-delete-dialog")
        onNodeWithTag("photo-delete-title").assertTextEquals("Delete this photo?")
        onNodeWithTag("photo-delete-body").assertTextEquals("It goes from Pins for good. This can’t be undone.")
        press(Key.Escape)
        waitGone("photo-delete-dialog")
        assertTrue(exists("photo-dialog"), "Esc keeps the photo")
        onNodeWithTag("photo-delete").performClick()
        waitFor("photo-delete-confirm")
        onNodeWithTag("photo-delete-confirm").performClick()
        waitText("photo-title", "Pins")
        assertEquals(1, runBlocking { f.app.photos.of(pinsId(f)) }.size)
    }

    /** Decision 4: the arrows beside the title turn the photos, each off at its end; the keys work after a click on one. */
    @Test
    fun theArrowsTurnThePhotos() = withSession(pins(photos = 3)) {
        openPins()
        waitFor("item-photo-2")
        onNodeWithTag("item-photo-0").performClick()
        waitText("photo-title", "Pins · 1 of 3")
        onNodeWithTag("photo-previous").assertContentDescriptionEquals("Previous photo").assertIsNotEnabled()
        onNodeWithTag("photo-next").assertContentDescriptionEquals("Next photo").assertIsEnabled().performClick()
        waitText("photo-title", "Pins · 2 of 3")
        onNodeWithTag("photo-previous").assertIsEnabled()
        onNode(isFocused()).performKeyInput { pressKey(Key.DirectionLeft) }
        waitText("photo-title", "Pins · 1 of 3")
        waitForIdle()
        onNode(isFocused()).performKeyInput { pressKey(Key.DirectionRight) }
        waitText("photo-title", "Pins · 2 of 3")
        // To the end, where the button clicked goes off and cannot keep the focus.
        onNodeWithTag("photo-next").performClick()
        waitText("photo-title", "Pins · 3 of 3")
        onNodeWithTag("photo-next").assertIsNotEnabled()
        waitForIdle()
        onNode(isFocused()).performKeyInput { pressKey(Key.DirectionLeft) }
        waitText("photo-title", "Pins · 2 of 3")
        onNodeWithTag("photo-previous").performClick()
        waitText("photo-title", "Pins · 1 of 3")
        waitForIdle()
        onNode(isFocused()).performKeyInput { pressKey(Key.Escape) }
        waitGone("photo-dialog")
        assertTrue(exists("item-pane"), "Esc closes the view, not the item")
    }

    /** The same from the keyboard: an arrow's tip is its key, and at its end it hands the focus to the other. */
    @Test
    fun anArrowAtItsEndHandsOverTheFocus() = withSession(pins(photos = 2)) {
        openPins()
        waitFor("item-photo-1")
        onNodeWithTag("item-photo-0").performClick()
        waitText("photo-title", "Pins · 1 of 2")
        waitForIdle()
        onNodeWithTag("photo-close").assertIsFocused()
        onNode(isFocused()).performKeyInput { pressKey(Key.Tab) }
        onNodeWithTag("photo-next").assertIsFocused()
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("→")).fetchSemanticsNodes().isNotEmpty() }
        onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitText("photo-title", "Pins · 2 of 2")
        waitForIdle()
        onNodeWithTag("photo-previous").assertIsFocused()
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("←")).fetchSemanticsNodes().isNotEmpty() }
        onNode(isFocused()).performKeyInput { pressKey(Key.DirectionLeft) }
        waitText("photo-title", "Pins · 1 of 2")
        waitForIdle()
        onNodeWithTag("photo-next").assertIsFocused()
    }

    /** The other device deletes a photo while an arrow has the focus: the arrows go, and the focus stays in the view. */
    @Test
    fun theArrowsGoingLeaveTheFocusInThePhoto() = withSession(pins(photos = 2)) { f ->
        openPins()
        waitFor("item-photo-1")
        onNodeWithTag("item-photo-0").performClick()
        waitText("photo-title", "Pins · 1 of 2")
        waitForIdle()
        onNodeWithTag("photo-next").requestFocus()
        onNodeWithTag("photo-next").assertIsFocused()
        runBlocking { f.app.photos.remove(f.app.photos.of(pinsId(f)).last().id) }
        waitText("photo-title", "Pins")
        waitGone("photo-next")
        waitForIdle()
        onNodeWithTag("photo-close").assertIsFocused()
        tabStaysInThePhoto()
    }

    /** A second photo arrives from the other device, then goes again: the focus stays where it was. */
    @Test
    fun theArrowsComingAndGoingLeaveTheFocusWhereItWas() = withSession(pins(photos = 1)) { f ->
        openPins()
        waitFor("item-photo-0")
        onNodeWithTag("item-photo-0").performClick()
        waitText("photo-title", "Pins")
        waitForIdle()
        onNodeWithTag("photo-delete").requestFocus()
        onNodeWithTag("photo-delete").assertIsFocused()
        runBlocking { f.app.photos.add(pinsId(f), null, bytesSource(picture(9))) }
        waitFor("photo-next")
        waitForIdle()
        onNodeWithTag("photo-delete").assertIsFocused()
        runBlocking { f.app.photos.remove(f.app.photos.of(pinsId(f)).last().id) }
        waitGone("photo-next")
        waitForIdle()
        onNodeWithTag("photo-delete").assertIsFocused()
    }

    /** One photo has nothing to turn to: no arrows. */
    @Test
    fun onePhotoHasNoArrows() = withSession(pins(photos = 1)) {
        openPins()
        waitFor("item-photo-0")
        onNodeWithTag("item-photo-0").performClick()
        waitText("photo-title", "Pins")
        assertFalse(exists("photo-previous"))
        assertFalse(exists("photo-next"))
    }

    /** Decision 4: a place's photo with a mark; Delete photo… names the mark, and the mark goes with the photo. */
    @Test
    fun deletePhotoTakesItsRegions() = withSession({ app ->
        val inv = app.inventory
        val cabinet = inv.addPlace("Cabinet")
        val bleach = inv.addItem("Bleach", cabinet)
        app.photos.add(null, cabinet, bytesSource(picture(7)))
        val photo = app.photos.of(cabinet).single().id
        inv.addRegion(photo, 0.1, 0.1, 0.3, 0.3, bleach)
    }) { f ->
        val cabinet = runBlocking { f.app.inventory.places() }.single().id
        val photo = runBlocking { f.app.photos.of(cabinet) }.single().id
        waitFor("nav-places")
        onNodeWithTag("nav-places").performClick()
        waitFor("place-row-cabinet")
        onNodeWithTag("place-row-cabinet").performClick()
        waitFor("place-photo")
        assertFalse(exists("place-photo-add"))
        onNodeWithTag("place-photo").performClick()
        waitFor("photo-dialog")
        onNodeWithTag("photo-title").assertTextEquals("Cabinet")
        onNodeWithTag("photo-delete").performClick()
        waitFor("photo-delete-dialog")
        onNodeWithTag("photo-delete-body")
            .assertTextEquals("It goes from Cabinet for good, with its mark. The item stays. This can’t be undone.")
        onNodeWithTag("photo-delete-confirm").performClick()
        waitGone("photo-dialog")
        waitFor("place-photo-add")
        assertTrue(runBlocking { f.app.photos.of(cabinet) }.isEmpty())
        assertNull(runBlocking { f.app.inventory.itemAt(photo, 0.2, 0.2) })
        assertEquals(0, runBlocking { f.app.inventory.regionCount(photo) })
    }

    /** Decisions 5 and 12: a place's outdated photo reads "Replace…", which replaces it from a file. */
    @Test
    fun aPlacesReplaceTakesAFile() = withSession({ app ->
        val cabinet = app.inventory.addPlace("Cabinet")
        app.photos.add(null, cabinet, bytesSource(picture(7)))
        app.inventory.setPhotoOutdated(cabinet, true)
    }) { f ->
        val cabinet = runBlocking { f.app.inventory.places() }.single().id
        val old = runBlocking { f.app.photos.of(cabinet) }.single().id
        waitFor("nav-places")
        onNodeWithTag("nav-places").performClick()
        waitFor("place-row-cabinet")
        onNodeWithTag("place-row-cabinet").performClick()
        waitFor("place-flag")
        onNodeWithTag("place-flag-text").assertTextEquals("Photo marked outdated. Replace it from a file when you can.")
        f.files.next = picture(9)
        onNodeWithTag("place-flag-new").assertTextContains("Replace…", substring = true).performScrollTo().performClick()
        waitGone("place-flag")
        val now = runBlocking { f.app.photos.of(cabinet) }
        assertEquals(1, now.size)
        assertTrue(now.single().id != old)
        assertFalse(runBlocking { f.app.inventory.getPlace(cabinet)!!.photoOutdated })
    }

    /** Decision 5: Replace… in the photo view of the first of two photos shows the new one, not the other. */
    @Test
    fun replacingInTheViewShowsTheNewPhoto() = withSession(pins(photos = 2, outdated = true)) { f ->
        val pins = runBlocking { f.app.inventory.items() }.first { it.name == "Pins" }.id
        val model = f.session.itemPage(pins)
        waitUntil(timeoutMillis = 5_000) { model.state.value.photos.size == 2 }
        val (first, second) = model.state.value.photos.map { it.id }
        model.openPhoto(0)
        f.files.next = picture(11)
        runBlocking { model.addPhotoFromPicker(replacing = first) }
        waitUntil(timeoutMillis = 5_000) { model.state.value.photos.let { p -> p.size == 2 && p.none { it.id == first } } }
        val state = model.state.value
        assertTrue(state.photos[state.viewing!!].id != second)
    }

    /** Decision 4: after Keep it on the photo's question the arrows still turn the photos; closed with ✕, Esc closes the item. */
    @Test
    fun theKeysWorkAfterThePhotosQuestion() = withSession(pins(photos = 2)) {
        openPins()
        waitFor("item-photo-1")
        onNodeWithTag("item-photo-0").performClick()
        waitText("photo-title", "Pins · 1 of 2")
        onNodeWithTag("photo-delete").performClick()
        waitFor("photo-delete-keep")
        waitForIdle()
        onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitGone("photo-delete-dialog")
        onNode(isFocused()).performKeyInput { pressKey(Key.DirectionRight) }
        waitText("photo-title", "Pins · 2 of 2")
        onNodeWithTag("photo-close").performClick()
        waitGone("photo-dialog")
        onNode(isFocused()).performKeyInput { pressKey(Key.Escape) }
        waitGone("item-name")
    }

    /** The same on a place's photo: each question closed, Esc closes the photo, then the place. */
    @Test
    fun theKeysWorkAfterAPlacesPhotoQuestions() = withSession({ app ->
        val inv = app.inventory
        val cabinet = inv.addPlace("Cabinet")
        app.photos.add(null, cabinet, bytesSource(picture(7)))
        inv.addRegion(app.photos.of(cabinet).single().id, 0.1, 0.1, 0.3, 0.3, inv.addItem("Bleach", cabinet))
        inv.setPhotoOutdated(cabinet, true)
    }) {
        waitFor("nav-places")
        onNodeWithTag("nav-places").performClick()
        waitFor("place-row-cabinet")
        onNodeWithTag("place-row-cabinet").performClick()
        waitFor("place-photo")
        onNodeWithTag("place-photo").performClick()
        waitFor("photo-dialog")
        onNodeWithTag("photo-delete").performClick()
        waitFor("photo-delete-keep")
        waitForIdle()
        onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitGone("photo-delete-dialog")
        onNodeWithTag("photo-flag-new").performClick()
        waitFor("replace-keep")
        waitForIdle()
        onNodeWithTag("replace-keep").assertIsFocused()
        onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitGone("replace-dialog")
        onNode(isFocused()).performKeyInput { pressKey(Key.Escape) }
        waitGone("photo-dialog")
        assertTrue(exists("place-pane"), "Esc closes the photo first")
        onNode(isFocused()).performKeyInput { pressKey(Key.Escape) }
        waitGone("place-pane")
    }

    /** P11: with several photos each thumbnail says which one it is; a single one is just the item's. */
    @Test
    fun theThumbnailsAreNumbered() {
        withSession(pins(photos = 2)) {
            openPins()
            waitFor("item-photo-1")
            onNodeWithTag("item-photo-0").assertContentDescriptionEquals("Photo of Pins · 1 of 2")
            onNodeWithTag("item-photo-1").assertContentDescriptionEquals("Photo of Pins · 2 of 2")
        }
        withSession(pins(photos = 1)) {
            openPins()
            waitFor("item-photo-0")
            onNodeWithTag("item-photo-0").assertContentDescriptionEquals("Photo of Pins")
        }
    }

    /** Tab and Shift+Tab stay in the photo: the page behind it is not reached, so nothing opens there unseen. */
    private fun ComposeUiTest.tabStaysInThePhoto() {
        val inPhoto = isFocused() and (hasTestTag("photo-dialog") or hasAnyAncestor(hasTestTag("photo-dialog")))
        repeat(8) { i ->
            onNode(isFocused()).performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
            assertTrue(onAllNodes(inPhoto).fetchSemanticsNodes().isNotEmpty(), "Tab ${i + 1} left the photo")
        }
        repeat(8) { i ->
            onNode(isFocused()).performKeyInput {
                keyDown(Key.ShiftLeft)
                pressKey(Key.Tab)
                keyUp(Key.ShiftLeft)
            }
            waitForIdle()
            assertTrue(onAllNodes(inPhoto).fetchSemanticsNodes().isNotEmpty(), "Shift+Tab ${i + 1} left the photo")
        }
    }

    /** Asks to delete the photo shown, then keeps it. */
    private fun ComposeUiTest.keepThePhoto() {
        onNode(isFocused()).performKeyInput { pressKey(Key.Delete) }
        waitFor("photo-delete-keep")
        waitForIdle()
        onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitGone("photo-delete-dialog")
        waitForIdle()
    }

    @Test
    fun tabStaysInAnItemsPhoto() = withSession(pins(photos = 2, outdated = true)) {
        openPins()
        waitFor("item-photo-0")
        onNodeWithTag("item-photo-0").performClick()
        waitFor("photo-dialog")
        waitForIdle()
        tabStaysInThePhoto()
        keepThePhoto()
        tabStaysInThePhoto()
        // "Still right" goes with the button that has the focus.
        onNodeWithTag("photo-flag-clear").requestFocus()
        onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitGone("photo-flag-clear")
        waitForIdle()
        tabStaysInThePhoto()
        onNode(isFocused()).performKeyInput { pressKey(Key.Escape) }
        waitGone("photo-dialog")
        assertTrue(exists("item-pane"), "Esc closes the photo first")
    }

    @Test
    fun tabStaysInAPlacesPhoto() = withSession({ app ->
        val inv = app.inventory
        val cabinet = inv.addPlace("Cabinet")
        app.photos.add(null, cabinet, bytesSource(picture(7)))
        inv.addRegion(app.photos.of(cabinet).single().id, 0.1, 0.1, 0.3, 0.3, inv.addItem("Bleach", cabinet))
        inv.setPhotoOutdated(cabinet, true)
    }) {
        waitFor("nav-places")
        onNodeWithTag("nav-places").performClick()
        waitFor("place-row-cabinet")
        onNodeWithTag("place-row-cabinet").performClick()
        waitFor("place-photo")
        onNodeWithTag("place-photo").performClick()
        waitFor("photo-dialog")
        waitForIdle()
        tabStaysInThePhoto()
        keepThePhoto()
        tabStaysInThePhoto()
        onNodeWithTag("photo-flag-new").performClick()
        waitFor("replace-keep")
        waitForIdle()
        onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitGone("replace-dialog")
        waitForIdle()
        tabStaysInThePhoto()
        onNode(isFocused()).performKeyInput { pressKey(Key.Escape) }
        waitGone("photo-dialog")
        assertTrue(exists("place-pane"), "Esc closes the photo first")
    }
}
