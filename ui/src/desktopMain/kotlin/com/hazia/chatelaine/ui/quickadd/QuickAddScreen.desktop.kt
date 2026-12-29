package com.hazia.chatelaine.ui.quickadd

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.ui.components.WithEnd
import com.hazia.chatelaine.ui.components.fieldMin
import com.hazia.chatelaine.ui.components.FailureBar
import com.hazia.chatelaine.ui.components.IconButton
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.SearchField
import com.hazia.chatelaine.ui.components.Tip
import com.hazia.chatelaine.ui.components.UndoBar
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.startBar
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.search.SearchNotice
import com.hazia.chatelaine.ui.search.NoticeBar
import kotlinx.coroutines.flow.StateFlow
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.components.Leaving
import com.hazia.chatelaine.ui.components.UnsavedQuestion
import androidx.compose.foundation.layout.Box

private fun KeyEvent.plain() = !isCtrlPressed && !isAltPressed && !isShiftPressed

/**
 * Windows has no Quick add screen (decision 9): the app never opens this route there. Kept because the common `expect`
 * needs an actual, and trivial: the pane's content, ✕ going back (the tests drive the phone's route through it).
 */
@Composable
actual fun QuickAddScreen(model: QuickAddModel, nav: Navigator, notice: StateFlow<SearchNotice?>, onUndoDelete: () -> Unit) {
    val leaving = remember { Leaving() }
    var focusTick by remember { mutableIntStateOf(0) }
    Box {
        QuickAddPane(
            model, onOpenItem = { nav.open(Route.Item(it)) }, onClose = { leaving.leave(model.unsaved) { model.letGo(); nav.back() } }, focusTick = focusTick,
            asking = leaving.asking,
        )
        UnsavedQuestion(leaving, wide = true) { focusTick++ }
    }
}

/**
 * Quick add in Search's item pane (`size-pane`, decision 9): the title and ✕ (Esc), the field and Add, this visit's
 * items at the pane's width, and the undo or failure bar at the pane's foot. The field takes the focus as the pane
 * opens and whenever [focusTick] changes (Ctrl+N again). Keys in the pane: Enter adds; Esc clears the field, then
 * [onClose]s, which ✕ does at once (whoever closes asks about a name in the field); Ctrl+Z with the field empty takes back the last add, with text in it undoes typing. [onFieldFocus]
 * tells Search whether the field has the focus (Ctrl+A then belongs to the field). A row shows its item through
 * [onOpenItem] (in Search's pane: Windows has no Item screen, item.md W1). [notice] is Search's line after a delete,
 * shown where the undo bar sits when there is nothing else to show: an item shown over the visit and deleted gives the
 * pane back to Quick add, which says so, and [onUndoDelete] is its Undo, for Ctrl+Z too while it shows. While the question about the typed name is up ([asking]), the focus is its own
 * and a failure's bar under it does not count as seen.
 */
@Composable
internal fun QuickAddPane(
    model: QuickAddModel,
    onOpenItem: (String) -> Unit,
    onClose: () -> Unit,
    focusTick: Int = 0,
    onFieldFocus: (Boolean) -> Unit = {},
    notice: SearchNotice? = null,
    onUndoDelete: () -> Unit = {},
    asking: Boolean = false,
) {
    val state by model.state.collectAsState()
    val p = LocalPalette.current
    val s = LocalStrings.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(focusTick) { if (focusTick >= 0) focus.requestFocus() }
    // A failed save (also one that comes back after Esc, which kept the visit open) puts the focus in the field, where
    // Enter tries again; the name is back in the field, and anything typed there meanwhile stays.
    LaunchedEffect(state.failures) { if (state.failures > 0 && !asking) focus.requestFocus() }

    /** The pane's keys, wherever the focus is in it. */
    fun onPaneKey(e: KeyEvent): Boolean {
        if (e.type != KeyEventType.KeyDown) return false
        return when {
            e.key == Key.Escape && e.plain() -> {
                if (model.state.value.text.isNotEmpty()) model.setText("") else onClose()
                true
            }
            // With text in the field, the field's own undo takes Ctrl+Z.
            e.key == Key.Z && e.isCtrlPressed && !e.isShiftPressed && !e.isAltPressed && model.state.value.text.isEmpty() -> {
                if (notice != null && model.noBar) onUndoDelete() else model.undo()
                true
            }
            else -> false
        }
    }

    /** Enter in the field adds. */
    fun onFieldKey(e: KeyEvent): Boolean {
        if (e.type != KeyEventType.KeyDown || !(e.key == Key.Enter || e.key == Key.NumPadEnter) || !e.plain()) return false
        model.submit()
        return true
    }

    Column(
        Modifier
            .testTag("quick-pane")
            .width(sizeToken("pane"))
            .fillMaxHeight()
            .background(p.bg)
            .startBar(sizeToken("rule"), p.rule)
            .onPreviewKeyEvent(::onPaneKey)
            .padding(vertical = spaceToken("l")),
        verticalArrangement = Arrangement.spacedBy(spaceToken("m")),
    ) {
        val inset = Modifier.padding(horizontal = spaceToken("gutter"))
        Row(
            // ✕ sits `space-s` nearer the pane's edge than the gutter, as drawn.
            Modifier.fillMaxWidth().padding(start = spaceToken("gutter"), end = spaceToken("gutter") - spaceToken("s")),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                s.quickAddTitle,
                Modifier.testTag("quick-title").weight(1f).semantics { heading() },
                style = type("title", p.ink),
            )
            Tip(s.keyEscape) { IconButton(LineIcons.x, s.close, onClose, testTag = "quick-close") }
        }
        WithEnd(
            { AddButton(model, state.text, Modifier.widthIn(min = QUICK_ADD_MIN_WIDTH_PANE)) { focus.requestFocus() } },
            inset.fillMaxWidth(), space = spaceToken("s"), least = fieldMin(s.itemName),
        ) {
            SearchField(
                state.text,
                model::setText,
                Modifier.focusRequester(focus).onFocusChanged { onFieldFocus(it.isFocused) }
                    .onPreviewKeyEvent(::onFieldKey),
                testTag = "quick-field",
                placeholder = s.itemName,
                icon = null,
                // Decision 11: the title names the field; the placeholder stays.
                label = s.quickAddTitle,
            )
        }

        if (state.added.isEmpty()) {
            BasicText(s.quickEmptyBodyWindows, inset.testTag("quick-empty-body"), style = type("meta", p.sub))
            Spacer(Modifier.weight(1f))
        } else {
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spaceToken("xs"))) {
                BasicText(
                    s.addedCount(state.added.size),
                    inset.testTag("added-count").semantics { heading() }.padding(top = spaceToken("l")),
                    style = type("meta-strong", p.sub),
                )
                // The rows run the pane's full width (the record's size exception, R96).
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = rememberAddedListState(state)) { addedRows(model, state, onOpenItem) }
            }
        }

        if (!asking) SideEffect { model.drawn(state) }
        val failed = state.failedName
        val last = state.lastAdd
        when {
            // A new bar for each failed attempt, so a repeated failure is announced again.
            failed != null -> key(state.failures) { FailureBar(s.saveFailedWindows(failed), inset) }
            last != null -> UndoBar(s.addedItem(last.name), model::undo, inset, undoTip = s.keyUndo)
            notice != null -> NoticeBar(notice, onUndoDelete, inset, undoTip = s.keyUndo)
        }
    }
}
