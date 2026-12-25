package com.hazia.chatelaine.ui.photo

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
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
import com.hazia.chatelaine.ui.components.decodePhoto
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.startBar
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.item.TextButton
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.theme.Tokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

/** A photo not added (the file not a picture, or a failure): the page's failure line, a new one for each ([count]). */
@Composable
internal fun PhotoNotice(notice: PhotoAdded?, count: Int, modifier: Modifier = Modifier) {
    if (notice == null || notice == PhotoAdded.Added || notice == PhotoAdded.NothingPicked) return
    val s = LocalStrings.current
    key(count) {
        FailureBar(
            if (notice == PhotoAdded.NotAPicture) s.photoNotAPicture else s.photoAddFailed,
            modifier.testTag("photo-notice"), textTag = "photo-notice-text", iconTag = "photo-notice-icon", inline = true,
        )
    }
}

/** A stored picture, whole ([ContentScale.Fit]), read off the main thread; "On its way" while its file is not here. */
@Composable
internal fun PhotoPicture(hash: String, present: Boolean, description: String, photoBytes: (String) -> ByteArray?, modifier: Modifier) {
    val p = LocalPalette.current
    val image by produceState<ImageBitmap?>(null, hash, present) {
        value = if (!present) null else withContext(Dispatchers.Default) { photoBytes(hash)?.let(::decodePhoto) }
    }
    Box(modifier.semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        val shown = image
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
 * The photo view (camera.md decision 4), dark: at the top the back arrow (phone, `photo-back`) or, [wide] (Windows),
 * ✕ (`photo-close`, Esc) and the [title] (`photo-title`); the outdated line ([flag]) when the photo is marked; the
 * picture ([view], `photo-view`); "Delete photo…" (`photo-delete`) at the foot. The delete question ([deleting]) is the
 * app's question over it: Keep it focused, Delete photo.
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
    flag: (@Composable () -> Unit)? = null,
    view: @Composable BoxScope.() -> Unit,
) = Dark {
    val p = LocalPalette.current
    val s = LocalStrings.current
    Box(modifier.background(p.bg)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .padding(start = spaceToken(if (wide) "gutter" else "s"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!wide) IconButton(LineIcons.back, s.back, onClose, testTag = "photo-back")
                BasicText(title, Modifier.testTag("photo-title").weight(1f).semantics { heading() }, style = type("title", p.ink))
                if (wide) Tip(s.keyEscape) { IconButton(LineIcons.x, s.close, onClose, testTag = "photo-close") }
            }
            if (flag != null) Box(Modifier.padding(start = spaceToken("gutter"), end = spaceToken("gutter"), bottom = spaceToken("s"))) { flag() }
            Box(Modifier.testTag("photo-view").weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center, content = view)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                horizontalArrangement = Arrangement.End,
            ) {
                val delete = @Composable {
                    TextButton(s.deletePhotoAction, LineIcons.bin, onDelete, testTag = "photo-delete", strong = true)
                }
                if (wide) Tip(s.keyDelete) { delete() } else delete()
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
