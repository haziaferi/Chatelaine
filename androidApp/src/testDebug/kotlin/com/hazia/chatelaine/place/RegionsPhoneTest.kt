package com.hazia.chatelaine.place

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.hazia.chatelaine.ChatelaineApplication
import com.hazia.chatelaine.MainActivity
import com.hazia.chatelaine.data.io.bytesSource
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.nav.Route
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Marking items on a place's photo, the phone layout (docs/design/camera.md decisions 6–9, R41, R29's settled-area
 * path), in the app as it starts. Frames are drawn with the finger, as a touch drag on the photo.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RegionsPhoneTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val session: AppSession by lazy {
        val app = ApplicationProvider.getApplicationContext<ChatelaineApplication>()
        runBlocking { withTimeout(10_000) { app.session.filterNotNull().first() } }
    }

    private class Cabinet(val place: String, val photo: String, val bleach: String)

    /** "Cabinet under the sink" with a photo, Bleach and Rubber gloves in it; [marked] puts a mark on Bleach. */
    private fun cabinet(marked: Boolean = false, outdated: Boolean = false): Cabinet = runBlocking {
        val app = session.app
        val inv = app.inventory
        val place = inv.addPlace("Cabinet under the sink")
        val bleach = inv.addItem("Bleach", place)
        inv.addItem("Rubber gloves", place)
        val photo = app.photos.add(null, place, bytesSource(ByteArray(3000) { (it * 7).toByte() }))
        if (marked) inv.addRegion(photo, 0.3, 0.3, 0.4, 0.4, bleach)
        if (outdated) inv.setPhotoOutdated(place, true)
        Cabinet(place, photo, bleach)
    }

    private fun exists(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun waitGone(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun waitText(tag: String, text: String) = compose.waitUntil(timeoutMillis = 5_000) {
        exists(tag) && runCatching { node(tag).assertTextEquals(text) }.isSuccess
    }
    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
    private fun open(route: Route) = compose.runOnUiThread { session.nav.open(route) }

    private fun openMarking(c: Cabinet) {
        open(Route.Place(c.place))
        waitFor("place-photo-mark")
        node("place-photo-mark").performScrollTo().assertTextContains("Mark items", substring = true).performClick()
        waitFor("regions-screen")
        assertEquals(Route.Regions(c.place), session.nav.stack.value.last())
        node("regions-title").assertTextEquals("Mark items")
        node("regions-hint").assertTextEquals("Drag a frame around a thing, then pick its item. Tap a frame to select it.")
        // The photo comes once it is read: until then there is nothing to drag on.
        waitFor("regions-photo")
    }

    /** A finger dragged on the photo from one point to another, as fractions of its box. */
    private fun drag(from: Offset, to: Offset) {
        node("regions-photo").performTouchInput {
            down(Offset(width * from.x, height * from.y))
            for (step in 1..10) {
                val t = step / 10f
                moveTo(Offset(width * (from.x + (to.x - from.x) * t), height * (from.y + (to.y - from.y) * t)))
            }
            up()
        }
    }

    /** R41: a frame drawn with the finger and an item picked saves a region; the photo stays in view over the sheet. */
    @Test
    fun aFrameDrawnAndAnItemPickedSavesARegion() {
        val c = cabinet()
        openMarking(c)
        drag(Offset(0.3f, 0.3f), Offset(0.7f, 0.7f))
        waitFor("sheet-title")
        node("sheet-title").assertTextEquals("Which item is this?")
        node("regions-photo").assertIsDisplayed()
        node("region-0").assertIsDisplayed()
        node("region-item-0").assertTextContains("Bleach", substring = true).performClick()
        node("region-confirm").assertTextContains("Mark it", substring = true).performClick()
        waitGone("sheet-title")
        waitText("region-0-name", "Bleach")
        node("marked-label").assertTextEquals("Marked (1)")
        node("marked-unmarked").assertTextEquals("Not marked yet: Rubber gloves.")
        val region = runBlocking { session.app.inventory.regions(c.photo) }.single()
        assertEquals(c.bleach, region.itemId)
        assertEquals(0.3, region.x, 0.02)
        assertEquals(0.3, region.y, 0.02)
    }

    /** A mark that could not be saved is said in the picker, which stays open over the foot of the screen. */
    @Test
    fun aFailedMarkIsSaidInThePicker() {
        val c = cabinet()
        openMarking(c)
        drag(Offset(0.3f, 0.3f), Offset(0.7f, 0.7f))
        waitFor("region-item-0")
        compose.runOnUiThread { session.regions(c.place).pick("an item gone since") }
        node("region-confirm").performClick()
        waitFor("regions-failed-text")
        val line = node("regions-failed-text").fetchSemanticsNode().boundsInRoot
        assertTrue(line.top >= node("sheet-title").fetchSemanticsNode().boundsInRoot.bottom)
        assertTrue(line.bottom <= node("region-confirm").fetchSemanticsNode().boundsInRoot.top)
    }

    /** Decision 6: a tap inside a mark on the Place page opens its item (itemAt). */
    @Test
    fun aTapInsideAMarkOpensItsItem() {
        val c = cabinet(marked = true)
        open(Route.Place(c.place))
        waitFor("place-region-0")
        node("place-region-0").performClick()
        waitFor("item-name")
        assertEquals(Route.Item(c.bleach), session.nav.stack.value.last())
    }

    /** Decision 6: a tap outside the marks opens the photo, which names them; a named frame opens its item too. */
    @Test
    fun aTapOutsideOpensThePhotoWithNamedFrames() {
        val c = cabinet(marked = true)
        open(Route.Place(c.place))
        waitFor("place-photo")
        node("place-photo").performTouchInput { click(Offset(width * 0.05f, height * 0.5f)) }
        waitFor("photo-view")
        waitText("photo-region-0-name", "Bleach")
        node("photo-region-0").performClick()
        waitFor("item-name")
        assertEquals(Route.Item(c.bleach), session.nav.stack.value.last())
    }

    /** Decision 8: a tap selects a mark, with its bar; Remove mark removes it with Undo; back drops the selection. */
    @Test
    fun selectAndRemoveWithUndo() {
        val c = cabinet(marked = true)
        openMarking(c)
        waitFor("region-0")
        node("region-0").performClick()
        waitText("region-selected-name", "Bleach")
        back()
        waitGone("region-selected")
        assertTrue(exists("regions-screen"))

        node("region-0").performClick()
        waitFor("region-remove")
        node("region-remove").performClick()
        waitText("region-removed-text", "Mark on Bleach removed")
        assertTrue(runBlocking { session.app.inventory.regions(c.photo) }.isEmpty())
        node("region-undo").performClick()
        waitFor("region-0")
        assertEquals(c.bleach, runBlocking { session.app.inventory.regions(c.photo) }.single().itemId)
    }

    /** R29's third path: "Make and mark it" saves a new item in this place with its region. */
    @Test
    fun makeAndMarkIt() {
        val c = cabinet()
        openMarking(c)
        drag(Offset(0.5f, 0.5f), Offset(0.8f, 0.9f))
        waitFor("region-find")
        node("region-find").performTextInput("Drain cleaner")
        waitFor("region-new")
        node("region-new").assertTextContains("Made here, in Cabinet under the sink", substring = true).performClick()
        node("region-confirm").assertTextContains("Make and mark it", substring = true).performClick()
        waitGone("sheet-title")
        waitText("region-0-name", "Drain cleaner")
        val drain = runBlocking { session.app.inventory.items() }.single { it.name == "Drain cleaner" }
        assertEquals(c.place, drain.placeId)
        assertEquals(drain.id, runBlocking { session.app.inventory.regions(c.photo) }.single().itemId)
    }

    /** Back closes the picker (its frame goes), then leaves for the Place page. */
    @Test
    fun backClosesThePickerThenLeaves() {
        val c = cabinet()
        openMarking(c)
        drag(Offset(0.2f, 0.2f), Offset(0.5f, 0.5f))
        waitFor("sheet-title")
        back()
        waitGone("sheet-title")
        assertTrue(!exists("region-0"))
        back()
        waitGone("regions-screen")
        assertEquals(Route.Place(c.place), session.nav.stack.value.last())
    }

    /** Decision 9: the new item is picked by itself, and the keyboard's Done makes and marks it, once for two presses. */
    @Test
    fun doneMakesAndMarksTheNewItem() {
        val c = cabinet()
        openMarking(c)
        drag(Offset(0.5f, 0.5f), Offset(0.8f, 0.9f))
        waitFor("region-find")
        node("region-find").performImeAction()
        compose.waitForIdle()
        assertTrue("nothing is picked yet", exists("sheet-title"))
        node("region-find").performTextInput("Drain cleaner")
        waitFor("region-new")
        node("region-new").assertIsSelected()
        node("region-confirm").assertTextContains("Make and mark it", substring = true).assertIsEnabled()
        val done = node("region-find").fetchSemanticsNode().config[SemanticsActions.OnImeAction].action!!
        compose.runOnUiThread { done(); done() }
        waitGone("sheet-title")
        waitText("region-0-name", "Drain cleaner")
        val drain = runBlocking { session.app.inventory.items() }.single { it.name == "Drain cleaner" }
        assertEquals(drain.id, runBlocking { session.app.inventory.regions(c.photo) }.single().itemId)
    }

    /** camera.md "For the build": New photo on a photo with marks asks first; Replace photo goes on to the camera. */
    @Test
    fun replacingAMarkedPhotoAsksFirst() {
        val c = cabinet(marked = true, outdated = true)
        open(Route.Place(c.place))
        waitFor("place-flag-new")
        node("place-flag-new").performScrollTo().performClick()
        waitFor("replace-dialog")
        node("replace-body").assertTextEquals("Its mark goes with it; mark the item again on the new one.")
        node("replace-keep").performClick()
        waitGone("replace-dialog")
        assertEquals(Route.Place(c.place), session.nav.stack.value.last())
        node("place-flag-new").performClick()
        waitFor("replace-confirm")
        node("replace-confirm").assertTextContains("Replace photo", substring = true).performClick()
        waitFor("camera-screen")
        assertEquals(Route.Camera(null, c.place, replacing = c.photo), session.nav.stack.value.last())
    }
}
