package com.hazia.chatelaine.ui.camera

import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.io.bytesSource
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.await
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.photo.PhotoAdded
import com.hazia.chatelaine.ui.photo.PhotoFakeFiles
import com.hazia.chatelaine.ui.testDir
import com.hazia.chatelaine.ui.testApp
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
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The phone's camera, its model as the session keeps it (docs/design/camera.md decisions 1–3, R31, R41). */
class CameraModelTest {

    private class Fixture(val app: LocalAppData, val session: AppSession, val files: PhotoFakeFiles)

    private fun withSession(check: suspend (Fixture) -> Unit) = runBlocking {
        val dir = testDir()
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val files = PhotoFakeFiles()
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            check(Fixture(app, AppSession(app, settings, scope, deviceTag = "en-GB", files = files), files))
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
            app.close()
            dir.deleteRecursively()
        }
    }

    private fun shot(seed: Int) = ByteArray(3000) { (it * seed).toByte() }

    /** Decision 2: turning the phone makes the screen again; the session's model keeps the shot not yet used. */
    @Test
    fun theShotIsKeptAcrossARecreatedScreen() = withSession { f ->
        val bleach = f.app.inventory.addItem("Bleach")
        val route = Route.Camera(bleach, null)
        val first = f.session.camera(route)
        first.allowed()
        first.shot(shot(3))
        first.state.await { it.name == "Bleach" }

        val again = f.session.camera(route)
        assertSame(first, again)
        assertIs<CameraView.Review>(again.state.value.view)
    }

    /** A shutter whose picture could not be written keeps the viewfinder and says so. */
    @Test
    fun aFailedShotStaysLiveAndSaysSo() = withSession { f ->
        val bleach = f.app.inventory.addItem("Bleach")
        val camera = f.session.camera(Route.Camera(bleach, null))
        camera.allowed()
        camera.shotFailed()
        val state = camera.state.value
        assertSame(CameraView.Live, state.view)
        kotlin.test.assertEquals(com.hazia.chatelaine.ui.photo.PhotoAdded.Failed, state.failed)
        camera.shot(shot(5))
        kotlin.test.assertNull(camera.state.value.failed, "a good shot clears it")
    }

    /** Decision 2, R31: Use photo stores the shot through the shrink, beside the others, and lowers the outdated mark. */
    @Test
    fun useStoresThroughTheShrinkAndLowersTheFlag() = withSession { f ->
        val bleach = f.app.inventory.addItem("Bleach")
        f.app.photos.add(bleach, null, bytesSource(shot(7)))
        f.app.inventory.setPhotoOutdated(bleach, true)
        val m = f.session.camera(Route.Camera(bleach, null))
        m.allowed()
        m.shot(shot(5))

        assertEquals(PhotoAdded.Added, m.use())

        assertTrue(m.state.value.done)
        assertEquals(1, f.files.shrunk.size)
        val photos = f.app.photos.of(bleach)
        assertEquals(2, photos.size)
        assertEquals("small:", String(f.app.photos.read(photos.last().hash)!!, 0, 6))
        assertFalse(f.app.inventory.getItem(bleach)!!.photoOutdated)
    }

    /** A place's camera replaces its one photo (place.md decision 4). */
    @Test
    fun aPlacesShotReplacesItsPhoto() = withSession { f ->
        val cabinet = f.app.inventory.addPlace("Cabinet")
        f.app.photos.add(null, cabinet, bytesSource(shot(7)))
        val old = f.app.photos.of(cabinet).single()
        val m = f.session.camera(Route.Camera(null, cabinet, old.id))
        m.allowed()
        m.shot(shot(9))
        assertEquals(PhotoAdded.Added, m.use())
        assertTrue(f.app.photos.of(cabinet).single().id != old.id)
    }

    /** A shot that is not a picture comes back to review with the failure, nothing stored. */
    @Test
    fun aShotThatFailsComesBackToReview() = withSession { f ->
        val bleach = f.app.inventory.addItem("Bleach")
        val m = f.session.camera(Route.Camera(bleach, null))
        m.allowed()
        m.shot("text, not a picture".toByteArray())
        assertEquals(PhotoAdded.NotAPicture, m.use())
        assertIs<CameraView.Review>(m.state.value.view)
        assertEquals(PhotoAdded.NotAPicture, m.state.value.failed)
        assertFalse(m.state.value.done)
        assertTrue(f.app.photos.of(bleach).isEmpty())
    }

    /** Decision 3: refused, the camera says so; allowed in the phone's settings since, the viewfinder comes back. */
    @Test
    fun theRefusedCameraSaysSo() = withSession { f ->
        val bleach = f.app.inventory.addItem("Bleach")
        val m = f.session.camera(Route.Camera(bleach, null))
        m.refused()
        assertEquals(CameraView.Denied, m.state.value.view)
        assertFalse(m.state.value.allowed)
        m.shot(shot(2))
        assertEquals(CameraView.Denied, m.state.value.view, "no shot without the camera")
        m.allowed()
        assertEquals(CameraView.Live, m.state.value.view)
    }

    /** Decision 3: the gallery from the camera stores through the same shrink, and ends the camera. */
    @Test
    fun theGalleryAddsAndEndsTheCamera() = withSession { f ->
        val bleach = f.app.inventory.addItem("Bleach")
        val m = f.session.camera(Route.Camera(bleach, null))
        m.refused()
        assertEquals(PhotoAdded.NothingPicked, m.fromGallery())
        assertFalse(m.state.value.done)
        f.files.next = shot(4)
        assertEquals(PhotoAdded.Added, m.fromGallery())
        assertTrue(m.state.value.done)
        assertEquals(1, f.app.photos.of(bleach).size)
    }

    /** Decision 1: the flash is off each time the camera opens; Retake drops the shot. */
    @Test
    fun theFlashStartsOffEachTime() = withSession { f ->
        val bleach = f.app.inventory.addItem("Bleach")
        val route = Route.Camera(bleach, null)
        val first = f.session.camera(route)
        assertFalse(first.state.value.flash)
        first.toggleFlash()
        assertTrue(first.state.value.flash)
        first.allowed()
        first.shot(shot(3))
        first.retake()
        assertEquals(CameraView.Live, first.state.value.view)

        f.session.closeCamera(first)
        val next = f.session.camera(route)
        assertNotSame(first, next)
        assertFalse(next.state.value.flash)
    }

    /** From the shutter to its picture a second tap takes nothing; a shot, or one that failed, frees it again. */
    @Test
    fun oneShotAtATime() = withSession { f ->
        val m = f.session.camera(Route.Camera(f.app.inventory.addItem("Bleach"), null))
        m.allowed()
        assertTrue(m.shoot())
        assertTrue(m.state.value.taking)
        assertFalse(m.shoot(), "the first picture is still on its way")
        m.shotFailed()
        assertFalse(m.state.value.taking)
        assertTrue(m.shoot())
        m.shot(shot(5))
        assertFalse(m.state.value.taking)
        assertFalse(m.shoot(), "no viewfinder during the review")
    }

    /** Use photo and Gallery: the screen can say it is saving, the still kept, until the photo is stored. */
    @Test
    fun savingIsSaid() = withSession { f ->
        val m = f.session.camera(Route.Camera(f.app.inventory.addItem("Bleach"), null))
        m.allowed()
        val seen = mutableListOf<CameraState>()
        f.files.onShrink = { seen += m.state.value }
        val taken = shot(5)
        m.shot(taken)
        assertEquals(PhotoAdded.Added, m.use())
        assertSame(taken, assertIs<CameraView.Saving>(seen.single().view).shot)

        assertEquals(PhotoAdded.NothingPicked, m.fromGallery())
        assertFalse(m.state.value.storing)
        f.files.next = shot(4)
        assertEquals(PhotoAdded.Added, m.fromGallery())
        assertTrue(seen.last().storing)
        assertFalse(m.state.value.storing)
    }

    /** While a photo from the gallery is stored, which ends the camera, no shot is taken that would go with it. */
    @Test
    fun noShotWhileAGalleryPhotoIsStored() = withSession { f ->
        val m = f.session.camera(Route.Camera(f.app.inventory.addItem("Bleach"), null))
        m.allowed()
        val shots = mutableListOf<Boolean>()
        f.files.onShrink = { shots += m.shoot() }
        f.files.next = shot(4)
        assertEquals(PhotoAdded.Added, m.fromGallery())
        assertEquals(listOf(false), shots)
    }

    /** Nor is the gallery opened while a shot is on its way: the photo picked would close the camera under it. */
    @Test
    fun noGalleryWhileAShotIsOnItsWay() = withSession { f ->
        val id = f.app.inventory.addItem("Bleach")
        val m = f.session.camera(Route.Camera(id, null))
        m.allowed()
        assertTrue(m.shoot())
        f.files.next = shot(4)
        assertEquals(PhotoAdded.NothingPicked, m.fromGallery())
        assertFalse(m.state.value.done)
        assertTrue(f.app.photos.of(id).isEmpty())
    }
}
