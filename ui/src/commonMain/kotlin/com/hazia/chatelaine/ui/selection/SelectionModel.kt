package com.hazia.chatelaine.ui.selection

import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.ITEM_TAG
import com.hazia.chatelaine.data.TAG
import com.hazia.chatelaine.data.TagCount
import com.hazia.chatelaine.data.app.AppData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

/** A tag taken off some selected items, so Undo can put it back on exactly those (record decision 6). */
data class Removal(val tagId: String, val itemIds: List<String>)

/**
 * The selected items and the accepted tags they carry, each with how many of them carry it. [lastRemoval] is the last
 * "Remove tag", until the next action; the screen keeps its Undo bar up for 10 s at most.
 */
data class SelectionState(
    val selected: Set<String> = emptySet(),
    val tagCounts: List<TagCount> = emptyList(),
    val lastRemoval: Removal? = null,
)

/**
 * Several items at once (R05): one pick tags or untags every selected item in one write. The selection is kept when
 * the search changes (record decision 3): it counts every selected item, shown or not. A deleted item leaves it.
 */
class SelectionModel(private val app: AppData, scope: CoroutineScope) {
    private val selected = MutableStateFlow<Set<String>>(emptySet())
    private val _state = MutableStateFlow(SelectionState())
    val state: StateFlow<SelectionState> = _state.asStateFlow()

    init {
        scope.launch {
            combine(selected, app.changes(ITEM, TAG, ITEM_TAG)) { s, _ -> s }.collectLatest { refresh(it) }
        }
    }

    fun toggle(itemId: String) = select { if (itemId in it) it - itemId else it + itemId }

    /** Adds [itemIds] (the current results) to the selection; items selected under another search stay. */
    fun selectAll(itemIds: List<String>) = select { it + itemIds }

    fun clear() = select { emptySet() }

    /** Puts [tagId] on every selected item in one write; an item that has it already is left alone. */
    suspend fun addTag(tagId: String) {
        endUndo()
        val ids = selected.value.toList()
        if (ids.isNotEmpty()) app.inventory.tag(ids, tagId)
    }

    /** Makes a tag named [name] and puts it on every selected item: one action for the person; the new tag's id. */
    suspend fun addNewTag(name: String): String {
        endUndo()
        val id = app.inventory.addTag(name)
        addTag(id)
        return id
    }

    /** Takes [tagId] off the selected items that carry it, and keeps which those were for [undoRemoval]. */
    suspend fun removeTag(tagId: String) {
        val ids = selected.value
        val carriers = app.inventory.itemsWith(tagId).map { it.id }.filter { it in ids }
        if (carriers.isNotEmpty()) app.inventory.untag(carriers, tagId)
        _state.update { it.copy(lastRemoval = Removal(tagId, carriers)) }
    }

    /** Puts the last removed tag back on exactly the items it was taken from, those still here. */
    suspend fun undoRemoval() {
        val removal = _state.value.lastRemoval ?: return
        endUndo()
        if (app.inventory.getTag(removal.tagId) == null) return
        val here = app.inventory.items().map { it.id }.toSet()
        val back = removal.itemIds.filter { it in here }
        if (back.isNotEmpty()) app.inventory.tag(back, removal.tagId)
    }

    private fun select(change: (Set<String>) -> Set<String>) {
        endUndo()
        val next = selected.updateAndGet(change)
        _state.update { it.copy(selected = next) }
    }

    private fun endUndo() = _state.update { it.copy(lastRemoval = null) }

    private suspend fun refresh(s: Set<String>) {
        if (s.isEmpty()) {
            if (selected.value == s) _state.update { it.copy(selected = s, tagCounts = emptyList()) }
            return
        }
        val here = app.inventory.items().mapTo(HashSet()) { it.id }
        val gone = s.filterNot { it in here }.toSet()
        if (gone.isNotEmpty()) {
            // The new value comes back through [selected], and this pass is cancelled for it.
            selected.update { it - gone }
            return
        }
        val counts = app.inventory.tagCounts(s.toList())
        // A selection changed meanwhile has its own pass coming; these counts are not for it.
        if (selected.value == s) _state.update { it.copy(selected = s, tagCounts = counts) }
    }
}
