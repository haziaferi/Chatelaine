package com.hazia.chatelaine.camera

import android.Manifest
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.hazia.chatelaine.ChatelaineApplication
import com.hazia.chatelaine.MainActivity
import com.hazia.chatelaine.data.io.bytesSource
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.camera.CameraView
import com.hazia.chatelaine.ui.nav.Route
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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

    /** P11: Add photo opens "Add a photo" with Open camera and Add from gallery; Open camera opens the camera. */
    @Test
    fun theAddAPhotoSheetOffersBothSources() {
        val id = bleach()
        open(Route.Item(id))
        waitFor("item-photo-add")
        node("item-photo-add").performScrollTo().assertTextContains("Add photo", substring = true)
        node("item-photo-add").performClick()
        waitFor("photo-add-camera")
        node("sheet-title").assertTextEquals("Add a photo")
        node("photo-add-camera").assertTextContains("Open camera", substring = true).assertHeightIsEqualTo(48.dp)
        node("photo-add-gallery").assertTextContains("Add from gallery", substring = true)

        node("photo-add-camera").performClick()
        waitFor("camera-screen")
        assertEquals(Route.Camera(id, null), session.nav.stack.value.last())
        node("camera-title").assertTextEquals("Photo of Bleach")
        assertFalse(exists("photo-add-camera"))

        back()
        waitGone("camera-screen")
        assertEquals(Route.Item(id), session.nav.stack.value.last())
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
}
