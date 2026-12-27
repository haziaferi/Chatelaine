package com.hazia.chatelaine.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.Fields
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.io.bytesSource
import com.hazia.chatelaine.ui.item.ItemPageState
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.photo.PhotoAdded
import com.hazia.chatelaine.ui.photo.PhotoFakeFiles
import com.hazia.chatelaine.ui.place.FrameBox
import com.hazia.chatelaine.ui.place.PlacePageState
import com.hazia.chatelaine.ui.place.PlaceSheet
import java.io.File
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * What fails as its screen is left, too late for that screen to say it: the session says it ([LateFailures]), and the app
 * shows it at the foot of the screen now showing (look.md, "A failure after its screen has gone").
 */
@OptIn(ExperimentalTestApi::class)
class LateFailureTest {

    private class Fixture(
        val real: LocalAppData, val app: GatedApp, val fields: FailingFields, val files: PhotoFakeFiles, val session: AppSession,
        val scope: CoroutineScope,
    )

    private val ItemPageState.photosFailed get() = photoNotes.count
    private val PlacePageState.photosFailed get() = photoNotes.count

    private fun withSession(check: suspend Fixture.() -> Unit) = withApp { real, scope ->
        val app = GatedApp(real)
        val fields = FailingFields(app)
        val files = PhotoFakeFiles()
        val settings = FileSettingsStore(File(testDir(), "$LOCAL_DIR/settings.json"))
        Fixture(real, app, fields, files, AppSession(fields, settings, scope, deviceTag = "en-GB", files = files), scope).check()
    }

    private suspend fun Fixture.said(): LateFailure = session.late.waiting.await { it.isNotEmpty() }.single()

    /** The next picture is [bytes]: counted down once it is being read, then read on only once the test says so. */
    private fun Fixture.slowPicture(bytes: String): Pair<CountDownLatch, CountDownLatch> {
        val entered = CountDownLatch(1)
        val hold = CountDownLatch(1)
        files.next = bytes.toByteArray()
        files.onShrink = { entered.countDown(); hold.await() }
        return entered to hold
    }

    /** The next picture is no picture, and is read only once the test says so. */
    private fun Fixture.slowBadPicture(): CountDownLatch {
        files.next = "text, not a picture".toByteArray()
        return CountDownLatch(1).also { hold -> files.onShrink = { hold.await() } }
    }

    /** A photo picked on an item's page, the page left while it is still read. */
    @Test
    fun aPhotoNotAddedAfterTheItemPageIsSaid() = withSession {
        val bleach = real.inventory.addItem("Bleach")
        val page = session.itemPage(bleach)
        page.state.await { !it.loading }
        val hold = slowBadPicture()
        page.save { addPhotoFromPicker() }
        session.closeItemPage(bleach)
        assertTrue(session.late.waiting.value.isEmpty())
        hold.countDown()
        assertEquals(PhotoAdded.NotAPicture, assertIs<LateFailure.Photo>(said()).result)
        assertNull(session.openItemPage, "nothing on the page is unsaved: it does not come back")
        assertTrue(session.unsavedItems.value.isEmpty())
    }

    /** The same on a place's page. */
    @Test
    fun aPhotoNotAddedAfterThePlacePageIsSaid() = withSession {
        val cabinet = real.inventory.addPlace("Cabinet")
        val page = session.placePage(cabinet)
        page.state.await { !it.loading }
        val hold = slowBadPicture()
        page.save { addPhotoFromPicker() }
        session.closePlacePage(page)
        hold.countDown()
        assertEquals(PhotoAdded.NotAPicture, assertIs<LateFailure.Photo>(said()).result)
    }

    /** One the page has said already is not said again. */
    @Test
    fun aPhotoFailureSeenOnThePageIsNotSaidAgain() = withSession {
        val bleach = real.inventory.addItem("Bleach")
        val page = session.itemPage(bleach)
        page.state.await { !it.loading }
        files.next = "text, not a picture".toByteArray()
        page.save { addPhotoFromPicker() }
        page.photoNoticeShown(page.state.await { it.photosFailed == 1 }.photosFailed)
        session.closeItemPage(bleach)
        session.itemPageSettles.await { it == 1 }
        assertTrue(session.late.waiting.value.isEmpty())
    }

    /** A place's page has no way back with what was typed (an item's has): what was not saved is said, by its name. */
    @Test
    fun aPlaceNotSavedAsItIsLeftIsSaid() = withSession {
        val cabinet = real.inventory.addPlace("Cabinet")
        val page = session.placePage(cabinet)
        page.state.await { it.place != null }
        page.editNotes("Behind the door")
        app.failing = true
        session.closePlacePage(page)
        assertEquals("Cabinet", assertIs<LateFailure.NotSaved>(said()).name)
        app.failing = false
    }

    /** A save under way that fails as the page is left, and goes through as the page ends, lost nothing. */
    @Test
    fun aPlaceSavedAtTheSecondTryIsNotSaid() = withSession {
        val cabinet = real.inventory.addPlace("Cabinet")
        val page = session.placePage(cabinet)
        page.state.await { it.place != null }
        page.editNotes("Behind the door")
        val failing = GatedApp.Gate(fail = true).also { app.gate = it }
        page.save { commitNotes() }
        failing.awaitEntered()
        val end = scope.async { page.finish() }
        app.gate = null
        failing.open.countDown()
        assertTrue(end.await())
        assertEquals(1, page.state.value.failures)
        assertEquals("Behind the door", real.inventory.getPlace(cabinet)?.notes)
    }

    /** The same with a save that the end does not wait for (the window that lost the focus): what counts is what is left. */
    @Test
    fun aPlaceWhoseOtherSaveFailedMeanwhileIsNotSaid() = withSession {
        val cabinet = real.inventory.addPlace("Cabinet")
        val page = session.placePage(cabinet)
        page.state.await { it.place != null }
        page.editNotes("Behind the door")
        val failing = GatedApp.Gate(fail = true).also { app.gate = it }
        val other = scope.async { page.saveDrafts() }
        failing.awaitEntered()
        val end = scope.async { page.finish() }
        delay(100) // the end waits for its turn to save
        app.gate = null
        failing.open.countDown()
        other.await()
        assertTrue(end.await())
        assertEquals("Behind the door", real.inventory.getPlace(cabinet)?.notes)
    }

    /** A change that failed under an open sheet, whose bar the sheet covers, has not been seen. */
    @Test
    fun aFailureUnderASheetIsSaid() = withSession {
        val cabinet = real.inventory.addPlace("Cabinet")
        val page = session.placePage(cabinet)
        page.state.await { it.place != null }
        page.openSheet(PlaceSheet.NewItem)
        app.failing = true
        page.clearOutdated()
        app.failing = false
        page.drawn(page.state.value)
        session.closePlacePage(page)
        assertEquals("Cabinet", assertIs<LateFailure.NotSaved>(said()).name)
    }

    /** Add in the sheet failed, unseen under it, and pressed again it saved: there is nothing left to say, then or later. */
    @Test
    fun aSheetsSecondTryThatSavesEndsTheFirstOnesFailure() = withSession {
        val cabinet = real.inventory.addPlace("Cabinet")
        val page = session.placePage(cabinet)
        page.state.await { it.place != null }
        page.openSheet(PlaceSheet.NewPlace)
        page.editDraft("Shelf")
        app.failing = true
        assertEquals(null, page.submitDraft())
        page.drawn(page.state.value)
        assertTrue(page.state.value.failed)
        app.failing = false
        assertTrue(page.submitDraft() != null)
        assertTrue(!page.state.value.failed)
        assertTrue(page.finish())
    }

    /** Another change saved meanwhile is no such try: the first one is still not saved, and is said. */
    @Test
    fun anotherChangeSavedLeavesTheFailureToBeSaid() = withSession {
        val cabinet = real.inventory.addPlace("Cabinet")
        val page = session.placePage(cabinet)
        page.state.await { it.place != null }
        page.openSheet(PlaceSheet.NewPlace)
        page.editDraft("Shelf")
        app.failing = true
        assertEquals(null, page.submitDraft())
        app.failing = false
        page.clearOutdated()
        assertTrue(page.state.value.failed)
        assertTrue(!page.finish())
    }

    /** The same in an item's photo view: Still right, pressed again, saved. */
    @Test
    fun aPhotoViewsSecondTryThatSavesEndsTheFirstOnesFailure() = withSession {
        val bleach = real.inventory.addItem("Bleach")
        real.photos.add(bleach, null, bytesSource("a picture".toByteArray()))
        real.inventory.setPhotoOutdated(bleach, true)
        val page = session.itemPage(bleach)
        page.state.await { it.photos.size == 1 }
        page.openPhoto(0)
        app.failing = true
        page.clearOutdated()
        page.drawn(page.state.value)
        app.failing = false
        page.clearOutdated()
        assertEquals(null, page.state.value.failure)
        assertTrue(page.finish())
    }

    /** Replace… in the photo view: a file that is no picture, then one that is. The first has nothing left to say. */
    @Test
    fun aReplacedPhotosSecondTryEndsTheFirstOnesNotice() = withSession {
        val bleach = real.inventory.addItem("Bleach")
        val photo = real.photos.add(bleach, null, bytesSource("a picture".toByteArray()))
        val page = session.itemPage(bleach)
        page.state.await { it.photos.size == 1 }
        page.openPhoto(0)
        files.next = "text, not a picture".toByteArray()
        assertEquals(PhotoAdded.NotAPicture, page.addPhotoFromPicker(photo))
        files.next = "a picture".toByteArray()
        assertEquals(PhotoAdded.Added, page.addPhotoFromPicker(photo))
        page.closePhoto()
        assertEquals(null, page.state.value.photoNotes.notice)
        session.closeItemPage(bleach)
        session.itemPageSettles.await { it == 1 }
        assertTrue(session.late.waiting.value.isEmpty())
    }

    /** Of two photos, the second replaced is no second try at the first: that one's notice is there once the view closes. */
    @Test
    fun anotherPhotoReplacedLeavesTheFirstOnesNotice() = withSession {
        val bleach = real.inventory.addItem("Bleach")
        val first = real.photos.add(bleach, null, bytesSource("a picture".toByteArray()))
        val second = real.photos.add(bleach, null, bytesSource("another picture".toByteArray()))
        val page = session.itemPage(bleach)
        page.state.await { it.photos.size == 2 }
        page.openPhoto(0)
        files.next = "text, not a picture".toByteArray()
        assertEquals(PhotoAdded.NotAPicture, page.addPhotoFromPicker(first))
        files.next = "a third picture".toByteArray()
        assertEquals(PhotoAdded.Added, page.addPhotoFromPicker(second))
        page.closePhoto()
        assertEquals(PhotoAdded.NotAPicture, page.state.value.photoNotes.notice)
        session.closeItemPage(bleach)
        assertEquals(PhotoAdded.NotAPicture, assertIs<LateFailure.Photo>(said()).result)
    }

    /** A delete that could not even look at what the place holds has not deleted it: said, as any change not saved. */
    @Test
    fun aPlaceNotDeletedAsItsPageIsLeftIsSaid() = withSession {
        val cabinet = real.inventory.addPlace("Cabinet")
        val page = session.placePage(cabinet)
        page.state.await { it.place != null }
        page.requestDelete()
        page.setTyped(page.state.value.word)
        app.failing = true
        page.save { confirmDelete() }
        session.closePlacePage(page)
        assertEquals("Cabinet", assertIs<LateFailure.NotSaved>(said()).name)
        app.failing = false
        assertTrue(real.inventory.getPlace(cabinet) != null)
    }

    /** Places' own panel over the pane hides the photos' line too: not seen until the panel is closed. */
    @Test
    fun aPhotoNoticeUnderPlacesPanelIsNotSeen() = withSession {
        val session = session
        val cabinet = real.inventory.addPlace("Cabinet")
        files.next = "text, not a picture".toByteArray()
        runComposeUiTest {
            setContent { ChatelaineApp(session) }
            waitUntil(timeoutMillis = 5_000) { exists("search-screen") }
            runOnIdle { session.nav.open(Route.Places) }
            waitUntil(timeoutMillis = 5_000) { exists("place-new") }
            runOnIdle { session.places.open(cabinet) }
            waitUntil(timeoutMillis = 5_000) { exists("place-pane") }
            onNodeWithTag("place-new").performClick()
            waitUntil(timeoutMillis = 5_000) { exists("places-panel") }
            val page = session.placePage(cabinet)
            runOnIdle { page.save { addPhotoFromPicker() } }
            waitUntil(timeoutMillis = 5_000) { exists("photo-notice") }
            waitForIdle()
            assertEquals(1, page.state.value.photoNotes.unseen.size)
            window().performKeyInput { pressKey(Key.Escape) }
            waitUntil(timeoutMillis = 5_000) { !exists("places-panel") }
            waitForIdle()
            assertTrue(page.state.value.photoNotes.unseen.isEmpty())
        }
    }

    /** Two photos at once: the one not added is said, though the other is added after it. */
    @Test
    fun aPhotoNotAddedIsSaidThoughTheNextOneIs() = withSession {
        val bleach = real.inventory.addItem("Bleach")
        val page = session.itemPage(bleach)
        page.state.await { !it.loading }
        val (bad, badHeld) = slowPicture("text, not a picture")
        page.save { addPhotoFromPicker() }
        bad.await()
        val (good, goodHeld) = slowPicture("a picture")
        page.save { addPhotoFromPicker() }
        good.await()
        session.closeItemPage(bleach)
        badHeld.countDown()
        page.state.await { it.photosFailed == 1 }
        goodHeld.countDown()
        assertEquals(PhotoAdded.NotAPicture, assertIs<LateFailure.Photo>(said()).result)
        assertEquals(1, real.photos.of(bleach).size)
    }

    /** Two photos not added are two, from a place's page as from an item's. */
    @Test
    fun twoPhotosNotAddedAreBothSaid() = withSession {
        val cabinet = real.inventory.addPlace("Cabinet")
        val page = session.placePage(cabinet)
        page.state.await { it.place != null }
        val held = List(2) {
            val (entered, held) = slowPicture("text, not a picture")
            page.save { addPhotoFromPicker() }
            entered.await()
            held
        }
        session.closePlacePage(page)
        held.forEach { it.countDown() }
        assertEquals(2, session.late.waiting.await { it.size == 2 }.count { it is LateFailure.Photo })
    }

    /** A place deleted while its photo was still read: there is nothing to try again on, so nothing is said. */
    @Test
    fun aPhotoOfADeletedPlaceIsNotSaid() = withSession {
        val cabinet = real.inventory.addPlace("Cabinet")
        val page = session.placePage(cabinet)
        page.state.await { it.place != null }
        val (entered, held) = slowPicture("a picture")
        page.save { addPhotoFromPicker() }
        entered.await()
        real.inventory.deletePlace(cabinet)
        page.state.await { it.gone }
        session.closePlacePage(page)
        held.countDown()
        page.finish()
        delay(200) // the page's own end has run too
        assertEquals(1, page.state.value.photosFailed)
        assertTrue(session.late.waiting.value.isEmpty())
    }

    /** Use photo, then the camera closed while it says that it is saving. */
    @Test
    fun aShotNotAddedAfterTheCameraIsSaid() = withSession {
        val camera = session.camera(Route.Camera(real.inventory.addItem("Bleach"), null))
        camera.allowed()
        val hold = slowBadPicture()
        camera.shot(files.next!!)
        camera.save { use() }
        session.closeCamera(camera)
        assertTrue(session.late.waiting.value.isEmpty())
        hold.countDown()
        assertEquals(PhotoAdded.NotAPicture, assertIs<LateFailure.Photo>(said()).result)
    }

    /** A gallery photo not added after the shot taken meanwhile was: the camera has closed with that one. */
    @Test
    fun aGalleryPhotoNotAddedAfterAShotIsSaid() = withSession {
        val bleach = real.inventory.addItem("Bleach")
        val camera = session.camera(Route.Camera(bleach, null))
        camera.allowed()
        val (entered, held) = slowPicture("text, not a picture")
        camera.save { fromGallery() }
        entered.await()
        files.onShrink = {}
        camera.shot("a picture".toByteArray())
        assertEquals(PhotoAdded.Added, camera.use())
        session.closeCamera(camera)
        held.countDown()
        assertEquals(PhotoAdded.NotAPicture, assertIs<LateFailure.Photo>(said()).result)
    }

    /** A mark being saved as the marking screen is left. */
    @Test
    fun aMarkNotSavedAsItsScreenIsLeftIsSaid() = withSession {
        val cabinet = real.inventory.addPlace("Cabinet")
        val pins = real.inventory.addItem("Pins", cabinet)
        real.photos.add(null, cabinet, bytesSource("a picture".toByteArray()))
        val marking = session.regions(cabinet)
        marking.state.await { it.photo != null }
        marking.drawFrame(FrameBox(0.1, 0.1, 0.2, 0.2))
        marking.pick(pins)
        val failing = GatedApp.Gate(fail = true).also { app.gate = it }
        marking.save { confirm() }
        failing.awaitEntered()
        session.closeRegions(marking)
        failing.open.countDown()
        assertEquals("Cabinet", assertIs<LateFailure.NotSaved>(said()).name)
        app.gate = null
    }

    /** One the camera has said, back on its review, is not said again when the camera is closed. */
    @Test
    fun aShotRefusedOnTheCameraIsNotSaidAgain() = withSession {
        val camera = session.camera(Route.Camera(real.inventory.addItem("Bleach"), null))
        camera.allowed()
        camera.shot("text, not a picture".toByteArray())
        camera.use()
        camera.drawn(camera.state.value)
        assertNull(camera.unseenFailure())
    }

    /** A field's name that could not be saved, Fields left meanwhile. */
    @Test
    fun aFieldNotSavedAsFieldsIsLeftIsSaid() = withSession {
        val size = real.fields.define("Size", FieldType.TEXT)
        val model = session.fields
        model.open(size)
        model.state.await { it.page != null }
        model.setName("Length")
        fields.failing = true
        model.left()
        assertNull(assertIs<LateFailure.NotSaved>(said()).name)
        assertTrue(!model.state.value.failed, "said once: not again on the next visit")
    }

    /** A name refused while the list's foot still shows a failed write: that line hid it, so it has not been seen. */
    @Test
    fun aNameRefusedBehindAnotherLineIsSaid() = withSession {
        real.fields.define("Brand", FieldType.TEXT)
        val size = real.fields.define("Size", FieldType.CHOICE)
        val model = session.fields
        model.open(size)
        model.state.await { it.page != null }
        fields.failing = true
        model.setMulti(true)
        fields.failing = false
        model.setName("Brand")
        model.open(null)
        val both = model.state.await { it.refused != null }
        assertTrue(both.failed)
        model.drawn(both)
        model.left()
        assertEquals("Brand", assertIs<LateFailure.NameTaken>(said()).refused.taken)
    }

    /** A name not saved the first time, unseen (the app in the background), and saved the second: nothing to say. */
    @Test
    fun aNameSavedAtTheSecondTryIsNotSaid() = withSession {
        val size = real.fields.define("Size", FieldType.TEXT)
        val model = session.fields
        model.open(size)
        model.state.await { it.page != null }
        model.setName("Length")
        fields.failing = true
        model.saveDrafts()
        assertTrue(model.state.value.failed)
        fields.failing = false
        model.commitName()
        assertTrue(!model.state.value.failed)
        model.left()
        model.commitPage() // its end has run
        assertEquals("Length", real.fields.getDef(size)?.name)
        assertTrue(session.late.waiting.value.isEmpty())
    }

    /** A new field's taken name that came as its form went, before it was drawn. */
    @Test
    fun aTakenNameNotYetDrawnIsSaidAsItsFormGoes() = withSession {
        real.fields.define("Brand", FieldType.TEXT)
        val model = session.fields
        suspend fun refuse() {
            model.startNew()
            model.setDraftName("Brand")
            model.pickType(FieldType.TEXT)
            assertEquals(null, model.addField())
            assertEquals("Brand", model.state.value.draft?.nameTaken)
        }
        refuse()
        model.closeNew()
        assertEquals("Brand", assertIs<LateFailure.NewFieldTaken>(said()).taken)
        session.late.close(session.late.waiting.value.single())
        refuse()
        model.left()
        assertEquals("Brand", assertIs<LateFailure.NewFieldTaken>(said()).taken)
        session.late.close(session.late.waiting.value.single())
        refuse()
        model.nameTakenShown()
        model.closeNew()
        assertTrue(session.late.waiting.value.isEmpty())
    }

    private fun ComposeUiTest.exists(tag: String) =
        onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /** The bar is under the screen, over nothing of it; its Close brings the next one, then the whole screen back. */
    @Test
    fun theBarSitsUnderTheScreenUntilClosed() = withSession {
        val session = session
        runComposeUiTest {
            setContent { ChatelaineApp(session) }
            waitUntil(timeoutMillis = 5_000) { exists("search-screen") }
            val whole = onNodeWithTag("search-screen").getBoundsInRoot()
            runOnIdle {
                session.late.say(LateFailure.Photo(PhotoAdded.Failed))
                session.late.say(LateFailure.NotSaved("Cabinet"))
            }
            waitUntil(timeoutMillis = 5_000) { exists("late-failed-text") }
            onNodeWithTag("late-failed-text", useUnmergedTree = true).assertTextEquals("Couldn’t add the photo. Try again.")
            val screen = onNodeWithTag("search-screen").getBoundsInRoot()
            assertTrue(screen.bottom <= onNodeWithTag("late-failed-text", useUnmergedTree = true).getBoundsInRoot().top)
            assertEquals(whole.top, screen.top)
            // Another screen shows it too, until it is closed.
            runOnIdle { session.nav.open(Route.Tags) }
            waitForIdle()
            onNodeWithTag("late-failed-close").performClick()
            waitForIdle()
            onNodeWithTag("late-failed-text", useUnmergedTree = true).assertTextEquals("Couldn’t save changes to “Cabinet”.")
            onNodeWithTag("late-failed-close").performClick()
            runOnIdle { session.nav.back() }
            waitUntil(timeoutMillis = 5_000) { exists("search-screen") }
            assertTrue(!exists("late-failed-text"))
            assertEquals(whole, onNodeWithTag("search-screen").getBoundsInRoot())
        }
    }

    /**
     * The keyboard reaches Close (Tab goes on from the screen's last control), and the screen, which else takes the keys
     * back, leaves them there. Closed, they are the screen's again: Esc goes back.
     */
    @Test
    fun theBarIsClosedFromTheKeyboard() = withSession {
        val session = session
        runComposeUiTest {
            setContent { ChatelaineApp(session) }
            waitUntil(timeoutMillis = 5_000) { exists("search-screen") }
            runOnIdle { session.nav.open(Route.Settings) }
            waitUntil(timeoutMillis = 5_000) { exists("settings-screen") }
            runOnIdle { session.late.say(LateFailure.NotSaved("Cabinet")) }
            waitUntil(timeoutMillis = 5_000) { exists("late-failed-close") }
            tabTo("late-failed-close")
            window().performKeyInput { pressKey(Key.Enter) }
            waitUntil(timeoutMillis = 5_000) { !exists("late-failed-text") }
            assertEquals(Route.Settings, session.nav.stack.value.last())
            window().performKeyInput { pressKey(Key.Escape) }
            waitUntil(timeoutMillis = 5_000) { session.nav.stack.value.last() == Route.Search }
            // Esc on Close closes the line, not the screen.
            runOnIdle { session.nav.open(Route.Settings); session.late.say(LateFailure.NotSaved("Cabinet")) }
            waitUntil(timeoutMillis = 5_000) { exists("late-failed-close") && exists("settings-screen") }
            tabTo("late-failed-close")
            window().performKeyInput { pressKey(Key.Escape) }
            waitUntil(timeoutMillis = 5_000) { !exists("late-failed-text") }
            assertEquals(Route.Settings, session.nav.stack.value.last())
        }
    }

    /** The window itself, not a tip over it. */
    private fun ComposeUiTest.window() = onAllNodes(isRoot()).onFirst()

    private fun ComposeUiTest.focused(tag: String) =
        onNodeWithTag(tag).fetchSemanticsNode().config.getOrElse(SemanticsProperties.Focused) { false }

    private fun ComposeUiTest.tabTo(tag: String) {
        repeat(60) {
            window().performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
            if (focused(tag)) return
        }
        error("Tab never reached $tag")
    }

    /** Pressed with the mouse while a question is open, Close leaves the keys with the question: Esc still means Keep it. */
    @Test
    fun closingTheBarLeavesAnOpenQuestionItsKeys() = withSession {
        val session = session
        val size = real.fields.define("Size", FieldType.TEXT)
        runComposeUiTest {
            setContent { ChatelaineApp(session) }
            waitUntil(timeoutMillis = 5_000) { exists("search-screen") }
            runOnIdle { session.nav.open(Route.Settings); session.nav.open(Route.Fields); session.fields.open(size) }
            waitUntil(timeoutMillis = 5_000) { exists("field-delete") }
            onNodeWithTag("field-delete").performClick()
            waitUntil(timeoutMillis = 5_000) { exists("delete-keep") && focused("delete-keep") }
            runOnIdle { session.late.say(LateFailure.NotSaved("Cabinet")) }
            waitUntil(timeoutMillis = 5_000) { exists("late-failed-close") }
            onNodeWithTag("late-failed-close").performMouseInput { click() }
            waitUntil(timeoutMillis = 5_000) { !exists("late-failed-text") }
            waitForIdle()
            assertTrue(focused("delete-keep"))
            window().performKeyInput { pressKey(Key.Escape) }
            waitUntil(timeoutMillis = 5_000) { !exists("delete-dialog") }
            assertEquals(Route.Fields, session.nav.stack.value.last())
        }
    }

    /** The notice of a photo not added is by the photos, at the top of the page: scrolled away, it has not been seen. */
    private fun noticeSaid(scrolled: Boolean) = withSession {
        val session = session
        val bleach = real.inventory.addItem("Bleach")
        real.inventory.setNotes(bleach, List(80) { "Line $it" }.joinToString("\n"))
        files.next = "text, not a picture".toByteArray()
        runComposeUiTest {
            setContent { ChatelaineApp(session) }
            waitUntil(timeoutMillis = 5_000) { exists("search-screen") }
            runOnIdle { session.search.showInPane(bleach) }
            waitUntil(timeoutMillis = 5_000) { exists("item-delete") }
            if (scrolled) onNodeWithTag("field-add").performScrollTo()
            val page = session.openItemPage!!
            runOnIdle { page.save { addPhotoFromPicker() } }
            waitUntil(timeoutMillis = 5_000) { exists("photo-notice") }
            waitForIdle()
            onNodeWithTag("item-close").performClick()
            waitUntil(timeoutMillis = 5_000) { session.itemPageSettles.value == 1 }
            waitForIdle()
            assertEquals(scrolled, exists("late-failed-text"))
        }
    }

    @Test
    fun aPhotoNoticeScrolledAwayIsSaidLater() = noticeSaid(scrolled = true)

    @Test
    fun aPhotoNoticeInViewIsNotSaidAgain() = noticeSaid(scrolled = false)
}
