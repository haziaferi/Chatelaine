package com.hazia.chatelaine.ui.search

import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.ITEM_TAG
import com.hazia.chatelaine.data.Item
import com.hazia.chatelaine.data.SearchQuery
import com.hazia.chatelaine.data.TAG
import com.hazia.chatelaine.data.Tag
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.ui.selection.SelectionModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What Search shows. [text] is what the field holds, at once; [results], [tagMatches] and [unplacedCount] follow
 * 150 ms after the last keystroke. [unplacedCount] is how many items of the current search have no place, the
 * "Not placed" toggle aside. [loading] until the first results are read.
 */
data class SearchState(
    val text: String = "",
    val filters: List<Tag> = emptyList(),
    val unplacedOnly: Boolean = false,
    val results: List<Item> = emptyList(),
    val tagMatches: List<Tag> = emptyList(),
    val unplacedCount: Int = 0,
    val loading: Boolean = true,
)

/**
 * Search and its results (docs/design/search.md): text over item and tag names with sub-tags (R81), tag filters, the
 * unplaced inbox, and the [selection]. Results are read again after every change to items, tags or their links, made
 * here or elsewhere; a filter whose tag was deleted is dropped.
 */
@OptIn(FlowPreview::class)
class SearchModel(private val app: AppData, scope: CoroutineScope) {
    val selection = SelectionModel(app, scope)

    private val text = MutableStateFlow("")
    private val filterIds = MutableStateFlow<List<String>>(emptyList())
    private val unplacedOnly = MutableStateFlow(false)
    private val _state = MutableStateFlow(SearchState())
    val state: StateFlow<SearchState> = _state.asStateFlow()

    init {
        var first = true
        val typed = text.debounce { if (first) 0L.also { first = false } else TYPING_PAUSE_MS }
        scope.launch {
            combine(typed, filterIds, unplacedOnly, app.changes(ITEM, TAG, ITEM_TAG)) { t, f, u, _ ->
                SearchQuery(t, f.toSet(), u) to f
            }.collectLatest { (query, order) -> read(query, order) }
        }
    }

    fun setText(text: String) {
        this.text.value = text
        _state.update { it.copy(text = text) }
    }

    fun addTagFilter(tagId: String) = filterIds.update { if (tagId in it) it else it + tagId }

    fun removeTagFilter(tagId: String) = filterIds.update { it - tagId }

    fun setUnplacedOnly(on: Boolean) {
        unplacedOnly.value = on
        _state.update { it.copy(unplacedOnly = on) }
    }

    private suspend fun read(query: SearchQuery, order: List<String>) {
        val tags = order.map { it to app.inventory.getTag(it) }
        val gone = tags.filter { it.second == null }.map { it.first }
        if (gone.isNotEmpty()) {
            // The new list comes back through [filterIds], and this pass is cancelled for it.
            filterIds.update { it - gone.toSet() }
            return
        }
        val results = app.inventory.search(query)
        val unplaced = if (query.unplacedOnly) results.size else app.inventory.search(query.copy(unplacedOnly = true)).size
        val matches = app.inventory.matchingTags(query.text)
        _state.update {
            it.copy(
                filters = tags.mapNotNull { (_, tag) -> tag },
                results = results,
                tagMatches = matches,
                unplacedCount = unplaced,
                loading = false,
            )
        }
    }

    private companion object {
        const val TYPING_PAUSE_MS = 150L
    }
}
