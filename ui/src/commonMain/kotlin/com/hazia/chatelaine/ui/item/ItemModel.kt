package com.hazia.chatelaine.ui.item

import com.hazia.chatelaine.data.DEVICE
import com.hazia.chatelaine.data.DeviceKind
import com.hazia.chatelaine.data.EarlierValue
import com.hazia.chatelaine.data.FIELD_ATTACH
import com.hazia.chatelaine.data.FIELD_DEF
import com.hazia.chatelaine.data.FIELD_OPTION
import com.hazia.chatelaine.data.FIELD_VALUE
import com.hazia.chatelaine.data.FieldDef
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.ITEM_TAG
import com.hazia.chatelaine.data.Item
import com.hazia.chatelaine.data.LinkChange
import com.hazia.chatelaine.data.PHOTO
import com.hazia.chatelaine.data.PLACE_TABLE
import com.hazia.chatelaine.data.PhotoRef
import com.hazia.chatelaine.data.Place
import com.hazia.chatelaine.data.TAG
import com.hazia.chatelaine.data.Tag
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.compareNames
import com.hazia.chatelaine.ui.place.FieldRow
import com.hazia.chatelaine.ui.place.FieldSave
import com.hazia.chatelaine.ui.place.MoveKind
import com.hazia.chatelaine.ui.place.MoveRow
import com.hazia.chatelaine.ui.place.fieldRow
import com.hazia.chatelaine.ui.place.savable
import com.hazia.chatelaine.ui.place.standing
import com.hazia.chatelaine.ui.place.placeTree
import com.hazia.chatelaine.ui.place.RECENT_PLACES
import com.hazia.chatelaine.ui.place.placeToMake
import com.hazia.chatelaine.ui.place.placePath
import com.hazia.chatelaine.ui.photo.AskedPhotos
import com.hazia.chatelaine.ui.photo.PhotoAdded
import com.hazia.chatelaine.ui.photo.PhotoAsk
import com.hazia.chatelaine.ui.photo.PhotoDelete
import com.hazia.chatelaine.ui.photo.PhotoIntake
import com.hazia.chatelaine.ui.photo.PlacePhotoAsks
import com.hazia.chatelaine.ui.search.tagPath
import com.hazia.chatelaine.ui.selection.SelectionModel
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
import com.hazia.chatelaine.ui.selection.tagNamed
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import com.hazia.chatelaine.ui.fields.AddableFields
import com.hazia.chatelaine.ui.fields.LinkPicker
import com.hazia.chatelaine.ui.fields.Linking
import com.hazia.chatelaine.ui.fields.addableFields
import com.hazia.chatelaine.ui.fields.linkUndo
import com.hazia.chatelaine.ui.fields.linkWrite
import com.hazia.chatelaine.ui.fields.parse
import com.hazia.chatelaine.data.PresetDef
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.Saves
import com.hazia.chatelaine.ui.Unseen
import com.hazia.chatelaine.ui.readHere
import com.hazia.chatelaine.ui.photo.PhotoNotes
import com.hazia.chatelaine.ui.wrote

/**
 * The item's field groups whose earlier values the page offers (R52, R54); [key] is the data's. The Place section's
 * Earlier values lists [PLACE] and [AWAY] together. A field's values have their own sheet ([ItemSheet.FieldEarlier]).
 */
enum class ItemGroup(val key: String) {
    NAME("name"), NOTES("notes"), QUANTITY("quantity"), PLACE("place"), AWAY("away"), TAGS("tags"),
}

/** What the page's undo bar offers to take back (record decisions 5 and 6), for [UNDO_MILLIS]. */
sealed interface ItemUndo {
    /** A tag row's ✕: [label] is the tag's path as its row showed it. */
    data class TagRemoved(val tagId: String, val label: String) : ItemUndo

    /** The field [def] taken off this one item or place (its ✕); its value waits, out of sight. */
    data class FieldRemoved(val def: FieldDef) : ItemUndo

    /** A link taken off the field [def], or replaced there: [name] is what it pointed to. */
    data class LinkRemoved(val change: LinkChange, val def: FieldDef, val name: String) : ItemUndo

    /** A split into [parts] items: the [copies] it made, and the item's count and About before it. */
    data class Split(val name: String, val parts: Int, val copies: List<String>, val count: Long?, val approx: Boolean) : ItemUndo
}

/** The sheet (phone) or panel (Windows) open over the page. */
sealed interface ItemSheet {
    data object Split : ItemSheet
    data object AddTag : ItemSheet
    data class Earlier(val group: ItemGroup) : ItemSheet

    /** The place picker (P15). */
    data object Move : ItemSheet

    /** Add field (P10). */
    data object AddField : ItemSheet

    /** What the link field [defId] points to, picked (fields.md decision 10). */
    data class Link(val defId: String) : ItemSheet

    /** The earlier values of the field [defId] (P13). */
    data class FieldEarlier(val defId: String) : ItemSheet
}

/** Where the item is (R30): no place yet, in its place, or taken out of it. Lent comes with lending (R105). */
enum class PlaceState { Unplaced, Placed, Away }

/**
 * A field being edited: while [dirty], its draft is kept over synced values; [seen] is the stored value it is edited
 * from (a synced value it never showed goes to history on saving, `Inventory.rename`'s `seen`). After a save made while
 * the person was still typing it is not dirty, and [before] is the value that save replaced: a read begun earlier may
 * still bring it.
 */
data class FieldEdit<T>(val dirty: Boolean = false, val seen: T? = null, val before: T? = null) {
    /** Whether a read that brings [stored] leaves the field's text: a draft, or the text saved as it was typed. */
    fun keeps(stored: T): Boolean = dirty || stored == seen || stored == before

    /** The edit after a read that brings [stored]. */
    fun read(stored: T): FieldEdit<T> = if (dirty || stored != seen && stored == before) this else FieldEdit(seen = stored)
}

/**
 * What the Item page shows (docs/design/item.md). [item] is the item as stored (the last one read, kept once it is
 * [gone], for its name); [draftName], [draftNotes] and [draftCount] what the fields hold, and [nameEdit], [notesEdit]
 * and [countEdit] whether each is being edited and from what. [tags] are its tags by name and [tagLabels] their paths
 * from the root ("sewing › red skirt"), in the same order. [hasEarlier] names the groups with earlier values (the
 * Place section's under [ItemGroup.PLACE]). [gone] once the item is
 * deleted anywhere ([deletedHere] when by this page); [nameRefused] while a blank name's message shows. [undo] is what
 * the undo bar takes back. [failure] while the last write failed: a change kept in a field ([ItemFailure.Change]) or a
 * one-off action ([ItemFailure.Action]); its bar shows where the undo bar sits, and [failures] counts the failed writes,
 * so each one is announced anew; [unseen] the one-off actions among
 * them that the page has not shown yet. [loading] until the first read. [sheet] is the sheet or panel open over the page (kept
 * here, so a rotation, or Windows' keys from Search, find it).
 *
 * The second pass (P9–P15): [path] the item's place and those above it, top first; [fields] its fields, [fieldDrafts]
 * those being typed ([fieldSaves] those of them saved as they stand, while typing went on), [fieldsEarlier] those with
 * earlier values, and [addable] what Add field offers. [photos] oldest
 * first, [askPhoto] while the question about them shows, [askPlaces] the one about the photos of the places a move left
 * and entered. The
 * move picker's [moveText], [moveRecent] (up to 3 recent places) and [moveRows], its pick ([movePick]) and the name of
 * the place just made in it ([moveMade]). [places] and [tagTree] name what earlier values hold; [devices] the kinds of the devices whose records
 * have arrived, [deviceId] this one.
 *
 * The photo view (camera.md decision 4): [viewing] the photo open full size, by its place in [photos]; [deletingPhoto]
 * while its delete question shows. [photoNotes] the photos that could not be added.
 *
 * [cursorIn] the field just added (P10), until its row has taken the cursor or the person writes on elsewhere.
 * [sheetFailed] while Add tag or the move picker is open and its last tag, or new place, was not saved.
 */
data class ItemPageState(
    val item: Item? = null,
    val draftName: String = "",
    val draftNotes: String = "",
    val tags: List<Tag> = emptyList(),
    val hasEarlier: Set<ItemGroup> = emptySet(),
    val gone: Boolean = false,
    val nameRefused: Boolean = false,
    val tagLabels: List<String> = emptyList(),
    val undo: ItemUndo? = null,
    val deletedHere: Boolean = false,
    val loading: Boolean = true,
    val sheet: ItemSheet? = null,
    val draftCount: String = "",
    val nameEdit: FieldEdit<String> = FieldEdit(),
    val notesEdit: FieldEdit<String> = FieldEdit(),
    /** The saves made from this page: a read notices one made while it read. */
    internal val saved: Int = 0,
    val countEdit: FieldEdit<Pair<Long?, Boolean>> = FieldEdit(),
    val failure: ItemFailure? = null,
    val failures: Int = 0,
    val unseen: Unseen = Unseen(),
    val path: List<Place> = emptyList(),
    val fields: List<FieldRow> = emptyList(),
    val fieldDrafts: Map<String, String> = emptyMap(),
    val fieldSaves: Map<String, FieldSave> = emptyMap(),
    val fieldsEarlier: Set<String> = emptySet(),
    val addable: AddableFields = AddableFields(),
    val photos: List<PhotoRef> = emptyList(),
    val askPhoto: Boolean = false,
    val askPlaces: PhotoAsk? = null,
    val moveText: String = "",
    val moveRecent: List<MoveRow> = emptyList(),
    val moveRows: List<MoveRow> = emptyList(),
    val movePick: String? = null,
    val moveMade: String? = null,
    val places: Map<String, Place> = emptyMap(),
    val tagTree: Map<String, Tag> = emptyMap(),
    val devices: Map<String, DeviceKind> = emptyMap(),
    val deviceId: String = "",
    val viewing: Int? = null,
    val deletingPhoto: PhotoDelete? = null,
    val photoNotes: PhotoNotes = PhotoNotes(),
    val cursorIn: String? = null,
    val sheetFailed: Boolean = false,
) {
    /** Whether the last write failed (its bar shows). */
    val saveFailed: Boolean get() = failure != null

    /** Decision 6: Split shows while there is something to split: a count of 2 or more, an "about" count, or none. */
    val canSplit: Boolean
        get() {
            val it = item ?: return false
            val count = it.count
            return count == null || it.approx || count >= 2
        }

    /** Whether a split takes the count as it is (an exact count), or a picked number (none, or "about"). */
    val splitsIntoCount: Boolean get() = item.let { it != null && it.count != null && !it.approx }

    /** Whether any field holds a draft not saved yet. */
    val edited: Boolean get() = nameEdit.dirty || notesEdit.dirty || countEdit.dirty || fieldDrafts.keys.any { it !in fieldSaves }

    /** Add tag or the move picker, open, itself says that its tag or new place was not saved; the page's foot, under it, does not. */
    val saidInSheet: Boolean get() = failure != null && sheetFailed && (sheet == ItemSheet.AddTag || sheet == ItemSheet.Move)

    /** The place the move picker offers to make, by the name typed (place.md decision 7). */
    val moveNew: String? get() = placeToMake(moveText, moveMade)

    /** Something shows over the page: a panel or sheet, or the photo full size. */
    val covered: Boolean get() = sheet != null || viewing != null

    /** R30's state, as the Place section shows it. */
    val placeState: PlaceState
        get() {
            val it = item ?: return PlaceState.Unplaced
            return when {
                it.placeId == null || path.isEmpty() -> PlaceState.Unplaced
                it.away -> PlaceState.Away
                else -> PlaceState.Placed
            }
        }
}

/**
 * What a failed write was: a [Change] kept in a field, which the same save again tries anew ("It’s not lost"), or a
 * one-off [Action] (a tag, a split, an undo, About, a delete) that nothing keeps, to do again.
 */
enum class ItemFailure { Change, Action }

/** How a count reads in its field: digits, or empty when not counted. */
private fun Item.countText() = count?.toString() ?: ""

/** The most digits How many's field takes: 999,999,999 is far past any count at home, and always fits a Long. */
const val MAX_COUNT_DIGITS = 9

/** After − or +, the photo question waits this long for another step ([ItemModel.stepCount]). */
const val STEP_PAUSE_MILLIS = 2_000L

/**
 * One item's page (R25, R26, R28, R30, R31, R43–R46, R52, R54, R152). The item is read again after every change to
 * items, tags, places, fields, photos or devices, here or elsewhere; a read that fails leaves the last state. A field
 * being edited keeps its draft when a sync changes it (the other fields take the synced values); saving makes the draft
 * the newest edit, and the value the sync brought goes to history.
 *
 * Saves and deletes run in [scope], the session's, so they outlive the page ([save]). A write that fails keeps the draft
 * and shows [ItemPageState.saveFailed]; the same save again (Enter, leaving the field, the next close) tries again.
 * [finish] waits for pending saves and saves the drafts, as a closing page does; [close] then ends the page's reads and
 * timers. [onGone] is called once, when the item is deleted, here or elsewhere. [intake] adds photos (none: an add
 * fails). [strings] are the interface's, which a typed field is read in. [askedPhotos] is the visit it opens in (R31).
 */
class ItemModel(
    private val app: AppData,
    val itemId: String,
    private val scope: CoroutineScope,
    private val undoMillis: () -> Long = { UNDO_MILLIS },
    private val intake: PhotoIntake? = null,
    private val strings: () -> Strings = { EnStrings },
    private val askedPhotos: AskedPhotos = AskedPhotos(),
    private val stepPause: Long = STEP_PAUSE_MILLIS,
    private val onGone: (ItemPageState) -> Unit = {},
) {
    private val job = SupervisorJob(scope.coroutineContext[Job])
    private val own = CoroutineScope(scope.coroutineContext + job)
    private val _state = MutableStateFlow(ItemPageState())
    val state: StateFlow<ItemPageState> = _state.asStateFlow()

    private val _tagPicker = MutableStateFlow<SelectionModel?>(null)

    /**
     * The tag picker for this one item while Add tag is open (decision 5): Search's selection model, holding only this
     * item, so its type-ahead counts what the item carries. It reads only while open.
     */
    val tagPicker: StateFlow<SelectionModel?> = _tagPicker.asStateFlow()
    private var pickerJob: Job? = null

    private val linking = Linking(app, itemId, own)

    /** The picker of the link field being filled in, while its sheet is open. */
    val linkPicker: StateFlow<LinkPicker?> get() = linking.picker

    /** One save of a field at a time, so Enter and leaving the field never save twice. */
    private val saving = Mutex()

    /** The places the item was in before, newest first, by id: read as the move picker opens and as the page reads again. */
    @Volatile
    private var movedFrom: List<String> = emptyList()

    /** The places items were last put in on this device, newest first, by id: read with [movedFrom]. */
    @Volatile
    private var lastUsed: List<String> = emptyList()

    /** The saves asked for by [save]. */
    private val saves = Saves(scope)

    /** The page has gone to the question now open: once, so it keeps its place when it shows again (`PhotoQuestion`). */
    @Volatile
    internal var wentToQuestion = false

    private val placeAsks = PlacePhotoAsks(app, own, askedPhotos) { ask ->
        if (_state.value.askPlaces == null) wentToQuestion = false
        _state.update { it.copy(askPlaces = ask) }
    }

    /** The page is being left ([finish]): what it still saves has no page to ask on. */
    @Volatile
    private var ending = false

    init {
        askedPhotos.join(this) { _state.value.let { if (it.askPhoto) it.photoIds() else emptySet() } }
        own.launch { _state.collect { if (it.askPlaces != null && !it.askPhoto) placeAsks.wasSeen() } }
        own.launch {
            app.changes(ITEM, TAG, ITEM_TAG, PLACE_TABLE, FIELD_DEF, FIELD_OPTION, FIELD_ATTACH, FIELD_VALUE, PHOTO, DEVICE)
                .collectLatest {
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
        while (!readOnce()) Unit
    }

    /** False when a save made here meanwhile leaves what was read behind: shown, it would bring the old text back. */
    private suspend fun readOnce(): Boolean {
        val from = _state.value.saved
        if (_state.value.gone) return true
        val inventory = app.inventory
        val item = inventory.getItem(itemId)
        if (item == null) {
            markGone(deletedHere = deleting)
            return true
        }
        val tags = inventory.tagsOf(itemId)
        val tree = inventory.tags().associateBy { it.id }
        val labelled = tags.map { it to tagPath(it, tree) }.sortedWith { a, b -> compareNames(a.second, b.second) }
        val history = app.history
        val groups = history.groupsWithEarlier(ITEM, itemId)
        val earlier = buildSet {
            for (g in listOf(ItemGroup.NAME, ItemGroup.NOTES, ItemGroup.QUANTITY, ItemGroup.TAGS)) if (g.key in groups) add(g)
            if (ItemGroup.PLACE.key in groups || ItemGroup.AWAY.key in groups) add(ItemGroup.PLACE)
        }
        val places = inventory.places().associateBy { it.id }
        val path = item.placeId?.let { places[it] }?.let { pathTo(it, places) }.orEmpty()
        val defs = app.fields.fieldsFor(itemId)
        val alone = app.fields.addedAlone(itemId)
        val rows = defs.map { fieldRow(app, itemId, it, alone) }
        val on = defs.mapTo(HashSet()) { it.id }
        val addable = addableFields(app, on)
        val fieldsEarlier = history.fieldsWithEarlier(itemId, on)
        askedPhotos.begin(app)
        val photos = app.photos.of(itemId)
        val devices = app.devices.kinds()
        _state.update { s ->
            if (s.gone || s.saved != from) return@update s
            val saves = standing(s.fieldSaves, rows)
            // A field not being edited takes the stored value, and is edited from it next.
            s.copy(
                item = item,
                draftName = if (s.nameEdit.keeps(item.name)) s.draftName else item.name,
                nameEdit = s.nameEdit.read(item.name),
                draftNotes = if (s.notesEdit.dirty) s.draftNotes else item.notes,
                notesEdit = if (s.notesEdit.dirty) s.notesEdit else FieldEdit(seen = item.notes),
                draftCount = if (s.countEdit.dirty) s.draftCount else item.countText(),
                countEdit = if (s.countEdit.dirty) s.countEdit else FieldEdit(seen = item.count to item.approx),
                tags = labelled.map { it.first },
                tagLabels = labelled.map { it.second },
                hasEarlier = earlier,
                loading = false,
                path = path,
                fields = rows,
                fieldDrafts = s.fieldDrafts.filterKeys { it !in s.fieldSaves || it in saves },
                fieldSaves = saves,
                fieldsEarlier = fieldsEarlier,
                addable = addable,
                photos = photos,
                // Asked about the photos there were: a newer one has its answer.
                askPhoto = s.askPhoto && photos.isNotEmpty() && photos.last().id == s.photos.lastOrNull()?.id && !item.photoOutdated,
                // The view stays on a photo there is; the last one gone, it closes.
                viewing = s.viewing?.let { v -> if (photos.isEmpty()) null else v.coerceAtMost(photos.lastIndex) },
                deletingPhoto = s.deletingPhoto?.takeIf { d -> photos.any { it.id == d.photoId } },
                places = places,
                tagTree = tree,
                devices = devices,
                deviceId = app.deviceId,
            )
        }
        if (_state.value.saved != from) return false
        if (_state.value.sheet == ItemSheet.Move) refreshMove()
        return true
    }

    /** [place] and the places above it, top first; the walk stops at a place it has met, so a cycle cannot loop it. */
    private fun pathTo(place: Place, all: Map<String, Place>): List<Place> {
        val out = ArrayDeque<Place>()
        val seen = HashSet<String>()
        var at: Place? = place
        while (at != null && seen.add(at.id)) {
            out.addFirst(at)
            at = at.parentId?.let { all[it] }
        }
        return out.toList()
    }

    /** The item is gone: the page's state says so once, and [onGone] hears of it once. */
    private fun markGone(deletedHere: Boolean) {
        while (true) {
            val s = _state.value
            if (s.gone) return
            val next = s.copy(
                gone = true, deletedHere = deletedHere, undo = null, loading = false, sheet = null,
                nameEdit = FieldEdit(), notesEdit = FieldEdit(), countEdit = FieldEdit(), failure = null, askPhoto = false,
                askPlaces = null,
                fieldDrafts = emptyMap(), fieldSaves = emptyMap(), viewing = null, deletingPhoto = null,
            )
            if (_state.compareAndSet(s, next)) {
                onGone(next)
                return
            }
        }
    }

    /**
     * After a new count or a split: an item with photos asks whether they still show it (P14, R31), once in a visit; the
     * photos it asks about now, none when it does not. Not when the newest was added in this visit, nor while they are
     * marked outdated: the page's line says so already, with its own "Still right".
     */
    private fun askPhoto(): Set<String> {
        val s = _state.value
        val newest = s.photos.lastOrNull() ?: return emptySet()
        if (s.gone || ending || !askedPhotos.mayAsk(newest.id) || s.item?.photoOutdated == true) return emptySet()
        val now = askedPhotos.ask(s.photoIds())
        wentToQuestion = false
        _state.update { it.copy(askPhoto = true) }
        return now
    }

    private fun ItemPageState.photoIds() = photos.mapTo(HashSet()) { it.id }

    /** After a save that may have changed the count from [before]: a number, and another one, is something a photo shows. */
    private fun askAfterCount(before: Long?, now: Long?) {
        if (now != null && now != before) askPhoto()
    }

    private var stepsAsk: Job? = null

    /** The count before the steps [stepsAsk] waits for. */
    private var stepsFrom: Long? = null

    /**
     * After −, + or leaving the field ([leaveCount]), from [before]: asks once no further step has come for
     * [stepPause]. The question opens above the buttons and moves them down, so sooner it would put something else under
     * the finger. Under [saving].
     */
    private fun askAfterSteps(before: Long?) {
        if (stepsAsk?.isActive != true) stepsFrom = before
        stepsAsk?.cancel()
        stepsAsk = own.launch {
            delay(stepPause)
            saving.withLock { askAfterCount(stepsFrom, storedItem()?.count) }
        }
    }

    // ---- Name and notes (decisions 1 and 2) ----

    fun editName(text: String) =
        _state.update { it.copy(draftName = text, nameRefused = false, nameEdit = it.nameEdit.copy(dirty = true)) }

    /**
     * Saves the name being edited (Enter, leaving the field or the page). A blank name is refused: false, the name last
     * saved here (or else the stored one) back in the field and [ItemPageState.nameRefused] set. Nothing to save, or
     * saved: true. A save that fails keeps the draft for the next try: false. While the person is still [typing], what
     * is typed stays as typed: only what is saved has the spaces around it taken off.
     */
    suspend fun commitName(typing: Boolean = false): Boolean = saving.withLock {
        val s = _state.value
        if (!s.nameEdit.dirty) {
            // Saved as it was typed: a space at its end goes now.
            if (!typing) _state.update { if (it.nameEdit.dirty) it else it.copy(draftName = it.nameEdit.seen ?: it.draftName) }
            return true
        }
        val stored = s.item ?: return false
        val draft = s.draftName
        val trimmed = draft.trim()
        if (trimmed.isEmpty()) {
            // A read may not have caught up with a rename saved here yet: what was saved is what comes back.
            val back = s.nameEdit.seen ?: stored.name
            _state.update {
                if (it.draftName != draft) it
                else it.copy(draftName = back, nameRefused = true, nameEdit = FieldEdit(seen = back))
            }
            return false
        }
        val seen = s.nameEdit.seen
        val same = trimmed == stored.name && seen == stored.name
        if (!same && !saveDraft { app.inventory.rename(itemId, trimmed, seen) }) return false
        // Clean unless typed into since; what was saved is what any further edit starts from.
        _state.update {
            when {
                // Typed into since, a draft that starts from what was saved; put back since (Esc), the next read shows that.
                it.draftName != draft -> if (it.nameEdit.dirty) it.copy(nameEdit = it.nameEdit.copy(seen = trimmed)) else it
                typing -> it.copy(nameEdit = FieldEdit(seen = trimmed, before = stored.name))
                else -> it.copy(draftName = trimmed, nameEdit = FieldEdit(seen = trimmed))
            }
        }
        true
    }

    fun editNotes(text: String) = _state.update { it.copy(draftNotes = text, notesEdit = it.notesEdit.copy(dirty = true)) }

    /** Saves the notes being edited (leaving the field or the page); a failed save keeps the draft. */
    suspend fun commitNotes(): Boolean = saving.withLock {
        val s = _state.value
        if (!s.notesEdit.dirty) return true
        val stored = s.item ?: return false
        val draft = s.draftNotes
        val seen = s.notesEdit.seen
        val same = draft == stored.notes && seen == stored.notes
        if (!same && !saveDraft { app.inventory.setNotes(itemId, draft, seen) }) return false
        _state.update {
            if (it.draftNotes == draft) it.copy(notesEdit = FieldEdit(seen = draft))
            else it.copy(notesEdit = it.notesEdit.copy(seen = draft))
        }
        true
    }

    /** Puts back the stored name (Esc while editing it); nothing is saved. */
    fun revertName() = _state.update {
        val item = it.item ?: return@update it
        it.copy(draftName = item.name, nameRefused = false, nameEdit = FieldEdit(seen = item.name))
    }

    /** Puts back the stored notes (Esc while editing them); nothing is saved. */
    fun revertNotes() = _state.update {
        val item = it.item ?: return@update it
        it.copy(draftNotes = item.notes, notesEdit = FieldEdit(seen = item.notes))
    }

    // ---- How many (decision 3, R26) ----

    /**
     * Typing in How many's field: only digits are kept, and at most [MAX_COUNT_DIGITS] of them, so the count always
     * reads as a number (a longer one would not fit a Long, and would save as "not counted").
     */
    fun editCount(text: String) = _state.update {
        // Typing a count ends a split's undo, as saving one does: the undo would put back the count from before the split.
        val undo = it.undo.takeUnless { u -> u is ItemUndo.Split }
        it.copy(draftCount = text.filter(Char::isDigit).take(MAX_COUNT_DIGITS), countEdit = it.countEdit.copy(dirty = true), undo = undo)
    }

    /** Puts back the stored count (Esc while typing it); false when nothing was being typed. */
    fun revertCount(): Boolean {
        var reverted = false
        _state.update {
            val item = it.item
            reverted = it.countEdit.dirty && item != null
            if (!reverted || item == null) it
            else it.copy(draftCount = item.countText(), countEdit = FieldEdit(seen = item.count to item.approx))
        }
        return reverted
    }

    /**
     * Saves the count typed (the keyboard's action key or Enter, leaving the field or the page): empty is not counted;
     * About stays as it is unless the count is 0 or none. A synced count the field never showed goes to history.
     */
    suspend fun commitCount(): Boolean = saving.withLock { saveCount(::askAfterCount) }

    /**
     * The count's field is left: saves as [commitCount], and asks as − and + do ([askAfterSteps]), since what took the
     * focus can be one of them, or what closes the page.
     */
    suspend fun leaveCount(): Boolean = saving.withLock { saveCount { before, _ -> askAfterSteps(before) } }

    /**
     * The item as it is stored now, for what is counted from it: the page may not have read the last tap's save yet, and
     * two quick taps would both start from the same count. Null once it is gone; a read that fails, the page's own.
     */
    private suspend fun storedItem(): Item? = try {
        app.inventory.getItem(itemId)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        _state.value.item
    }

    /** [commitCount]'s save, under [saving]; [ask] hears the count before it and the one saved. */
    private suspend fun saveCount(ask: (before: Long?, now: Long?) -> Unit): Boolean {
        val s = _state.value
        if (!s.countEdit.dirty) return true
        val stored = storedItem() ?: return false
        val draft = s.draftCount
        val count = draft.toLongOrNull()
        val about = stored.approx && count != null && count > 0
        val seen = s.countEdit.seen
        val same = stored.count == count && stored.approx == about && seen == (stored.count to stored.approx)
        // A new count ends the undo bar (a split's would write the count from before the split over it).
        if (!same) endUndo()
        if (!same && !saveDraft { app.inventory.setQuantity(itemId, count, about, seen) }) return false
        _state.update {
            if (it.draftCount == draft) it.copy(countEdit = FieldEdit(seen = count to about))
            else it.copy(countEdit = it.countEdit.copy(seen = count to about))
        }
        ask(stored.count, count)
        return true
    }

    /**
     * − or + (decision 3): one less or more than the count typed (+ after typing 7 saves 8), or else than the one
     * stored, − stopping at 0. The field shows the new count, saved as a typed count is; a failed save keeps it there,
     * to try again.
     */
    suspend fun stepCount(delta: Int): Boolean = saving.withLock {
        if (_state.value.item == null) return false
        val stored = storedItem() ?: return false
        _state.update {
            val from = if (it.countEdit.dirty) it.draftCount.toLongOrNull() else stored.count
            val seen = if (it.countEdit.dirty) it.countEdit.seen else stored.count to stored.approx
            it.copy(draftCount = ((from ?: 0L) + delta).coerceAtLeast(0L).toString(), countEdit = FieldEdit(seen = seen, dirty = true))
        }
        saveCount { before, _ -> askAfterSteps(before) }
    }

    /** About on or off (decision 3), for the count the field holds; About needs a number above 0. */
    suspend fun setAbout(on: Boolean): Boolean = saving.withLock {
        if (_state.value.item == null) return false
        val stored = storedItem() ?: return false
        val s = _state.value
        val draft = s.draftCount
        val typed = s.countEdit.dirty
        val count = if (typed) draft.toLongOrNull() else stored.count
        val seen = if (typed) s.countEdit.seen else stored.count to stored.approx
        val about = on && count != null && count > 0
        if (stored.count == count && stored.approx == about) return true
        endUndo()
        if (!act("quantity") { app.inventory.setQuantity(itemId, count, about, seen) }) return false
        _state.update {
            if (!typed || it.draftCount == draft) it.copy(countEdit = FieldEdit(seen = count to about)) else it
        }
        askAfterCount(stored.count, count)
        true
    }

    /**
     * Sets how many to [count] and About at once, the field's typed count dropped for it (the field then follows the
     * store). About needs a number above 0, so it goes off at 0 or with no number.
     */
    suspend fun setQuantity(count: Long?, approx: Boolean): Boolean = saving.withLock {
        val c = count?.coerceAtLeast(0)
        val about = approx && c != null && c > 0
        if (_state.value.item == null) return false
        val now = storedItem() ?: return false
        if (now.count == c && now.approx == about) return true
        endUndo()
        if (!act("quantity") { app.inventory.setQuantity(itemId, c, about) }) return false
        _state.update { it.copy(draftCount = c?.toString() ?: "", countEdit = FieldEdit(seen = c to about)) }
        askAfterCount(now.count, c)
        true
    }

    // ---- Split (decision 6, R28) ----

    /**
     * Opens Split's sheet once what is typed on the page is saved: the sheet says how many the count makes, and every
     * item of the split has the name, the notes and the values as typed (on the phone a tap on Split does not leave the
     * field). When a save fails, its bar shows instead; a blank name, or a value that does not read as its type, is put
     * back as on leaving the field, and the sheet opens.
     */
    suspend fun openSplit() {
        val failures = _state.value.failures
        commitDrafts()
        if (_state.value.failures != failures || !job.isActive) return
        // The page may not have read again yet what was just saved.
        val stored = storedItem() ?: return
        _state.update { if (it.item == null) it else it.copy(item = stored) }
        openSheet(ItemSheet.Split)
    }

    /**
     * Splits the item into [parts] items of 1; the undo bar offers to take it back. The item's id first, then the
     * copies'; nothing when the split failed (its bar shows).
     */
    suspend fun split(parts: Int): List<String> {
        val before = _state.value.item ?: return emptyList()
        var ids = emptyList<String>()
        if (!act("split") { ids = app.inventory.splitItem(itemId, parts) }) return emptyList()
        askedBySplit = askPhoto()
        offerUndo(ItemUndo.Split(before.name, parts, ids.drop(1), before.count, before.approx))
        return ids
    }

    /** The photos the last split asked about, if it did: its Undo takes the question back too. */
    @Volatile
    private var askedBySplit: Set<String> = emptySet()

    // ---- Tags (decision 5, R05) ----

    suspend fun addTag(tagId: String) {
        endUndo()
        sheetWrote(act("tag $tagId") { app.inventory.tag(listOf(itemId), tagId) })
    }

    /** Add tag stays open (decision 5), as the move picker with a new place, and says itself that its own was not saved. */
    private fun sheetWrote(ok: Boolean) = _state.update {
        if (ok && it.failure != null) it else it.copy(sheetFailed = !ok && (it.sheet == ItemSheet.AddTag || it.sheet == ItemSheet.Move))
    }

    /**
     * Makes a top-level tag named [name] and puts it on the item: one action for the person. A top-level tag of that name
     * (made meanwhile, on another device) is put on instead (`tagNamed`); a sub-tag of that name is not.
     */
    suspend fun addNewTag(name: String) {
        endUndo()
        val done = act("new tag ${name.trim().lowercase()}") {
            val inventory = app.inventory
            val id = tagNamed(inventory.tags(), name)?.id ?: inventory.addTag(name.trim())
            inventory.tag(listOf(itemId), id)
        }
        sheetWrote(done)
    }

    /** Takes [tagId] off the item; the undo bar offers to put it back. */
    suspend fun removeTag(tagId: String) {
        val s = _state.value
        val label = s.tagLabels.getOrNull(s.tags.indexOfFirst { it.id == tagId }) ?: return
        if (act("tag $tagId") { app.inventory.untag(listOf(itemId), tagId) }) {
            offerUndo(ItemUndo.TagRemoved(tagId, label))
        }
    }

    /**
     * The undo bar's Undo: the tag, the field with its value or the link back on, or the split taken back (one write). A
     * failed one offers Undo again. A tag or a field deleted meanwhile has nothing to go back on: the bar ends, as
     * Search's does (`SelectionModel.undoRemoval`).
     */
    suspend fun undo() {
        val u = _state.value.undo ?: return
        endUndo()
        val done = when (u) {
            is ItemUndo.TagRemoved -> act("tag ${u.tagId}") {
                if (app.inventory.getTag(u.tagId) != null) app.inventory.tag(listOf(itemId), u.tagId)
            }
            is ItemUndo.FieldRemoved -> act("add field ${u.def.id}") {
                if (app.fields.getDef(u.def.id) != null) app.fields.attachToItem(u.def.id, itemId)
            }
            is ItemUndo.LinkRemoved -> act("undo link ${u.change.defId}") { app.fields.undoLinks(u.change) }
            is ItemUndo.Split -> act("undo split") { app.inventory.undoSplit(itemId, u.copies, u.count, u.approx) }
        }
        if (!done) {
            offerUndo(u)
        } else if (u is ItemUndo.Split && askedBySplit.isNotEmpty() && _state.value.askPhoto) {
            _state.update { it.copy(askPhoto = false) }
            askedPhotos.forget(askedBySplit)
        }
    }

    private fun offerUndo(u: ItemUndo) {
        val offer = ++undoOffers
        _state.update { it.copy(undo = u) }
        own.launch {
            delay(undoMillis())
            // Only this offer's chance ends; a later one keeps its own time, the same undo offered again after a
            // failed Undo too.
            if (undoOffers == offer) _state.update { it.copy(undo = null) }
        }
    }

    /** Counts the undo offers, so a timer ends only the offer it was started for. */
    private var undoOffers = 0

    private fun endUndo() = _state.update { it.copy(undo = null) }

    // ---- Place (P9, P15, R29, R30) ----

    /** Opens the place picker (P15), its field empty and nothing picked. */
    fun openMove() {
        if (_state.value.gone) return
        _state.update { it.copy(sheet = ItemSheet.Move, moveText = "", movePick = null, moveMade = null, sheetFailed = false) }
        closePicker()
        linking.show(null)
        own.launch { refreshMove() }
    }

    /** What is typed filters what the picker read as it opened; before that read lands, it lands with the text typed. */
    fun setMoveText(text: String) {
        _state.update { it.copy(moveText = text) }
        own.launch { showMove() }
    }

    /**
     * The picker's rows: up to [RECENT_PLACES] places, first those the item was in before (this device's own history,
     * newest first), then those items were last put in on this device, the current place and deleted ones left out; then
     * every place as a tree, the current one reading "now".
     */
    private suspend fun refreshMove() {
        try {
            movedFrom = app.history.earlier(ITEM, itemId, ItemGroup.PLACE.key).asReversed().mapNotNull { it.values["placeId"] as? String }.distinct()
            // One more than shown: the current place may be among them.
            lastUsed = app.inventory.recentPlaces(RECENT_PLACES + 1).map { it.id }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return
        }
        showMove()
    }

    private fun showMove() {
        // The rows follow the text as it is now: a read started before a keystroke cannot put back older rows.
        _state.update {
            val item = it.item
            if (it.sheet != ItemSheet.Move || item == null) return@update it
            val all = it.places
            val recent = (movedFrom + lastUsed).distinct().filter { id -> id != item.placeId }.mapNotNull { id -> all[id] }.take(RECENT_PLACES)
            val rows = placeTree(all, it.moveText) { p -> if (p.id == item.placeId) MoveKind.Now else MoveKind.Target }
            it.copy(
                moveRows = rows,
                moveRecent = if (it.moveText.isBlank()) recent.map { p -> MoveRow(p, 0, MoveKind.Target, placePath(p.id, all)) } else emptyList(),
                // A pick what is typed has taken off the list is no pick: Move here never moves to a row out of sight.
                movePick = it.movePick?.takeIf { pick -> rows.any { row -> row.place.id == pick } },
            )
        }
    }

    /** A row of the picker picked; Move here then puts the item there. */
    fun pickMove(placeId: String) = _state.update { it.copy(movePick = placeId) }

    private val making = Mutex()

    /**
     * "New place “…”" (place.md decision 7): makes a top-level place of the name typed and picks it. One at a time: a
     * second quick tap makes no other.
     */
    suspend fun newMovePlace(): Boolean {
        if (!making.tryLock()) return false
        try {
            val name = _state.value.moveNew ?: return false
            var id: String? = null
            sheetWrote(act("new place") { id = app.inventory.addPlace(name) })
            val made = id ?: return false
            val all = readPlaces()
            _state.update {
                val now = if (all != null) it.copy(places = all) else it
                if (now.sheet == ItemSheet.Move) now.copy(moveMade = name, movePick = made) else now
            }
            showMove()
            return true
        } finally {
            making.unlock()
        }
    }

    private suspend fun readPlaces(): Map<String, Place>? = try {
        app.inventory.places().associateBy { it.id }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /** Puts the item in the place picked (an item taken out is put back there, R30), and closes the picker. */
    suspend fun confirmMove(): Boolean {
        val pick = _state.value.movePick ?: return false
        closeSheet()
        return moveTo(pick)
    }

    /** Puts the item in [placeId]. */
    suspend fun moveTo(placeId: String): Boolean {
        val item = _state.value.item ?: return false
        if (item.placeId == placeId && !item.away) return true
        val from = storedItem()?.placeId
        if (!act("place") { app.inventory.placeItem(itemId, placeId) }) return false
        askAfterMove(from, placeId)
        return true
    }

    /** The item left [from] for [to]: the question is about those places' photos, not its own (search.md S3). */
    private suspend fun askAfterMove(from: String?, to: String?) {
        if (from != to) placeAsks.moved(listOfNotNull(from, to))
    }

    /** Take out (R30): in use / away, its place kept. */
    suspend fun takeOut(): Boolean = setAway(true)

    /** Put back (R30): in its place again. */
    suspend fun putBack(): Boolean = setAway(false)

    /** Written even when the page shows it so already: the page may not have read the last change yet. */
    private suspend fun setAway(away: Boolean): Boolean {
        val item = _state.value.item ?: return false
        if (away && item.placeId == null) return false
        return act("away") { app.inventory.setAway(itemId, away) }
    }

    // ---- Fields (P10, R43–R46) ----

    fun editField(defId: String, text: String) =
        _state.update { it.copy(fieldDrafts = it.fieldDrafts + (defId to text), fieldSaves = it.fieldSaves - defId) }

    /**
     * Esc in a typed field (W2): its draft goes, the stored value shows again. A field saves as it loses the focus, so
     * the drafts are the focused field's. False when there was nothing to put back, or only what is saved already.
     */
    fun revertFields(): Boolean {
        var had = false
        _state.update { s ->
            had = s.fieldDrafts.keys.any { it !in s.fieldSaves }
            s.copy(fieldDrafts = emptyMap(), fieldSaves = emptyMap())
        }
        return had
    }

    /**
     * Saves a typed field (leaving it, or Enter), read as the interface's language writes it ([parse]). A value that does
     * not read as its type is put back; false then, or when the write failed. While the person is still [typing], what is
     * typed stays as typed.
     */
    suspend fun commitField(defId: String, typing: Boolean = false): Boolean = saving.withLock {
        val s = _state.value
        val draft = s.fieldDrafts[defId] ?: return true
        val row = s.fields.firstOrNull { it.def.id == defId }
        if (defId in s.fieldSaves) {
            // Saved as it was typed: the stored value, or a newer one, shows from now on.
            if (!typing) _state.update { if (defId in it.fieldSaves) it.copy(fieldDrafts = it.fieldDrafts - defId, fieldSaves = it.fieldSaves - defId) else it }
            return true
        }
        if (row == null || draft == row.shown(strings())) {
            _state.update { it.copy(fieldDrafts = it.fieldDrafts - defId) }
            return true
        }
        val input = parse(row.def, draft, strings(), row.value)
        // Nor is there anything to empty in a field that holds nothing.
        if (input == null || input == FieldInput.EMPTIED && row.shown(strings()).isEmpty()) {
            _state.update { it.copy(fieldDrafts = it.fieldDrafts - defId) }
            return input != null
        }
        if (!saveDraft { app.fields.set(itemId, defId, input) }) return false
        _state.update {
            when {
                it.fieldDrafts[defId] != draft -> it
                typing -> it.copy(fieldSaves = it.fieldSaves + (defId to FieldSave(input, before = row.value)))
                else -> it.copy(fieldDrafts = it.fieldDrafts - defId)
            }
        }
        true
    }

    /** A checkbox field ticked or not. */
    suspend fun setCheck(defId: String, on: Boolean): Boolean = setField(defId, FieldInput.Check(on))

    /**
     * A choice field's [optionId] picked, or unpicked; a field that takes one pick holds only the last one picked. The
     * picks are read from the store, not the page: two quick taps would otherwise both start from the same picks.
     */
    suspend fun toggleChoice(defId: String, optionId: String): Boolean = saving.withLock {
        val row = _state.value.fields.firstOrNull { it.def.id == defId } ?: return false
        // One pick takes the place of the last; of several, each is a change of its own.
        act(if (row.def.multi) "field $defId $optionId" else "field $defId") {
            val now = (app.fields.get(itemId, defId) as? FieldInput.Choice)?.optionIds.orEmpty()
            val next = when {
                optionId in now -> now - optionId
                row.def.multi -> now + optionId
                else -> listOf(optionId)
            }
            app.fields.set(itemId, defId, FieldInput.Choice(next))
        }
    }

    private suspend fun setField(defId: String, input: FieldInput): Boolean = act("field $defId") { app.fields.set(itemId, defId, input) }

    /** Link it: links the field whose picker is open to the row picked, and closes the picker. */
    suspend fun confirmLink(): Boolean {
        val picker = linkPicker.value ?: return false
        val pick = picker.state.value.pick ?: return false
        closeSheet()
        return changeLink(picker.defId, pick) { app.fields.addLink(itemId, picker.defId, pick) }
    }

    /** ✕ on a link: it goes, and the undo bar offers to put it back. */
    suspend fun removeLink(defId: String, targetId: String): Boolean =
        changeLink(defId, targetId) { app.fields.removeLink(itemId, defId, targetId) }

    private suspend fun changeLink(defId: String, targetId: String, change: suspend () -> LinkChange): Boolean = saving.withLock {
        val row = _state.value.fields.firstOrNull { it.def.id == defId } ?: return false
        var made: LinkChange? = null
        if (!act(linkWrite(row, targetId)) { made = change() }) return false
        // A second tap on a ✕ finds the link gone already: the offer to put it back stays.
        if (made?.let { it.removed.isEmpty() && it.added == null } == true) return true
        val undo = made?.let { linkUndo(it, row) }
        if (undo != null) offerUndo(undo) else endUndo()
        // No question about the photo: a link is not something it shows (R31).
        true
    }

    /** "Add field": [defId] goes on this item, and the cursor in it. */
    suspend fun addField(defId: String) {
        closeSheet()
        endUndo()
        addingField(defId) { defId.takeIf { act("add field $defId") { app.fields.attachToItem(defId, itemId) } } }
    }

    /**
     * Adds a field with [add], which gives its id, or null when it was not saved. The cursor is asked for as [asked] before
     * the save, not after it: the person can put it elsewhere meanwhile ([cursorPlaced]), and then it stays there.
     */
    private suspend fun addingField(asked: String, add: suspend () -> String?) {
        cursorTo(asked)
        val id = add()
        _state.update { if (it.cursorIn == asked) it.copy(cursorIn = id) else it }
    }

    /** The field [defId], just added, takes the cursor once its row shows. */
    fun cursorTo(defId: String) = _state.update { it.copy(cursorIn = defId) }

    /** The cursor is in the field just added, or the person put it elsewhere meanwhile. */
    fun cursorPlaced() = _state.update { if (it.cursorIn == null) it else it.copy(cursorIn = null) }

    /** "Add field" on a ready-made field (R45): it is made, as the person's own, and goes on this item. */
    suspend fun addReady(preset: PresetDef) {
        closeSheet()
        endUndo()
        val name = "${preset.module} ${preset.key}"
        addingField(name) {
            var made: String? = null
            val ok = act("add field $name") { made = app.fields.definePreset(preset).also { app.fields.attachToItem(it, itemId) } }
            made.takeIf { ok }
        }
    }

    /**
     * ✕ on a field added to this item alone (R46): it goes, with what is typed in it saved first, and the undo bar offers
     * to put it back with its value. While that text is not saved, the field stays, and the failure's bar says so.
     */
    suspend fun removeField(defId: String): Boolean {
        val row = _state.value.fields.firstOrNull { it.def.id == defId && it.alone } ?: return false
        commitField(defId)
        if (defId in _state.value.fieldDrafts) return false
        if (!act("add field $defId") { app.fields.detachFromItem(defId, itemId) }) return false
        offerUndo(ItemUndo.FieldRemoved(row.def))
        return true
    }

    // ---- Photos (P11, P14, R31) ----

    /** A stored picture's bytes (a thumbnail); null while its file is not here, or when it cannot be read. */
    fun photoBytes(hash: String): ByteArray? = runCatching { app.photos.read(hash) }.getOrNull()

    /** The photo question's answer: "It’s outdated" marks the photos to retake; either way the question goes. */
    suspend fun answerPhoto(outdated: Boolean) {
        closePhotoQuestion()
        if (outdated) act("outdated") { app.inventory.setPhotoOutdated(itemId, true) }
    }

    /** ✕ on the photo question: it goes, and the photos stay as they were. */
    fun closePhotoQuestion() = _state.update { it.copy(askPhoto = false) }

    /** The answer about the places' photos after a move: "Retake them" marks each outdated; either way the question goes. */
    suspend fun answerPlacePhotos(outdated: Boolean) {
        val places = placeAsks.close()
        if (outdated) act("outdated places") { placeAsks.retake(places) }
    }

    /** ✕ on that question. */
    suspend fun closePlacePhotos() {
        placeAsks.close()
    }

    /**
     * Add photo from the platform's picker (P11; on Windows a file, R21): the photo is added beside the others, or
     * replaces [replacing] (the photo view's, camera.md decision 5). A file that is not a picture, or an add that
     * failed, shows its notice. Replaced in the photo view, the view shows the new photo, the item's last.
     */
    suspend fun addPhotoFromPicker(replacing: String? = null): PhotoAdded {
        closeSheet()
        val before = _state.value.photoNotes.count
        val result = intake?.fromPicker(itemId, null, replacing) ?: PhotoAdded.Failed
        if (result == PhotoAdded.Added && replacing != null) showNewest()
        _state.update { it.copy(photoNotes = it.photoNotes.after(result, before, replacing)) }
        return result
    }

    private suspend fun showNewest() {
        val photos = try {
            app.photos.of(itemId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return
        }
        _state.update { if (it.viewing == null || photos.isEmpty()) it else it.copy(photos = photos, viewing = photos.lastIndex) }
    }

    /** The line of the [number]th photo not added has been on the screen. */
    fun photoNoticeShown(number: Int) = _state.update { it.copy(photoNotes = it.photoNotes.shown(number)) }

    /** Still right on the outdated line (camera.md decision 5): the mark goes without a new photo (R31). */
    suspend fun clearOutdated() {
        act("outdated") { app.inventory.setPhotoOutdated(itemId, false) }
    }

    // ---- The photo view (camera.md decision 4) ----

    /** Opens the photo at [index] full size. */
    fun openPhoto(index: Int) = _state.update {
        if (it.gone || index !in it.photos.indices) it else it.copy(viewing = index, sheet = null)
    }

    /** The photo view's swipe (phone) or ← → (Windows): the photo at [index], within the item's photos. */
    fun showPhoto(index: Int) = _state.update {
        if (it.viewing == null || it.photos.isEmpty()) it else it.copy(viewing = index.coerceIn(0, it.photos.lastIndex))
    }

    fun closePhoto() = _state.update { it.copy(viewing = null, deletingPhoto = null) }

    /** Delete photo…: asks first, with the marks that would go with it. */
    suspend fun askDeletePhoto() {
        val s = _state.value
        val photo = s.viewing?.let { s.photos.getOrNull(it) } ?: return
        val marks = try {
            withContext(NonCancellable) { app.inventory.regionCount(photo.id) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            0
        }
        _state.update { if (it.viewing == null) it else it.copy(deletingPhoto = PhotoDelete(photo.id, s.item?.name.orEmpty(), marks)) }
    }

    /** Keep it: the question goes. */
    fun cancelDeletePhoto() = _state.update { it.copy(deletingPhoto = null) }

    /** Delete photo: the photo goes, with its marks; the view shows the next one, or closes after the last. */
    suspend fun confirmDeletePhoto(): Boolean {
        var asked: PhotoDelete? = null
        _state.update { asked = it.deletingPhoto; it.copy(deletingPhoto = null) }
        val photo = asked ?: return false
        if (!act("photo ${photo.photoId}") { app.photos.remove(photo.photoId) }) return false
        _state.update { s ->
            val left = s.photos.filter { it.id != photo.photoId }
            s.copy(photos = left, viewing = s.viewing?.let { v -> if (left.isEmpty()) null else v.coerceAtMost(left.lastIndex) })
        }
        return true
    }

    // ---- Earlier values (P13, R52, R54) ----

    /**
     * Both kinds of earlier value of [group], oldest first: this device's own edits and another device's replaced
     * values. The Place section's ([ItemGroup.PLACE]) holds its away values too.
     */
    suspend fun earlier(group: ItemGroup): List<EarlierValue> = own.readHere {
        val history = app.history
        val values = history.earlier(ITEM, itemId, group.key)
        if (group != ItemGroup.PLACE) return@readHere values
        (values + history.earlier(ITEM, itemId, ItemGroup.AWAY.key)).sortedWith(compareBy({ it.stamp }, { it.entryId }))
    }

    /** The earlier values of the field [defId], oldest first. */
    suspend fun earlierField(defId: String): List<EarlierValue> = own.readHere { app.history.earlierFieldValues(itemId, defId) }

    /** The names of what the links among [values] point to, by id: an item in the trash is named too, while it can come back. */
    suspend fun linkNames(values: List<EarlierValue>): Map<String, String> {
        val ids = values.flatMapTo(HashSet()) { (it.fieldInput as? FieldInput.Link)?.ids.orEmpty() }
        if (ids.isEmpty()) return emptyMap()
        return own.readHere {
            val inventory = app.inventory
            inventory.places().filter { it.id in ids }.associate { it.id to it.name } +
                inventory.itemNames(ids)
        }
    }

    /**
     * Makes [lost] current again, everywhere; the field takes the restored value. False when the data layer refuses it
     * (restored already, or the item or what it names gone): nothing changes then, and the sheet closes (no failure bar:
     * nothing to retry). A save like the page's others: a page being closed waits for it.
     */
    suspend fun restore(lost: EarlierValue): Boolean = saves.result { makeCurrent(lost) }

    private suspend fun makeCurrent(lost: EarlierValue): Boolean {
        _state.update {
            when (lost.group) {
                ItemGroup.NAME.key -> it.copy(nameEdit = FieldEdit())
                ItemGroup.NOTES.key -> it.copy(notesEdit = it.notesEdit.copy(dirty = false))
                ItemGroup.QUANTITY.key -> it.copy(countEdit = it.countEdit.copy(dirty = false))
                else -> {
                    val defId = (lost.values["defId"] as? String)
                    if (defId != null) it.copy(fieldDrafts = it.fieldDrafts - defId, fieldSaves = it.fieldSaves - defId) else it
                }
            }
        }
        val before = storedItem()
        return try {
            withContext(NonCancellable) { app.history.restore(lost) }
            if (lost.group == ItemGroup.QUANTITY.key) askAfterCount(before?.count, storedItem()?.count)
            if (lost.group == ItemGroup.PLACE.key) askAfterMove(before?.placeId, storedItem()?.placeId)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    // ---- Sheets and panels ----

    /**
     * Opens [sheet] over the page: Split only while there is something to split; the tag picker's text starts empty.
     * Move goes through [openMove], and Split is asked for with [openSplit].
     */
    fun openSheet(sheet: ItemSheet) {
        if (sheet == ItemSheet.Move) return openMove()
        var opened = false
        _state.update {
            opened = !(it.gone || (sheet == ItemSheet.Split && !it.canSplit))
            if (opened) it.copy(sheet = sheet, cursorIn = null, sheetFailed = false) else it
        }
        if (opened) {
            if (sheet == ItemSheet.AddTag) openPicker() else closePicker()
            linking.show((sheet as? ItemSheet.Link)?.defId)
        }
    }

    fun closeSheet() {
        _state.update { it.copy(sheet = null, moveText = "", movePick = null, moveMade = null, sheetFailed = false) }
        closePicker()
        linking.show(null)
    }

    private fun openPicker() {
        if (_tagPicker.value != null) return
        val pj = SupervisorJob(job)
        pickerJob = pj
        _tagPicker.value = SelectionModel(app, CoroutineScope(own.coroutineContext + pj), undoMillis).also {
            it.toggle(itemId)
            it.setPickerOpen(true)
        }
    }

    private fun closePicker() {
        pickerJob?.cancel()
        pickerJob = null
        _tagPicker.value = null
    }

    // ---- Delete (P12, R152) ----

    /**
     * Moves the item to the trash at once (R152): no question, since the line that says so has Undo. The drafts are saved
     * first, so that Undo brings back what was typed too; one that cannot be saved keeps the item, and the page with its
     * bar. The page then closes ([ItemPageState.gone]). A failed delete keeps everything.
     */
    suspend fun delete() {
        // Nothing goes before the page has shown what it is (the Delete key right after an arrow, on Windows); and a
        // second press while the first is under way asks for nothing more.
        if (_state.value.let { it.gone || it.item == null } || !deletes.tryLock()) return
        try {
            closeSheet()
            val failures = _state.value.failures
            ending = true
            try {
                commitDrafts()
            } finally {
                ending = false
            }
            if (_state.value.let { it.gone || it.failures != failures }) return
            // The line names the item as it was just saved, though the page may not have read it again yet.
            _state.update { s -> s.copy(item = s.item?.let { it.copy(name = s.nameEdit.seen ?: it.name) }) }
            // Set before the write: the read that follows the delete may see the item gone before the write returns, and
            // must not call this page's own delete one on another device.
            deleting = true
            if (act("delete") { app.inventory.trashItem(itemId) }) markGone(deletedHere = true) else deleting = false
        } finally {
            deletes.unlock()
        }
    }

    /** Held by the delete under way. */
    private val deletes = Mutex()

    /** This page's delete is under way: an item seen gone meanwhile was deleted here. */
    @Volatile
    private var deleting = false

    // ---- The page's life ----

    /** Runs [block] (a save or an undo the page asked for) in the session's scope, so it ends after the page has gone. */
    fun save(block: suspend ItemModel.() -> Unit) = saves.start { block() }

    /** The page has drawn [state]: with the bar of a one-off action, and nothing over it, that one has been seen. */
    internal fun drawn(state: ItemPageState, inSheet: Boolean = false) {
        if (state.failure != ItemFailure.Action || if (inSheet) !state.saidInSheet else state.covered) return
        _state.update { s -> s.unseen.shown(state.failures).let { if (it === s.unseen) s else s.copy(unseen = it) } }
    }

    /**
     * What a closing page does first: waits for the saves under way, then saves the drafts. True when the page may
     * close; false when a draft is still not saved, or a one-off action failed that the page has not shown (no draft
     * keeps it): the page stays, with its bar and its drafts. A blank name is refused, not failed: the stored name
     * stays, and the page may close.
     */
    suspend fun finish(): Boolean {
        ending = true
        try {
            saves.ended()
            if (_state.value.gone) return true
            commitDrafts()
            return _state.value.let { it.gone || !it.edited && !it.unseen.any }
        } finally {
            ending = false
        }
    }

    private suspend fun commitDrafts() {
        commitName()
        commitNotes()
        commitCount()
        for (defId in _state.value.fieldDrafts.keys) commitField(defId)
    }

    /**
     * Saves the drafts while the page stays open (the phone's app going to the background, where Android may end it):
     * as [finish], except that what is still being typed is left as it is: a name or count blank for now (saving it
     * would refuse the name, and write the count as not counted, About lost with it), and a field blank or half-typed
     * ([savable]); the text of what is saved stays as typed. It does not wait for the saves under way, which go in their
     * order anyway: one can be waiting for the person, as the gallery's picker does.
     */
    suspend fun saveDrafts() {
        if (_state.value.gone) return
        if (_state.value.draftName.isNotBlank()) commitName(typing = true)
        commitNotes()
        if (_state.value.draftCount.isNotBlank()) commitCount()
        for (defId in _state.value.let { savable(it.fieldDrafts, it.fields, strings()) }) commitField(defId, typing = true)
    }

    /** Ends the page's reads and timers. Call after [finish]. */
    fun close() {
        askedPhotos.leave(this)
        placeAsks.end()
        job.cancel()
    }

    /** Saves a field's text: a failed save leaves it there, to be saved again. */
    private suspend fun saveDraft(block: suspend () -> Unit) = write(null, block)

    /** A one-off action, which nothing else holds: [what] tells the same one asked for again from any other. */
    private suspend fun act(what: String, block: suspend () -> Unit) = write(what, block)

    /**
     * One write, not cancelled with the page; false when it failed (one transaction: nothing half done), which shows
     * the failure bar and counts the failure; a write that succeeds takes the bar away. The bar of a one-off action not
     * shown yet stays whatever else is written after it: a draft that fails too is still in its field.
     */
    private suspend fun write(what: String?, block: suspend () -> Unit): Boolean {
        val ok = wrote(block)
        _state.update {
            val n = if (ok) it.failures else it.failures + 1
            val unseen = when {
                what == null -> it.unseen
                ok -> it.unseen.done(what)
                else -> it.unseen.failed(what, n)
            }
            val failure = when {
                unseen.any -> ItemFailure.Action
                ok -> null
                else -> ItemFailure.Change
            }
            it.copy(failure = failure, failures = n, unseen = unseen, saved = if (ok) it.saved + 1 else it.saved)
        }
        return ok
    }
}
