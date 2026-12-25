package com.hazia.chatelaine.ui.place

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.ui.SystemBack
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.Sheet
import com.hazia.chatelaine.ui.components.shapeToken
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.topRule
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.item.TextButton
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * The phone's Place page (docs/design/place.md): back and "Place", the sections in the record's order, and "Delete
 * place…" at the end under a rule. Back closes the delete question or a sheet first, then saves the drafts and goes
 * back. The sheets are Search's bottom sheet; the delete question is the Item page's dialog, its word field focused.
 */
@Composable
internal actual fun PlacePageLayout(
    model: PlaceModel,
    photoBytes: (String) -> ByteArray?,
    onOpenPlace: (String) -> Unit,
    onOpenItem: (String) -> Unit,
    onMarkItems: () -> Unit,
    onClose: () -> Unit,
) {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val sheet = state.sheet

    fun back() {
        when {
            state.replacing != null -> model.keepPhoto()
            state.deletingPhoto != null -> model.cancelDeletePhoto()
            state.viewingPhoto -> model.closePhoto()
            state.deleting != null -> model.cancelDelete()
            sheet != null -> model.closeSheet()
            else -> onClose()
        }
    }
    SystemBack(enabled = state.deleting != null || sheet != null || state.viewingPhoto || state.replacing != null) { back() }

    Box(Modifier.testTag("place-screen").fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .padding(start = spaceToken("s"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(LineIcons.back, s.back, ::back, testTag = "place-back")
                BasicText(s.placeTitle, Modifier.testTag("place-title").weight(1f).semantics { heading() }, style = type("title", p.ink))
            }
            // While the place is read there is nothing to scroll: attached then, the scroll would forget where it was.
            val scroll = rememberScrollState()
            Column(
                Modifier.weight(1f).fillMaxWidth().then(if (state.loading) Modifier else Modifier.verticalScroll(scroll))
                    .padding(bottom = spaceToken("l")),
            ) {
                PlaceSections(model, state, photoBytes, onOpenPlace, onOpenItem, onMarkItems = onMarkItems)
                if (state.place != null) {
                    Box(
                        Modifier.fillMaxWidth()
                            .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("l"))
                            .topRule(sizeToken("rule"), p.rule)
                            .padding(top = spaceToken("l")),
                    ) {
                        TextButton(s.deletePlace, LineIcons.bin, { model.launch { requestDelete() } }, testTag = "place-delete", strong = true)
                    }
                }
            }
            PlaceFootBar(model, state, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")))
        }

        if (sheet != null) {
            val focus = remember(sheet) { FocusRequester() }
            Sheet(
                placeSheetTitle(s, sheet, state.place?.name.orEmpty()), model::closeSheet,
                foot = placeSheetFoot(model, state, sheet),
            ) {
                PlaceSheetBody(model, state, sheet, focus, fieldTestTag = "sheet-field")
            }
        }

        if (state.deleting != null) DeleteDialog(model, state)

        // The photo full size, over the whole screen (camera.md decision 4).
        if (state.viewingPhoto) {
            PlacePhotoView(model, state, photoBytes, wide = false, Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }, onOpenItem)
        }

        PlaceReplaceQuestion(model, state, wide = false)
    }
}

/** The delete question over a scrim (the Item page's dialog): `space-gutter` from the sides, 30 % down. */
@Composable
private fun DeleteDialog(model: PlaceModel, state: PlacePageState) {
    val p = LocalPalette.current
    val title = state.deleting?.let { LocalStrings.current.deletePlaceTitle(it.name) }.orEmpty()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().background(p.scrim).pointerInput(Unit) { detectTapGestures { } })
        val shape = shapeToken("control")
        Column(
            Modifier
                .testTag("delete-dialog")
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = maxHeight * 0.3f)
                .fillMaxWidth()
                .semantics { paneTitle = title }
                .clip(shape)
                .background(p.bg)
                .border(sizeToken("rule-strong"), p.ink, shape)
                .padding(spaceToken("l")),
        ) {
            PlaceDeleteQuestion(model, state, Modifier.fillMaxWidth()) { keep, delete ->
                Row(
                    Modifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
                    horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                ) {
                    Box(Modifier.weight(1f)) { keep() }
                    Box(Modifier.weight(1f)) { delete() }
                }
            }
        }
    }
}
