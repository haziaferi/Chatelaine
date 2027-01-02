package com.hazia.chatelaine.ui.place

import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.Item
import com.hazia.chatelaine.data.ItemSpot
import com.hazia.chatelaine.data.PHOTO
import com.hazia.chatelaine.data.PHOTO_REGION
import com.hazia.chatelaine.data.PLACE_TABLE
import com.hazia.chatelaine.data.PhotoRef
import com.hazia.chatelaine.data.Place
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.compareNames
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import com.hazia.chatelaine.data.foldForSearch
import com.hazia.chatelaine.data.searchWords
import com.hazia.chatelaine.ui.Drawn
import com.hazia.chatelaine.ui.Saves
import com.hazia.chatelaine.ui.wrote

/** The smallest frame that counts as drawn, as a fraction of the photo's width and of its height: less is a tap. */
const val MIN_FRAME = 0.03

/** An area of a photo: its left and top edge and its size, as fractions of the photo's width and height (R41). */
data class FrameBox(val x: Double, val y: Double, val w: Double, val h: Double) {
    fun holds(px: Double, py: Double) = px >= x && px <= x + w && py >= y && py <= y + h
    val area: Double get() = w * h

    companion object {
        /** The frame between two corners, clamped to the photo. */
        fun between(ax: Double, ay: Double, bx: Double, by: Double): FrameBox {
            val l = minOf(ax, bx).coerceIn(0.0, 1.0)
            val t = minOf(ay, by).coerceIn(0.0, 1.0)
            val r = maxOf(ax, bx).coerceIn(0.0, 1.0)
            val b = maxOf(ay, by).coerceIn(0.0, 1.0)
            return FrameBox(l, t, r - l, b - t)
        }
    }
}

/** A mark on the photo: the region [regionId], pointing to [itemId], named [name]. */
data class Mark(val regionId: String, val itemId: String, val name: String, val box: FrameBox)

/** A row of the picker: an item, and how often it is marked on this photo. */
data class PickItem(val item: Item, val marks: Int)

/** What the picker has picked: an item there is, or the new item of the name typed ("Make and mark it"). */
sealed interface RegionPick {
    data class Existing(val itemId: String) : RegionPick
    data object New : RegionPick
}

/** What the undo bar takes back. */
sealed interface RegionUndo {
    val name: String

    /** A mark removed (decision 8): Undo marks the same area again. */
    data class Removed(override val name: String, val photoId: String, val box: FrameBox, val itemId: String) : RegionUndo

    /** An item from another place marked here, so moved here (decision 9): Undo moves it back and takes the mark off. */
    data class Moved(override val name: String, val itemId: String, val from: ItemSpot, val regionId: String) : RegionUndo
}

/**
 * The marking screen (docs/design/camera.md decisions 8–10). [place] and its newest [photo]; [marks] on it by name,
 * [unmarked] the place's items with none. [drawing] the frame under the finger or mouse; [pending] a frame let go of,
 * while the picker asks for its item ([find] typed, [inPlace] unmarked first, [others] from other places, [newName]
 * when no item has the name typed, [picked]). [selected] the mark tapped. [undo] while the undo bar shows. [gone] once
 * the place or its photo is gone: the screen leaves.
 */
data class RegionsState(
    val loading: Boolean = true,
    val place: Place? = null,
    val photo: PhotoRef? = null,
    val marks: List<Mark> = emptyList(),
    val unmarked: List<String> = emptyList(),
    val drawing: FrameBox? = null,
    /** Where the frame being drawn started. */
    val anchor: Pair<Double, Double>? = null,
    val pending: FrameBox? = null,
    val find: String = "",
    val inPlace: List<PickItem> = emptyList(),
    val others: List<PickItem> = emptyList(),
    val newName: String? = null,
    val picked: RegionPick? = null,
    /** The new item was picked by hand, not by itself. */
    val newByHand: Boolean = false,
    val selected: String? = null,
    val undo: RegionUndo? = null,
    val undos: Int = 0,
    val failed: Boolean = false,
    val failures: Int = 0,
    val gone: Boolean = false,
) {
    val picking: Boolean get() = pending != null
    val selectedMark: Mark? get() = marks.firstOrNull { it.regionId == selected }
}

/**
 * Marking items on [placeId]'s photo (R41, R29's settled-area path). Read again after every change to places, items,
 * photos or regions, here or on another device. [close] ends its reads.
 */
class RegionsModel(
    private val app: AppData,
    val placeId: String,
    private val scope: CoroutineScope,
    private val undoMillis: () -> Long = { UNDO_MILLIS },
) {
    private val job = SupervisorJob(scope.coroutineContext[Job])
    private val own = CoroutineScope(scope.coroutineContext + job)
    private val _state = MutableStateFlow(RegionsState())
    val state: StateFlow<RegionsState> = _state.asStateFlow()

    /** Every live item, as last read: the picker filters it as the name is typed. */
    @kotlin.concurrent.Volatile
    private var all: List<Item> = emptyList()

    init {
        own.launch {
            app.changes(PLACE_TABLE, ITEM, PHOTO, PHOTO_REGION).collectLatest {
                try {
                    read()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The last good state stays; the next change reads again.
                }
            }
        }
    }

    private suspend fun read() {
        val inventory = app.inventory
        val place = inventory.getPlace(placeId)
        val photo = place?.let { app.photos.of(placeId).lastOrNull() }
        if (place == null || photo == null) {
            _state.update { it.copy(loading = false, gone = true, pending = null, drawing = null) }
            return
        }
        val items = inventory.items()
        val names = items.associate { it.id to it.name }
        val marks = inventory.regions(photo.id).mapNotNull { r ->
            names[r.itemId]?.let { Mark(r.id, r.itemId, it, FrameBox(r.x, r.y, r.w, r.h)) }
        }.sortedWith { a, b -> compareNames(a.name, b.name).takeIf { it != 0 } ?: a.regionId.compareTo(b.regionId) }
        all = items
        val marked = marks.mapTo(HashSet()) { it.itemId }
        val unmarked = items.filter { it.placeId == placeId && it.id !in marked }.map { it.name }.sortedWith(::compareNames)
        _state.update { s ->
            val samePhoto = s.photo == null || s.photo.id == photo.id
            picker(
                s.copy(
                    loading = false,
                    place = place,
                    photo = photo,
                    marks = marks,
                    unmarked = unmarked,
                    pending = s.pending.takeIf { samePhoto },
                    drawing = s.drawing.takeIf { samePhoto },
                    selected = s.selected?.takeIf { id -> marks.any { it.regionId == id } },
                ),
            )
        }
    }

    /**
     * The picker's lists for what is typed, found as Search finds names (case and accents ignored, every word): this
     * place's items (unmarked first), others by name, and a new name. A pick no longer listed is no pick. While nothing
     * matches, the new item is picked by itself; once something does, only a pick of it by hand stays.
     */
    private fun picker(s: RegionsState): RegionsState {
        val needle = s.find.trim()
        val counts = s.marks.groupingBy { it.itemId }.eachCount()
        val words = searchWords(needle)
        fun matches(i: Item) = foldForSearch(i.name).let { name -> words.all { it in name } }
        val here = all.filter { it.placeId == placeId && matches(it) }
            .map { PickItem(it, counts[it.id] ?: 0) }
            .sortedWith(compareBy<PickItem> { it.marks > 0 }.then { a, b -> compareNames(a.item.name, b.item.name) })
        val others = if (needle.isEmpty()) emptyList() else all.filter { it.placeId != placeId && matches(it) }
            .sortedWith { a, b -> compareNames(a.name, b.name) }
            .map { PickItem(it, counts[it.id] ?: 0) }
        val newName = needle.takeIf { n -> n.isNotEmpty() && all.none { it.name.equals(n, ignoreCase = true) } }
        val noMatch = newName != null && here.isEmpty() && others.isEmpty()
        val kept = when (val p = s.picked) {
            is RegionPick.Existing -> p.takeIf { (here + others).any { it.item.id == p.itemId } }
            RegionPick.New -> p.takeIf { newName != null && s.newByHand }
            null -> null
        }
        return s.copy(
            inPlace = here, others = others, newName = newName,
            picked = kept ?: RegionPick.New.takeIf { noMatch }, newByHand = kept == RegionPick.New,
        )
    }

    // ---- Drawing a frame (decision 8) ----

    /** A finger or the mouse went down at ([x], [y]), fractions of the photo: a frame starts there. */
    fun startFrame(x: Double, y: Double) = _state.update {
        if (it.picking || it.gone) it else it.copy(drawing = FrameBox.between(x, y, x, y), selected = null, anchor = x to y)
    }

    /** The frame follows the finger or the mouse to ([x], [y]), held inside the photo. */
    fun dragFrame(x: Double, y: Double) = _state.update { s ->
        val (ax, ay) = s.anchor ?: return@update s
        if (s.drawing == null) s else s.copy(drawing = FrameBox.between(ax, ay, x, y))
    }

    /** Let go: a frame of a size opens the picker (decision 9); a smaller one was a tap, and goes. */
    fun endFrame() = _state.update { s ->
        val box = s.drawing
        if (box == null || box.w < MIN_FRAME || box.h < MIN_FRAME) s.copy(drawing = null, anchor = null)
        else picker(s.copy(drawing = null, anchor = null, pending = box, find = "", picked = null))
    }

    /** A frame drawn at once, as from a drag from one corner to the other; it opens the picker. */
    fun drawFrame(box: FrameBox) {
        startFrame(box.x, box.y)
        dragFrame(box.x + box.w, box.y + box.h)
        endFrame()
    }

    /**
     * Esc (decision 10), or the picker's ✕: drops a frame being drawn, else closes the picker with its frame; false
     * when there was neither (Esc then leaves).
     */
    fun dropFrame(): Boolean {
        var dropped = false
        _state.update { s ->
            dropped = s.drawing != null || s.pending != null
            when {
                s.drawing != null -> s.copy(drawing = null, anchor = null)
                s.pending != null -> s.copy(pending = null, find = "", picked = null)
                else -> s
            }
        }
        return dropped
    }

    // ---- The picker (decision 9) ----

    fun setFind(text: String) = _state.update { picker(it.copy(find = text)) }

    fun pick(itemId: String) = _state.update { it.copy(picked = RegionPick.Existing(itemId)) }

    fun pickNew() = _state.update { if (it.newName != null) it.copy(picked = RegionPick.New, newByHand = true) else it }

    /**
     * Mark it, or Make and mark it: the mark saves on the item picked; an item from another place moves here first
     * (with Undo), and a new one is made here with its mark in one write. True once saved; a second quick tap while the
     * first still saves does nothing.
     */
    suspend fun confirm(): Boolean {
        if (!confirming.tryLock()) return false
        try {
            return confirmPick()
        } finally {
            confirming.unlock()
        }
    }

    /** The items a mark moved here, still here: undone, one leaves the list. */
    private val movedHere = MutableStateFlow<List<RegionUndo.Moved>>(emptyList())

    /** The places marking took items from, once every save has ended: their photos may be out of date (R31). */
    internal suspend fun takenFrom(): Set<String> {
        saves.ended()
        return movedHere.value.mapNotNullTo(HashSet()) { it.from.placeId }
    }

    /** Held while [confirm] saves. */
    private val confirming = Mutex()

    private suspend fun confirmPick(): Boolean {
        val s = _state.value
        val box = s.pending ?: return false
        val photo = s.photo ?: return false
        val pick = s.picked ?: return false
        var undo: RegionUndo.Moved? = null
        val ok = write {
            val inventory = app.inventory
            when (pick) {
                RegionPick.New -> {
                    val name = s.newName ?: error("no name")
                    inventory.addItemWithRegion(name, placeId, photo.id, box.x, box.y, box.w, box.h)
                }
                is RegionPick.Existing -> {
                    val item = inventory.getItem(pick.itemId) ?: error("no item ${pick.itemId}")
                    val from = ItemSpot(item.placeId, item.away)
                    if (from.placeId != placeId) inventory.placeItem(item.id, placeId)
                    val region = inventory.addRegion(photo.id, box.x, box.y, box.w, box.h, item.id)
                    if (from.placeId != placeId) undo = RegionUndo.Moved(item.name, item.id, from, region)
                }
            }
        }
        if (!ok) return false
        _state.update { it.copy(pending = null, find = "", picked = null) }
        undo?.let { moved ->
            movedHere.update { it + moved }
            showUndo(moved)
        }
        return true
    }

    // ---- Selecting and removing (decisions 8 and 10) ----

    /** The smallest mark under ([x], [y]), as itemAt reads the photo (R41); null where there is none. */
    fun markAt(x: Double, y: Double): Mark? =
        _state.value.marks.filter { it.box.holds(x, y) }.minWithOrNull(compareBy({ it.box.area }, { it.regionId }))

    /** A tap or click on the photo: selects the mark there, or drops the selection. */
    fun tapAt(x: Double, y: Double) = select(markAt(x, y)?.regionId)

    fun select(regionId: String?) = _state.update { if (it.picking) it else it.copy(selected = regionId) }

    /** ✕ on a Marked row, Remove mark, or Delete: the mark goes, with Undo ("Mark on Bleach removed"). */
    suspend fun remove(regionId: String): Boolean {
        val s = _state.value
        val mark = s.marks.firstOrNull { it.regionId == regionId } ?: return false
        val photo = s.photo ?: return false
        if (!write { app.inventory.removeRegion(regionId) }) return false
        _state.update { st ->
            st.copy(marks = st.marks.filter { it.regionId != regionId }, selected = st.selected.takeIf { it != regionId })
        }
        showUndo(RegionUndo.Removed(mark.name, photo.id, mark.box, mark.itemId))
        return true
    }

    /** Delete on Windows: removes the selected mark. */
    suspend fun removeSelected(): Boolean = _state.value.selected?.let { remove(it) } ?: false

    /** Undo: the removed mark comes back with the same area; a moved item goes back, without its mark. */
    suspend fun undo(): Boolean {
        var taken: RegionUndo? = null
        _state.update { taken = it.undo; it.copy(undo = null) }
        val undo = taken ?: return false
        return write {
            val inventory = app.inventory
            when (undo) {
                is RegionUndo.Removed -> inventory.addRegion(undo.photoId, undo.box.x, undo.box.y, undo.box.w, undo.box.h, undo.itemId)
                is RegionUndo.Moved -> {
                    runCatching { inventory.removeRegion(undo.regionId) }
                    inventory.moveBack(mapOf(undo.itemId to undo.from))
                    movedHere.update { it - undo }
                }
            }
        }
    }

    private fun showUndo(undo: RegionUndo) {
        val mine = _state.updateAndGet { it.copy(undo = undo, undos = it.undos + 1) }.undos
        own.launch {
            delay(undoMillis())
            _state.update { if (it.undos == mine) it.copy(undo = null) else it }
        }
    }

    // ---- The screen's life ----

    /** The writes asked for by [save]. */
    private val saves = Saves(scope)

    /** Runs [block] (a write the screen asked for) in the session's scope, so it ends after the screen has gone. */
    fun save(block: suspend RegionsModel.() -> Unit) = saves.start { block() }

    private val seen = Drawn()

    /** The screen has drawn [state]: with the failure line, its failures have been seen. */
    internal fun drawn(state: RegionsState) {
        if (state.failed) seen.drawn(state.failures)
    }

    /** Once no write is under way: whether one failed that the screen, closed meanwhile, never showed. */
    internal suspend fun lostWrite(): Boolean {
        saves.ended()
        return _state.value.let { !it.gone && it.failures > seen.count }
    }

    fun close() = job.cancel()

    /** One write, not cancelled with the screen; false when it failed, which shows the failure line. */
    private suspend fun write(block: suspend () -> Unit): Boolean {
        val ok = wrote(block)
        // A failure not shown yet keeps its line, whatever is written after it.
        _state.update { if (ok) it.copy(failed = it.failures > seen.count) else it.copy(failed = true, failures = it.failures + 1) }
        return ok
    }
}
