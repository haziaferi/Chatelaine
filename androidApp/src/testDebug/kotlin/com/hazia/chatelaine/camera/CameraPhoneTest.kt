package com.hazia.chatelaine.camera

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.test.core.app.ApplicationProvider
import com.hazia.chatelaine.ChatelaineApplication
import com.hazia.chatelaine.MainActivity
import com.hazia.chatelaine.data.io.bytesSource
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.camera.CameraModel
import com.hazia.chatelaine.ui.camera.CameraState
import com.hazia.chatelaine.ui.camera.CameraView
import com.hazia.chatelaine.ui.nav.Route
import android.Manifest
import android.content.pm.ActivityInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The phone's photo sources and camera (docs/design/camera.md, item.md P11), in the app as it starts. Robolectric runs
 * no camera: the permission is refused here, and the screen is driven through its model.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CameraPhoneTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val session: AppSession by lazy {
        val app = ApplicationProvider.getApplicationContext<ChatelaineApplication>()
        shadowOf(app).denyPermissions(Manifest.permission.CAMERA)
        runBlocking { withTimeout(10_000) { app.session.filterNotNull().first() } }
    }

    private fun exists(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun waitGone(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun bleach(photos: Int = 0): String = runBlocking {
        val id = session.app.inventory.addItem("Bleach")
        repeat(photos) { n -> session.app.photos.add(id, null, bytesSource(ByteArray(3000) { (it * (n + 3)).toByte() })) }
        id
    }

    private fun open(route: Route) = compose.runOnUiThread { session.nav.open(route) }

    /** The camera, at once after a tap on [tag]'s button, for [camera], with [shows]; back is [page], no photo open. */
    private fun assertOpensTheCamera(tag: String, camera: Route.Camera, page: Route, shows: () -> Unit = {}) {
        waitFor(tag)
        node(tag).performClick()
        waitFor("camera-screen")
        assertEquals(camera, session.nav.stack.value.last())
        shows()
        back()
        waitGone("camera-screen")
        assertEquals(page, session.nav.stack.value.last())
        compose.waitForIdle()
        assertFalse(exists("sheet-title") || exists("photo-view"))
    }

    /** P11: Add photo opens the camera at once, with Gallery beside the shutter; back is the item. */
    @Test
    fun addPhotoOpensTheCamera() {
        val id = bleach()
        open(Route.Item(id))
        waitFor("item-photo-add")
        node("item-photo-add").performScrollTo().assertTextContains("Add photo", substring = true)
        val camera = Route.Camera(id, null)
        // All in one opening: in Robolectric the permission question stays open, and Android refuses a second one meanwhile.
        assertOpensTheCamera("item-photo-add", camera, Route.Item(id)) {
            waitFor("camera-gallery")
            node("camera-gallery").assertTextContains("Gallery", substring = true)
            // The name comes once it is read.
            compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("camera-title").assertTextEquals("Photo of Bleach") }.isSuccess }
            // Not allowed, the gallery is still there.
            session.camera(camera).refused()
            waitFor("camera-denied-gallery")
        }
    }

    /** camera.md decision 5: New photo does the same; on the item's page it adds one, in the photo view it replaces that one. */
    @Test
    fun newPhotoOfAnItemOpensTheCamera() {
        val id = bleach(photos = 1)
        val photo = runBlocking {
            session.app.inventory.setPhotoOutdated(id, true)
            session.app.photos.of(id).single().id
        }
        open(Route.Item(id))
        waitFor("item-flag-new")
        node("item-flag-new").performScrollTo()
        assertOpensTheCamera("item-flag-new", Route.Camera(id, null), Route.Item(id))
        node("item-photo-0").performScrollTo().performClick()
        assertOpensTheCamera("photo-flag-new", Route.Camera(id, null, replacing = photo), Route.Item(id))
    }

    /** place.md decision 12: the same on a place, whose one photo a new one replaces. */
    @Test
    fun aPlacesPhotoOpensTheCamera() {
        val place = runBlocking { session.app.inventory.addPlace("Cabinet") }
        open(Route.Place(place))
        waitFor("place-photo-add")
        node("place-photo-add").performScrollTo()
        assertOpensTheCamera("place-photo-add", Route.Camera(null, place), Route.Place(place))

        val photo = runBlocking {
            session.app.photos.add(null, place, bytesSource(ByteArray(3000) { (it * 3).toByte() }))
            session.app.inventory.setPhotoOutdated(place, true)
            session.app.photos.of(place).single().id
        }
        waitFor("place-flag-new")
        node("place-flag-new").performScrollTo()
        assertOpensTheCamera("place-flag-new", Route.Camera(null, place, replacing = photo), Route.Place(place))
        node("place-photo").performScrollTo().performClick()
        assertOpensTheCamera("photo-flag-new", Route.Camera(null, place, replacing = photo), Route.Place(place))
    }

    /** Decision 3: the camera refused says so, with Open settings and Add from gallery; never a crash. */
    @Test
    fun theRefusedCameraShowsWhyAndTheWayOn() {
        val id = bleach()
        val route = Route.Camera(id, null)
        open(Route.Item(id))
        waitFor("item-photo-add")
        open(route)
        waitFor("camera-screen")
        session.camera(route).refused()
        waitFor("camera-denied-title")
        node("camera-denied-title").assertTextEquals("The camera is off for Chatelaine")
        node("camera-denied-body").assertTextContains("allow the camera in the phone’s settings", substring = true)
        node("camera-denied-settings").assertTextContains("Open settings", substring = true)
        node("camera-denied-gallery").assertTextContains("Add from gallery", substring = true)
        assertFalse(exists("camera-shutter"))
        assertEquals(CameraView.Denied, session.camera(route).state.value.view)
        node("camera-close").assertHeightIsEqualTo(48.dp).assertWidthIsEqualTo(48.dp).performClick()
        waitGone("camera-screen")
    }

    /** Decision 2: a shot handed to the camera shows for review, with Retake and Use photo; it stays over a new screen. */
    @Test
    fun aShotShowsForReview() {
        val id = bleach()
        val route = Route.Camera(id, null)
        open(Route.Item(id))
        waitFor("item-photo-add")
        open(route)
        waitFor("camera-screen")
        // A shot handed over as CameraX would (the viewfinder itself cannot run here).
        val model = session.camera(route)
        model.shot(ByteArray(10) { 1 })
        waitFor("camera-use")
        node("camera-use").assertTextContains("Use photo", substring = true)
        node("camera-retake").assertTextContains("Retake", substring = true)
        assertTrue(exists("camera-still"))
        compose.activityRule.scenario.recreate()
        waitFor("camera-use")
        node("camera-retake").performClick()
        waitGone("camera-use")
    }

    /** Decision 4: a thumbnail opens the photo full size, with back; one photo is titled with the name. */
    @Test
    fun aThumbnailOpensThePhoto() {
        val id = bleach(photos = 1)
        open(Route.Item(id))
        waitFor("item-photo-0")
        node("item-photo-0").performClick()
        waitFor("photo-view")
        node("photo-title").assertTextEquals("Bleach")
        assertTrue(exists("photo-back"))
        node("photo-delete").assertTextContains("Delete photo…", substring = true)
        back()
        waitGone("photo-view")
        assertEquals(Route.Item(id), session.nav.stack.value.last())
    }

    /** The words of [tag]'s button are all drawn, on one line or more, none broken in two. */
    private fun assertNotCut(tag: String, at: String) {
        val results = mutableListOf<TextLayoutResult>()
        compose.runOnUiThread { node(tag).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(results) }
        val text = results.single()
        val words = text.layoutInput.text.text
        assertFalse("“$words” is cut $at", text.didOverflowHeight)
        for (line in 0 until text.lineCount) {
            assertTrue("“$words” is cut $at", text.getLineRight(line) <= text.layoutInput.constraints.maxWidth)
            val end = text.getLineEnd(line)
            assertTrue("“$words” is broken in a word $at", end == words.length || words[end - 1] == ' ')
        }
    }

    /** Beside or above the [other], and inside the 360 dp screen. */
    private fun DpRect.clearOf(other: DpRect) = left >= 0.dp && right <= 360.dp &&
        (right <= other.left || left >= other.right || bottom <= other.top || top >= other.bottom)

    /**
     * Decisions 1 and 2 on a narrow phone in Italian, also at larger text: the shutter in the middle, its neighbours
     * clear of it and whole; then "Rifai" clear of "Usa la foto".
     */
    private fun assertButtonsClear(scale: Float) {
        runBlocking { session.settings.update { it.copy(language = "it") } }
        val route = Route.Camera(bleach(), null)
        RuntimeEnvironment.setFontScale(scale)
        compose.activityRule.scenario.recreate()
        open(route)
        waitFor("camera-shutter")
        val flash = node("camera-flash").getUnclippedBoundsInRoot()
        val shutter = node("camera-shutter").getUnclippedBoundsInRoot()
        val gallery = node("camera-gallery").getUnclippedBoundsInRoot()
        assertTrue("flash $flash, shutter $shutter at ×$scale", flash.clearOf(shutter))
        assertTrue("gallery $gallery, shutter $shutter at ×$scale", gallery.clearOf(shutter) && gallery.clearOf(flash))
        assertEquals("in the middle at ×$scale", 180f, (shutter.left + shutter.right).value / 2, 1f)
        assertNotCut("camera-flash", "at ×$scale")
        assertNotCut("camera-gallery", "at ×$scale")

        session.camera(route).shot(ByteArray(10) { 1 })
        waitFor("camera-use")
        val retake = node("camera-retake").getUnclippedBoundsInRoot()
        val use = node("camera-use").getUnclippedBoundsInRoot()
        assertTrue(
            "retake $retake, use $use at ×$scale",
            retake.clearOf(use),
        )
        assertNotCut("camera-retake", "at ×$scale")
        assertNotCut("camera-use", "at ×$scale")
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun theCamerasButtonsStayClear() = assertButtonsClear(1f)

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun theCamerasButtonsStayClearAtLargerText() = assertButtonsClear(1.3f)

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun theCamerasButtonsStayClearAtDoubleText() = assertButtonsClear(2f)

    /** Dark in both themes: the phone's clock and battery are light over the camera, and as before once it closes. */
    @Test
    fun theStatusIconsAreLightOverTheCamera() {
        fun darkIcons() = compose.runOnUiThread {
            compose.activity.window.let { WindowCompat.getInsetsController(it, it.decorView).isAppearanceLightStatusBars }
        }
        val id = bleach()
        open(Route.Item(id))
        waitFor("item-photo-add")
        assertTrue("dark icons on the light page", darkIcons())
        open(Route.Camera(id, null))
        waitFor("camera-screen")
        compose.waitForIdle()
        assertFalse("light icons on the dark camera", darkIcons())
        back()
        waitGone("camera-screen")
        compose.waitForIdle()
        assertTrue("dark icons again", darkIcons())
    }

    /** A shot that could not be added is said on the review; seen there, it is not said again once the camera is closed. */
    @Test
    fun aRefusedShotIsSaidOnce() {
        val route = Route.Camera(bleach(), null)
        open(route)
        waitFor("camera-shutter")
        val model = session.camera(route)
        model.shot("text, not a picture".toByteArray())
        waitFor("camera-use")
        node("camera-use").performClick()
        waitFor("camera-failed-text")
        back()
        waitGone("camera-screen")
        assertEquals(1, model.state.value.failures)
        Thread.sleep(200) // the camera's own end has run
        compose.waitForIdle()
        assertFalse(exists("late-failed-text"))
    }

    /** Turning the phone lays the screen out again without starting it anew, which would close the camera mid-shot. */
    @Test
    fun turningThePhoneKeepsTheActivity() {
        val info = compose.activity.packageManager.getActivityInfo(compose.activity.componentName, 0)
        val turn = ActivityInfo.CONFIG_ORIENTATION or ActivityInfo.CONFIG_SCREEN_SIZE or
            ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE or ActivityInfo.CONFIG_SCREEN_LAYOUT
        assertEquals(turn, info.configChanges and turn)
    }

    /** The shutter pressed: the screen says so and takes no other tap until the picture is there. */
    @Test
    fun theShutterWaitsForItsPicture() {
        val route = Route.Camera(bleach(), null)
        open(route)
        waitFor("camera-shutter")
        assertFalse(exists("camera-status"))
        session.camera(route).shoot()
        waitFor("camera-status")
        node("camera-status").assertTextEquals("Taking the photo…")
        node("camera-shutter").assertIsNotEnabled()
        session.camera(route).shot(ByteArray(10) { 1 })
        waitFor("camera-use")
        assertFalse(exists("camera-status"))
    }

    /** Use photo pressed: the still keeps its place and size while "Saving photo…" shows, at every text size. */
    private fun assertStillStays(scale: Float) {
        runBlocking { session.settings.update { it.copy(language = "it") } }
        val route = Route.Camera(bleach(), null)
        RuntimeEnvironment.setFontScale(scale)
        compose.activityRule.scenario.recreate()
        open(route)
        waitFor("camera-shutter")
        val shot = ByteArray(10) { 1 }
        session.camera(route).shot(shot)
        waitFor("camera-use")
        val before = node("camera-still").getUnclippedBoundsInRoot()
        // The save itself is over in a moment here: its state is set by hand.
        val state = CameraModel::class.java.getDeclaredField("_state").apply { isAccessible = true }.get(session.camera(route))
        @Suppress("UNCHECKED_CAST")
        (state as MutableStateFlow<CameraState>).update { it.copy(view = CameraView.Saving(shot)) }
        waitFor("camera-status")
        assertEquals("at ×$scale", before, node("camera-still").getUnclippedBoundsInRoot())
        assertFalse("the buttons are gone", exists("camera-use") || exists("camera-retake"))
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun theStillStaysWhileThePhotoIsSaved() = assertStillStays(1f)

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun theStillStaysWhileThePhotoIsSavedAtDoubleText() = assertStillStays(2f)
}
