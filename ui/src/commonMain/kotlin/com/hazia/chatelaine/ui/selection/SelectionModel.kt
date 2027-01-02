package com.hazia.chatelaine.ui.selection

import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.ITEM_TAG
import com.hazia.chatelaine.data.ItemSpot
import com.hazia.chatelaine.data.PLACE_TABLE
import com.hazia.chatelaine.data.Place
import com.hazia.chatelaine.data.TAG
import com.hazia.chatelaine.data.Tag
import com.hazia.chatelaine.data.TagCount
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.compareNames
import com.hazia.chatelaine.data.sameItemName
import com.hazia.chatelaine.ui.photo.AskedPhotos
import com.hazia.chatelaine.ui.photo.PhotoAsk
import com.hazia.chatelaine.ui.photo.PlacePhotoAsks
import com.hazia.chatelaine.ui.photo.photosNow
import com.hazia.chatelaine.ui.place.MoveKind
import com.hazia.chatelaine.ui.place.MoveRow
import com.hazia.chatelaine.ui.place.RECENT_PLACES
import com.hazia.chatelaine.ui.place.placeToMake
import com.hazia.chatelaine.ui.place.placePath
import com.hazia.chatelaine.ui.place.placeTree
import com.hazia.chatelaine.ui.search.tagPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

/**
 * A tag taken off some selected items, so Undo can put it back on exactly those (record decision 6). [tagName] is the
 * tag's name as it was taken off, for the Undo bar.
 */
data class Removal(val tagId: String, val itemIds: List<String>, val tagName: String = "")

/**
 * A tag put on the selected items that did not have it (search.md S7), so Undo can take it off exactly those. [tagName]
 * is the tag's name as it was put on, for the Undo bar.
 */
data class Addition(val tagId: String, val itemIds: List<String>, val tagName: String)

/**
 * The selected items moved to [placeId] together (search.md S2), with where each was before ([from], in use / away
 * included), so Undo can put each back. [placeName] is the place's name as moved to, for the Undo bar.
 */
data class BulkMove(val placeId: String, val placeName: String, val from: Map<String, ItemSpot>)

/** Decision 6: the Undo bar stays this long, or until the next action. */
const val UNDO_MILLIS = 10_000L

/**
 * The selected items and the accepted tags they carry, each with how many of them carry it. [lastRemoval] is the last
 * "Remove tag", until the next action or for [UNDO_MILLIS] at most (kept here, so leaving Search or a rotation does not
 * restart it), [lastAddition] the last "Add tag", as long; at most one of the two is there. [pickMatches] are the tag
 * picker's type-ahead ([SelectionModel.setPickText]): the matching tags, each with how many selected items carry it.
 * While a picker is open ([SelectionModel.setPickerOpen]), [allTags] are every tag, and [tagNames] the top-level ones' names, read with each
 * change, not with the typing: the add picker makes a top-level tag, so it offers a new tag only for a name none of
 * them has (a name is refused only among siblings; the matches follow the typing 150 ms late), and none at all while
 * they are null (not read yet, or no picker open); [pickLabels] are the paths, by tag id, of the matches and of the
 * selected items' tags ("sewing › buttons"), as the pickers' rows show them. [writeFailed] while the last tag write failed, for [UNDO_MILLIS] at most, until the next write or a change of
 * the selection; [failures] counts the failed writes, so each one is read out anew. [lastMove] is the last bulk move
 * while its Undo lasts, [photoAsk] the photo question after it; the move picker ([SelectionModel.openMove]) shows
 * [moveRows] for [moveText], under up to 3 [moveRecent] places while nothing is typed, with [movePick] the row picked and
 * [moveMade] the name of the place just made in it; [moveNone] once read with no place at all, [moveFailed] while the
 * write that failed is that of a new place.
 */
data class SelectionState(
    val selected: Set<String> = emptySet(),
    val tagCounts: List<TagCount> = emptyList(),
    val lastRemoval: Removal? = null,
    val lastAddition: Addition? = null,
    val pickMatches: List<TagCount> = emptyList(),
    val allTags: List<Tag>? = null,
    val writeFailed: Boolean = false,
    val failures: Int = 0,
    val pickLabels: Map<String, String> = emptyMap(),
    val lastCleared: Set<String>? = null,
    val lastMove: BulkMove? = null,
    val photoAsk: PhotoAsk? = null,
    val moveText: String = "",
    val moveRows: List<MoveRow> = emptyList(),
    val movePick: String? = null,
    val moveRecent: List<MoveRow> = emptyList(),
    val moveNone: Boolean = false,
    val moveMade: String? = null,
    val moveFailed: Boolean = false,
) {
    /** The place the move picker offers to make, by the name typed (place.md decision 7). */
    val moveNew: String? get() = placeToMake(moveText, moveMade)

    val tagNames: List<String>? get() = allTags?.filter { it.parentId == null }?.map { it.name }
}

/**
 * The top-level tag a new (top-level) tag named [name] would duplicate, among [tags] (case and outer spaces ignored);
 * one written exactly so first, should a sync have brought two together. A sub-tag of that name is not one: under its
 * parent the name is its own. Null when no top-level tag has the name.
 */
fun tagNamed(tags: List<Tag>, name: String): Tag? {
    val trimmed = name.trim()
    return tags.filter { it.parentId == null && sameItemName(it.name, trimmed) }.minByOrNull { it.name.trim() != trimmed }
}

/**
 * Several items at once (R05): one pick tags or untags every selected item in one write. The selection is kept when
 * the search changes (record decision 3): it counts every selected item, shown or not. A deleted item leaves it.
 * Tags here are the accepted ones, as the counts show them: Remove takes off accepted tags only, leaving a suggestion
 * alone; Add, and Undo after Remove, put the tag on as accepted, which accepts a suggestion of it (`Inventory.tag`).
 * A read that fails leaves the last state as it was, and the next change reads again.
 */
@OptIn(FlowPreview::class)
class SelectionModel(private val app: AppData, private val scope: CoroutineScope, private val undoMillis: () -> Long = { UNDO_MILLIS }) {
    private val selected = MutableStateFlow<Set<String>>(emptySet())
    private val pickText = MutableStateFlow("")
    private val pickerOpen = MutableStateFlow(false)
    private val _state = MutableStateFlow(SelectionState())
    val state: StateFlow<SelectionState> = _state.asStateFlow()

    /** The photos asked about in this visit to Search, on Windows by the items open in its pane too (R31). */
    val askedPhotos = AskedPhotos()

    private val placeAsks = PlacePhotoAsks(app, scope, askedPhotos) { ask -> _state.update { it.copy(photoAsk = ask) } }

    /** The places' photos there were as the last move was made: the question comes only once its Undo is over. */
    @Volatile
    private var photosAtMove: Set<String>? = null

    private class Pass(val selected: Set<String>, val text: String, val open: Boolean)

    init {
        var first = true
        val typed = pickText.debounce { if (first) 0L.also { first = false } else TYPING_PAUSE_MS }
        scope.launch {
            combine(selected, typed, pickerOpen, app.changes(ITEM, TAG, ITEM_TAG, PLACE_TABLE)) { s, t, o, _ -> Pass(s, t, o) }
                .collectLatest { pass ->
                    while (true) {
                        try {
                            refresh(pass.selected, pass.text, pass.open)
                            break
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // The last good state stays; the next change reads again. While a picker is open, a
                            // failed read is tried again shortly, so its names (and "Add as a new tag") come back.
                            if (!pass.open) break
                            delay(READ_RETRY_MS)
                        }
                    }
                }
        }
    }

    /**
     * Runs a tag write ([addTag], [addNewTag], [removeTag], their undos) in the model's scope, so it ends even when
     * the screen that asked for it has gone. One that fails changes nothing (each write is one transaction) and sets
     * [SelectionState.writeFailed], which the screen shows where its undo bar sits; the models read again on the next
     * change.
     */
    fun write(block: suspend SelectionModel.() -> Unit) {
        _state.update { it.copy(writeFailed = false) }
        scope.launch {
            try {
                // Ends even when the window closes meanwhile.
                withContext(NonCancellable) { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Nothing half done; the screen says so, for the undo bar's time at most.
                val mine = _state.updateAndGet { it.copy(writeFailed = true, failures = it.failures + 1) }.failures
                delay(undoMillis())
                _state.update { if (it.failures == mine) it.copy(writeFailed = false) else it }
            }
        }
    }

    /** Whether a tag picker (Add or Remove) is open: only then are the top-level names and the rows' paths read. */
    fun setPickerOpen(open: Boolean) {
        pickerOpen.value = open
    }

    fun toggle(itemId: String) = select { if (itemId in it) it - itemId else it + itemId }

    /** Adds [itemIds] (the current results) to the selection; items selected under another search stay. */
    fun selectAll(itemIds: List<String>) = select { it + itemIds }

    fun clear() = select { emptySet() }

    /**
     * Back (Esc on Windows) clears the selection, and keeps it for [undoClear] as the undo bar does after a removal:
     * for [UNDO_MILLIS], or until the next action (owner, 2026-12-06: a long selection is work a slip of back loses).
     */
    fun clearWithUndo() {
        // A copy: its identity tells this clear's timer from a later one's, even when Undo brought back the same set.
        val was = selected.value.toSet()
        if (was.isEmpty()) return
        clear()
        _state.update { it.copy(lastCleared = was) }
        scope.launch {
            delay(undoMillis())
            _state.update { if (it.lastCleared === was) it.copy(lastCleared = null) else it }
        }
    }

    /** Brings back the selection [clearWithUndo] cleared; items deleted meanwhile leave it on the next read. */
    fun undoClear() {
        val was = _state.value.lastCleared ?: return
        select { was }
    }

    /** The tag picker's text; [SelectionState.pickMatches] follow 150 ms after the last keystroke. */
    fun setPickText(text: String) {
        pickText.value = text
    }

    /**
     * Puts [tagId] on every selected item still here, in one write; an item that has it already is left alone, and
     * one deleted meanwhile leaves the selection. Keeps which items did not have it for [undoAddition]; when all had it,
     * there is nothing to undo.
     */
    suspend fun addTag(tagId: String) {
        endUndo()
        val ids = present(selected.value)
        if (ids.isEmpty()) return
        val name = app.inventory.getTag(tagId)?.name.orEmpty()
        val got = app.inventory.tag(ids, tagId)
        if (got.isEmpty()) return
        val addition = Addition(tagId, got, name)
        _state.update { it.copy(lastAddition = addition, lastRemoval = null) }
        scope.launch {
            delay(undoMillis())
            _state.update { if (it.lastAddition === addition) it.copy(lastAddition = null) else it }
        }
    }

    /**
     * Makes a tag named [name] and puts it on every selected item: one action for the person; the tag's id. A tag of
     * that name at the top level (made meanwhile, on another device) is put on instead ([tagNamed]); a sub-tag of that
     * name is not: the new tag is a top-level one.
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
        _state.update { it.copy(lastRemoval = removal, lastAddition = null) }
        scope.launch {
            delay(undoMillis())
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
        val here = inventory.liveIds(removal.itemIds)
        val back = removal.itemIds.filter { it in here }
        if (back.isNotEmpty()) inventory.tag(back, removal.tagId)
    }

    /** Takes the last added tag off exactly the items that got it then, one in the trash meanwhile included. */
    suspend fun undoAddition() {
        val addition = _state.value.lastAddition ?: return
        endUndo()
        app.inventory.untag(addition.itemIds, addition.tagId)
    }

    /**
     * Moves every selected item still here to [placeId] in one write (search.md S2) and ends the selection; keeps where
     * each was for [undoMove], for [UNDO_MILLIS] or until the next action. Then the photo question ([PhotoAsk]) asks
     * about the photos of the places they left and entered; none has one, no question.
     */
    suspend fun moveTo(placeId: String) {
        endUndo()
        val inventory = app.inventory
        val ids = present(selected.value)
        if (ids.isEmpty()) return
        val before = inventory.items(ids).associate { it.id to ItemSpot(it.placeId, it.away) }
        val name = inventory.getPlace(placeId)?.name.orEmpty()
        val photos = photosNow(app)
        inventory.moveItems(ids, placeId)
        photosAtMove = photos
        val move = BulkMove(placeId, name, before)
        val none = selected.updateAndGet { emptySet() }
        _state.update { it.copy(selected = none, lastMove = move) }
        scope.launch {
            delay(undoMillis())
            // Only this move's chance ends; a later action has ended it already.
            if (_state.value.lastMove === move) endUndo()
        }
    }

    /** Whether the move picker is open: its places are read after each change ([refresh]). */
    @Volatile
    private var moveOpen = false

    /** Every place, for the move picker: read as it opens and after each change until it closes ([closeMove]), else null. */
    @Volatile
    private var movePlaces: Map<String, Place>? = null

    /** The places items were last put in on this device, newest first: read with [movePlaces]. */
    @Volatile
    private var lastUsed: List<String> = emptyList()

    /** The move picker opens: every place as a tree, nothing picked (search.md S2, the Item page's picker). */
    fun openMove() {
        moveOpen = true
        _state.update { it.copy(moveText = "", movePick = null, moveMade = null, moveFailed = false) }
        scope.launch { readMovePlaces() }
    }

    /**
     * The move picker is on screen: once [openMove] has opened it, or drawn anew while it is open (the phone's theme
     * changed), its text and pick as they were.
     */
    fun followMove() {
        moveOpen = true
        if (movePlaces == null) scope.launch { readMovePlaces() }
    }

    /** What is typed filters the places read; before the first read lands, or after one that failed, they are read. */
    fun setMoveText(text: String) {
        _state.update { it.copy(moveText = text) }
        scope.launch { movePlaces?.let(::showMoveRows) ?: readMovePlaces() }
    }

    fun pickMove(placeId: String) = _state.update { it.copy(movePick = placeId) }

    private val making = Mutex()

    /**
     * "New place “…”" (place.md decision 7): makes a top-level place of the name typed and picks it. One at a time: a
     * second quick tap makes no other.
     */
    suspend fun newMovePlace() {
        if (!making.tryLock()) return
        try {
            val name = _state.value.moveNew ?: return
            _state.update { it.copy(moveFailed = false) }
            val made = try {
                app.inventory.addPlace(name)
            } catch (e: Exception) {
                _state.update { it.copy(moveFailed = true) }
                throw e
            }
            readMovePlaces()
            // Typed on meanwhile, the list may not have it: then it is not picked.
            _state.update { it.copy(moveMade = name, movePick = made.takeIf { id -> it.moveRows.any { row -> row.place.id == id } } ?: it.movePick) }
        } finally {
            making.unlock()
        }
    }

    /** The move picker left the screen: its places are not followed any more. */
    fun closeMove() {
        moveOpen = false
        movePlaces = null
    }

    /** "Move here": the selected items go to the picked place ([moveTo]). */
    suspend fun confirmMove() {
        val pick = _state.value.movePick ?: return
        _state.update { it.copy(movePick = null, moveText = "") }
        moveTo(pick)
    }

    private suspend fun readMovePlaces() {
        val all = try {
            lastUsed = app.inventory.recentPlaces(RECENT_PLACES).map { it.id }
            app.inventory.places().associateBy { it.id }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return
        }
        // Closed while this read was under way.
        if (!moveOpen) return
        movePlaces = all
        showMoveRows(all)
    }

    private fun showMoveRows(all: Map<String, Place>) = _state.update {
        val rows = placeTree(all, it.moveText) { MoveKind.Target }
        val recent = if (it.moveText.isBlank()) lastUsed.mapNotNull { id -> all[id] } else emptyList()
        it.copy(
            moveRows = rows,
            moveRecent = recent.map { p -> MoveRow(p, 0, MoveKind.Target, placePath(p.id, all)) },
            moveNone = all.isEmpty(),
            // As the Item page's picker: a pick no longer listed is no pick.
            movePick = it.movePick?.takeIf { pick -> rows.any { row -> row.place.id == pick } },
        )
    }

    /**
     * Puts each item of the last move back where it was, in one write (no place for one that had none, in use / away
     * when it was; one whose old place has gone stays); no photo question then.
     */
    suspend fun undoMove() {
        val move = _state.value.lastMove ?: return
        _state.update { it.copy(lastMove = null) }
        app.inventory.moveBack(move.from)
    }

    /** Whether the undo bar offers something of the selection's: a move, a tag put on or taken off, or a clear. */
    val canUndo: Boolean
        get() = _state.value.let {
            it.lastMove != null || it.lastRemoval != null || it.lastAddition != null || it.lastCleared != null
        }

    /** The undo bar's Undo, whichever of them it shows (Windows: Ctrl+Z too). */
    fun undoShown() {
        val s = _state.value
        when {
            s.lastMove != null -> write { undoMove() }
            s.lastRemoval != null -> write { undoRemoval() }
            s.lastAddition != null -> write { undoAddition() }
            s.lastCleared != null -> undoClear()
        }
    }

    /** The photo question's answer: "Retake them" ([outdated]) raises the flag on each; either way the question goes. */
    suspend fun answerPhotos(outdated: Boolean) {
        val places = placeAsks.close()
        if (outdated) placeAsks.retake(places)
    }

    /** ✕ on the photo question: it goes, and no flag changes. */
    fun closePhotoQuestion() {
        scope.launch { placeAsks.close() }
    }

    /** Marking took items out of [placeIds], and its place's page is not on screen to ask about their photos (R31). */
    suspend fun takenFrom(placeIds: Set<String>) = placeAsks.moved(placeIds)

    /** Search shows again: a new visit, which may ask about the same photos again (R31). */
    suspend fun backInSearch() = askedPhotos.newVisit(app)

    private fun select(change: (Set<String>) -> Set<String>) {
        endUndo()
        val next = selected.updateAndGet(change)
        _state.update { it.copy(selected = next, writeFailed = false) }
    }

    /**
     * Search's line after a delete here has come: it is newer than any undo bar there was, which would hide its Undo
     * (item.md P12), so that one ends, as at any next action.
     */
    fun noticeShown() = endUndo()

    private fun endUndo() {
        val ended = _state.value.lastMove
        _state.update { it.copy(lastRemoval = null, lastAddition = null, lastCleared = null, lastMove = null) }
        if (ended == null) return
        // The question is about the places the items left and entered (S3); one that was there already did neither.
        val left = ended.from.values.map { it.placeId }.filter { it != ended.placeId }
        val then = photosAtMove
        if (left.isNotEmpty()) scope.launch { placeAsks.moved((left.filterNotNull() + ended.placeId).toSet(), then) }
    }

    /** The ids of [ids] that are still items; the others leave the selection. */
    private suspend fun present(ids: Set<String>): List<String> {
        if (ids.isEmpty()) return emptyList()
        val here = app.inventory.liveIds(ids)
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
            val here = inventory.liveIds(s)
            val gone = s.filterNot { it in here }.toSet()
            if (gone.isNotEmpty()) {
                // The new selection comes back through [selected], and this pass is cancelled for it.
                drop(gone)
                return
            }
        }
        val counts = if (s.isEmpty()) emptyList() else inventory.tagCounts(s.toList())
        // Every tag, only while a picker is open: for the new-tag check (top-level names) and the rows' paths.
        val tree = if (open) inventory.tags().associateBy { it.id } else emptyMap()
        val all = if (open) tree.values.toList() else null
        // Nothing typed in an open picker: every tag, by path, so there is something to pick before typing (walk).
        val matches = if (open && text.isBlank()) {
            tree.values.map { it to tagPath(it, tree) }.sortedWith { a, b -> compareNames(a.second, b.second) }.map { it.first }
        } else {
            inventory.matchingTags(text, knownTags = all)
        }
        val labels = if (open) (matches + counts.map { it.tag }).associate { it.id to tagPath(it, tree) } else emptyMap()
        val carried = counts.associate { it.tag.id to it.items }
        val picks = matches.map { TagCount(it, carried[it.id] ?: 0) }
        // A selection changed meanwhile has its own pass coming; these counts are not for it.
        _state.update {
            if (it.selected == s) it.copy(tagCounts = counts, pickMatches = picks, allTags = all, pickLabels = labels) else it
        }
        // A place that came or went while the move picker shows.
        if (moveOpen) readMovePlaces()
    }

    private companion object {
        const val TYPING_PAUSE_MS = 150L

        /** A failed read while a picker is open is tried again after this long. */
        const val READ_RETRY_MS = 500L
    }
}
