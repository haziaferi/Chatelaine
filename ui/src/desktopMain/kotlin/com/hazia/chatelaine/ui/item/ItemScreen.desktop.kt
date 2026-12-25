package com.hazia.chatelaine.ui.item

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.Panel
import com.hazia.chatelaine.ui.components.Tip
import com.hazia.chatelaine.ui.components.shapeToken
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.startBar
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.photo.OutdatedLine
import com.hazia.chatelaine.ui.photo.PhotoPicture
import com.hazia.chatelaine.ui.photo.PhotoViewFrame
import kotlin.math.min
import kotlin.math.roundToInt

private fun KeyEvent.plain() = !isCtrlPressed && !isAltPressed && !isShiftPressed

private fun KeyEvent.isEnter() = key == Key.Enter || key == Key.NumPadEnter

/**
 * Never reached, so it draws nothing: Windows has no Item screen (W1), and `ChatelaineApp` shows every item in Search's
 * pane instead. Kept only because the common `expect` needs an actual.
 */
@Composable
actual fun ItemScreen(model: ItemModel, nav: Navigator) = Unit

/**
 * The Item page in Search's item pane (`size-pane`, W1): the header ("Item", "Delete…", "Split into items…" while
 * split is possible, ✕), the fields, and the undo bar at the pane's foot. Split, Earlier values, Add tag, Move… and
 * Add field open Search's panel under what opened them; a part of the place's path opens that place ([onOpenPlace]). Keys (W2): Enter saves Name and How many; in Notes Tab moves on and saves.
 * Esc closes an open panel, then puts back the field being edited, then [onClose]s. Ctrl+Z outside a text field takes
 * the undo bar's Undo; Delete there asks to delete; Ctrl+Shift+S opens Split. Each new [focusName] puts the cursor
 * in Name (W3); [focus] tells Search which field has the focus.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ItemPane(
    model: ItemModel,
    onClose: () -> Unit,
    focusName: Int = -1,
    focus: FieldFocus = remember { FieldFocus() },
    onOpenPlace: (String) -> Unit = {},
) {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val paneFocus = remember { FocusRequester() }
    val nameFocus = remember { FocusRequester() }
    val panelFocus = remember { FocusRequester() }
    var origin by remember { mutableStateOf(Rect.Zero) }
    val anchors = remember { mutableStateMapOf<String, Rect>() }
    val sheet = state.sheet
    val loaded = state.item != null

    LaunchedEffect(focusName, loaded) { if (focusName >= 0 && loaded) nameFocus.requestFocus() }
    // As a panel opens, its first control takes the focus; as it closes, the keys come back to the pane.
    LaunchedEffect(sheet) { if (sheet != null) panelFocus.requestFocus() }

    fun closeSheet() {
        model.closeSheet()
        paneFocus.requestFocus()
    }

    /** The pane's keys, wherever the focus is in it. */
    fun onPaneKey(e: KeyEvent): Boolean {
        if (e.type != KeyEventType.KeyDown) return false
        val st = model.state.value
        if (st.sheet != null) {
            if (e.key != Key.Escape) return false
            closeSheet()
            return true
        }
        return when {
            e.key == Key.Escape && e.plain() -> {
                when {
                    focus.name && st.nameEdit.dirty -> model.revertName()
                    focus.notes && st.notesEdit.dirty -> model.revertNotes()
                    focus.quantity && model.revertCount() -> Unit
                    focus.typed && model.revertFields() -> Unit
                    else -> onClose()
                }
                true
            }
            e.key == Key.S && e.isCtrlPressed && e.isShiftPressed && !e.isAltPressed -> {
                model.openSheet(ItemSheet.Split)
                true
            }
            // Inside a text field, the field's own undo takes Ctrl+Z, and Delete deletes text.
            focus.any -> false
            e.key == Key.Z && e.isCtrlPressed && !e.isShiftPressed && !e.isAltPressed && st.undo != null -> {
                model.save { undo() }
                true
            }
            e.key == Key.Delete && e.plain() -> {
                model.requestDelete()
                true
            }
            else -> false
        }
    }

    /** Enter in Name saves it and stays there (W2). */
    fun onNameKey(e: KeyEvent): Boolean {
        if (e.type != KeyEventType.KeyDown || !e.isEnter() || !e.plain()) return false
        model.save { commitName() }
        return true
    }

    /** Tab in Notes moves on (saved as the field is left); Enter makes a new line. */
    fun onNotesKey(e: KeyEvent): Boolean {
        if (e.type != KeyEventType.KeyDown || e.key != Key.Tab || e.isCtrlPressed || e.isAltPressed) return false
        focusManager.moveFocus(if (e.isShiftPressed) FocusDirection.Previous else FocusDirection.Next)
        return true
    }

    fun anchored(name: String) = Modifier.onGloballyPositioned { anchors[name] = it.boundsInRoot() }

    Box(
        Modifier
            .testTag("item-pane")
            .width(sizeToken("pane"))
            .fillMaxHeight()
            .background(p.bg)
            .startBar(sizeToken("rule"), p.rule)
            .onGloballyPositioned { origin = it.boundsInRoot() }
            .onPreviewKeyEvent(::onPaneKey)
            .focusRequester(paneFocus)
            .focusable(),
    ) {
        Column(Modifier.fillMaxSize()) {
            // The header, in two rows so every language fits the pane at any text size (device walk, Italian): the
            // title and ✕ (✕ `space-s` nearer the edge than the gutter), then Delete… and Split into items…, wrapping.
            Column(anchored("header").fillMaxWidth().padding(top = spaceToken("s"), bottom = spaceToken("s"))) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
                        .padding(start = spaceToken("gutter"), end = spaceToken("s")),
                    horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        s.itemTitle,
                        Modifier.testTag("item-title").weight(1f).semantics { heading() },
                        style = type("title", p.ink),
                    )
                    Tip(s.keyEscape) { IconButton(LineIcons.x, s.close, onClose, testTag = "item-close") }
                }
                if (loaded) {
                    FlowRow(
                        Modifier.fillMaxWidth().padding(start = spaceToken("gutter") - spaceToken("s"), end = spaceToken("s")),
                        horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                        verticalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Tip(s.keyDelete) {
                            TextButton(s.deleteItemWindows, LineIcons.bin, model::requestDelete, testTag = "item-delete", strong = true)
                        }
                        if (state.canSplit) {
                            Tip(s.keySplit) {
                                ActionButton(
                                    s.splitItemWindows, { model.openSheet(ItemSheet.Split) }, testTag = "item-split",
                                    kind = ButtonKind.Ghost, icon = LineIcons.split,
                                )
                            }
                        }
                    }
                }
            }

            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = spaceToken("l"))) {
                if (loaded) {
                    ItemSections(
                        model, state, focus, onOpenPlace,
                        nameModifier = Modifier.focusRequester(nameFocus).onPreviewKeyEvent(::onNameKey),
                        notesModifier = Modifier.onPreviewKeyEvent(::onNotesKey),
                        tagAddModifier = anchored("item-tag-add"),
                        earlierModifier = { group -> anchored("earlier-${group.key}") },
                        anchor = ::anchored,
                    )
                }
            }

            ItemFootBar(
                model, state, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")), undoTip = s.keyUndo,
            )
        }

        if (sheet != null && loaded) {
            // A click outside the panel closes it.
            Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { closeSheet() } })
            val under = when (sheet) {
                ItemSheet.Split -> anchors["header"]
                ItemSheet.AddTag -> anchors["item-tag-add"]
                is ItemSheet.Earlier -> anchors["earlier-${sheet.group.key}"]
                is ItemSheet.FieldEarlier -> anchors["field-earlier-${sheet.defId}"]
                ItemSheet.Move -> anchors["item-move"]
                ItemSheet.AddField -> anchors["field-add"]
                // Windows has no Add a photo sheet (R21): Add photo opens the file picker at once.
                is ItemSheet.AddPhoto -> anchors["item-photo-add"]
            } ?: Rect.Zero
            val panelWidth = sizeToken("panel")
            val gutter = with(density) { spaceToken("gutter").toPx() }
            val x = (origin.width - gutter - with(density) { panelWidth.toPx() }).coerceAtLeast(0f)
            // Just under its anchor, moved up when its title and three rows would not fit above the pane's bottom gutter.
            val least = with(density) { (sizeToken("target") * 4).toPx() }
            val below = under.bottom - origin.top + with(density) { spaceToken("xs").toPx() }
            val y = min(below, origin.height - gutter - least).coerceAtLeast(0f)
            // Down to the pane's bottom gutter at most; the content scrolls inside.
            val room = with(density) { (origin.height - y - gutter).coerceAtLeast(0f).toDp() }
            Panel(
                title = sheetTitle(s, sheet, state.item?.name.orEmpty()),
                onClose = ::closeSheet,
                modifier = Modifier
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .heightIn(max = room)
                    .testTag("item-panel")
                    .semantics { paneTitle = sheetTitle(s, sheet, state.item?.name.orEmpty()) }
                    // Clicks on the panel stay on it.
                    .pointerInput(Unit) { detectTapGestures { } },
                width = panelWidth,
                closeTip = s.keyEscape,
                foot = if (sheet == ItemSheet.Move) ({ MoveFoot(model, state) }) else null,
            ) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    when (sheet) {
                        ItemSheet.Split -> SplitBody(model, state, onDone = ::closeSheet, confirmModifier = Modifier.focusRequester(panelFocus))
                        ItemSheet.AddTag -> TagAddBody(model, ::closeSheet, "pop-field", Modifier.focusRequester(panelFocus))
                        is ItemSheet.Earlier, is ItemSheet.FieldEarlier -> {
                            // The panel itself takes the focus: its Restore buttons follow on Tab.
                            Box(Modifier.focusRequester(panelFocus).focusable())
                            EarlierBody(model, state, sheet, ::closeSheet)
                        }
                        ItemSheet.Move -> MoveBody(model, state, Modifier.focusRequester(panelFocus))
                        ItemSheet.AddField -> AddFieldBody(model, state, Modifier.focusRequester(panelFocus))
                        is ItemSheet.AddPhoto -> Box(Modifier.focusRequester(panelFocus).focusable())
                    }
                }
            }
        }
    }
}

/**
 * The delete question (decision 7, W4) over a scrim that covers the window: `size-panel-wide` wide, centred, 30 % down,
 * the buttons at the right; Keep it has the focus, so Enter keeps the item. Esc keeps it too (Search's keys).
 */
@Composable
internal fun ItemDeleteDialog(model: ItemModel) {
    val state by model.state.collectAsState()
    if (!state.confirmingDelete) return
    val name = state.item?.name ?: return
    val p = LocalPalette.current
    val s = LocalStrings.current
    val keep = remember { FocusRequester() }
    BoxWithConstraints(
        Modifier.fillMaxSize().onPreviewKeyEvent { e ->
            if (e.type == KeyEventType.KeyDown && e.key == Key.Escape) {
                model.cancelDelete()
                true
            } else {
                false
            }
        },
    ) {
        Box(Modifier.matchParentSize().background(p.scrim).pointerInput(Unit) { detectTapGestures { } })
        val shape = shapeToken("control")
        Column(
            Modifier
                .testTag("delete-dialog")
                .align(Alignment.TopCenter)
                .padding(top = maxHeight * 0.3f)
                .width(sizeToken("panel-wide"))
                .semantics { paneTitle = s.deleteTitle(name) }
                .clip(shape)
                .background(p.bg)
                .border(sizeToken("rule-strong"), p.ink, shape)
                .padding(spaceToken("l")),
        ) {
            DeleteQuestion(name, model, keep, Modifier.widthIn(min = DIALOG_BUTTON_MIN)) { keepIt, delete ->
                Row(
                    Modifier.fillMaxWidth().padding(top = spaceToken("l"), bottom = spaceToken("s")),
                    horizontalArrangement = Arrangement.spacedBy(spaceToken("s"), Alignment.End),
                ) {
                    Tip(s.keyEscape) { keepIt() }
                    delete()
                }
            }
        }
    }
}

/**
 * The photo view's keys on Windows (camera.md decision 4): Esc closes its delete question, then the view; ← and →
 * go through the item's photos; Delete asks to delete the photo shown. False for any other key, and when no photo
 * is open.
 */
internal fun itemPhotoKey(e: KeyEvent, model: ItemModel): Boolean {
    if (e.type != KeyEventType.KeyDown) return false
    val st = model.state.value
    val at = st.viewing ?: return false
    if (st.deletingPhoto != null) {
        if (e.key != Key.Escape) return false
        model.cancelDeletePhoto()
        return true
    }
    return when {
        e.key == Key.Escape -> { model.closePhoto(); true }
        e.key == Key.DirectionLeft && e.plain() -> { model.showPhoto(at - 1); true }
        e.key == Key.DirectionRight && e.plain() -> { model.showPhoto(at + 1); true }
        e.key == Key.Delete && e.plain() -> { model.save { askDeletePhoto() } ; true }
        else -> false
    }
}

/**
 * An item's photo full size on Windows (camera.md decision 4): over the window, inset `space-gutter` × 2, as large as
 * fits; "Bleach · 1 of 2" with ← → (one photo: its name). The outdated line's "Replace…" replaces the photo shown
 * from a file (decision 5). A click on the backdrop closes it.
 */
@Composable
internal fun ItemPhotoDialog(model: ItemModel) {
    val state by model.state.collectAsState()
    val viewing = state.viewing ?: return
    val item = state.item ?: return
    val photo = state.photos.getOrNull(viewing) ?: return
    val p = LocalPalette.current
    val s = LocalStrings.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val title = if (state.photos.size > 1) s.photoCount(item.name, viewing + 1, state.photos.size) else item.name
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.matchParentSize().background(p.scrim).pointerInput(Unit) { detectTapGestures { model.closePhoto() } })
        val shape = shapeToken("control")
        PhotoViewFrame(
            title = title,
            wide = true,
            onClose = model::closePhoto,
            onDelete = { model.save { askDeletePhoto() } },
            deleting = state.deletingPhoto,
            onKeep = model::cancelDeletePhoto,
            onConfirmDelete = { model.save { confirmDeletePhoto() } },
            modifier = Modifier.fillMaxSize().padding(spaceToken("gutter") * 2).testTag("photo-dialog")
                .semantics { paneTitle = title }.clip(shape).border(sizeToken("rule-strong"), p.ink, shape)
                .pointerInput(Unit) { detectTapGestures { } }.focusRequester(focus).focusable(),
            flag = if (!item.photoOutdated) null else {
                {
                    OutdatedLine(
                        "photo-flag", s.photoOutdatedLineDesk, s.replacePhoto, null,
                        onNew = { model.save { addPhotoFromPicker(replacing = photo.id) } },
                        onClear = { model.save { clearOutdated() } },
                    )
                }
            },
        ) {
            PhotoPicture(photo.hash, photo.present, s.photoOf(item.name), model::photoBytes, Modifier.fillMaxSize())
        }
    }
}

/**
 * The dialog's buttons are at least this wide: the approved page's 120, not a token on purpose (the width below which
 * Search's toolbar buttons wrap, as for Quick add's Add).
 */
internal val DIALOG_BUTTON_MIN = 120.dp
