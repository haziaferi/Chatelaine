package com.hazia.chatelaine.ui.place

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.ui.components.decodePhoto
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * A place's photo with its marks (docs/design/camera.md decisions 6, 8 and 10; R41): the Place page's (cropped to
 * 16:9, frames without names), the photo view's and the marking screen's (the whole photo, frames named). Frames are
 * the same in both themes: a white edge with black inside and out, names dark on white.
 */

/** A photo's width over its height while its picture cannot be read (not here yet): the camera's 4:3. */
const val DEFAULT_ASPECT = 4f / 3f

private val FRAME_INK = Color(0xFF121212)
private val FRAME_EDGE = Color(0xFFFAFAFA)
private val NAME_INK = Color(0xFF1A1A1A)

/** The picture of [hash], read off the main thread; null while its file is not here or it does not decode. */
@Composable
internal fun rememberPicture(hash: String, present: Boolean, photoBytes: (String) -> ByteArray?): ImageBitmap? {
    val image by produceState<ImageBitmap?>(null, hash, present) {
        value = if (!present) null else withContext(Dispatchers.Default) { photoBytes(hash)?.let(::decodePhoto) }
    }
    return image
}

/** [image]'s width over its height, or [DEFAULT_ASPECT] while there is none. */
internal fun aspectOf(image: ImageBitmap?): Float =
    image?.takeIf { it.width > 0 && it.height > 0 }?.let { it.width.toFloat() / it.height } ?: DEFAULT_ASPECT

/**
 * The part of a photo [aspect] wide for each unit high that a box [boxAspect] wide shows when the photo is cropped to
 * fill it: the middle of the photo (decision 6: a 4:3 photo on the 16:9 page loses its top and bottom eighths).
 */
fun cropWindow(aspect: Float, boxAspect: Float): FrameBox = if (aspect <= boxAspect) {
    val h = (aspect / boxAspect).toDouble()
    FrameBox(0.0, (1 - h) / 2, 1.0, h)
} else {
    val w = (boxAspect / aspect).toDouble()
    FrameBox((1 - w) / 2, 0.0, w, 1.0)
}

/** How a frame draws: [Plain] (a mark), [Selected] (4 dp edge, a light fill, handles), [New] (dashed, with handles). */
enum class FrameLook { Plain, Selected, New }

/**
 * A frame over the photo: its [box] (fractions of the whole photo), its [tag], its [name] when drawn (null: no name,
 * the Place page's), [label] for a screen reader, and [onClick] for a screen reader's activation (a pointer's tap goes
 * to the photo under it, which finds the smallest frame there).
 */
class PhotoFrame(
    val box: FrameBox,
    val tag: String,
    val label: String,
    val name: String? = null,
    val look: FrameLook = FrameLook.Plain,
    val onClick: (() -> Unit)? = null,
)

/** A point of a box [size] pixels, in [window] (the part of the photo shown), as fractions of the whole photo. */
internal fun toPhoto(at: Offset, size: IntSize, window: FrameBox): Pair<Double, Double> {
    val fx = if (size.width == 0) 0.0 else (at.x / size.width).toDouble()
    val fy = if (size.height == 0) 0.0 else (at.y / size.height).toDouble()
    return (window.x + fx * window.w) to (window.y + fy * window.h)
}

/**
 * [image] filling the box ([crop]: cropped to it, else the box has the photo's own shape), [window] the part of the
 * photo it shows, [frames] over it, clipped to the box. The pointer goes to [modifier]'s handlers ([photoTaps]).
 */
@Composable
internal fun FramedPicture(
    image: ImageBitmap?,
    present: Boolean,
    window: FrameBox,
    frames: List<PhotoFrame>,
    modifier: Modifier = Modifier,
    crop: Boolean = false,
) {
    val p = LocalPalette.current
    BoxWithConstraints(modifier.clipToBounds()) {
        if (image != null) {
            Image(image, null, Modifier.matchParentSize(), contentScale = if (crop) ContentScale.Crop else ContentScale.FillBounds)
        } else if (!present) {
            BasicText(LocalStrings.current.photoOnItsWay, Modifier.align(Alignment.Center), style = type("meta", p.sub))
        }
        val bw = maxWidth
        val bh = maxHeight
        frames.forEach { f ->
            val l = (f.box.x - window.x) / window.w
            val t = (f.box.y - window.y) / window.h
            val w = f.box.w / window.w
            val h = f.box.h / window.h
            Box(
                Modifier
                    .offset(bw * l.toFloat(), bh * t.toFloat())
                    .size(bw * w.toFloat(), bh * h.toFloat())
                    .testTag(f.tag)
                    .semantics {
                        contentDescription = f.label
                        role = Role.Button
                        selected = f.look == FrameLook.Selected
                        f.onClick?.let { go -> onClick { go(); true } }
                    }
                    .frameOutline(f.look),
            ) {
                if (f.name != null) FrameName(f.name, "${f.tag}-name")
            }
        }
    }
}

/** A frame's name at its top left, dark on white, kept at its size at large text (pinned to what it names). */
@Composable
private fun FrameName(name: String, tag: String) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, 1f)) {
        BasicText(
            name,
            Modifier.testTag(tag).padding(4.dp).background(FRAME_EDGE).padding(horizontal = spaceToken("xs")),
            style = type("meta-strong", NAME_INK),
            maxLines = 1,
        )
    }
}

/** The frame's edge: 2 dp white with 1 dp black inside and out; selected 4 dp with a light fill; new dashed. */
private fun Modifier.frameOutline(look: FrameLook): Modifier = drawBehind {
    val edge = (if (look == FrameLook.Selected) 4.dp else 2.dp).toPx()
    val rim = 1.dp.toPx()
    if (look == FrameLook.Selected) drawRect(FRAME_EDGE.copy(alpha = 0.2f))
    val dash = if (look == FrameLook.New) PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())) else null
    val inset = edge / 2
    val at = Offset(inset, inset)
    val inner = Size((size.width - edge).coerceAtLeast(0f), (size.height - edge).coerceAtLeast(0f))
    drawRect(FRAME_INK, at, inner, style = Stroke(edge + 2 * rim, pathEffect = dash))
    drawRect(FRAME_EDGE, at, inner, style = Stroke(edge, pathEffect = dash))
    if (look != FrameLook.Plain) {
        val r = 6.dp.toPx()
        for (c in listOf(Offset(0f, 0f), Offset(size.width, 0f), Offset(0f, size.height), Offset(size.width, size.height))) {
            drawCircle(FRAME_INK, r + rim, c)
            drawCircle(FRAME_EDGE, r, c)
        }
    }
}

/** Taps on a box showing [window] of the photo, as fractions of the whole photo; [onDoubleTap] for Windows' open. */
internal fun Modifier.photoTaps(
    window: FrameBox,
    onTap: (Double, Double) -> Unit,
    onDoubleTap: ((Double, Double) -> Unit)? = null,
): Modifier = pointerInput(window, onTap, onDoubleTap) {
    detectTapGestures(
        onDoubleTap = onDoubleTap?.let { go -> { at -> toPhoto(at, size, window).let { (x, y) -> go(x, y) } } },
        onTap = { at -> toPhoto(at, size, window).let { (x, y) -> onTap(x, y) } },
    )
}

/**
 * A drag on the whole photo (the marking screen's box): a frame from where the finger or mouse went down (not where
 * the drag was first seen) to where it is let go. A gesture that never moves past the touch slop is a tap, left to
 * [photoTaps].
 */
internal fun Modifier.photoDrags(model: RegionsModel): Modifier = pointerInput(model) {
    val whole = FrameBox(0.0, 0.0, 1.0, 1.0)
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val moved = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
        toPhoto(down.position, size, whole).let { (x, y) -> model.startFrame(x, y) }
        toPhoto(moved.position, size, whole).let { (x, y) -> model.dragFrame(x, y) }
        val ended = drag(moved.id) { change ->
            toPhoto(change.position, size, whole).let { (x, y) -> model.dragFrame(x, y) }
            change.consume()
        }
        if (ended) model.endFrame() else model.dropFrame()
    }
}

/**
 * A box the photo's shape, as large as fits, centred in what holds it: the whole photo, uncropped. [fill]: it takes
 * all the room it is given; else (a scrolling page) only the photo's width and height.
 */
@Composable
internal fun FittedPhoto(aspect: Float, modifier: Modifier = Modifier, fill: Boolean = true, content: @Composable (Modifier) -> Unit) {
    Box(if (fill) modifier.fillMaxSize() else modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        content(Modifier.aspectRatio(aspect))
    }
}
