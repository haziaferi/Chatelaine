package com.hazia.chatelaine.ui.camera

import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.io.bytesSource
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.Drawn
import com.hazia.chatelaine.ui.Saves
import com.hazia.chatelaine.ui.photo.PhotoAdded
import com.hazia.chatelaine.ui.photo.PhotoIntake
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the camera shows (camera.md decisions 1–3). */
sealed interface CameraView {
    /** The viewfinder, the shutter between Flash and Gallery. */
    data object Live : CameraView

    /** The shot not used yet, with Retake and Use photo (decision 2). Kept by the model, so a rotation keeps it. */
    class Review(val shot: ByteArray) : CameraView

    /** The camera not allowed (decision 3): Open settings and Add from gallery. */
    data object Denied : CameraView

    /** Use photo pressed: [shot], still shown, is being shrunk and stored. */
    class Saving(val shot: ByteArray) : CameraView
}

/**
 * What the camera screen shows: [view]; [flash] on or off (off each time the camera opens); [name] the owner's, for
 * "Photo of Bleach"; [failed] while the last Use photo or gallery pick could not be added ([failures] counts them, so
 * each is announced anew); [done] once the photo is stored, and the screen goes back. [allowed] once the camera
 * permission is known to be given: only then does the viewfinder start. [taking] from the shutter to its picture;
 * [storing] while a gallery photo is shrunk and stored.
 */
data class CameraState(
    val view: CameraView = CameraView.Live,
    val allowed: Boolean = false,
    val flash: Boolean = false,
    val name: String = "",
    val failed: PhotoAdded? = null,
    val failures: Int = 0,
    val done: Boolean = false,
    val taking: Boolean = false,
    val storing: Boolean = false,
) {
    /** A shot on its way or a gallery photo being stored: neither the shutter nor the gallery acts now. */
    val busy: Boolean get() = taking || storing
}

/**
 * The phone's camera for one [route] (camera.md, R41): a photo of its item or place, through the same shrink as the
 * gallery's ([PhotoIntake]). The session keeps it while its route is on the stack, so turning the phone keeps the shot
 * not yet used; a new opening starts afresh, its flash off. The platform's screen reports the permission
 * ([allowed], [refused]) and hands over the shot ([shot]); the store happens here ([use]), in [scope], the session's.
 */
class CameraModel(
    private val app: AppData,
    val route: Route.Camera,
    private val intake: PhotoIntake,
    private val scope: CoroutineScope,
) {
    private val job = SupervisorJob(scope.coroutineContext[Job])
    private val own = CoroutineScope(scope.coroutineContext + job)
    private val _state = MutableStateFlow(CameraState())
    val state: StateFlow<CameraState> = _state.asStateFlow()

    init {
        own.launch {
            val name = try {
                route.ownerItemId?.let { app.inventory.getItem(it)?.name } ?: route.ownerPlaceId?.let { app.inventory.getPlace(it)?.name }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (name != null) _state.update { it.copy(name = name) }
        }
    }

    /** The camera is allowed: the viewfinder starts; a refused camera, allowed since in the phone's settings, shows it. */
    fun allowed() = _state.update { it.copy(allowed = true, view = if (it.view == CameraView.Denied) CameraView.Live else it.view) }

    /** The camera is refused (decision 3): the screen says so. A shot taken already stays, to use. */
    fun refused() = _state.update { it.copy(allowed = false, view = if (it.view == CameraView.Live) CameraView.Denied else it.view) }

    /** Flash off, then on (decision 1). */
    fun toggleFlash() = _state.update { it.copy(flash = !it.flash) }

    /**
     * The shutter pressed: true when a picture is to be taken, false while there is no viewfinder, or while one is on its
     * way or a photo from the gallery is stored, which ends the camera: the shot would go with it.
     */
    fun shoot(): Boolean {
        val before = _state.getAndUpdate { if (it.view == CameraView.Live && !it.busy) it.copy(taking = true, failed = null) else it }
        return before.view == CameraView.Live && !before.busy
    }

    /** The shutter's shot, as the camera wrote it: the still to review (decision 2). */
    fun shot(bytes: ByteArray) = _state.update {
        if (it.view == CameraView.Live) it.copy(view = CameraView.Review(bytes), failed = null, taking = false) else it.copy(taking = false)
    }

    /** The shutter's picture could not be written: the viewfinder stays, with the failure shown. */
    fun shotFailed() = _state.update { it.copy(failed = PhotoAdded.Failed, failures = it.failures + 1, taking = false) }

    /** Retake: back to the viewfinder; the shot goes. */
    fun retake() = _state.update { if (it.view is CameraView.Review) it.copy(view = CameraView.Live, failed = null) else it }

    /**
     * Use photo: the shot is shrunk and stored on its owner (its outdated mark lowered, R31), replacing the route's
     * photo when it names one; then [CameraState.done]. One that cannot be added comes back to review, with the failure.
     */
    suspend fun use(): PhotoAdded {
        var shot: ByteArray? = null
        _state.update { s ->
            val review = s.view as? CameraView.Review ?: return@update s
            shot = review.shot
            s.copy(view = CameraView.Saving(review.shot), failed = null)
        }
        val bytes = shot ?: return PhotoAdded.NothingPicked
        val result = intake.add(route.ownerItemId, route.ownerPlaceId, bytesSource(bytes), route.replacing)
        _state.update {
            if (result == PhotoAdded.Added) it.copy(done = true)
            else it.copy(view = CameraView.Review(bytes), failed = result, failures = it.failures + 1)
        }
        return result
    }

    /**
     * Gallery (decisions 1 and 3): Android's own picker, through the same shrink; a photo picked ends the camera. It does
     * not open while a shot is on its way or another photo is stored.
     */
    suspend fun fromGallery(): PhotoAdded {
        if (_state.value.busy) return PhotoAdded.NothingPicked
        val result = intake.fromPicker(route.ownerItemId, route.ownerPlaceId, route.replacing) {
            _state.update { it.copy(storing = true, failed = null) }
        }
        _state.update {
            when (result) {
                PhotoAdded.Added -> it.copy(done = true)
                PhotoAdded.NothingPicked -> it
                else -> it.copy(failed = result, failures = it.failures + 1)
            }.copy(storing = false)
        }
        return result
    }

    /** The saves asked for by [save]. */
    private val saves = Saves(scope)

    /** Runs [block] in the session's scope, so a photo being stored is stored even when the screen goes. */
    fun save(block: suspend CameraModel.() -> Unit) = saves.start { block() }

    private val seen = Drawn()

    /** The screen has drawn [state]: its failure has been seen. */
    internal fun drawn(state: CameraState) = seen.drawn(state.failures)

    /**
     * Once no save is under way: why a photo was not added, when the screen, closed meanwhile, never drew it. Also when
     * another was added since and closed the camera: each add takes the failure before it away as it starts.
     */
    internal suspend fun unseenFailure(): PhotoAdded? {
        saves.ended()
        return _state.value.run { failed.takeIf { failures > seen.count } }
    }

    /** Ends the model's reads. */
    fun close() = job.cancel()
}
