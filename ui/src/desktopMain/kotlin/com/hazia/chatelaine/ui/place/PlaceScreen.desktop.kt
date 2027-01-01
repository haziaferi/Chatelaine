package com.hazia.chatelaine.ui.place

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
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
import com.hazia.chatelaine.ui.item.FieldFocus
import com.hazia.chatelaine.ui.item.PANEL_TALL_ROWS
import com.hazia.chatelaine.ui.item.TextButton
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.components.Leaving
import com.hazia.chatelaine.ui.components.UnsavedQuestion
import com.hazia.chatelaine.ui.photo.rememberPhotoFocus
import kotlin.math.roundToInt

private fun KeyEvent.plain() = !isCtrlPressed && !isAltPressed && !isShiftPressed

/**
 * Windows reaches a place through Places' pane (decision 13); a `Route.Place` on its own (none is opened on Windows)
 * shows the same pane at the window's left, with its panels and dialog.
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
    val frame = rememberPaneFrame()
    val root = remember { FocusRequester() }
    val focus = remember { FieldFocus() }
    val state by model.state.collectAsState()
    val covered = state.covered
    val leaving = remember(state.sheet) { Leaving() }
    LaunchedEffect(covered) { if (!covered) root.requestFocus() }
    Box(
        Modifier.fillMaxSize().background(LocalPalette.current.bg).then(frame.origin)
            .onPreviewKeyEvent { placeKey(it, model, focus.any, leaving, onClose = onClose) }
            .focusRequester(root).focusable(),
    ) {
        PlacePane(model, photoBytes, onOpenPlace, onOpenItem, onClose, frame, focus, onMarkItems = onMarkItems)
        PlaceOverlays(model, frame, leaving, photoBytes, onOpenItem)
    }
}

/** Where a control is, also while it is scrolled out of view: a panel it opened may still be open. */
internal fun LayoutCoordinates.wholeInRoot(): Rect = findRootCoordinates().localBoundingBoxOf(this, clipBounds = false)

/** Where the pane's panels open: the screen's bounds and each control's, by name. */
internal class PaneFrame(val anchors: SnapshotStateMap<String, Rect>) {
    var bounds by mutableStateOf(Rect.Zero)
    val origin: Modifier = Modifier.onGloballyPositioned { bounds = it.boundsInRoot() }
    fun anchored(name: String) = Modifier.onGloballyPositioned { anchors[name] = it.wholeInRoot() }
}

@Composable
internal fun rememberPaneFrame() = remember { PaneFrame(mutableStateMapOf()) }

/**
 * The place's keys (decision 14): Esc closes the delete question, then a panel, then puts back the name, notes or typed
 * field being edited, then closes the pane ([onClose]); Delete asks to delete the place, and Ctrl+Z takes back what the
 * undo bar shows, when no text field of the page has the focus ([fieldFocused]), nor one beside it ([besideFocused]),
 * from which Esc puts nothing back: what the page holds unsaved there is a save that failed, tried again as it closes. A
 * name typed in a panel is asked about before Esc closes it ([leaving]).
 */
internal fun placeKey(
    e: KeyEvent, model: PlaceModel, fieldFocused: Boolean, leaving: Leaving, besideFocused: Boolean = false, onClose: () -> Unit,
): Boolean {
    if (e.type != KeyEventType.KeyDown) return false
    val st = model.state.value
    return when {
        // Replacing a photo with marks asks first: Esc keeps it.
        st.replacing != null -> if (e.key == Key.Escape) { model.keepPhoto(); true } else false
        // The photo full size (camera.md decision 4): Esc closes its question, then it; Delete asks.
        st.deletingPhoto != null -> if (e.key == Key.Escape) { model.cancelDeletePhoto(); true } else false
        st.viewingPhoto -> when {
            e.key == Key.Escape -> { model.closePhoto(); true }
            e.key == Key.Delete && e.plain() -> { model.save { askDeletePhoto() }; true }
            else -> false
        }
        st.deleting != null -> if (e.key == Key.Escape) { model.cancelDelete(); true } else false
        leaving.asking -> leaving.onKey(e)
        // As Quick add's (its decision 5): with a name typed, the field's own undo takes it.
        st.sheet.addsHere && st.draft.isEmpty() && e.key == Key.Z && e.isCtrlPressed && !e.isShiftPressed && !e.isAltPressed -> {
            model.save { undoLast() }
            true
        }
        st.sheet != null -> if (e.key == Key.Escape) { leaving.leave(model.unsaved, model::closeSheet); true } else false
        // As the Item pane (its W2): Esc first puts back the field being edited. A field saves when it loses the focus,
        // so a dirty name, notes or field draft is the focused field's.
        e.key == Key.Escape && fieldFocused && st.nameEdit.dirty -> { model.revertName(); true }
        e.key == Key.Escape && fieldFocused && st.notesEdit.dirty -> { model.revertNotes(); true }
        e.key == Key.Escape && fieldFocused && model.revertFields() -> true
        e.key == Key.Escape -> { onClose(); true }
        // Inside a text field, the field's own undo takes Ctrl+Z.
        e.key == Key.Z && e.isCtrlPressed && !e.isShiftPressed && !e.isAltPressed && !fieldFocused && !besideFocused && st.undo != null -> {
            model.save { undo() }
            true
        }
        e.key == Key.Delete && e.plain() && !fieldFocused && !besideFocused && st.place != null -> {
            model.launch { requestDelete() }
            true
        }
        else -> false
    }
}

/**
 * The place's pane (`size-pane`, decision 13): "Place" and ✕ (Esc), "Delete…" (Delete) in the header's second row, then
 * the page's sections. [focus] hears which text field of the page has the focus, for its keys. With a photo,
 * "Mark items" ([onMarkItems]) sits in that row before Delete… (camera.md decision 7).
 */
@Composable
internal fun PlacePane(
    model: PlaceModel,
    photoBytes: (String) -> ByteArray?,
    onOpenPlace: (String) -> Unit,
    onOpenItem: (String) -> Unit,
    onClose: () -> Unit,
    frame: PaneFrame,
    focus: FieldFocus,
    modifier: Modifier = Modifier,
    onMarkItems: () -> Unit = {},
    covered: Boolean = false,
) {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    Column(
        modifier
            .testTag("place-pane")
            .width(sizeToken("pane"))
            .fillMaxHeight()
            .background(p.bg)
            .startBar(sizeToken("rule"), p.rule),
    ) {
        Column(Modifier.fillMaxWidth().padding(top = spaceToken("s"), bottom = spaceToken("s"))) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = sizeToken("target")).padding(start = spaceToken("gutter"), end = spaceToken("s")),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(s.placeTitle, Modifier.testTag("place-title").weight(1f).semantics { heading() }, style = type("title", p.ink))
                Tip(s.keyEscape) { IconButton(LineIcons.x, s.close, onClose, testTag = "place-close") }
            }
            if (state.place != null) {
                FlowRow(
                    Modifier.fillMaxWidth().padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("xs")),
                    horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                    verticalArrangement = Arrangement.spacedBy(spaceToken("xs")),
                ) {
                    if (state.photo != null) TextButton(s.markItems, LineIcons.box, onMarkItems, testTag = "place-photo-mark")
                    Tip(s.keyDelete) {
                        TextButton(s.deletePlaceWindows, LineIcons.bin, { model.launch { requestDelete() } }, testTag = "place-delete", strong = true)
                    }
                }
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = spaceToken("l")),
        ) {
            PlaceSections(
                model, state, photoBytes, onOpenPlace, onOpenItem, anchor = frame::anchored, focus = focus, covered = covered,
            )
        }
        PlaceFootBar(model, state, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")), undoTip = s.keyUndo)
    }
}

/**
 * The pane's panel, under the control that opened it, and over the window the delete question and the photo full size
 * (camera.md decision 4: inset `space-gutter` × 2, as large as fits; a click on the backdrop closes it).
 */
@Composable
internal fun BoxScope.PlaceOverlays(
    model: PlaceModel,
    frame: PaneFrame,
    leaving: Leaving,
    photoBytes: (String) -> ByteArray?,
    onOpenItem: (String) -> Unit,
) {
    val state by model.state.collectAsState()
    val s = LocalStrings.current
    val sheet = state.sheet
    if (sheet != null) {
        val close = { leaving.leave(model.unsaved, model::closeSheet) }
        // A click outside the panel closes it.
        Box(Modifier.matchParentSize().pointerInput(leaving) { detectTapGestures { close() } })
        val focus = remember(sheet) { FocusRequester() }
        val title = placeSheetTitle(s, sheet, state.place?.name.orEmpty())
        val tall = sheet is PlaceSheet.Link
        val under = rememberAnchor(sheet, frame.bounds) { frame.anchors[anchorOf(sheet)] }
        val side = remember(sheet, frame.bounds) { PanelSide() }
        Panel(
            title = title,
            onClose = close,
            modifier = Modifier
                .anchoredPanel(
                    under, frame.bounds,
                    tall = if (tall) sizeToken("target") * PANEL_TALL_ROWS else null,
                    side = side,
                )
                .testTag("place-panel")
                .semantics { paneTitle = title }
                .pointerInput(Unit) { detectTapGestures { } },
            width = sizeToken("panel"),
            closeTip = s.keyEscape,
            titleTag = "pop-title",
            foot = placeSheetFoot(model, state, sheet),
        ) {
            PlaceSheetBar(model, state, focus, leaving.asking)
            Column(Modifier.weight(1f, fill = tall).verticalScroll(rememberScrollState())) {
                PlaceSheetBody(model, state, sheet, focus, fieldTestTag = "pop-field")
            }
        }
        UnsavedQuestion(leaving, wide = true) { focus.requestFocus() }
    }
    PlaceDeleteQuestion(model, state, wide = true)
    if (state.viewingPhoto && state.photo != null) {
        val p = LocalPalette.current
        val focus = rememberPhotoFocus(
            asking = state.deletingPhoto != null || state.replacing != null, flagged = state.place?.photoOutdated == true,
        )
        Box(Modifier.matchParentSize().background(p.scrim).pointerInput(Unit) { detectTapGestures { model.closePhoto() } })
        val shape = shapeToken("control")
        PlacePhotoView(
            model, state, photoBytes, wide = true,
            Modifier.matchParentSize().padding(spaceToken("gutter") * 2).testTag("photo-dialog")
                .clip(shape).border(sizeToken("rule-strong"), p.ink, shape)
                .pointerInput(Unit) { detectTapGestures { } },
            onOpenItem, close = focus,
        )
    }
    PlaceReplaceQuestion(model, state, wide = true)
}

/**
 * Places a panel `size-panel` wide by the control that opened it ([under]), inside the window ([origin]): its right
 * edge on the control's, below it when it fits, else above it (a control near the window's foot), never past the
 * window's gutters; taller than the window, its content scrolls. One [tall] goes from below the control, or as far
 * above it as that height takes, down to the window's gutter, whatever it holds: it stays put as its list changes.
 * With a [side] it stays on the side of the control it opened on, however tall it gets: below, it then moves up only by
 * what does not fit.
 */
@Composable
internal fun Modifier.anchoredPanel(under: Rect, origin: Rect, tall: Dp? = null, side: PanelSide? = null): Modifier {
    val density = LocalDensity.current
    val widthPx = with(density) { sizeToken("panel").toPx() }
    val gutter = with(density) { spaceToken("gutter").toPx() }
    val gap = with(density) { spaceToken("xs").toPx() }
    return layout { measurable, constraints ->
        val tallest = (origin.height - 2 * gutter).coerceAtLeast(0f).roundToInt()
        val below = under.bottom - origin.top + gap
        val top = tall?.let { minOf(below, origin.height - gutter - it.toPx()).coerceAtLeast(gutter) }
        val most = (if (top == null) tallest else (origin.height - gutter - top).coerceAtLeast(0f).roundToInt()).coerceAtMost(constraints.maxHeight)
        val placeable = measurable.measure(constraints.copy(minHeight = if (top == null) 0 else most, maxHeight = most))
        val x = (under.right - origin.left - widthPx).coerceIn(0f, (origin.width - widthPx - gutter).coerceAtLeast(0f))
        val above = under.top - origin.top - gap - placeable.height
        val fits = below + placeable.height <= origin.height - gutter
        val opensAbove = side?.above ?: (!fits && above >= gutter)
        if (under != Rect.Zero) side?.above = opensAbove
        val y = when {
            top != null -> top
            // Its control can be out of view, below the window.
            opensAbove && above >= gutter -> minOf(above, origin.height - gutter - placeable.height)
            fits -> below.coerceAtLeast(gutter)
            else -> (origin.height - gutter - placeable.height).coerceAtLeast(gutter)
        }
        layout(placeable.width, placeable.height) { placeable.place(x.roundToInt(), y.roundToInt()) }
    }
}

/** The side of its control an open panel is on, once it is laid out. */
internal class PanelSide {
    var above: Boolean? = null
}

/**
 * Where the control [at] was as the panel [sheet] opened, in a window of [origin]: what is added while it is open can
 * move the control, and the panel stays under the pointer.
 */
@Composable
internal fun rememberAnchor(sheet: Any, origin: Rect, at: () -> Rect?): Rect {
    val opened = remember(sheet, origin) { arrayOfNulls<Rect>(1) }
    return opened[0] ?: at()?.also { opened[0] = it } ?: Rect.Zero
}

/** The control a panel opens under: the button that opened it. */
private fun anchorOf(sheet: PlaceSheet): String = when (sheet) {
    PlaceSheet.Move -> "place-move"
    PlaceSheet.AddTag -> "tag-add"
    PlaceSheet.AddField -> "field-add"
    is PlaceSheet.Link -> "link-${sheet.defId}"
    PlaceSheet.NewPlace -> "place-child-add"
    PlaceSheet.NewItem -> "place-item-add"
    PlaceSheet.AddPhoto -> "place-photo-add"
}
