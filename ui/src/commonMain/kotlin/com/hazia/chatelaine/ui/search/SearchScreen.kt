package com.hazia.chatelaine.ui.search

import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.data.Item
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.EmptyState
import com.hazia.chatelaine.ui.components.FailureBar
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.NavButton
import com.hazia.chatelaine.ui.components.PickRow
import com.hazia.chatelaine.ui.components.SearchField
import com.hazia.chatelaine.ui.place.PlacePhotosQuestion
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.item.ItemPages
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.quickadd.QuickAddVisits
import com.hazia.chatelaine.ui.selection.SelectionModel
import com.hazia.chatelaine.ui.selection.SelectionState
import com.hazia.chatelaine.ui.components.UndoBar
import androidx.compose.runtime.DisposableEffect
import com.hazia.chatelaine.ui.theme.LocalPalette
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.hazia.chatelaine.data.Tag
import com.hazia.chatelaine.ui.components.PickerHeading
import com.hazia.chatelaine.ui.place.PlaceRows
import com.hazia.chatelaine.ui.place.MoveConfirm

/**
 * Search and results with the selection toolbar (docs/design/search.md). The phone and Windows layouts are designed
 * and approved apart: the phone's in `androidMain`, Windows' in `desktopMain`. Both draw the record's test tags.
 * "New item" opens Quick add: on the phone its own screen, on Windows the [quickAdd] visit in the item pane. An item
 * opens on the phone's Item page; on Windows its page, from [items], fills the item pane (item.md W1). After a delete,
 * the model's notice shows where the undo bar sits.
 */
@Composable
expect fun SearchScreen(model: SearchModel, nav: Navigator, quickAdd: QuickAddVisits, items: ItemPages, openPlace: (String) -> Unit)

/* What both layouts share: the record's elements whose look and behaviour are the same on both. */


/** The open picker: none, "Add tag", "Remove tag" or "Move…" (search.md S2). */
internal enum class TagPanel { None, Add, Remove, Move }

/**
 * The title and the ways to Places, Tags and Settings (`top-title`, `nav-places`, `nav-tags`, `nav-settings`). The bar
 * wraps, as the approved pages do: on a narrow phone the three go to a second line and the title keeps its own.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SearchTopBar(nav: Navigator) {
    val s = LocalStrings.current
    FlowRow(
        Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
            .padding(start = spaceToken("gutter"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(s.searchTitle, Modifier.testTag("top-title").weight(1f).semantics { heading() }, style = type("title", LocalPalette.current.ink))
        NavButton(s.navPlaces, LineIcons.pin, { nav.open(Route.Places) }, testTag = "nav-places")
        NavButton(s.navTags, LineIcons.tag, { nav.open(Route.Tags) }, testTag = "nav-tags")
        NavButton(s.navSettings, LineIcons.gear, { nav.open(Route.Settings) }, testTag = "nav-settings")
    }
}

/** The number of results (`result-count`), `meta` in `colour-sub`. */
@Composable
internal fun ResultCount(n: Int) {
    BasicText(
        LocalStrings.current.itemCount(n),
        Modifier.testTag("result-count").fillMaxWidth().padding(horizontal = spaceToken("gutter"), vertical = spaceToken("xs")),
        style = type("meta", LocalPalette.current.sub),
    )
}

/** No items at all: nothing typed or filtered, and still no results. The "Not placed" filter is left out then. */
internal fun SearchState.noItems(): Boolean =
    !loading && results.isEmpty() && text.isBlank() && resultsText.isBlank() && filters.isEmpty() && !unplacedOnly

/**
 * The empty states: no items yet (nothing typed or filtered), nothing unplaced (only the inbox filter on), or nothing
 * matching, with "Clear search", which drops the text and every filter.
 */
@Composable
internal fun SearchEmpty(state: SearchState, model: SearchModel, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    val searching = state.text.isNotBlank() || state.resultsText.isNotBlank() || state.filters.isNotEmpty()
    when {
        !searching && !state.unplacedOnly -> EmptyState(s.emptyItemsTitle, s.emptyItemsBody, modifier)
        !searching -> EmptyState(s.emptyUnplacedTitle, s.emptyUnplacedBody, modifier)
        else -> {
            val what = state.resultsText.trim().ifEmpty { state.filters.joinToString(", ") { it.name } }
            EmptyState(s.emptyResultsTitle(what), s.emptyResultsBody, modifier) {
                ActionButton(
                    s.clearSearch, { model.clearSearch() }, testTag = "clear-search", kind = ButtonKind.Ghost, icon = LineIcons.x,
                )
            }
        }
    }
}

/** Whether the search narrows the list: text, a tag filter or "Not placed". */
internal fun SearchState.narrowed() = text.isNotBlank() || filters.isNotEmpty() || unplacedOnly

/** Drops the text, the tag filters and the inbox filter: "Clear search". */
internal fun SearchModel.clearSearch() {
    setText("")
    state.value.filters.forEach { removeTagFilter(it.id) }
    setUnplacedOnly(false)
}

/** Makes [tagId] a filter chip from the type-ahead; the text that found it is done with. */
internal fun SearchModel.pickTag(tagId: String) {
    addTagFilter(tagId)
    setText("")
}

/**
 * A closed Item page whose changes could not be saved (the newest, if several), where the undo bar sits: the failure
 * bar (warning icon, ink edge, read out at once), "Couldn’t save changes to “Pins”." and "Open", which takes it up
 * again (`unsaved-text`, `unsaved-icon`, `unsaved-open`). Nothing while none is held.
 */
@Composable
internal fun UnsavedBar(items: ItemPages, modifier: Modifier = Modifier) {
    val unsaved by items.unsavedItems.collectAsState()
    val last = unsaved.lastOrNull() ?: return
    val s = LocalStrings.current
    FailureBar(
        if (unsaved.size == 1) s.itemSaveFailedNamed(last.name) else s.itemSaveFailedMore(last.name, unsaved.size - 1),
        modifier,
        textTag = "unsaved-text",
        iconTag = "unsaved-icon",
        actionLabel = s.openItem,
        onAction = { items.openUnsaved(last.itemId) },
        actionTag = "unsaved-open",
    )
}

/**
 * The bar Search shows where its undo bar sits after a tag write that failed (Add tag, a new tag, Remove tag, Undo):
 * the Item page's `itemActionFailed` on the failure bar (`search-failed-text`, `search-failed-icon`), a new bar for
 * each failure. Nothing while the last write did not fail.
 */
@Composable
internal fun WriteFailedBar(state: SelectionState, modifier: Modifier = Modifier) {
    if (!state.writeFailed) return
    key(state.failures) {
        FailureBar(
            LocalStrings.current.itemActionFailed, modifier, textTag = "search-failed-text", iconTag = "search-failed-icon",
        )
    }
}

/** No taller than half of the height still free. */
private fun Modifier.atMostHalfHeight() = layout { measurable, constraints ->
    val room = if (constraints.hasBoundedHeight) constraints.copy(minHeight = 0, maxHeight = constraints.maxHeight / 2) else constraints
    val placed = measurable.measure(room)
    layout(placed.width, placed.height) { placed.place(0, 0) }
}

/**
 * What sits where Search's undo bar sits, one at a time: the undo bar after a bulk move (search.md S2); the undo bar
 * after a tag is taken off or put on (S7); after a cleared selection; the line after a delete ([notice]; Windows shows it in the empty pane
 * instead, and passes none); an Item page closed unsaved, with Open; the bar after a failed tag write; else the photo
 * question after a move (S3). The unsaved page and the delete line come before the failed write, which would otherwise
 * hide them for its time. The photo question waits for its answer, however long, so everything else shows over it.
 */
@Composable
internal fun SearchFootBar(model: SearchModel, items: ItemPages, notice: SearchNotice?, modifier: Modifier, undoTip: String? = null) {
    val sel by model.selection.state.collectAsState()
    val unsaved by items.unsavedItems.collectAsState()
    val s = LocalStrings.current
    val removal = sel.lastRemoval
    val addition = sel.lastAddition
    val cleared = sel.lastCleared
    val move = sel.lastMove
    val ask = sel.photoAsk
    // At large text with long names it is taller than a small phone has room for: it scrolls, and the field stays.
    Box(Modifier.atMostHalfHeight().verticalScroll(rememberScrollState())) {
        when {
            move != null -> UndoBar(s.movedMany(move.from.size, move.placeName), model.selection::undoShown, modifier, undoTip = undoTip)
            removal != null -> UndoBar(
                s.removedTag(removal.tagName, removal.itemIds.size), model.selection::undoShown, modifier, undoTip = undoTip,
            )
            addition != null -> UndoBar(
                s.addedTag(addition.tagName, addition.itemIds.size), model.selection::undoShown, modifier, undoTip = undoTip,
            )
            cleared != null -> UndoBar(s.selectionCleared, model.selection::undoShown, modifier, undoTip = undoTip)
            notice != null -> NoticeBar(notice, model::undoDelete, modifier, undoTip = undoTip)
            unsaved.isNotEmpty() -> UnsavedBar(items, modifier)
            sel.writeFailed -> WriteFailedBar(sel, modifier)
            ask != null -> PlacePhotosQuestion(ask, modifier, onClose = model.selection::closePhotoQuestion) { outdated ->
                model.selection.write { answerPhotos(outdated) }
            }
        }
    }
}

/**
 * The bulk move's picker (search.md S2), the Item page's place picker for several items: "Find a place", every place
 * as a tree, sites first, indented `space-l` a level; a row picks; "Move here", in the picker's foot ([BulkMoveFoot]),
 * moves the selection there.
 */
@Composable
internal fun BulkMoveBody(selection: SelectionModel, state: SelectionState, focusModifier: Modifier = Modifier) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    DisposableEffect(selection) {
        selection.followMove()
        onDispose { selection.closeMove() }
    }
    SearchField(
        state.moveText, selection::setMoveText, focusModifier, testTag = "move-field", placeholder = s.findPlace,
        icon = LineIcons.find, label = s.findPlace,
    )
    if (state.moveText.isBlank()) {
        BasicText(
            s.allPlaces, Modifier.testTag("move-all-heading").padding(top = spaceToken("l"), bottom = spaceToken("xs")).semantics { heading() },
            style = type("meta-strong", p.sub),
        )
    }
    PlaceRows(state.moveRows, state.movePick, selection::pickMove)
}

/** The bulk move picker's foot: Move here, once a row is picked. */
@Composable
internal fun BulkMoveFoot(selection: SelectionModel, state: SelectionState, onDone: () -> Unit) =
    MoveConfirm(enabled = state.movePick != null) {
        onDone()
        selection.write { confirmMove() }
    }

/**
 * The matching tags while typing on the phone (`suggest-tag-N`), each with its count of items: a tap makes one a filter
 * chip. At most [SUGGESTED_ROWS] rows high, then they scroll: the field being typed in and the results stay in view.
 * [crowded]: at most half of the height still free, the heading scrolling too.
 */
@Composable
internal fun SuggestedTags(
    state: SearchState,
    tags: List<Tag>,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    crowded: Boolean = false,
) {
    val s = LocalStrings.current
    val scrolls = Modifier.verticalScroll(rememberScrollState())
    Column(modifier.then(if (crowded) Modifier.atMostHalfHeight().then(scrolls) else Modifier).fillMaxWidth().padding(horizontal = spaceToken("gutter"))) {
        PickerHeading(s.tagsHeading)
        Column(if (crowded) Modifier else Modifier.heightIn(max = sizeToken("target") * SUGGESTED_ROWS).then(scrolls)) {
            tags.forEachIndexed { i, tag ->
                PickRow(
                    LineIcons.tag, state.tagLabels[tag.id] ?: tag.name, { onPick(tag.id) }, testTag = "suggest-tag-$i",
                    count = s.itemCount(state.tagMatchCounts[tag.id] ?: 0),
                )
            }
        }
    }
}

/** Two rows and a half: the half one shows that there are more. */
private const val SUGGESTED_ROWS = 2.5f

/** Tells [selection] whether one of its pickers (Add, Remove) is [open] while this shows; closed again when it goes. */
@Composable
internal fun PickerOpen(selection: SelectionModel, open: Boolean) {
    DisposableEffect(selection, open) {
        selection.setPickerOpen(open)
        onDispose { selection.setPickerOpen(false) }
    }
}

/**
 * The bar [notice] shows where the undo bar sits: "Deleted “Pins”" with Undo ([onUndo]), that an Undo failed with Undo
 * again, or that the item was deleted on another device, with nothing to take back.
 */
@Composable
internal fun NoticeBar(
    notice: SearchNotice,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
    undoTip: String? = null,
    textTag: String = "undo-text",
    actionTag: String = "undo",
) {
    val s = LocalStrings.current
    when (notice) {
        is SearchNotice.Deleted ->
            UndoBar(s.deletedItem(notice.name), onUndo, modifier, undoTip = undoTip, textTag = textTag, actionTag = actionTag)
        is SearchNotice.UndoFailed -> FailureBar(
            s.itemActionFailed, modifier, textTag = textTag, iconTag = "undo-failed-icon",
            actionLabel = s.undo, onAction = onUndo, actionTag = actionTag,
        )
        SearchNotice.DeletedElsewhere -> UndoBar(s.deletedElsewhere, null, modifier, textTag = textTag)
    }
}

/** Whether [item] shows "not placed" on its row: no place and not away (as `unplacedCount` counts). */
internal fun notPlaced(item: Item) = item.placeId == null && !item.away
