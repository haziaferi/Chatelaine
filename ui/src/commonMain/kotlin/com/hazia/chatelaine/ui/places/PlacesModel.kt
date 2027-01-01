package com.hazia.chatelaine.ui.places

import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.PLACE_TABLE
import com.hazia.chatelaine.data.Place
import com.hazia.chatelaine.data.PlaceCount
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.compareNames
import com.hazia.chatelaine.data.searchWords
import com.hazia.chatelaine.ui.ScreenReads
import com.hazia.chatelaine.ui.place.InsideRow
import com.hazia.chatelaine.ui.place.MoveKind
import com.hazia.chatelaine.ui.place.placeTree
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
import com.hazia.chatelaine.ui.components.Unsaved
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

/**
 * What the Places screen shows (docs/design/places.md). [sites] and [places] are the sites and the top-level places
 * outside a site, each with what it holds through its tree. [find] what is typed in "Find a place", and [found] the places
 * it finds, which then show in their stead (decision 7). [newOpen] while the New place sheet (phone) or panel
 * (Windows) shows, with [draft] its name and [draftSite] its check. [openId] is the place open in Windows' pane.
 * [deletedElsewhere] while the notice of a place deleted on another device shows. [failed] while the last write
 * failed, [failures] counting them.
 */
data class PlacesState(
    val loading: Boolean = true,
    val sites: List<InsideRow> = emptyList(),
    val places: List<InsideRow> = emptyList(),
    val find: String = "",
    val found: List<FoundPlace> = emptyList(),
    val newOpen: Boolean = false,
    val draft: String = "",
    val draftSite: Boolean = false,
    val openId: String? = null,
    val deletedElsewhere: Boolean = false,
    val notices: Int = 0,
    val failed: Boolean = false,
    val failures: Int = 0,
) {
    val empty: Boolean get() = !loading && sites.isEmpty() && places.isEmpty()

    /** Something is typed to find places by. */
    val finding: Boolean get() = searchWords(find).isNotEmpty()

    /** The ids of the places listed now, in order. */
    val listed: List<String> get() = (if (finding) found.map { it.row } else sites + places).map { it.place.id }
}

/** A place found by what is typed, at its [path] ("Home › Bathroom"). */
data class FoundPlace(val row: InsideRow, val path: String)

/**
 * The Places screen (R09, R29, R30). Its lists are read while it is on screen ([reads]), again after every change to
 * places or items, here or on another device; a read that fails leaves the last state.
 */
class PlacesModel(
    private val app: AppData,
    private val scope: CoroutineScope,
    private val undoMillis: () -> Long = { UNDO_MILLIS },
) {
    private val _state = MutableStateFlow(PlacesState())
    val state: StateFlow<PlacesState> = _state.asStateFlow()

    /** The lists, read while the screen is on screen. */
    internal val reads = ScreenReads(scope, { app.changes(PLACE_TABLE, ITEM) }) { read() }

    /** Every place, and what each holds, as last read: what is typed finds among these, no keystroke reading them again. */
    private class Known(val places: Map<String, Place> = emptyMap(), val counts: Map<String, PlaceCount> = emptyMap()) {
        fun row(place: Place) = InsideRow(place, counts[place.id] ?: PlaceCount(0, 0))

        fun found(text: String): List<FoundPlace> =
            if (searchWords(text).isEmpty()) emptyList()
            else placeTree(places, text) { MoveKind.Target }.map { FoundPlace(row(it.place), it.label) }
    }

    @Volatile
    private var known = Known()

    private suspend fun read() {
        val inventory = app.inventory
        val sites = inventory.sites()
        val tops = inventory.topLevelPlaces().filter { !it.isSite }
        val all = inventory.places().associateBy { it.id }
        val now = Known(all, inventory.placeCounts(all.keys.toList()))
        known = now
        fun rows(list: List<Place>) = list.sortedWith { a, b -> compareNames(a.name, b.name) }.map(now::row)
        _state.update { it.copy(loading = false, sites = rows(sites), places = rows(tops), found = now.found(it.find)) }
    }

    /** "Find a place" (decision 7): the places [text] finds, by path; empty, the whole list is back. */
    fun setFind(text: String) = _state.update { it.copy(find = text, found = known.found(text)) }

    // ---- New place (decision 4) ----

    fun openNew() = _state.update { it.copy(newOpen = true, draft = "", draftSite = false) }

    /** The name typed for a new place, which leaving its form asks about; none while Add saves it. */
    val unsaved: Unsaved? get() = _state.value.takeIf { it.newOpen && !adding.isLocked }?.let { Unsaved.name(it.draft) }

    fun closeNew() = _state.update { it.copy(newOpen = false, draft = "", draftSite = false) }

    fun editDraft(text: String) = _state.update { it.copy(draft = text) }

    fun setDraftSite(on: Boolean) = _state.update { it.copy(draftSite = on) }

    /**
     * Add place: a top-level place, or a site; the sheet closes. An empty name does nothing: null, as a second quick tap
     * while the first still saves.
     */
    suspend fun add(): String? {
        if (!adding.tryLock()) return null
        try {
            return addDraft()
        } finally {
            adding.unlock()
        }
    }

    /** Held while [add] saves. */
    private val adding = Mutex()

    private suspend fun addDraft(): String? {
        val s = _state.value
        val name = s.draft.trim()
        if (!s.newOpen || name.isEmpty()) return null
        val id = try {
            withContext(NonCancellable) { app.inventory.addPlace(name, null, s.draftSite) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed()
            return null
        }
        // The new place is in the list, whatever was typed to find another.
        _state.update { it.copy(newOpen = false, draft = "", draftSite = false, failed = false, find = "", found = emptyList()) }
        return id
    }

    // ---- Windows' pane (decision 6) ----

    fun open(placeId: String?) = _state.update { it.copy(openId = placeId) }

    /** The open place was deleted: on another device the notice shows for its time (place.md decision 11). */
    fun placeGone(placeId: String, elsewhere: Boolean) {
        _state.update { if (it.openId == placeId) it.copy(openId = null) else it }
        if (!elsewhere) return
        val mine = _state.updateAndGet { it.copy(deletedElsewhere = true, notices = it.notices + 1) }.notices
        scope.launch {
            delay(undoMillis())
            _state.update { if (it.notices == mine) it.copy(deletedElsewhere = false) else it }
        }
    }

    /** Runs [block] (a write the screen asked for) in the session's scope. */
    fun launch(block: suspend PlacesModel.() -> Unit) {
        scope.launch { block() }
    }

    private fun failed() {
        val mine = _state.updateAndGet { it.copy(failed = true, failures = it.failures + 1) }.failures
        scope.launch {
            delay(undoMillis())
            _state.update { if (it.failures == mine) it.copy(failed = false) else it }
        }
    }
}
