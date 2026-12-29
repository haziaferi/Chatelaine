package com.hazia.chatelaine.ui.search

import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.ITEM_TAG
import com.hazia.chatelaine.data.Item
import com.hazia.chatelaine.data.PLACE_TABLE
import com.hazia.chatelaine.data.Place
import com.hazia.chatelaine.data.SearchQuery
import com.hazia.chatelaine.data.TAG
import com.hazia.chatelaine.data.compareNames
import com.hazia.chatelaine.data.foldForSearch
import com.hazia.chatelaine.data.searchWords
import com.hazia.chatelaine.data.Tag
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.ui.selection.SelectionModel
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
import com.hazia.chatelaine.ui.settings.OWN_LOG_TABLE
import com.hazia.chatelaine.ui.settings.dueNotice
import com.hazia.chatelaine.ui.wrote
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
import com.hazia.chatelaine.data.app.RecoveryState
import kotlinx.coroutines.flow.runningFold

/**
 * What Search shows. [text] is what the field holds, at once; the rest follows 150 ms after the last keystroke, and
 * [resultsText] is the text those results belong to (the empty state names it, not a text still being read).
 * [rowTags] are each result's tag labels for its row ([rowLabels]); [tagMatchCounts] how many items each of
 * [tagMatches] would show as a filter, sub-tags included; [unplacedCount] how many of [results] have no place and are
 * not away. [loading] until the first results are read. [backupsWaiting] while backups wait for a recovery (the note
 * due, not hidden, and backups held: settings.md decision 9), read again with the results and after each change to the
 * own-log mark: the screen then points to Settings. [tagLabels] are the paths,
 * by tag id, of [tagMatches] and [filters] ("fabric › red"; a top-level tag its name), for the type-ahead and the chips.
 * [asked] is what [results] were asked for (words, filters, "Not placed"), empty for every item: it changes with them, so
 * a list knows another search from a change to the items.
 */
data class SearchState(
    val text: String = "",
    val filters: List<Tag> = emptyList(),
    val unplacedOnly: Boolean = false,
    val results: List<Item> = emptyList(),
    val tagMatches: List<Tag> = emptyList(),
    val unplacedCount: Int = 0,
    val loading: Boolean = true,
    val rowTags: Map<String, List<String>> = emptyMap(),
    val tagMatchCounts: Map<String, Int> = emptyMap(),
    val resultsText: String = "",
    val backupsWaiting: Boolean = false,
    val tagLabels: Map<String, String> = emptyMap(),
    val rowPlaces: Map<String, PlaceLine> = emptyMap(),
    val resultWords: List<String> = emptyList(),
    val asked: String = "",
)

/**
 * A result's place line (search.md S5): [parts] of its place path to show, the last two, or the whole path when a word
 * matched a part above them; [away] for "Taken out"; no parts and not away for "Not placed".
 */
data class PlaceLine(val parts: List<String> = emptyList(), val away: Boolean = false)

/** [item]'s place line among [places] (by id), for the search [words] (folded, [searchWords]). */
fun placeLine(item: Item, places: Map<String, Place>, words: List<String>): PlaceLine {
    if (item.away) return PlaceLine(away = true)
    val path = ArrayDeque<String>()
    val seen = mutableSetOf<String>()
    var at = item.placeId?.let(places::get)
    while (at != null && seen.add(at.id)) {
        path.addFirst(at.name)
        at = at.parentId?.let(places::get)
    }
    if (path.size <= 2) return PlaceLine(path.toList())
    val above = path.dropLast(2).map(::foldForSearch)
    val full = words.any { w -> above.any { w in it } }
    return PlaceLine(if (full) path.toList() else path.takeLast(2))
}

/**
 * The ranges of [text] that a search word matches, for bold (search.md S4): each occurrence of each of [words]
 * (folded), merged where they touch. Nothing when folding changed the text's length (a letter folding to two).
 */
fun matchRanges(text: String, words: List<String>): List<IntRange> {
    if (words.isEmpty()) return emptyList()
    val folded = foldForSearch(text)
    if (folded.length != text.length) return emptyList()
    val hits = mutableListOf<IntRange>()
    for (w in words) {
        var from = folded.indexOf(w)
        while (from >= 0) {
            hits += from until from + w.length
            from = folded.indexOf(w, from + 1)
        }
    }
    val merged = mutableListOf<IntRange>()
    for (r in hits.sortedBy { it.first }) {
        val last = merged.lastOrNull()
        if (last != null && r.first <= last.last + 1) merged[merged.size - 1] = last.first..maxOf(last.last, r.last)
        else merged += r
    }
    return merged
}

/**
 * Windows' item pane (search.md decisions 7 and 14): [openId] is the item shown there; [overQuickAdd] while it is
 * shown in place of an open Quick add visit. [focusName] when it was opened by a click or Enter (item.md W3: the cursor
 * goes to its Name), not by the arrow keys; [opened] counts the openings, so each one can take the focus anew.
 * [backFromGone] while the pane holds the Quick add visit again because the item shown over it was deleted: Quick add
 * then shows Search's line after a delete, and no other pane does.
 */
data class PaneChoice(
    val openId: String? = null,
    val overQuickAdd: Boolean = false,
    val focusName: Boolean = false,
    val opened: Int = 0,
    val backFromGone: Boolean = false,
)

/** A line Search shows where its undo bar sits, about an item that is gone (item.md decisions 7 and 10, P12). */
sealed interface SearchNotice {
    /** One [SearchModel.undoDelete] brings back: the item [itemId], in the trash. */
    sealed interface Undoable : SearchNotice {
        val itemId: String
    }

    /** An item deleted from its page: "Deleted “Pins”", with Undo. */
    data class Deleted(override val itemId: String, val name: String) : Undoable

    /** Its Undo failed: said, and offered again. */
    data class UndoFailed(override val itemId: String) : Undoable

    /** The open item deleted on another device: nothing to take back here. */
    data object DeletedElsewhere : SearchNotice
}

/**
 * Search and its results (docs/design/search.md): text over item and tag names with sub-tags (R81), tag filters, the
 * unplaced inbox, and the [selection]. Results are read again after every change to items, tags, their links or
 * places, made here or elsewhere; a filter whose tag was deleted is dropped. A read that fails leaves the last state
 * as it was, and the next change reads again. [dismissedNotices] are the kept files the recovery note was hidden for.
 */
@OptIn(FlowPreview::class)
class SearchModel(
    private val app: AppData,
    private val scope: CoroutineScope,
    private val undoMillis: () -> Long = { UNDO_MILLIS },
    private val dismissedNotices: () -> Set<String> = { emptySet() },
    private val onShowInPane: (String) -> Unit = {},
) {
    val selection = SelectionModel(app, scope, undoMillis)

    private val text = MutableStateFlow("")
    private val filterIds = MutableStateFlow<List<String>>(emptyList())
    private val unplacedOnly = MutableStateFlow(false)
    private val _state = MutableStateFlow(SearchState())
    val state: StateFlow<SearchState> = _state.asStateFlow()

    /** [recoveries]: how often what the recovery note says may have changed before this pass. */
    private class Pass(val text: String, val filterIds: List<String>, val unplacedOnly: Boolean, val recoveries: Int)

    /** The last recovery read, with the [Pass.recoveries] it was read at: read again only when it may have changed. */
    private var recovery: Pair<Int, RecoveryState>? = null

    init {
        var first = true
        val typed = text.debounce { if (first) 0L.also { first = false } else TYPING_PAUSE_MS }
        scope.launch {
            val recoveries = app.changes(OWN_LOG_TABLE).runningFold(0) { n, _ -> n + 1 }
            combine(typed, filterIds, unplacedOnly, app.changes(ITEM, TAG, ITEM_TAG, PLACE_TABLE), recoveries) { t, f, u, _, r ->
                Pass(t, f, u, r)
            }.collectLatest { pass ->
                try {
                    read(pass)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The last good state stays; the next change reads again.
                }
            }
        }
    }

    private val _pane = MutableStateFlow(PaneChoice())

    /** Windows: what the item pane shows; kept here, so the Item page and back leave the pane as it was. */
    val pane: StateFlow<PaneChoice> = _pane.asStateFlow()

    /**
     * Windows: a result clicked or reached by the arrows, or a row of Quick add's list, shows in the pane, over an open
     * Quick add visit; [focusName] puts the cursor in its Name (a click or Enter, not the arrows). The model's
     * `onShowInPane` hears of it (the session: an item of the open visit's list opened, its undo ends).
     */
    fun showInPane(itemId: String, focusName: Boolean = false) {
        onShowInPane(itemId)
        _pane.update { PaneChoice(itemId, overQuickAdd = true, focusName = focusName, opened = it.opened + 1) }
    }

    /**
     * Windows: ✕ or Esc on the item: the pane is left empty (item.md W1), or, for an item shown over an open Quick add
     * visit, given back to the visit with its list (quick-add.md decision 9; with no visit open, the pane is empty).
     */
    fun closePane() = _pane.update { PaneChoice(opened = it.opened) }

    /**
     * Windows: [itemId], shown in the pane, was deleted: the pane closes as for ✕, and when it goes back to a Quick add
     * visit, that visit shows the line after the delete ([PaneChoice.backFromGone]). Nothing if [itemId] is not shown.
     */
    fun paneItemGone(itemId: String) = _pane.update {
        if (it.openId != itemId) it else PaneChoice(opened = it.opened, backFromGone = it.overQuickAdd)
    }

    private val _notice = MutableStateFlow<SearchNotice?>(null)

    /** The line where the undo bar sits ("Deleted “Pins”"), for [UNDO_MILLIS] or until the next one, or its Undo. */
    val notice: StateFlow<SearchNotice?> = _notice.asStateFlow()

    private val noticeCount = MutableStateFlow(0)

    fun showNotice(notice: SearchNotice) {
        val mine = noticeCount.updateAndGet { it + 1 }
        _notice.value = notice
        scope.launch {
            delay(undoMillis())
            // Only this one's time ends; a later one keeps its own.
            if (noticeCount.value == mine) _notice.compareAndSet(notice, null)
        }
    }

    /**
     * The line's Undo (P12): the item comes back from the trash, whole, and the line goes. One that is not in the trash any
     * more (restored, or the trash emptied, here or on another device) leaves nothing to do. A failed one is said, with
     * Undo again.
     */
    fun undoDelete() {
        val shown = _notice.value as? SearchNotice.Undoable ?: return
        if (!_notice.compareAndSet(shown, null)) return
        scope.launch {
            val done = wrote {
                val inventory = app.inventory
                if (inventory.trash().any { it.item.id == shown.itemId }) inventory.restoreFromTrash(shown.itemId)
            }
            if (!done) showNotice(SearchNotice.UndoFailed(shown.itemId))
        }
    }

    /** Windows: "New item" or Ctrl+N gives the pane back to the Quick add visit (no line after a delete there then). */
    fun showQuickAddInPane() = _pane.update { it.copy(overQuickAdd = false, backFromGone = false) }

    fun setText(text: String) {
        this.text.value = text
        _state.update { it.copy(text = text) }
    }

    fun addTagFilter(tagId: String) = filterIds.update { if (tagId in it) it else it + tagId }

    fun removeTagFilter(tagId: String) = filterIds.update { it - tagId }

    /**
     * Tags' "Show its items" (tags.md, Interactions): Search with only [tagId] as a filter (its sub-tags included, as
     * any filter) and an empty field; the "Not placed" filter goes too.
     */
    fun showTag(tagId: String) {
        setText("")
        setUnplacedOnly(false)
        filterIds.value = listOf(tagId)
    }

    fun setUnplacedOnly(on: Boolean) {
        unplacedOnly.value = on
        _state.update { it.copy(unplacedOnly = on) }
    }

    private suspend fun read(pass: Pass) {
        val inventory = app.inventory
        val tags = inventory.tags()
        val tree = tags.associateBy { it.id }
        val gone = pass.filterIds.filter { it !in tree }
        if (gone.isNotEmpty()) {
            // The new list comes back through [filterIds], and this pass is cancelled for it.
            filterIds.update { it - gone.toSet() }
            return
        }
        val allPlaces = inventory.places()
        val results = inventory.search(SearchQuery(pass.text, pass.filterIds.toSet(), pass.unplacedOnly), tags, allPlaces)
        val rows = inventory.tagsOfItems(results.map { it.id }).mapValues { (_, tags) -> rowLabels(tags, tree) }
        val matches = inventory.matchingTags(pass.text, knownTags = tags)
        val counts = if (matches.isEmpty()) emptyMap() else filterCounts(matches)
        val recovered = recovery?.takeIf { it.first == pass.recoveries }?.second
            ?: app.recovery().also { recovery = pass.recoveries to it }
        val backupsWaiting = dueNotice(recovered, dismissedNotices())?.backupsHeld == true
        val filters = pass.filterIds.map(tree::getValue)
        val labels = (matches + filters).associate { it.id to tagPath(it, tree) }
        val words = searchWords(pass.text)
        val places = allPlaces.associateBy { it.id }
        val lines = results.associate { it.id to placeLine(it, places, words) }
        _state.update {
            it.copy(
                rowPlaces = lines,
                resultWords = words,
                asked = (words + pass.filterIds + listOfNotNull("?".takeIf { pass.unplacedOnly })).joinToString(" "),
                filters = filters,
                tagLabels = labels,
                results = results,
                rowTags = rows,
                tagMatches = matches,
                tagMatchCounts = counts,
                unplacedCount = results.count { item -> item.placeId == null && !item.away },
                resultsText = pass.text,
                loading = false,
                backupsWaiting = backupsWaiting,
            )
        }
    }

    /** For each of [matches], the items carrying it or one of its sub-tags (accepted), as its filter would show. */
    private suspend fun filterCounts(matches: List<Tag>): Map<String, Int> {
        val counts = app.inventory.subTreeItemCounts(matches.map { it.id })
        return matches.associate { it.id to (counts[it.id] ?: 0) }
    }

    private companion object {
        const val TYPING_PAUSE_MS = 150L
    }
}

/** Between the names of a sub-tag's path on a row: "sewing › red skirt". */
const val TAG_PATH_SEPARATOR = " › "

/**
 * The labels of the tags [onItem] carries, for its row: a tag whose parent the item also carries shows its own name;
 * any other sub-tag shows its path from the root ("sewing › red skirt"). Parents come before their sub-tags, then
 * by name. [tree] holds every tag by id.
 */
fun rowLabels(onItem: List<Tag>, tree: Map<String, Tag>): List<String> {
    val here = onItem.mapTo(HashSet()) { it.id }
    return onItem.map { tag ->
        val path = pathOf(tag, tree)
        val label = if (tag.parentId != null && tag.parentId in here) tag.name else path.joinToString(TAG_PATH_SEPARATOR)
        path to label
    }.sortedWith { a, b -> comparePaths(a.first, b.first) }.map { it.second }
}

/** [tag]'s path from the root, "sewing › red skirt", as the Item page's tag rows show it. [tree] holds every tag by id. */
fun tagPath(tag: Tag, tree: Map<String, Tag>): String = pathOf(tag, tree).joinToString(TAG_PATH_SEPARATOR)

/** The names from the root down to [tag]; a parent not here, or a loop, ends the walk. */
private fun pathOf(tag: Tag, tree: Map<String, Tag>): List<String> {
    val names = ArrayDeque<String>()
    val seen = mutableSetOf<String>()
    var at: Tag? = tag
    while (at != null && seen.add(at.id)) {
        names.addFirst(at.name)
        at = at.parentId?.let(tree::get)
    }
    return names
}

private fun comparePaths(a: List<String>, b: List<String>): Int {
    for (i in 0 until minOf(a.size, b.size)) {
        val c = compareNames(a[i], b[i])
        if (c != 0) return c
    }
    return a.size - b.size
}
