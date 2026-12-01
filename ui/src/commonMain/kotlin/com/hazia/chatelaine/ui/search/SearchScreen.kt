package com.hazia.chatelaine.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.hazia.chatelaine.data.Item
import com.hazia.chatelaine.ui.components.ButtonKind
import com.hazia.chatelaine.ui.components.ActionButton
import com.hazia.chatelaine.ui.components.EmptyState
import com.hazia.chatelaine.ui.components.LineIcons
import com.hazia.chatelaine.ui.components.NavButton
import com.hazia.chatelaine.ui.components.sizeToken
import com.hazia.chatelaine.ui.components.spaceToken
import com.hazia.chatelaine.ui.components.type
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.selection.Removal
import com.hazia.chatelaine.ui.theme.LocalPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Search and results with the selection toolbar (docs/design/search.md). The phone and Windows layouts are designed
 * and approved apart: the phone's in `androidMain`, Windows' in `desktopMain`. Both draw the record's test tags.
 */
@Composable
expect fun SearchScreen(model: SearchModel, nav: Navigator)

/* What both layouts share: the record's elements whose look and behaviour are the same on both. */

/** Decision 6: the Undo bar stays this long after a removal, or until the next action. */
internal const val UNDO_MILLIS = 10_000L

/** The open tag picker: none, "Add tag" or "Remove tag". */
internal enum class TagPanel { None, Add, Remove }

/** The title and the ways to Tags and Settings (`top-title`, `nav-tags`, `nav-settings`). */
@Composable
internal fun SearchTopBar(nav: Navigator) {
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = sizeToken("target"))
            .padding(start = spaceToken("gutter"), end = spaceToken("s"), top = spaceToken("s"), bottom = spaceToken("s")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(s.searchTitle, Modifier.testTag("top-title").weight(1f), style = type("title", LocalPalette.current.ink))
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

/** Whether [item] shows "not placed" on its row: no place and not away (as `unplacedCount` counts). */
internal fun notPlaced(item: Item) = item.placeId == null && !item.away

/**
 * Whether the Undo bar for [removal] still shows: from the removal for [UNDO_MILLIS], or until the next action ends
 * it in the model.
 */
@Composable
internal fun undoShowing(removal: Removal?): Boolean {
    var shown by remember(removal) { mutableStateOf(removal != null) }
    LaunchedEffect(removal) {
        if (removal != null) {
            delay(UNDO_MILLIS)
            shown = false
        }
    }
    return shown && removal != null
}

/** Runs a write of the selection in [scope]; one that fails leaves things as they were, and the screen as it is. */
internal fun CoroutineScope.write(block: suspend () -> Unit) {
    launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The models read again on the next change; nothing is half done (each write is one transaction).
        }
    }
}
