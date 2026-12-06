package com.hazia.chatelaine.ui.tags

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.FailureBar
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.PickRow
import com.hazia.chatelaine.ui.components.PickerHeading
import com.hazia.chatelaine.ui.components.TagChip
import com.hazia.chatelaine.ui.components.ToggleChip
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.topRule
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.search.SearchState
import com.hazia.chatelaine.ui.search.clearSearch
import com.hazia.chatelaine.ui.search.narrowed
import com.hazia.chatelaine.ui.search.noItems
import com.hazia.chatelaine.ui.search.pickTag
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * A tag's "Add items…" (tags.md, "Adding items from a tag"): every item, with selection on and a search of its own;
 * the picks stay whatever the search shows, and one save tags and untags them all. The phone's layout is in
 * `androidMain`, Windows' in `desktopMain`.
 */
@Composable
expect fun TagItemsScreen(model: TagItemsModel, nav: Navigator)

/**
 * Back (Esc on Windows), one step at a time (owner, 2026-12-06): a narrowed list comes back whole, the picks kept;
 * then, with picks not saved, the question ([ask]); with none, the screen leaves.
 */
internal fun TagItemsModel.back(nav: Navigator, ask: () -> Unit) {
    when {
        // While a save runs, leaving would cancel it half way through what the question says; it ends in a moment.
        state.value.saving -> Unit
        search.state.value.narrowed() -> search.clearSearch()
        state.value.changes -> ask()
        else -> nav.back()
    }
}

/** ✕: as back on the whole list: the question with picks not saved, else the screen leaves; nothing while saving. */
internal fun TagItemsModel.close(nav: Navigator, ask: () -> Unit) {
    when {
        state.value.saving -> Unit
        state.value.changes -> ask()
        else -> nav.back()
    }
}

/**
 * Leaves once the picks were saved, or the tag was deleted meanwhile; only while this screen is on top, so a save and
 * a delete landing together go back once, not past the tag page.
 */
@Composable
internal fun LeaveWhenDone(state: TagItemsState, tagId: String, nav: Navigator) {
    LaunchedEffect(state.saved, state.gone) {
        if ((state.saved || state.gone) && nav.stack.value.lastOrNull() == Route.TagItems(tagId)) nav.back()
    }
}

/**
 * The matching tags while typing (`suggest-tag-N`): a tap makes one a filter chip, as on Search. Nothing while the
 * text matches no tag not already a filter.
 */
@Composable
internal fun TagItemsSuggestions(model: TagItemsModel, state: SearchState, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    val open = state.tagMatches.filter { t -> state.filters.none { it.id == t.id } }
    if (state.text.isBlank() || open.isEmpty()) return
    Column(modifier.fillMaxWidth().padding(horizontal = spaceToken("gutter"))) {
        PickerHeading(s.tagsHeading)
        open.forEachIndexed { i, tag ->
            PickRow(
                LineIcons.tag, state.tagLabels[tag.id] ?: tag.name, { model.search.pickTag(tag.id) }, testTag = "suggest-tag-$i",
                count = s.itemCount(state.tagMatchCounts[tag.id] ?: 0),
            )
        }
    }
}

/** The filter chips and "Not placed", as on Search. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TagItemsFilters(model: TagItemsModel, state: SearchState, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    FlowRow(
        modifier.fillMaxWidth().padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("s"), bottom = spaceToken("xs")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
        verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
    ) {
        state.filters.forEach { tag -> TagChip(state.tagLabels[tag.id] ?: tag.name, { model.search.removeTagFilter(tag.id) }) }
        if (!state.noItems()) ToggleChip(s.filterNotPlaced(state.unplacedCount), state.unplacedOnly, model.search::setUnplacedOnly)
    }
}

/**
 * The save bar (`picked-count`, `tag-items-save`): under a strong ink rule, what the picks are ("6 picked · 3 not
 * shown") and the primary, named by what it does; disabled with nothing to save, or while saving. A save that failed
 * shows the failure bar above it.
 */
@Composable
internal fun TagItemsSaveBar(model: TagItemsModel, state: TagItemsState, hidden: Int, modifier: Modifier = Modifier, wide: Boolean = false) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    Column(
        modifier.fillMaxWidth().topRule(sizeToken("rule-strong"), p.ink)
            .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("s"), bottom = spaceToken("l")),
        verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
    ) {
        if (state.writeFailed) {
            key(state.failures) {
                FailureBar(s.itemActionFailed, Modifier, textTag = "tag-items-failed-text", iconTag = "tag-items-failed-icon")
            }
        }
        BasicText(
            s.pickedCount(state.toAdd.size, state.toRemove.size, hidden),
            Modifier.testTag("picked-count").semantics { heading() },
            style = type("meta-strong", p.ink),
        )
        ActionButton(
            s.saveTagging(state.toAdd.size, state.toRemove.size), model::save, testTag = "tag-items-save",
            kind = ButtonKind.Primary, enabled = state.changes && !state.saving,
            modifier = if (wide) Modifier else Modifier.fillMaxWidth(),
        )
    }
}

/**
 * The question before leaving with picks not saved (`leave-title`, `leave-body`, `leave-keep`, `leave-confirm`): Keep
 * picking (outlined, focused, so Enter keeps) and Leave. [buttons] lays out the two.
 */
@Composable
internal fun LeaveQuestion(
    state: TagItemsState,
    onKeep: () -> Unit,
    onLeave: () -> Unit,
    keepFocus: FocusRequester,
    buttonModifier: Modifier,
    buttons: @Composable (keep: @Composable () -> Unit, leave: @Composable () -> Unit) -> Unit,
) {
    val p = LocalPalette.current
    val s = LocalStrings.current
    BasicText(s.leaveTitle, Modifier.testTag("leave-title").semantics { heading() }, style = type("title", p.ink))
    BasicText(
        s.leaveBody(state.toAdd.size, state.toRemove.size, state.tag?.name.orEmpty()),
        Modifier.testTag("leave-body").padding(top = spaceToken("s")), style = type("body", p.ink),
    )
    LaunchedEffect(Unit) { keepFocus.requestFocus() }
    buttons(
        { ActionButton(s.keepPicking, onKeep, testTag = "leave-keep", kind = ButtonKind.Secondary, modifier = buttonModifier.focusRequester(keepFocus)) },
        { ActionButton(s.leave, onLeave, testTag = "leave-confirm", kind = ButtonKind.Primary, modifier = buttonModifier) },
    )
}
