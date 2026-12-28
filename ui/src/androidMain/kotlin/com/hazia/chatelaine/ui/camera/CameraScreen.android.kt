package com.hazia.chatelaine.ui.camera

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.FailureBar
import com.hazia.chatelaine.ui.components.Icon
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcon
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.focusRing
import com.hazia.chatelaine.ui.components.rememberSource
import com.hazia.chatelaine.ui.components.shapeToken
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.photo.Dark
import com.hazia.chatelaine.ui.photo.photoFailedText
import com.hazia.chatelaine.ui.theme.LocalPalette
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.Settings
import android.view.OrientationEventListener
import android.view.Surface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File

/** The shutter's ring (camera.md: 72 dp, `colour-ink`; not a token on purpose, a camera's usual size). */
private val SHUTTER = 72.dp

/** The longest side the review still is decoded at: enough for a phone's screen, far below the shot's own. */
private const val STILL_SIDE = 2048

/**
 * The phone's camera (camera.md decisions 1–3), dark in both themes: ✕ and "Photo of Bleach" at the top; the
 * viewfinder (CameraX's preview); at the foot "Flash off" (a tap turns it on), the 72 dp shutter in the middle and
 * "Gallery" (Android's own picker). After the shot: the still, "Retake" and "Use photo". The camera permission is asked
 * for as it opens; refused, the screen says so, with Open settings and Add from gallery at the bottom. The shot is
 * written to a file in the cache, read into the model and the file deleted; the model keeps it across a rotation.
 */
@Composable
actual fun CameraScreen(model: CameraModel, onClose: () -> Unit) = Dark {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current

    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) model.allowed() else model.refused()
    }
    LaunchedEffect(model) {
        if (cameraAllowed(context)) model.allowed() else runCatching { ask.launch(Manifest.permission.CAMERA) }.onFailure { model.refused() }
    }
    // Back from Android's settings with the camera allowed: the viewfinder shows.
    DisposableEffect(lifecycle, model) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && cameraAllowed(context)) model.allowed()
        }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(state.done) { if (state.done) onClose() }

    // Made only once the camera is allowed and live: nothing of CameraX starts before.
    val captures = remember(model) { lazy { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() } }
    val live = state.allowed && state.view == CameraView.Live
    // The shot's rotation follows how the phone is held, not the screen: with auto-rotate off, a photo taken sideways
    // would otherwise be stored sideways (CameraX's own advice: an orientation listener sets the target rotation).
    DisposableEffect(context, captures) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(degrees: Int) {
                if (degrees == ORIENTATION_UNKNOWN || !captures.isInitialized()) return
                captures.value.targetRotation = when (degrees) {
                    in 45 until 135 -> Surface.ROTATION_270
                    in 135 until 225 -> Surface.ROTATION_180
                    in 225 until 315 -> Surface.ROTATION_90
                    else -> Surface.ROTATION_0
                }
            }
        }
        listener.enable()
        onDispose { listener.disable() }
    }
    LaunchedEffect(live, state.flash) {
        if (live) captures.value.flashMode = if (state.flash) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
    }
    fun shoot() {
        if (!live || !model.shoot()) return
        val capture = captures.value
        val file = runCatching { File.createTempFile("shot", ".jpg", context.cacheDir) }.getOrNull() ?: return model.shotFailed()
        capture.takePicture(
            ImageCapture.OutputFileOptions.Builder(file).build(),
            context.mainExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    // In the session's scope: a rotation right after the shot must not drop it.
                    model.save {
                        val bytes = withContext(Dispatchers.IO) { runCatching { file.readBytes() }.getOrNull().also { file.delete() } }
                        if (bytes != null) shot(bytes) else shotFailed()
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    file.delete()
                    model.shotFailed()
                }
            },
        )
    }

    Box(Modifier.testTag("camera-screen").fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .padding(start = spaceToken("s"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(LineIcons.x, s.closeCamera, onClose, testTag = "camera-close")
                BasicText(
                    s.photoOf(state.name), Modifier.testTag("camera-title").weight(1f).semantics { heading() },
                    style = type("title", p.ink),
                )
            }

            val view = state.view
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (view) {
                    CameraView.Live -> if (state.allowed) Viewfinder(captures.value)
                    is CameraView.Review -> Still(view.shot, s.photoOf(state.name))
                    is CameraView.Saving -> Still(view.shot, s.photoOf(state.name))
                    CameraView.Denied -> Denied(
                        onSettings = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(intent) }
                        },
                        onGallery = { model.save { fromGallery() } },
                    )
                }
                if (state.taking) Status(s.takingPhoto, Modifier.align(Alignment.BottomCenter))
                else if (state.storing || view is CameraView.Saving) Status(s.savingPhoto, Modifier.align(Alignment.BottomCenter))
            }

            SideEffect { model.drawn(state) }
            state.failed?.let { failed ->
                key(state.failures) {
                    FailureBar(
                        photoFailedText(s, failed),
                        Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                        textTag = "camera-failed-text", iconTag = "camera-failed-icon",
                    )
                }
            }

            val foot = Modifier.heightIn(min = SHUTTER).padding(horizontal = spaceToken("gutter"), vertical = spaceToken("l"))
            when (view) {
                CameraView.Live -> CameraFoot(
                    foot,
                    start = {
                        CamButton(
                            if (state.flash) s.flashOn else s.flashOff, if (state.flash) LineIcons.flash else LineIcons.flashOff,
                            model::toggleFlash, "camera-flash",
                        )
                    },
                    middle = { Shutter(::shoot, taking = state.taking, enabled = !state.busy) },
                    end = { CamButton(s.gallery, LineIcons.image, { model.save { fromGallery() } }, "camera-gallery", enabled = !state.busy) },
                )
                // While it is saved, the same buttons unseen, unread and doing nothing: the still keeps its place and size.
                is CameraView.Review, is CameraView.Saving -> CameraFoot(
                    if (view is CameraView.Saving) Modifier.alpha(0f).clearAndSetSemantics { }.then(foot) else foot,
                    start = { CamButton(s.retake, LineIcons.retake, { if (view is CameraView.Review) model.retake() }, "camera-retake") },
                    middle = {
                        ActionButton(
                            s.usePhoto, { if (view is CameraView.Review) model.save { use() } }, testTag = "camera-use", kind = ButtonKind.Primary,
                            icon = LineIcons.check, modifier = Modifier.widthIn(min = sizeToken("primary-min")),
                        )
                    },
                )
                CameraView.Denied -> Unit
            }
        }
    }
}

/**
 * The camera's foot: [middle] in the middle, [start] and [end] at its sides, a label wrapping between its words before
 * it reaches the middle. Where a word does not fit there (larger text), the two go on a row of their own under it. With
 * no [end], a wide [start] first moves [middle] over.
 */
@Composable
private fun CameraFoot(
    modifier: Modifier,
    start: @Composable () -> Unit,
    middle: @Composable () -> Unit,
    end: (@Composable () -> Unit)? = null,
) {
    val space = spaceToken("s")
    Layout(listOf(start, middle, end ?: {}), modifier.fillMaxWidth()) { (starts, middles, ends), constraints ->
        val gap = space.roundToPx()
        val all = constraints.maxWidth
        val mid = middles.single().measure(Constraints(maxWidth = all))
        val room = if (ends.isEmpty()) all - mid.width - gap else (all - mid.width) / 2 - gap
        // The narrowest a button goes without breaking a word.
        val under = (starts + ends).any { it.minIntrinsicWidth(Constraints.Infinity) > room }
        val side = Constraints(maxWidth = if (!under) room else if (ends.isEmpty()) all else (all - gap) / 2)
        val first = starts.single().measure(side)
        val last = ends.singleOrNull()?.measure(side)
        val sides = maxOf(first.height, last?.height ?: 0)
        val row = if (under) mid.height else maxOf(mid.height, sides)
        val height = maxOf(constraints.minHeight, if (under) row + gap + sides else row)
        layout(all, height) {
            val top = if (under) 0 else (height - row) / 2
            val centre = (all - mid.width) / 2
            val x = if (under || ends.isNotEmpty()) centre else maxOf(centre, first.width + gap)
            fun beside(h: Int) = if (under) row + gap + (sides - h) / 2 else top + (row - h) / 2
            mid.placeRelative(x, top + (row - mid.height) / 2)
            first.placeRelative(0, beside(first.height))
            last?.placeRelative(all - last.width, beside(last.height))
        }
    }
}

/** What the camera is doing (`camera-status`), over the foot of the picture, read out as it comes. */
@Composable
private fun Status(text: String, modifier: Modifier) {
    val p = LocalPalette.current
    BasicText(
        text,
        modifier.padding(spaceToken("s")).testTag("camera-status").background(p.bg, shapeToken("control"))
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = spaceToken("m"), vertical = spaceToken("s")),
        style = type("body", p.ink),
    )
}

private fun cameraAllowed(context: Context) =
    context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

/** CameraX's preview (`camera-view`), bound to the screen's life with [capture]; a phone with no camera shows none. */
@Composable
private fun Viewfinder(capture: ImageCapture) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val preview = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FIT_CENTER } }
    DisposableEffect(lifecycle, capture) {
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        var left = false
        future.addListener(
            {
                // The provider can come after the viewfinder has gone: binding then would leave the camera on.
                if (!left) runCatching {
                    val got = future.get()
                    provider = got
                    got.unbindAll()
                    val use = Preview.Builder().build().also { it.setSurfaceProvider(preview.surfaceProvider) }
                    got.bindToLifecycle(lifecycle, CameraSelector.DEFAULT_BACK_CAMERA, use, capture)
                }
            },
            context.mainExecutor,
        )
        onDispose {
            left = true
            runCatching { provider?.unbindAll() }
        }
    }
    AndroidView({ preview }, Modifier.testTag("camera-view").fillMaxSize())
}

/** The shot to review (`camera-still`), upright as its EXIF says, decoded off the main thread at a screen's size. */
@Composable
private fun Still(shot: ByteArray, description: String) {
    val image by produceState<ImageBitmap?>(null, shot) { value = withContext(Dispatchers.Default) { decodeUpright(shot) } }
    Box(Modifier.testTag("camera-still").fillMaxSize().semantics { contentDescription = description }) {
        image?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
    }
}

private fun decodeUpright(bytes: ByteArray): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= STILL_SIDE) sample *= 2
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        ?: return@runCatching null
    val degrees = when (ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    val upright = if (degrees == 0f) bitmap
    else Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees) }, true)
    upright.asImageBitmap()
}.getOrNull()

/**
 * The refused camera (decision 3): its title and why, then Open settings (filled) and Add from gallery (outlined),
 * full width, at the bottom near the thumb.
 */
@Composable
private fun Denied(onSettings: () -> Unit, onGallery: () -> Unit) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    Column(
        Modifier.fillMaxSize().padding(horizontal = spaceToken("gutter"), vertical = spaceToken("l")),
        verticalArrangement = Arrangement.Bottom,
    ) {
        // At a large text size the words can be taller than the screen: they scroll, and the buttons stay.
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Icon(LineIcons.camera, size = sizeToken("target"), color = p.sub)
            BasicText(
                s.cameraOffTitle, Modifier.testTag("camera-denied-title").padding(top = spaceToken("l")).semantics { heading() },
                style = type("title", p.ink),
            )
            BasicText(s.cameraOffBody, Modifier.testTag("camera-denied-body").padding(top = spaceToken("s")), style = type("body", p.ink))
        }
        ActionButton(
            s.openSettings, onSettings, testTag = "camera-denied-settings", kind = ButtonKind.Primary, icon = LineIcons.gear,
            modifier = Modifier.fillMaxWidth().padding(top = spaceToken("l")),
        )
        ActionButton(
            s.addFromGallery, onGallery, testTag = "camera-denied-gallery", kind = ButtonKind.Secondary, icon = LineIcons.image,
            modifier = Modifier.fillMaxWidth().padding(top = spaceToken("s")),
        )
    }
}

/** Flash, Gallery and Retake: plain text buttons with their icon, `size-target` high, type `action`; pressed, filled. */
@Composable
private fun CamButton(label: String, icon: LineIcon, onClick: () -> Unit, testTag: String, enabled: Boolean = true) {
    val p = LocalPalette.current
    val source = rememberSource()
    val pressed by source.collectIsPressedAsState()
    val shape = shapeToken("control")
    Row(
        Modifier.testTag(testTag).heightIn(min = sizeToken("target")).clip(shape)
            .background(if (pressed) p.selected else Color.Transparent)
            .focusRing(source, shape)
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { if (testTag == "camera-flash") stateDescription = label }
            .padding(horizontal = spaceToken("s")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon)
        BasicText(label, style = type("action", p.ink))
    }
}

/**
 * The shutter (`camera-shutter`, camera/shoot, the primary): a 72 dp ring in `colour-ink` around a filled disc. Pressed,
 * and until its picture is there ([taking]), the disc is smaller on a `colour-selected` fill. It takes no
 * tap then, nor while a photo from the gallery is stored ([enabled]).
 */
@Composable
private fun Shutter(onClick: () -> Unit, taking: Boolean, enabled: Boolean) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val source = rememberSource()
    val pressed by source.collectIsPressedAsState()
    val down = pressed || taking
    Box(
        Modifier.testTag("camera-shutter").size(SHUTTER).clip(CircleShape)
            .background(if (down) p.selected else Color.Transparent)
            .border(4.dp, p.ink, CircleShape)
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = s.takePhoto }
            // Between the ring and the disc: on the ring it would hardly show.
            .padding(4.dp).focusRing(source, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(SHUTTER - (if (down) 28.dp else 16.dp)).clip(CircleShape).background(p.ink))
    }
}
