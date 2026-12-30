package com.hazia.chatelaine.ui.photo

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.FailureBar
import com.hazia.chatelaine.ui.components.Icon
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcon
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.PickRow
import com.hazia.chatelaine.ui.components.QuestionDialog
import com.hazia.chatelaine.ui.components.Tip
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.startBar
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.item.TextButton
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.theme.Tokens
import com.hazia.chatelaine.ui.components.rememberPicture
import com.hazia.chatelaine.ui.components.TitleRow

/*
 * What the Item and Place pages share for their photos (item.md P11, place.md decision 12, camera.md decisions 4
 * and 5): the phone's Add a photo sheet, the outdated line, the notice of a photo not added, and the photo view.
 */

/**
 * Opens the camera for a photo (`Route.Camera`): the phone's, set by the app; null on Windows, which adds photos from
 * files and never takes them (R21).
 */
val LocalOpenCamera = staticCompositionLocalOf<((Route.Camera) -> Unit)?> { null }

/** The phone's "Add a photo" sheet's rows (P11): Open camera and Add from gallery, as Search's pick rows. */
@Composable
internal fun AddPhotoBody(onCamera: () -> Unit, onGallery: () -> Unit) {
    val s = LocalStrings.current
    PickRow(LineIcons.camera, s.openCamera, onCamera, testTag = "photo-add-camera")
    PickRow(LineIcons.image, s.addFromGallery, onGallery, testTag = "photo-add-gallery", modifier = Modifier.padding(bottom = spaceToken("s")))
}

/**
 * The outdated line (camera.md decision 5, R31): a `size-rule-strong` `colour-info` edge at its start, the info icon
 * and [text] in `meta`, then [newLabel] (a new photo) and Still right, both outlined. Tags `[stem]`, `-text`, `-new`,
 * `-clear`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OutdatedLine(
    stem: String,
    text: String,
    newLabel: String,
    newIcon: LineIcon?,
    onNew: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    many: Boolean = false,
) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    Column(
        modifier.testTag(stem).fillMaxWidth().startBar(sizeToken("rule-strong"), p.info)
            .padding(start = spaceToken("m"), top = spaceToken("xs"), bottom = spaceToken("xs")),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(spaceToken("s")), verticalAlignment = Alignment.Top) {
            Icon(LineIcons.info, color = p.info)
            BasicText(text, Modifier.testTag("$stem-text").weight(1f), style = type("meta", p.ink))
        }
        FlowRow(
            Modifier.padding(top = spaceToken("s")),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
            verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
        ) {
            ActionButton(newLabel, onNew, testTag = "$stem-new", kind = ButtonKind.Secondary, icon = newIcon)
            ActionButton(s.stillRight(many), onClear, testTag = "$stem-clear", kind = ButtonKind.Secondary)
        }
    }
}

/** What a photo not added says: the file is not a picture, or it failed. */
internal fun photoFailedText(s: Strings, result: PhotoAdded): String =
    if (result == PhotoAdded.NotAPicture) s.photoNotAPicture else s.photoAddFailed

/**
 * The photos an item's or a place's page could not add: [notice] what its line under the photos says of the last one
 * (null: no line), [count] how many there were, and [unseen] those that have not been on the screen yet, by their
 * number: the page left, they are said at the foot of the screen showing then (look.md).
 */
data class PhotoNotes(val notice: PhotoAdded? = null, val count: Int = 0, val unseen: Map<Int, MissedPhoto> = emptyMap()) {

    /**
     * After an add, in the place of the photo [replacing] or of none, that ended as [result], [before] of them having
     * failed when it began. One added, or nothing picked, ends the line of the one before, once seen; one added also
     * says all there is to say of those for the same photo that had failed when it began: it is the next try.
     */
    internal fun after(result: PhotoAdded, before: Int, replacing: String?): PhotoNotes {
        if (result != PhotoAdded.Added && result != PhotoAdded.NothingPicked) {
            return PhotoNotes(result, count + 1, unseen + (count + 1 to MissedPhoto(result, replacing)))
        }
        val left = if (result != PhotoAdded.Added) unseen
        else unseen.filter { (number, missed) -> number > before || missed.replacing != replacing }
        return copy(notice = notice.takeIf { count in left }, unseen = left)
    }

    /** The [number]th's line has been on the screen. */
    internal fun shown(number: Int): PhotoNotes = if (number in unseen) copy(unseen = unseen - number) else this
}

/** Why a photo was not added, and the photo it was to replace, if any. */
data class MissedPhoto(val result: PhotoAdded, val replacing: String?)

/**
 * A photo not added (the file not a picture, or a failure): the page's failure line, a new one for each. [onShown]
 * hears its number once it is on the screen: scrolled to, and with nothing over the page ([covered]).
 */
@Composable
internal fun PhotoNotice(notes: PhotoNotes, covered: Boolean, onShown: (Int) -> Unit, modifier: Modifier = Modifier) {
    val notice = notes.notice ?: return
    val s = LocalStrings.current
    key(notes.count) {
        var inView by remember { mutableStateOf(false) }
        if (inView && !covered) LaunchedEffect(Unit) { onShown(notes.count) }
        FailureBar(
            photoFailedText(s, notice),
            // The part of it inside the window and the page's scroll: all of its height, or it cannot be read.
            modifier.testTag("photo-notice").onGloballyPositioned { inView = it.boundsInWindow().height >= it.size.height - 1 },
            textTag = "photo-notice-text", iconTag = "photo-notice-icon", inline = true,
        )
    }
}

/** A stored picture, whole ([ContentScale.Fit]), read off the main thread; "On its way" while its file is not here. */
@Composable
internal fun PhotoPicture(hash: String, present: Boolean, description: String, photoBytes: (String) -> ByteArray?, modifier: Modifier) {
    val p = LocalPalette.current
    val shown = rememberPicture(hash, present, photoBytes)
    Box(modifier.semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        if (shown != null) {
            Image(shown, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        } else if (!present) {
            BasicText(LocalStrings.current.photoOnItsWay, style = type("meta", p.sub))
        }
    }
}

/** [content] in the dark palette, whatever the system's: the camera and the photo view are dark in both themes. */
@Composable
internal fun Dark(content: @Composable () -> Unit) {
    LightSystemIcons()
    CompositionLocalProvider(LocalPalette provides Tokens.dark, content = content)
}

/** The phone's clock, battery and navigation bar in light, while a dark screen shows over a light theme. */
@Composable
internal expect fun LightSystemIcons()

/**
 * What gives the photo view on Windows the focus: as it opens, and again when what had it goes, a question over the
 * photo ([asking]) or the outdated line ([flagged]). Else the screen behind would take it, and Tab with it. Its ✕ has
 * it, where it shows.
 */
@Composable
internal fun rememberPhotoFocus(asking: Boolean, flagged: Boolean): FocusRequester {
    val focus = remember { FocusRequester() }
    LaunchedEffect(asking, flagged) { if (!asking) runCatching { focus.requestFocus() } }
    return focus
}

/**
 * The photo view (camera.md decision 4), dark: at the top the back arrow (phone, `photo-back`) or, [wide] (Windows),
 * ✕ (`photo-close`, Esc) and the [title] (`photo-title`) with what turns the photos ([turn]) beside it; the outdated line ([flag]) when the photo is marked; the
 * picture ([view], `photo-view`); "Delete photo…" (`photo-delete`) at the foot. The delete question ([deleting]) is the
 * app's question over it: Keep it focused, Delete photo. On Windows Tab stays in the view, as in a question, and [close] gives
 * ✕ the focus.
 */
@Composable
internal fun PhotoViewFrame(
    title: String,
    wide: Boolean,
    onClose: () -> Unit,
    onDelete: () -> Unit,
    deleting: PhotoDelete?,
    onKeep: () -> Unit,
    onConfirmDelete: () -> Unit,
    modifier: Modifier = Modifier,
    close: FocusRequester = remember { FocusRequester() },
    turn: (@Composable () -> Unit)? = null,
    flag: (@Composable () -> Unit)? = null,
    view: @Composable BoxScope.() -> Unit,
) = Dark {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val delete = remember { FocusRequester() }
    val holdsTab = Modifier.focusProperties {
        onExit = {
            when (requestedFocusDirection) {
                FocusDirection.Next -> close.requestFocus()
                FocusDirection.Previous -> delete.requestFocus()
                // The page behind taking the focus back as the view closes, and the arrows, which its keys handle.
                else -> Unit
            }
        }
    }.focusGroup()
    // Named as a pane: a screen reader leaves out what it covers.
    Box((if (wide) holdsTab else Modifier).then(modifier).semantics { paneTitle = title }.background(p.bg)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            TitleRow(
                {
                    if (!wide) IconButton(LineIcons.back, s.back, onClose, testTag = "photo-back")
                    else Tip(s.keyEscape) { IconButton(LineIcons.x, s.close, onClose, testTag = "photo-close", modifier = Modifier.focusRequester(close)) }
                },
                atStart = !wide,
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .padding(start = spaceToken(if (wide) "gutter" else "s"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")), verticalAlignment = Alignment.CenterVertically) {
                    BasicText(
                        title, Modifier.testTag("photo-title").weight(1f, fill = turn == null).semantics { heading() },
                        style = type("title", p.ink),
                    )
                    if (turn != null) turn()
                }
            }
            if (flag != null) Box(Modifier.padding(start = spaceToken("gutter"), end = spaceToken("gutter"), bottom = spaceToken("s"))) { flag() }
            Box(Modifier.testTag("photo-view").weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center, content = view)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                horizontalArrangement = Arrangement.End,
            ) {
                val button = @Composable {
                    TextButton(
                        s.deletePhotoAction, LineIcons.bin, onDelete, testTag = "photo-delete", strong = true,
                        modifier = Modifier.focusRequester(delete),
                    )
                }
                if (wide) Tip(s.keyDelete) { button() } else button()
            }
        }
        if (deleting != null) {
            QuestionDialog(
                stem = "photo-delete",
                title = s.deletePhotoTitle,
                body = s.deletePhotoBody(deleting.owner, deleting.marks),
                keepLabel = s.keepTag,
                confirmLabel = s.deletePhoto,
                onKeep = onKeep,
                onConfirm = onConfirmDelete,
                wide = wide,
            )
        }
    }
}
