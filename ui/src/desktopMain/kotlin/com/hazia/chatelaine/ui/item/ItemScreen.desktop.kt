package com.hazia.chatelaine.ui.item

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.LocalKeyboard
import com.hazia.chatelaine.ui.components.Panel
import com.hazia.chatelaine.ui.components.Tip
import com.hazia.chatelaine.ui.components.shapeToken
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.startBar
import com.hazia.chatelaine.ui.components.takesKeys
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.place.rememberAnchor
import com.hazia.chatelaine.ui.place.wholeInRoot
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.photo.OutdatedLine
import com.hazia.chatelaine.ui.photo.PhotoPicture
import com.hazia.chatelaine.ui.photo.PhotoViewFrame
import com.hazia.chatelaine.ui.photo.rememberPhotoFocus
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
 * Add field open Search's panel under what opened them; a part of the place's path opens that place ([onOpenPlace]), a link what it points to ([onOpenItem] an item). Keys (W2): Enter saves Name and How many; in Notes Tab moves on and saves.
 * Esc closes an open panel, then puts back the field being edited, then [onClose]s. Ctrl+Z outside a text field takes
 * the undo bar's Undo; Delete there deletes the item (P12); Ctrl+Shift+S opens Split. Each new [focusName] puts the cursor
 * in Name (W3); [focus] tells Search which field has the focus, and [paneFocus] gives the pane its keys.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ItemPane(
    model: ItemModel,
    onClose: () -> Unit,
    focusName: Int = -1,
    focus: FieldFocus = remember { FieldFocus() },
    paneFocus: FocusRequester = remember { FocusRequester() },
    onOpenPlace: (String) -> Unit = {},
    onOpenItem: (String) -> Unit = {},
) {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val density = LocalDensity.current
    val nameFocus = remember { FocusRequester() }
    val panelFocus = remember { FocusRequester() }
    var origin by remember { mutableStateOf(Rect.Zero) }
    val anchors = remember { mutableStateMapOf<String, Rect>() }
    val sheet = state.sheet
    val loaded = state.item != null

    LaunchedEffect(focusName, loaded) { if (focusName >= 0 && loaded) nameFocus.requestFocus() }
    // As a panel opens, its first control takes the focus; as it closes, by a pick too, the keys it had come back to
    // the button it was opened from, or the pane. Not when they had gone elsewhere, as to Search's field.
    var panelHasKeys by remember { mutableStateOf(false) }
    val keyboard = LocalKeyboard.current
    LaunchedEffect(sheet) {
        if (sheet != null) {
            keyboard.opened()
            panelFocus.requestFocus()
        } else {
            if (panelHasKeys && state.viewing == null && !keyboard.back()) paneFocus.requestFocus()
            panelHasKeys = false
        }
    }
    // The photo full size is over the window, but opened from here.
    LaunchedEffect(state.viewing != null) {
        if (state.viewing != null) keyboard.opened() else keyboard.back()
    }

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
                model.save { openSplit() }
                true
            }
            // Inside a text field, the field's own undo takes Ctrl+Z, and Delete deletes text.
            focus.any -> false
            e.key == Key.Z && e.isCtrlPressed && !e.isShiftPressed && !e.isAltPressed && st.undo != null -> {
                model.save { undo() }
                true
            }
            e.key == Key.Delete && e.plain() -> {
                model.save { delete() }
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

    fun anchored(name: String) = Modifier.onGloballyPositioned { anchors[name] = it.wholeInRoot() }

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
            .takesKeys(),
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
                            TextButton(s.deleteItemWindows, LineIcons.bin, { model.save { delete() } }, testTag = "item-delete", strong = true)
                        }
                        if (state.canSplit) {
                            Tip(s.keySplit) {
                                ActionButton(
                                    s.splitItemWindows, { model.save { openSplit() } }, testTag = "item-split",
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
                        model, state, focus, onOpenPlace, onOpenItem,
                        nameModifier = Modifier.focusRequester(nameFocus).onPreviewKeyEvent(::onNameKey),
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
            val button = when (sheet) {
                ItemSheet.Split -> anchors["header"]
                ItemSheet.AddTag -> anchors["item-tag-add"]
                is ItemSheet.Earlier -> anchors["earlier-${sheet.group.key}"]
                is ItemSheet.FieldEarlier -> anchors["field-earlier-${sheet.defId}"]
                ItemSheet.Move -> anchors["item-move"]
                ItemSheet.AddField -> anchors["field-add"]
                is ItemSheet.Link -> anchors["link-${sheet.defId}"]
                // Windows has no Add a photo sheet (R21): Add photo opens the file picker at once.
                is ItemSheet.AddPhoto -> anchors["item-photo-add"]
            }
            val under = rememberAnchor(sheet, origin) { button }
            val panelWidth = sizeToken("panel")
            val gutter = with(density) { spaceToken("gutter").toPx() }
            val x = (origin.width - gutter - with(density) { panelWidth.toPx() }).coerceAtLeast(0f)
            // Just under its anchor and down to the pane's bottom gutter at most, the content scrolling inside. With less
            // room there than its title, a heading and three rows take, it opens that much above the gutter, whatever it
            // holds: it stays put while what is typed in it changes its list. The link picker, with a field above its list
            // and a button below, takes PANEL_TALL_ROWS and goes down to the gutter.
            val lowest = origin.height - gutter
            val below = under.bottom - origin.top + with(density) { spaceToken("xs").toPx() }
            val tall = sheet is ItemSheet.Link
            val least = with(density) { (sizeToken("target") * if (tall) PANEL_TALL_ROWS else PANEL_LEAST_ROWS).toPx() }
            val y = min(below, lowest - least).coerceAtLeast(0f)
            val room = with(density) { (lowest - y).coerceAtLeast(0f).toDp() }
            Panel(
                title = sheetTitle(s, sheet, state.item?.name.orEmpty()),
                onClose = ::closeSheet,
                modifier = Modifier
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .then(if (tall) Modifier.height(room) else Modifier.heightIn(max = room))
                    .testTag("item-panel")
                    // A pick closes the sheet before the panel, and the focus with it, goes: that loss does not count.
                    .onFocusChanged { if (it.hasFocus) panelHasKeys = true else if (model.state.value.sheet != null) panelHasKeys = false }
                    .semantics { paneTitle = sheetTitle(s, sheet, state.item?.name.orEmpty()) }
                    // Clicks on the panel stay on it.
                    .pointerInput(Unit) { detectTapGestures { } },
                width = panelWidth,
                closeTip = s.keyEscape,
                foot = itemSheetFoot(model, state, sheet),
            ) {
                ItemSheetBar(model, state)
                Column(Modifier.weight(1f, fill = tall).verticalScroll(rememberScrollState())) {
                    when (sheet) {
                        ItemSheet.Split -> SplitBody(model, state, onDone = ::closeSheet, confirmModifier = Modifier.focusRequester(panelFocus))
                        ItemSheet.AddTag -> TagAddBody(model, "pop-field", panelFocus)
                        is ItemSheet.Earlier, is ItemSheet.FieldEarlier -> EarlierBody(model, state, sheet, ::closeSheet, focus = panelFocus)
                        ItemSheet.Move -> MoveBody(model, state, Modifier.focusRequester(panelFocus))
                        is ItemSheet.Link -> ItemLinkBody(model, Modifier.focusRequester(panelFocus))
                        ItemSheet.AddField -> AddFieldBody(model, state, Modifier.focusRequester(panelFocus))
                        is ItemSheet.AddPhoto -> Box(Modifier.focusRequester(panelFocus).focusable())
                    }
                }
            }
        }
    }
}

/** What a panel always has the height for, in rows: its title and padding (two), a heading and three rows. */
private const val PANEL_LEAST_ROWS = 6

/** The height the link picker's panel always has, in rows: the above, its field, its button and more of its list. */
internal const val PANEL_TALL_ROWS = 12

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
 * fits; "Bleach · 1 of 2" with ← → and their buttons (one photo: its name). The outdated line's "Replace…" replaces the photo shown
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
    val focus = rememberPhotoFocus(asking = state.deletingPhoto != null, flagged = item.photoOutdated)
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
                .clip(shape).border(sizeToken("rule-strong"), p.ink, shape)
                .pointerInput(Unit) { detectTapGestures { } },
            close = focus,
            turn = if (state.photos.size < 2) null else ({ PhotoArrows(viewing, state.photos.lastIndex, model::showPhoto) }),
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
 * The buttons beside the photo view's title (camera.md decision 4): the photo before the one [at] (`photo-previous`, ←)
 * and the one after it (`photo-next`, →), each off at its end. One that goes off while it has the focus gives it to the
 * other: with the focus nowhere, the keys would do nothing.
 */
@Composable
private fun PhotoArrows(at: Int, last: Int, onTurn: (Int) -> Unit) {
    val s = LocalStrings.current
    val previous = remember { FocusRequester() }
    val next = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    // Read as the photo turns, before the button goes off and loses it.
    val held = remember(at, last) { focused }
    LaunchedEffect(at, last) {
        if (held && at == last) previous.requestFocus() else if (held && at == 0) next.requestFocus()
    }
    Row(Modifier.onFocusChanged { focused = it.hasFocus }) {
        Tip(s.keyLeft) {
            IconButton(
                LineIcons.back, s.previousPhoto, { onTurn(at - 1) }, testTag = "photo-previous",
                modifier = Modifier.focusRequester(previous), enabled = at > 0,
            )
        }
        Tip(s.keyRight) {
            IconButton(
                LineIcons.chevron, s.nextPhoto, { onTurn(at + 1) }, testTag = "photo-next",
                modifier = Modifier.focusRequester(next), enabled = at < last,
            )
        }
    }
}
