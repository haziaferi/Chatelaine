package com.hazia.chatelaine.ui.search

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.ItemRow
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.LocalKeyboard
import com.hazia.chatelaine.ui.components.Notice
import com.hazia.chatelaine.ui.components.Panel
import com.hazia.chatelaine.ui.components.PickRow
import com.hazia.chatelaine.ui.components.SearchField
import com.hazia.chatelaine.ui.components.SelectionToolbar
import com.hazia.chatelaine.ui.components.TagChip
import com.hazia.chatelaine.ui.components.TagPicker
import com.hazia.chatelaine.ui.components.TagPickerMode
import com.hazia.chatelaine.ui.components.Tip
import com.hazia.chatelaine.ui.components.ToggleChip
import com.hazia.chatelaine.ui.components.ToolbarAction
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.UndoBar
import com.hazia.chatelaine.ui.components.bottomRule
import com.hazia.chatelaine.ui.components.rememberResultsList
import com.hazia.chatelaine.ui.components.rememberTabRound
import com.hazia.chatelaine.ui.components.shapeToken
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.startBar
import com.hazia.chatelaine.ui.components.takesKeys
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.item.FieldFocus
import com.hazia.chatelaine.ui.item.ItemPhotoDialog
import com.hazia.chatelaine.ui.item.itemPhotoKey
import com.hazia.chatelaine.ui.item.ItemPages
import com.hazia.chatelaine.ui.item.ItemPane
import com.hazia.chatelaine.ui.item.ItemSheet
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.quickadd.QuickAddPane
import com.hazia.chatelaine.ui.quickadd.QuickAddVisits
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.components.Leaving
import com.hazia.chatelaine.ui.components.UnsavedQuestion
import androidx.compose.ui.unit.max
import kotlin.math.roundToInt
import com.hazia.chatelaine.ui.components.PickerFoot
import androidx.compose.ui.input.key.isAltPressed
import com.hazia.chatelaine.ui.components.keepsKeys
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf

/** The keyboard modifiers of the last press on a row, read before the row's click (decision 8: Ctrl- and Shift-click). */
private class PressModifiers {
    var last: PointerKeyboardModifiers? = null
}

/**
 * The Windows layout (record decisions 7 to 10): the search row (at most `size-content` wide), the filters or, while
 * selecting, the toolbar in their place, the results as a grid, and the item beside them (`size-pane`). The box shows
 * under the pointer and on every row while selecting; a click shows the row beside the results, Ctrl-click toggles it,
 * Shift-click selects the run from the last one; a long press (touch) starts selecting. Keys: Ctrl+F the field,
 * Ctrl+A every result, Esc closes a panel or clears the selection, the arrows move between rows, Enter opens the
 * item, Space selects it. Typed text shows the matching tags in a panel under the field; "Add tag" and "Remove tag"
 * open a panel under their button, closed by Esc or a click outside. "New item" or Ctrl+N puts the [quickAdd] visit in
 * the pane (decision 14), "New item" shown pressed meanwhile; a click on a result shows that item there instead, and
 * "New item" or Ctrl+N brings the visit back with its list. Esc or ✕ ends the visit (Esc clears a typed name first).
 * The pane holds the Item page itself, from [items] (item.md W1): a click, Enter on a row or a Quick add row shows its
 * item there with the cursor in Name, the arrows show it and leave the focus in the list (W3). Esc, after Search's own
 * steps, closes the item and leaves the pane empty, or gives it back to the Quick add visit the item was shown over;
 * Delete and Ctrl+Shift+S act on it from the list, and Ctrl+Z takes its undo bar's Undo. After a delete the pane's
 * foot says so. A tag write that failed leaves the failure bar where the undo bar sits.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
actual fun SearchScreen(
    model: SearchModel,
    nav: Navigator,
    quickAdd: QuickAddVisits,
    items: ItemPages,
    openPlace: (String) -> Unit,
) {
    val state by model.state.collectAsState()
    val sel by model.selection.state.collectAsState()
    val quick by quickAdd.quickAddOpen.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val density = LocalDensity.current
    val selection = model.selection
    val results = state.results

    var picker by remember { mutableStateOf(TagPanel.None) }
    var pickText by remember { mutableStateOf("") }
    // The pane's choice lives in the model, so the Item page and back leave it as it was (decisions 7 and 14).
    val pane by model.pane.collectAsState()
    val openId = pane.openId
    val notice by model.notice.collectAsState()
    // The Item page in the pane (item.md W1): its model is the session's, one open at a time.
    val itemModel = openId?.let { id -> remember(id) { items.itemPage(id) } }
    val itemState = itemModel?.state?.collectAsState()?.value
    val itemFields = remember { FieldFocus() }
    var itemFocused by remember { mutableStateOf(false) }
    LaunchedEffect(openId) { if (openId == null) items.closeItemPage() }
    // Shift-click's range starts from the last row clicked; back from another screen, from the item the pane shows.
    var anchorId by remember { mutableStateOf(model.pane.value.openId) }
    var fieldFocused by remember { mutableStateOf(false) }
    var suggestFocused by remember { mutableStateOf(-1) }
    var rootFocused by remember { mutableStateOf(false) }
    // The item of the result reached with Tab; and whether the item's pane had the keys last, for when what had them there goes.
    var rowFocused by remember { mutableStateOf<String?>(null) }
    var hasFocus by remember { mutableStateOf(false) }
    var lastInItem by remember { mutableStateOf(false) }
    LaunchedEffect(itemFocused) { if (itemFocused) lastInItem = true else if (hasFocus) lastInItem = false }
    var quickFocused by remember { mutableStateOf(false) }
    var quickFieldFocused by remember { mutableStateOf(false) }
    var quickFocusTick by remember { mutableStateOf(0) }
    // Esc closes the type-ahead until the text changes.
    var typeAheadClosed by remember(state.text) { mutableStateOf(false) }
    val press = remember { PressModifiers() }
    val rootFocus = remember { FocusRequester() }
    val itemFocus = remember { FocusRequester() }
    val keyboard = LocalKeyboard.current
    val fieldFocus = remember { FocusRequester() }
    val popFieldFocus = remember { FocusRequester() }
    val suggestFocus = remember { List(MAX_SUGGESTIONS) { FocusRequester() } }
    val listState = rememberResultsList(crowded = false, state)

    // Where the panels go, in the screen's coordinates.
    var origin by remember { mutableStateOf(Rect.Zero) }
    var findRow by remember { mutableStateOf(Rect.Zero) }
    var field by remember { mutableStateOf(Rect.Zero) }
    var toolbar by remember { mutableStateOf(Rect.Zero) }

    val selecting = sel.selected.isNotEmpty()
    val count = sel.selected.size
    // search.md S2: as selecting starts the open item's pane closes; an item opened while selecting (a click, Enter,
    // the arrows: decision 11) shows again. [hiddenAt] is the pane's opening count when selecting started.
    // Kept while another screen shows, so that one opened from there counts as opened while selecting too.
    var hiddenAt by rememberSaveable { mutableStateOf(-1) }
    LaunchedEffect(selecting) { if (!selecting) hiddenAt = -1 else if (hiddenAt < 0) hiddenAt = model.pane.value.opened }
    val itemHidden = selecting && (hiddenAt < 0 || pane.opened == hiddenAt)
    // A picker acts on the selection: with none left (cleared elsewhere, items deleted), it closes for good.
    val panel = if (selecting) picker else TagPanel.None
    // What selecting put away comes back without the cursor: the openings of the item and of Quick add that have had it.
    var named by remember { mutableIntStateOf(-1) }
    var quickGiven by remember { mutableIntStateOf(-1) }
    LaunchedEffect(selecting, panel) {
        if (selecting) {
            // With no panel over it, an item opened since selecting started is one to give the cursor to.
            named = maxOf(named, if (panel == TagPanel.None) hiddenAt else pane.opened)
            quickGiven = quickFocusTick
        }
    }
    val openIndex = results.indexOfFirst { it.id == openId }
    // Where the open row is, and, once its item is deleted, where it was: the arrows go on from there (item.md P12)
    // until another item opens or the results are of another search.
    var lastOpen by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var deletedAt by remember(state.asked) { mutableStateOf<Pair<String, Int>?>(null) }
    LaunchedEffect(openId, openIndex) {
        if (openId != null && openIndex >= 0) {
            lastOpen = openId to openIndex
            deletedAt = null
        }
    }
    LaunchedEffect(notice) {
        val deleted = (notice as? SearchNotice.Deleted)?.itemId
        if (deleted != null && deleted == lastOpen?.first) deletedAt = lastOpen
    }
    // While typing in the field: the panel covers the rows under it, so it goes when the field is left.
    val suggestions = if (!(fieldFocused || suggestFocused >= 0) || typeAheadClosed || state.text.isBlank()) {
        emptyList()
    } else {
        state.tagMatches.filter { t -> state.filters.none { it.id == t.id } }.take(MAX_SUGGESTIONS)
    }

    /** Closes the tag panel, by a pick, Esc or a click outside; the keys go back to its button, or to the screen. */
    fun closePanel() {
        picker = TagPanel.None
        if (!keyboard.back()) rootFocus.requestFocus()
    }

    // Quick add's visit is open; the pane shows it unless a result was clicked or reached since (decision 14).
    val quickShown = quick != null && !pane.overQuickAdd
    val quickHasFocus = quickShown && quickFocused

    /** The arrows: the row's item in the pane, the focus left in the list (W3). */
    fun openRow(index: Int) {
        if (index !in results.indices) return
        val id = results[index].id
        model.showInPane(id)
        anchorId = id
    }

    /**
     * The row [step] (1 or -1) from the open one. With none open, the first; after a delete, the row now in the deleted
     * one's place or the one before it, or the item itself once it is back.
     */
    fun stepRow(step: Int) {
        val spot = deletedAt
        val there = results.indexOfFirst { it.id == spot?.first }
        val row = when {
            openIndex >= 0 -> openIndex + step
            spot == null -> 0
            // Still listed though deleted: the results have not been read again yet.
            there >= 0 -> if ((notice as? SearchNotice.Undoable)?.itemId == spot.first) there + step else there
            else -> if (step > 0) spot.second else spot.second - 1
        }
        openRow(maxOf(minOf(row, results.lastIndex), 0))
    }

    /** A click or Enter on a row: its item in the pane, the cursor in its Name (W3). */
    fun showItem(id: String) {
        model.showInPane(id, focusName = true)
        anchorId = id
    }

    /**
     * ✕ or Esc on the item: the pane is left empty, or shows the Quick add visit the item was shown over, with its list
     * (Quick add's decision 9); the keys come back to the screen (W1).
     */
    fun closeItem() {
        model.closePane()
        rootFocus.requestFocus()
    }

    /** "New item" or Ctrl+N: Quick add in the pane, this visit's list kept, its field focused. */
    fun openQuick() {
        quickAdd.quickAdd()
        model.showQuickAddInPane()
        quickFocusTick++
    }

    /** ✕ or Esc: the visit ends, and the keys come back to the screen; a name in its field is asked about first. */
    val leaving = remember(quick) { Leaving() }
    fun closeQuick() = leaving.leave(quick?.unsaved) {
        quick?.letGo()
        quickAdd.endQuickAdd()
        rootFocus.requestFocus()
    }

    fun clickRow(index: Int, id: String) {
        rootFocus.requestFocus()
        // The modifiers of the press that made this click; none for a click made by keyboard (Enter on a row).
        val mods = press.last
        press.last = null
        val ctrl = mods?.isCtrlPressed == true
        val shift = mods?.isShiftPressed == true
        val anchor = results.indexOfFirst { it.id == anchorId }
        when {
            shift && anchor >= 0 -> selection.selectAll(results.subList(minOf(anchor, index), maxOf(anchor, index) + 1).map { it.id })
            ctrl -> {
                selection.toggle(id)
                anchorId = id
            }
            else -> showItem(id)
        }
    }

    /**
     * The screen's keys, seen before the focused control (preview). Esc, Ctrl+F and Ctrl+A act wherever the focus is
     * (Ctrl+A not in a text field); the arrows act from the screen, the field and the type-ahead; Enter opens the open
     * row from the screen and the field; Space acts on it only while the screen itself holds the focus, so a focused
     * button or box takes its own keys.
     */
    fun onKey(e: KeyEvent): Boolean {
        if (e.type != KeyEventType.KeyDown) return false
        if (leaving.asking) return leaving.onKey(e)
        // While selecting the item's pane is closed (search.md S2), so its keys are not taken.
        val item = if (quickShown || itemHidden) null else itemModel
        val itemNow = item?.state?.value
        // The photo view takes the keys while it is open (camera.md decision 4): Esc, ← →, Delete.
        if (item != null && itemNow?.viewing != null) {
            val handled = itemPhotoKey(e, item)
            if (handled && item.state.value.viewing == null) rootFocus.requestFocus()
            return handled
        }
        // A panel of the item holds the keys, as a question does (R154).
        if (itemNow?.sheet != null && e.isCtrlPressed && (e.key == Key.F || e.key == Key.N)) return true
        if (e.isCtrlPressed && e.key == Key.N && panel == TagPanel.None) {
            openQuick()
            return true
        }
        if (item != null && itemFocused) {
            // Search's keys that act wherever the focus is: Ctrl+F, and Ctrl+A outside a text field.
            return when {
                e.isCtrlPressed && e.key == Key.F -> {
                    fieldFocus.requestFocus()
                    true
                }
                e.isCtrlPressed && e.key == Key.A && !itemFields.any && itemNow?.sheet == null -> {
                    selection.selectAll(results.map { it.id })
                    true
                }
                // The rest are the pane's own.
                else -> false
            }
        }
        if (quickHasFocus) {
            // Search's keys that act wherever the focus is: Ctrl+F, and Ctrl+A outside a text field.
            return when {
                e.isCtrlPressed && e.key == Key.F -> {
                    fieldFocus.requestFocus()
                    true
                }
                e.isCtrlPressed && e.key == Key.A && !quickFieldFocused -> {
                    selection.selectAll(results.map { it.id })
                    true
                }
                // The rest are Quick add's own.
                else -> false
            }
        }
        if (e.key == Key.Escape) {
            val open = quick
            return when {
                panel != TagPanel.None -> {
                    closePanel()
                    true
                }
                suggestions.isNotEmpty() -> {
                    typeAheadClosed = true
                    fieldFocus.requestFocus()
                    true
                }
                selecting -> {
                    selection.clearWithUndo()
                    true
                }
                quickShown && open != null -> {
                    // A typed name is not lost by one press: the first Esc clears it, the next ends the visit.
                    if (open.state.value.text.isNotEmpty()) open.setText("") else closeQuick()
                    true
                }
                item != null -> {
                    if (itemNow?.sheet != null) item.closeSheet() else closeItem()
                    true
                }
                else -> false
            }
        }
        // While a panel is open, its field takes the keys.
        if (panel != TagPanel.None) return false
        val inTypeAhead = suggestions.isNotEmpty() && (fieldFocused || suggestFocused >= 0)
        val row = results.indexOfFirst { it.id == rowFocused }
        return when {
            e.isCtrlPressed && e.key == Key.F -> {
                fieldFocus.requestFocus()
                true
            }
            e.isCtrlPressed && e.key == Key.A && !fieldFocused -> {
                selection.selectAll(results.map { it.id })
                true
            }
            // Takes back what the undo bar shows. Inside a text field, the field's own undo takes Ctrl+Z.
            e.isCtrlPressed && !e.isShiftPressed && !e.isAltPressed && e.key == Key.Z && !fieldFocused && !itemFocused &&
                selection.canUndo -> {
                selection.undoShown()
                true
            }
            // Quick add's bar too, still in its pane when the focus has left it.
            e.isCtrlPressed && !e.isShiftPressed && !e.isAltPressed && e.key == Key.Z && !fieldFocused && quickShown &&
                quick?.state?.value?.let { it.lastAdd != null && it.failedName == null } == true -> {
                quick?.undo()
                true
            }
            // The line after a delete, where it shows: at the empty pane's foot, or Quick add's (P12).
            e.isCtrlPressed && !e.isShiftPressed && !e.isAltPressed && e.key == Key.Z && !fieldFocused &&
                notice is SearchNotice.Undoable &&
                (if (quickShown) pane.backFromGone && quick?.noBar == true else openId == null) -> {
                model.undoDelete()
                true
            }
            inTypeAhead && e.key == Key.DirectionDown -> {
                suggestFocus[minOf(suggestFocused + 1, suggestions.lastIndex)].requestFocus()
                true
            }
            inTypeAhead && e.key == Key.DirectionUp -> {
                if (suggestFocused <= 0) fieldFocus.requestFocus() else suggestFocus[suggestFocused - 1].requestFocus()
                true
            }
            // A result reached with Tab: Space and the arrows act as from the screen (decision 9).
            row >= 0 && e.key == Key.Spacebar -> {
                selection.toggle(results[row].id)
                anchorId = results[row].id
                true
            }
            row >= 0 && (e.key == Key.DirectionDown || e.key == Key.DirectionUp) -> {
                openRow((row + if (e.key == Key.DirectionDown) 1 else -1).coerceIn(results.indices))
                rootFocus.requestFocus()
                true
            }
            !(rootFocused || fieldFocused) -> false
            e.key == Key.DirectionDown -> {
                stepRow(1)
                true
            }
            e.key == Key.DirectionUp -> {
                stepRow(-1)
                true
            }
            // Enter opens the row the arrows reached, from the screen or from the field (Search decision 9).
            (e.key == Key.Enter || e.key == Key.NumPadEnter) && openIndex >= 0 -> {
                showItem(results[openIndex].id)
                true
            }
            !rootFocused -> false
            // The open item's keys, from the list (W2).
            item != null && e.key == Key.Delete && !e.isCtrlPressed && !e.isShiftPressed -> {
                item.save { delete() }
                true
            }
            item != null && e.isCtrlPressed && e.isShiftPressed && e.key == Key.S -> {
                item.openSheet(ItemSheet.Split)
                true
            }
            item != null && e.isCtrlPressed && !e.isShiftPressed && e.key == Key.Z && itemNow?.undo != null -> {
                item.save { undo() }
                true
            }
            e.key == Key.Spacebar && openIndex >= 0 -> {
                selection.toggle(results[openIndex].id)
                anchorId = results[openIndex].id
                true
            }
            else -> false
        }
    }

    LaunchedEffect(selecting) {
        // With the selection gone, an open panel closes, and the keys come back to the screen.
        if (!selecting && picker != TagPanel.None) closePanel()
    }
    // As a panel opens: the Add panel's field takes the focus, the Remove panel's first tag (once it is listed).
    val removeListed = sel.tagCounts.isNotEmpty()
    PickerOpen(selection, panel == TagPanel.Add || panel == TagPanel.Remove)
    LaunchedEffect(panel) { if (panel != TagPanel.None) keyboard.opened() }
    LaunchedEffect(panel, removeListed) {
        if (panel == TagPanel.Add || panel == TagPanel.Move || (panel == TagPanel.Remove && removeListed)) popFieldFocus.requestFocus()
    }
    LaunchedEffect(Unit) { rootFocus.requestFocus() }
    // The open row last brought into view: kept with the list's place, so coming back to Search leaves the list as it was.
    var broughtIn by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(openIndex, state.asked) {
        val row = if (openIndex < 0) null else "$openId $openIndex ${state.asked}"
        if (row == broughtIn) return@LaunchedEffect
        broughtIn = row
        if (row == null) return@LaunchedEffect
        val visible = listState.layoutInfo.visibleItemsInfo
        if (visible.none { it.index == openIndex && it.offset >= 0 && it.offset + it.size <= listState.layoutInfo.viewportEndOffset }) {
            listState.scrollToItem(openIndex)
        }
    }

    Box(
        Modifier
            .testTag("search-screen")
            .fillMaxSize()
            .background(p.bg)
            .onGloballyPositioned { origin = it.boundsInRoot() }
            .onPreviewKeyEvent(::onKey)
            .keepsKeys(rootFocus) { lastInItem && itemModel != null && !quickShown && !itemHidden && itemFocus.requestFocus() }
            .onFocusChanged {
                rootFocused = it.isFocused
                hasFocus = it.hasFocus
            }
            .takesKeys(marked = openIndex >= 0),
    ) {
        Column(Modifier.fillMaxSize()) {
            SearchTopBar(nav)
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    if (state.backupsWaiting) {
                        Notice(
                            { nav.open(Route.Settings) },
                            Modifier.widthIn(max = sizeToken("content"))
                                .padding(horizontal = spaceToken("gutter"), vertical = spaceToken("xs")),
                        )
                    }
                    Row(
                        Modifier
                            .testTag("find-row")
                            .widthIn(max = sizeToken("content"))
                            .fillMaxWidth()
                            .onGloballyPositioned { findRow = it.boundsInRoot() }
                            .padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                        horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                    ) {
                        Box(Modifier.weight(1f).onGloballyPositioned { field = it.boundsInRoot() }) {
                            // The field shows its key on the pointer only: a focus tip would cover the type-ahead.
                            Tip(s.keyFind, onFocus = false) {
                                SearchField(
                                    state.text,
                                    model::setText,
                                    Modifier.focusRequester(fieldFocus).onFocusChanged { fieldFocused = it.isFocused },
                                )
                            }
                        }
                        Tip(s.keyNew) {
                            ActionButton(
                                s.newItem, ::openQuick, testTag = "quick-add", kind = ButtonKind.Secondary,
                                icon = LineIcons.plus, on = quickShown,
                            )
                        }
                    }

                    if (selecting) {
                        SelectionToolbar(
                            count = count,
                            // search.md S1: Move…, Add tag, Remove tag, three equal outlined buttons.
                            actions = listOf(
                                ToolbarAction("search-move", s.moveMany, destructive = false) {
                                    selection.openMove()
                                    picker = TagPanel.Move
                                },
                                ToolbarAction("tag-add", s.tagAdd, destructive = false) {
                                    pickText = ""
                                    selection.setPickText("")
                                    picker = TagPanel.Add
                                },
                                ToolbarAction("tag-remove", s.tagRemove, destructive = false) { picker = TagPanel.Remove },
                            ),
                            outlined = true,
                            onSelectAll = { selection.selectAll(results.map { it.id }) },
                            onClear = selection::clear,
                            resultCount = results.size,
                            wide = true,
                            selectAllTip = s.keySelectAll,
                            clearTip = s.keyEscape,
                            // The actions end the bar, at its gutter: the panels open under them from there.
                            modifier = Modifier.onGloballyPositioned { toolbar = it.boundsInRoot() },
                        )
                    } else {
                        FlowRow(
                            Modifier.fillMaxWidth().padding(
                                start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("xs"), bottom = spaceToken("s"),
                            ),
                            horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                            verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
                        ) {
                            state.filters.forEach { tag -> TagChip(state.tagLabels[tag.id] ?: tag.name, { model.removeTagFilter(tag.id) }) }
                            if (!state.noItems()) ToggleChip(s.filterNotPlaced(state.unplacedCount), state.unplacedOnly, model::setUnplacedOnly)
                        }
                    }

                    when {
                        state.loading -> Spacer(Modifier.weight(1f))
                        results.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth()) { SearchEmpty(state, model) }
                        else -> Column(Modifier.weight(1f)) {
                            ResultCount(results.size)
                            GridHead(place = true)
                            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState) {
                                itemsIndexed(results, key = { _, item -> item.id }) { i, item ->
                                    val id = item.id
                                    ItemRow(
                                        name = item.name,
                                        tags = state.rowTags[id].orEmpty(),
                                        notPlaced = notPlaced(item),
                                        count = item.count,
                                        approx = item.approx,
                                        onClick = { clickRow(i, id) },
                                        testTag = "row-$i",
                                        modifier = Modifier.onFocusChanged {
                                            if (it.isFocused) rowFocused = id else if (rowFocused == id) rowFocused = null
                                        }.pointerInput(Unit) {
                                            awaitPointerEventScope {
                                                while (true) {
                                                    val e = awaitPointerEvent(PointerEventPass.Initial)
                                                    if (e.type == PointerEventType.Press) press.last = e.keyboardModifiers
                                                }
                                            }
                                        },
                                        selecting = selecting,
                                        selected = id in sel.selected,
                                        onToggle = {
                                            selection.toggle(id)
                                            anchorId = id
                                        },
                                        onLongPress = { if (id !in sel.selected) selection.toggle(id) },
                                        wide = true,
                                        open = id == openId,
                                        place = state.rowPlaces[id],
                                        words = state.resultWords,
                                        placeTag = "result-$i-place",
                                        keys = id == openId && rootFocused && keyboard.last,
                                    )
                                }
                            }
                        }
                    }

                    // The line after a delete shows at the pane's foot instead (or Quick add's, over a visit).
                    SearchFootBar(
                        model, items, null,
                        Modifier.widthIn(max = sizeToken("content")).padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
                        undoTip = s.keyUndo,
                    )
                }

                val visit = quick
                if (panel == TagPanel.Move) {
                    // The picker in the pane's place, so the Place column stays in view (search.md S2).
                    MovePane(count, ::closePanel, foot = { BulkMoveFoot(selection, sel, onDone = ::closePanel) }) {
                        BulkMoveBody(selection, sel, focusModifier = Modifier.focusRequester(popFieldFocus))
                    }
                } else if (itemHidden && !quickShown && openId != null) {
                    // The open item's pane is closed while selecting (S2); it comes back with the selection gone.
                    EmptyPane(null, model::undoDelete)
                } else if (quickShown && visit != null) {
                    Box(Modifier.fillMaxHeight().onFocusChanged { quickFocused = it.hasFocus }) {
                        QuickAddPane(
                            visit, onOpenItem = ::showItem, onClose = ::closeQuick, focusTick = if (quickFocusTick == quickGiven) -1 else quickFocusTick,
                            onFieldFocus = { quickFieldFocused = it },
                            notice = if (pane.backFromGone) notice else null,
                            onUndoDelete = model::undoDelete,
                            asking = leaving.asking,
                        )
                    }
                } else if (itemModel != null) {
                    Box(Modifier.fillMaxHeight().onFocusChanged { itemFocused = it.hasFocus }) {
                        key(itemModel) {
                            ItemPane(
                                itemModel, onClose = ::closeItem,
                                focusName = if (pane.focusName && pane.opened != named) pane.opened else -1,
                                focus = itemFields, paneFocus = itemFocus, onOpenPlace = openPlace, onOpenItem = ::showItem,
                            )
                        }
                    }
                } else {
                    EmptyPane(notice, model::undoDelete)
                }
            }
        }

        // The matching tags, in a panel under the field (decision 10's type-ahead).
        if (suggestions.isNotEmpty() && panel == TagPanel.None) {
            DisposableEffect(Unit) { onDispose { suggestFocused = -1 } }
            Column(
                Modifier
                    .offset { IntOffset((field.left - origin.left).roundToInt(), (findRow.bottom - origin.top).roundToInt()) }
                    .testTag("suggest-panel")
                    .width(sizeToken("panel-wide"))
                    .clip(shapeToken("control"))
                    .background(p.bg)
                    .border(sizeToken("rule"), p.edge, shapeToken("control"))
                    .padding(start = spaceToken("s"), end = spaceToken("s"), bottom = spaceToken("s")),
            ) {
                BasicText(
                    s.tagsHeading,
                    Modifier.padding(top = spaceToken("s"), bottom = spaceToken("xs")),
                    style = type("meta-strong", p.sub),
                )
                suggestions.forEachIndexed { i, tag ->
                    PickRow(
                        LineIcons.tag, state.tagLabels[tag.id] ?: tag.name,
                        {
                            model.pickTag(tag.id)
                            fieldFocus.requestFocus()
                        },
                        testTag = "suggest-tag-$i",
                        // A tag pressed or reached by Down takes the focus from the field; the panel stays for it.
                        modifier = Modifier.focusRequester(suggestFocus[i]).onFocusChanged {
                            if (it.isFocused) suggestFocused = i else if (suggestFocused == i) suggestFocused = -1
                        },
                        count = s.itemCount(state.tagMatchCounts[tag.id] ?: 0),
                    )
                }
            }
        }

        UnsavedQuestion(leaving, wide = true) { quickFocusTick++ }
        // The open item's photo full size, over the whole window (camera.md decision 4).
        if (itemModel != null && !quickShown && !itemHidden && itemState?.viewing != null) ItemPhotoDialog(itemModel)

        if (panel == TagPanel.Add || panel == TagPanel.Remove) {
            // A click outside the panel closes it.
            Box(
                Modifier.matchParentSize().pointerInput(Unit) {
                    detectTapGestures { closePanel() }
                },
            )
            val panelWidth = sizeToken("panel")
            val widthPx = with(density) { panelWidth.toPx() }
            val gap = with(density) { spaceToken("xs").toPx() }
            val bar = toolbar
            val x =(bar.right - origin.left - with(density) { spaceToken("gutter").toPx() } - widthPx).coerceAtLeast(0f)
            val y = bar.bottom - origin.top + gap
            // Down to the window's bottom gutter at most; the list scrolls inside.
            val room = with(density) { (origin.height - y - spaceToken("gutter").toPx()).coerceAtLeast(0f).toDp() }
            Panel(
                title = if (panel == TagPanel.Add) s.addTagTitle(count) else s.removeTagTitle(count),
                onClose = ::closePanel,
                modifier = Modifier
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .heightIn(max = max(room, sizeToken("target") * 3))
                    .testTag("tag-panel")
                    // Clicks on the panel stay on it.
                    .pointerInput(Unit) { detectTapGestures { } },
                width = panelWidth,
                closeTip = s.keyEscape,
            ) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    if (panel == TagPanel.Add) {
                        TagPicker(
                            mode = TagPickerMode.Add,
                            selectedCount = count,
                            tags = sel.pickMatches,
                            onPick = { tag ->
                                closePanel()
                                selection.write { addTag(tag.id) }
                            },
                            text = pickText,
                            onText = {
                                pickText = it
                                selection.setPickText(it)
                            },
                            onNewTag = { name ->
                                closePanel()
                                selection.write { addNewTag(name) }
                            },
                            fieldTestTag = "pop-field",
                            focusModifier = Modifier.focusRequester(popFieldFocus),
                            tagNames = sel.tagNames,
                            labels = sel.pickLabels,
                        )
                    } else {
                        TagPicker(
                            mode = TagPickerMode.Remove,
                            selectedCount = count,
                            tags = sel.tagCounts,
                            labels = sel.pickLabels,
                            focusModifier = Modifier.focusRequester(popFieldFocus),
                            onPick = { tag ->
                                closePanel()
                                selection.write { removeTag(tag.id) }
                            },
                        )
                    }
                }
            }
        }
    }
}

/** As many tags as `matchingTags` gives the type-ahead. */
private const val MAX_SUGGESTIONS = 8

/** The grid's column heads (Name, Tags, and Place with [place]) over the rows, in `meta` `colour-sub`. */
@Composable
internal fun GridHead(place: Boolean = false) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().bottomRule(sizeToken("rule"), p.rule)
            .padding(start = spaceToken("xs"), end = spaceToken("l"), top = spaceToken("xs"), bottom = spaceToken("xs")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("m")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(sizeToken("target")))
        BasicText(s.colName, Modifier.weight(1f), style = type("meta", p.sub))
        BasicText(s.colTags, Modifier.weight(1f), style = type("meta", p.sub))
        if (place) BasicText(s.colPlace, Modifier.weight(1f), style = type("meta", p.sub))
        Spacer(Modifier.size(sizeToken("icon")))
    }
}

/**
 * The pane with no item in it (W1: after ✕ or Esc, or a delete): empty, with the line after a delete at its foot
 * ("Deleted “Pins”" and Undo, [onUndo]; item.md decision 7 and P12), where the item's undo bar sat.
 */
@Composable
private fun EmptyPane(notice: SearchNotice?, onUndo: () -> Unit) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    Column(
        Modifier
            .testTag("item-pane")
            .width(sizeToken("pane"))
            .fillMaxHeight()
            .startBar(sizeToken("rule"), p.rule),
    ) {
        Spacer(Modifier.weight(1f))
        if (notice != null) {
            NoticeBar(notice, onUndo, Modifier.padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")), undoTip = s.keyUndo)
        }
    }
}

/**
 * The bulk move's picker in the item pane's place (search.md S2): the title "Move 3 items to…" (`move-title`), ✕
 * (`move-close`, Esc) and the picker under them, scrolling inside the pane over its [foot], which stays in view. It holds
 * Tab while it is open.
 */
@Composable
private fun MovePane(count: Int, onClose: () -> Unit, foot: @Composable () -> Unit, body: @Composable () -> Unit) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    val round = rememberTabRound()
    Column(
        Modifier
            .testTag("item-pane")
            .then(round.holds)
            .width(sizeToken("pane"))
            .fillMaxHeight()
            .startBar(sizeToken("rule"), p.rule)
            .padding(top = spaceToken("s")),
    ) {
        val sides = Modifier.padding(horizontal = spaceToken("gutter"))
        Row(sides, verticalAlignment = Alignment.CenterVertically) {
            BasicText(s.moveManyTitle(count), Modifier.testTag("move-title").weight(1f), style = type("title", p.ink))
            Tip(s.keyEscape) { IconButton(LineIcons.x, s.close, onClose, testTag = "move-close", modifier = round.first) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).then(sides).padding(bottom = spaceToken("s"))) { body() }
        PickerFoot(foot)
        round.End()
    }
}
