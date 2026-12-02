package com.hazia.chatelaine.ui.selection

import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.ITEM_TAG
import com.hazia.chatelaine.data.PLACE_TABLE
import com.hazia.chatelaine.data.TAG
import com.hazia.chatelaine.data.Tag
import com.hazia.chatelaine.data.TagCount
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.sameItemName
import com.hazia.chatelaine.ui.search.tagPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

/**
 * A tag taken off some selected items, so Undo can put it back on exactly those (record decision 6). [tagName] is the
 * tag's name as it was taken off, for the Undo bar.
 */
data class Removal(val tagId: String, val itemIds: List<String>, val tagName: String = "")

/** Decision 6: the Undo bar stays this long after a removal, or until the next action. */
const val UNDO_MILLIS = 10_000L

/**
 * The selected items and the accepted tags they carry, each with how many of them carry it. [lastRemoval] is the last
 * "Remove tag", until the next action or for [UNDO_MILLIS] at most (kept here, so leaving Search or a rotation does not
 * restart it). [pickMatches] are the tag
 * picker's type-ahead ([SelectionModel.setPickText]): the matching tags, each with how many selected items carry it.
 * While the add picker is open ([SelectionModel.setPickerOpen]), [tagNames] are every tag's name, read with each
 * change, not with the typing: the picker offers a new tag only for a name none of them has (the matches follow the
 * typing 150 ms late), and none at all while they are null (not read yet, or the picker closed); [pickLabels] are the matches' paths by tag id ("sewing › buttons"), as the picker's rows show
 * them. [writeFailed] while the last tag write failed, for [UNDO_MILLIS] at most, until the next write or a change of
 * the selection; [failures] counts the failed writes, so each one is read out anew.
 */
data class SelectionState(
    val selected: Set<String> = emptySet(),
    val tagCounts: List<TagCount> = emptyList(),
    val lastRemoval: Removal? = null,
    val pickMatches: List<TagCount> = emptyList(),
    val tagNames: List<String>? = null,
    val writeFailed: Boolean = false,
    val failures: Int = 0,
    val pickLabels: Map<String, String> = emptyMap(),
)

/**
 * The tag a new tag named [name] would duplicate, among [tags] named so (case and outer spaces ignored): a top-level one
 * first, then one written exactly so, before any sub-tag. Null when none has the name.
 */
fun tagNamed(tags: List<Tag>, name: String): Tag? {
    val trimmed = name.trim()
    return tags.filter { sameItemName(it.name, trimmed) }
        .minWithOrNull(compareBy<Tag>({ it.parentId != null }, { it.name.trim() != trimmed }))
}

/**
 * Several items at once (R05): one pick tags or untags every selected item in one write. The selection is kept when
 * the search changes (record decision 3): it counts every selected item, shown or not. A deleted item leaves it.
 * Tags here are the accepted ones, as the counts show them: Remove takes off accepted tags only, leaving a suggestion
 * alone; Add and Undo put the tag on as accepted, which accepts a suggestion of it (`Inventory.tag`). A read that
 * fails leaves the last state as it was, and the next change reads again.
 */
@OptIn(FlowPreview::class)
class SelectionModel(private val app: AppData, private val scope: CoroutineScope, private val undoMillis: Long = UNDO_MILLIS) {
    private val selected = MutableStateFlow<Set<String>>(emptySet())
    private val pickText = MutableStateFlow("")
    private val pickerOpen = MutableStateFlow(false)
    private val _state = MutableStateFlow(SelectionState())
    val state: StateFlow<SelectionState> = _state.asStateFlow()

    private class Pass(val selected: Set<String>, val text: String, val open: Boolean)

    init {
        var first = true
        val typed = pickText.debounce { if (first) 0L.also { first = false } else TYPING_PAUSE_MS }
        scope.launch {
            combine(selected, typed, pickerOpen, app.changes(ITEM, TAG, ITEM_TAG, PLACE_TABLE)) { s, t, o, _ -> Pass(s, t, o) }
                .collectLatest { pass ->
                    try {
                        refresh(pass.selected, pass.text, pass.open)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // The last good state stays; the next change reads again.
                    }
                }
        }
    }

    /**
     * Runs a tag write ([addTag], [addNewTag], [removeTag], [undoRemoval]) in the model's scope, so it ends even when
     * the screen that asked for it has gone. One that fails changes nothing (each write is one transaction) and sets
     * [SelectionState.writeFailed], which the screen shows where its undo bar sits; the models read again on the next
     * change.
     */
    fun write(block: suspend SelectionModel.() -> Unit) {
        _state.update { it.copy(writeFailed = false) }
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Nothing half done; the screen says so, for the undo bar's time at most.
                val mine = _state.updateAndGet { it.copy(writeFailed = true, failures = it.failures + 1) }.failures
                delay(undoMillis)
                _state.update { if (it.failures == mine) it.copy(writeFailed = false) else it }
            }
        }
    }

    /** Whether the add picker is open: only then are every tag's name and the matches' paths read. */
    fun setPickerOpen(open: Boolean) {
        pickerOpen.value = open
    }

    fun toggle(itemId: String) = select { if (itemId in it) it - itemId else it + itemId }

    /** Adds [itemIds] (the current results) to the selection; items selected under another search stay. */
    fun selectAll(itemIds: List<String>) = select { it + itemIds }

    fun clear() = select { emptySet() }

    /** The tag picker's text; [SelectionState.pickMatches] follow 150 ms after the last keystroke. */
    fun setPickText(text: String) {
        pickText.value = text
    }

    /**
     * Puts [tagId] on every selected item still here, in one write; an item that has it already is left alone, and
     * one deleted meanwhile leaves the selection.
     */
    suspend fun addTag(tagId: String) {
        endUndo()
        val ids = present(selected.value)
        if (ids.isNotEmpty()) app.inventory.tag(ids, tagId)
    }

    /**
     * Makes a tag named [name] and puts it on every selected item: one action for the person; the tag's id. A tag of
     * that name made meanwhile (another device's, read since the picker showed) is put on instead ([tagNamed]: a
     * top-level one first): one name, one tag.
     */
    suspend fun addNewTag(name: String): String {
        endUndo()
        val inventory = app.inventory
        val id = tagNamed(inventory.tags(), name)?.id ?: inventory.addTag(name)
        addTag(id)
        return id
    }

    /**
     * Takes [tagId] off the selected items that carry it (accepted), and keeps which those were for [undoRemoval].
     * When none carries it, nothing changes and there is nothing to undo.
     */
    suspend fun removeTag(tagId: String) {
        val ids = present(selected.value)
        val carriers = app.inventory.tagsOfItems(ids).filterValues { tags -> tags.any { it.id == tagId } }.keys.toList()
        if (carriers.isEmpty()) {
            endUndo()
            return
        }
        val name = app.inventory.getTag(tagId)?.name.orEmpty()
        app.inventory.untag(carriers, tagId)
        val removal = Removal(tagId, carriers, name)
        _state.update { it.copy(lastRemoval = removal) }
        scope.launch {
            delay(undoMillis)
            // Only this removal's chance ends; a later one keeps its own time.
            _state.update { if (it.lastRemoval === removal) it.copy(lastRemoval = null) else it }
        }
    }

    /**
     * Puts the last removed tag back, accepted, on exactly the items it was taken from that are still here; one that
     * got a suggestion of the tag meanwhile has it accepted, as it had before the removal.
     */
    suspend fun undoRemoval() {
        val removal = _state.value.lastRemoval ?: return
        endUndo()
        val inventory = app.inventory
        if (inventory.getTag(removal.tagId) == null) return
        val here = inventory.items().mapTo(HashSet()) { it.id }
        val back = removal.itemIds.filter { it in here }
        if (back.isNotEmpty()) inventory.tag(back, removal.tagId)
    }

    private fun select(change: (Set<String>) -> Set<String>) {
        endUndo()
        val next = selected.updateAndGet(change)
        _state.update { it.copy(selected = next, writeFailed = false) }
    }

    private fun endUndo() = _state.update { it.copy(lastRemoval = null) }

    /** The ids of [ids] that are still items; the others leave the selection. */
    private suspend fun present(ids: Set<String>): List<String> {
        if (ids.isEmpty()) return emptyList()
        val here = app.inventory.items().mapTo(HashSet()) { it.id }
        val gone = ids.filterNot { it in here }.toSet()
        if (gone.isNotEmpty()) drop(gone)
        return ids.filter { it in here }
    }

    private fun drop(gone: Set<String>) {
        val next = selected.updateAndGet { it - gone }
        _state.update { it.copy(selected = next) }
    }

    private suspend fun refresh(s: Set<String>, text: String, open: Boolean) {
        val inventory = app.inventory
        if (s.isNotEmpty()) {
            val here = inventory.items().mapTo(HashSet()) { it.id }
            val gone = s.filterNot { it in here }.toSet()
            if (gone.isNotEmpty()) {
                // The new selection comes back through [selected], and this pass is cancelled for it.
                drop(gone)
                return
            }
        }
        val counts = if (s.isEmpty()) emptyList() else inventory.tagCounts(s.toList())
        val matches = inventory.matchingTags(text)
        // Every tag, only while the add picker is open: for its new-tag check and its rows' paths.
        val tree = if (open) inventory.tags().associateBy { it.id } else emptyMap()
        val names = if (open) tree.values.map { it.name } else null
        val labels = if (open) matches.associate { it.id to tagPath(it, tree) } else emptyMap()
        val carried = counts.associate { it.tag.id to it.items }
        val picks = matches.map { TagCount(it, carried[it.id] ?: 0) }
        // A selection changed meanwhile has its own pass coming; these counts are not for it.
        _state.update {
            if (it.selected == s) it.copy(tagCounts = counts, pickMatches = picks, tagNames = names, pickLabels = labels) else it
        }
    }

    private companion object {
        const val TYPING_PAUSE_MS = 150L
    }
}
