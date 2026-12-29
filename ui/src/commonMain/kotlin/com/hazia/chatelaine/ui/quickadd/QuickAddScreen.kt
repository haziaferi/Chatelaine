package com.hazia.chatelaine.ui.quickadd

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.ItemRow
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.search.notPlaced
import com.hazia.chatelaine.ui.search.SearchNotice
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable

/**
 * Quick add (docs/design/quick-add.md): items by name only, several in a row. The phone's layout is a screen of its
 * own, in `androidMain`; Windows' lives in Search's item pane (decision 9), in `desktopMain`, where this function
 * draws that pane's content on its own. Both draw the record's test tags. [notice] is Search's line after a delete
 * ("Deleted “Pins”"): the phone shows it where the undo bar sits, back from an item opened from the list (item.md
 * decision 7); Windows shows it at the empty pane's foot instead. [onUndoDelete] is that line's Undo.
 */
@Composable
expect fun QuickAddScreen(model: QuickAddModel, nav: Navigator, notice: StateFlow<SearchNotice?>, onUndoDelete: () -> Unit)

/* What both layouts share. */

/**
 * Where the Quick add visit is kept ([com.hazia.chatelaine.ui.AppSession]): [quickAddOpen] is the open visit's model
 * or null, [quickAdd] opens one (or gives the open one), [endQuickAdd] ends it. Windows' Search uses it for its pane.
 */
interface QuickAddVisits {
    val quickAddOpen: StateFlow<QuickAddModel?>
    fun quickAdd(): QuickAddModel
    fun endQuickAdd()
}

/** The phone's Add at least this wide (the record: not a token on purpose; Search's toolbar buttons wrap below it). */
val QUICK_ADD_MIN_WIDTH_PHONE = 120.dp

/** Windows' Add in the pane at least this wide (the pane's width allows no more beside the field). */
val QUICK_ADD_MIN_WIDTH_PANE = 96.dp

/** Add (`quick-add-item`): the primary, disabled while the field is blank (look.md "Control states"). */
@Composable
internal fun AddButton(model: QuickAddModel, text: String, modifier: Modifier = Modifier, then: () -> Unit = {}) {
    ActionButton(
        LocalStrings.current.add,
        {
            model.submit()
            then()
        },
        testTag = "quick-add-item",
        kind = ButtonKind.Primary,
        modifier = modifier,
        enabled = text.isNotBlank(),
    )
}

/**
 * The scroll of this visit's list. Decision 1: the item just added is the one to check, so whenever the newest item
 * changes (an add, or Undo of the last add) the list goes back to its top, the newest row fully in view under the
 * heading. (A lazy list otherwise keeps the rows it shows in place, and a row added above them lands out of view.)
 */
@Composable
internal fun rememberAddedListState(state: QuickAddState): LazyListState {
    val list = rememberLazyListState()
    val newest = state.added.firstOrNull()?.id
    // Kept with the list's place, so coming back from an item is not taken for an add.
    var seen by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(newest) {
        if (newest != null && newest != seen) list.scrollToItem(0)
        seen = newest
    }
    return list
}

/**
 * This visit's items (`added-N`), newest first: Search's phone row, "not placed" and the same-name note. A row opens
 * its item through [onOpen] (the phone: its Item page; Windows: Search's item pane); opening the last add's item ends
 * its undo bar ([QuickAddModel.opening]).
 */
internal fun LazyListScope.addedRows(model: QuickAddModel, state: QuickAddState, onOpen: (String) -> Unit) {
    itemsIndexed(state.added, key = { _, item -> item.id }) { i, item ->
        val s = LocalStrings.current
        ItemRow(
            name = item.name,
            tags = emptyList(),
            notPlaced = notPlaced(item),
            count = item.count,
            approx = item.approx,
            onClick = {
                model.opening(item.id)
                onOpen(item.id)
            },
            testTag = "added-$i",
            notes = if (item.id in state.sameName) listOf(s.sameName) else emptyList(),
        )
    }
}
