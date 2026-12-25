package com.hazia.chatelaine.ui.item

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.ui.SystemBack
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.Sheet
import com.hazia.chatelaine.ui.components.shapeToken
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.topRule
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.photo.AddPhotoBody
import com.hazia.chatelaine.ui.photo.LocalOpenCamera
import com.hazia.chatelaine.ui.photo.OutdatedLine
import com.hazia.chatelaine.ui.photo.PhotoPicture
import com.hazia.chatelaine.ui.photo.PhotoViewFrame
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState

/**
 * The phone layout (docs/design/item.md): the back arrow and "Item" at the top, then the fields, each under its label
 * (the photos, Name, Place, How many, Tags, Notes, Fields), "Split into separate items" while there is something to split, and "Delete item" at
 * the page's end under a rule. The undo bar sits at the screen's foot. Split, Earlier values, Add tag, Move… and Add
 * field open Search's bottom sheet; Delete asks first, in a dialog with Keep it focused. Back closes a sheet or the question first, then
 * leaves (the fields are saved as the page ends). When the item is gone, the page closes back to Search.
 */
@Composable
actual fun ItemScreen(model: ItemModel, nav: Navigator) {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val focus = remember { FieldFocus() }
    val sheet = state.sheet

    val openCamera = LocalOpenCamera.current
    SystemBack(enabled = sheet != null || state.confirmingDelete || state.viewing != null) {
        when {
            state.deletingPhoto != null -> model.cancelDeletePhoto()
            state.viewing != null -> model.closePhoto()
            state.confirmingDelete -> model.cancelDelete()
            else -> model.closeSheet()
        }
    }
    // Deleted here or elsewhere: back to Search, which says so (decisions 7 and 10).
    LaunchedEffect(state.gone) {
        if (state.gone && nav.stack.value.lastOrNull() == Route.Item(model.itemId)) nav.back()
    }

    Box(Modifier.testTag("item-screen").fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                    .padding(start = spaceToken("s"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(LineIcons.back, s.back, { nav.back() }, testTag = "item-back")
                BasicText(
                    s.itemTitle,
                    Modifier.testTag("item-title").weight(1f).semantics { heading() },
                    style = type("title", p.ink),
                )
            }

            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = spaceToken("l"))) {
                if (state.item != null) {
                    ItemSections(model, state, focus, onOpenPlace = { nav.open(Route.Place(it)) })
                    if (state.canSplit) {
                        ActionButton(
                            s.splitItem, { model.openSheet(ItemSheet.Split) }, testTag = "item-split", kind = ButtonKind.Secondary,
                            modifier = Modifier.fillMaxWidth()
                                .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("l")),
                            icon = LineIcons.split, contentStart = true,
                        )
                    }
                    // Delete at the page's end, under a rule (decision 8).
                    Box(
                        Modifier.fillMaxWidth()
                            .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("l"))
                            .topRule(sizeToken("rule"), p.rule)
                            .padding(top = spaceToken("l")),
                    ) {
                        TextButton(s.deleteItem, LineIcons.bin, model::requestDelete, testTag = "item-delete", strong = true)
                    }
                }
            }

            ItemFootBar(model, state, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")))
        }

        val name = state.item?.name.orEmpty()
        if (sheet != null && state.item != null) {
            Sheet(
                sheetTitle(s, sheet, name), model::closeSheet,
                foot = if (sheet == ItemSheet.Move) ({ MoveFoot(model, state) }) else null,
            ) {
                when (sheet) {
                    ItemSheet.Split -> SplitBody(model, state, onDone = model::closeSheet)
                    ItemSheet.AddTag -> {
                        val field = remember { FocusRequester() }
                        // The field takes the focus, so the keyboard comes up with the sheet.
                        LaunchedEffect(Unit) { field.requestFocus() }
                        TagAddBody(model, model::closeSheet, "sheet-field", Modifier.focusRequester(field))
                    }
                    is ItemSheet.Earlier, is ItemSheet.FieldEarlier -> EarlierBody(model, state, sheet, model::closeSheet)
                    ItemSheet.Move -> MoveBody(model, state, Modifier)
                    ItemSheet.AddField -> AddFieldBody(model, state, Modifier)
                    is ItemSheet.AddPhoto -> AddPhotoBody(
                        onCamera = {
                            model.closeSheet()
                            openCamera?.invoke(Route.Camera(model.itemId, null, sheet.replacing))
                        },
                        onGallery = { model.save { addPhotoFromPicker(sheet.replacing) } },
                    )
                }
            }
        }

        if (state.confirmingDelete && state.item != null) DeleteDialog(model, name)

        val viewing = state.viewing
        if (viewing != null && state.item != null) ItemPhotoView(model, state, viewing)
    }
}

/**
 * An item's photos full size (camera.md decision 4), over the whole screen: they swipe, titled "Bleach · 1 of 2" (one
 * photo: its name). Back closes it; "New photo" on the outdated line replaces the photo shown.
 */
@Composable
private fun ItemPhotoView(model: ItemModel, state: ItemPageState, viewing: Int) {
    val s = LocalStrings.current
    val photos = state.photos
    val item = state.item ?: return
    val pager = rememberPagerState(initialPage = viewing) { photos.size }
    LaunchedEffect(pager.currentPage) { model.showPhoto(pager.currentPage) }
    LaunchedEffect(viewing) { if (pager.currentPage != viewing && viewing < photos.size) pager.scrollToPage(viewing) }
    val shown = photos.getOrNull(pager.currentPage) ?: return
    val title = if (photos.size > 1) s.photoCount(item.name, pager.currentPage + 1, photos.size) else item.name
    PhotoViewFrame(
        title = title,
        wide = false,
        onClose = model::closePhoto,
        onDelete = { model.save { askDeletePhoto() } },
        deleting = state.deletingPhoto,
        onKeep = model::cancelDeletePhoto,
        onConfirmDelete = { model.save { confirmDeletePhoto() } },
        modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } },
        flag = if (!item.photoOutdated) null else {
            {
                OutdatedLine(
                    "photo-flag", s.photoOutdatedLine(many = false), s.newPhoto, LineIcons.camera,
                    onNew = {
                        model.closePhoto()
                        model.openSheet(ItemSheet.AddPhoto(replacing = shown.id))
                    },
                    onClear = { model.save { clearOutdated() } },
                )
            }
        },
    ) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
            val photo = photos.getOrNull(page)
            if (photo != null) {
                PhotoPicture(photo.hash, photo.present, s.photoOf(item.name), model::photoBytes, Modifier.fillMaxSize())
            }
        }
    }
}

/** The delete question over a scrim (decision 7): `space-gutter` from the sides, 30 % down; the buttons share the row. */
@Composable
private fun DeleteDialog(model: ItemModel, name: String) {
    val p = LocalPalette.current
    val keep = remember { FocusRequester() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().background(p.scrim).pointerInput(Unit) { detectTapGestures { } })
        val shape = shapeToken("control")
        Column(
            Modifier
                .testTag("delete-dialog")
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = maxHeight * 0.3f)
                .fillMaxWidth()
                .semantics { paneTitle = name }
                .clip(shape)
                .background(p.bg)
                .border(sizeToken("rule-strong"), p.ink, shape)
                .padding(spaceToken("l")),
        ) {
            DeleteQuestion(name, model, keep, Modifier.fillMaxWidth()) { keepIt, delete ->
                Row(
                    Modifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
                    horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                ) {
                    Box(Modifier.weight(1f)) { keepIt() }
                    Box(Modifier.weight(1f)) { delete() }
                }
            }
        }
    }
}
