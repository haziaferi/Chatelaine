package com.hazia.chatelaine.ui.place

import com.hazia.chatelaine.data.FIELD_ATTACH
import com.hazia.chatelaine.data.FIELD_DEF
import com.hazia.chatelaine.data.FIELD_OPTION
import com.hazia.chatelaine.data.FIELD_VALUE
import com.hazia.chatelaine.data.FieldDef
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.FieldOption
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.ITEM_TAG
import com.hazia.chatelaine.data.Item
import com.hazia.chatelaine.data.PHOTO
import com.hazia.chatelaine.data.PHOTO_REGION
import com.hazia.chatelaine.data.PLACE_TABLE
import com.hazia.chatelaine.data.PLACE_TAG
import com.hazia.chatelaine.data.PhotoRef
import com.hazia.chatelaine.data.Place
import com.hazia.chatelaine.data.PlaceCount
import com.hazia.chatelaine.data.PlaceCycle
import com.hazia.chatelaine.data.PlaceDeleteChanged
import com.hazia.chatelaine.data.PlaceDeleteShape
import com.hazia.chatelaine.data.TAG
import com.hazia.chatelaine.data.Tag
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.compareNames
import com.hazia.chatelaine.ui.components.Unsaved
import com.hazia.chatelaine.ui.components.wordTyped
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.i18n.Strings
import com.hazia.chatelaine.ui.item.FieldEdit
import com.hazia.chatelaine.ui.item.ItemUndo
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.photo.AskedPhotos
import com.hazia.chatelaine.ui.photo.PhotoAdded
import com.hazia.chatelaine.ui.photo.PhotoAsk
import com.hazia.chatelaine.ui.photo.PhotoDelete
import com.hazia.chatelaine.ui.photo.PhotoIntake
import com.hazia.chatelaine.ui.photo.PlacePhotoAsks
import com.hazia.chatelaine.ui.search.tagPath
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
import com.hazia.chatelaine.ui.selection.tagNamed
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import com.hazia.chatelaine.data.foldForSearch
import com.hazia.chatelaine.data.searchWords
import kotlinx.coroutines.delay
import com.hazia.chatelaine.ui.fields.AddableFields
import com.hazia.chatelaine.ui.fields.LinkPicker
import com.hazia.chatelaine.ui.fields.LinkTarget
import com.hazia.chatelaine.ui.fields.Linking
import com.hazia.chatelaine.ui.fields.addableFields
import com.hazia.chatelaine.ui.fields.linkTargets
import com.hazia.chatelaine.ui.fields.linkUndo
import com.hazia.chatelaine.ui.fields.linkWrite
import com.hazia.chatelaine.ui.fields.parse
import com.hazia.chatelaine.ui.fields.shown
import com.hazia.chatelaine.ui.fields.yearMayGoOn
import com.hazia.chatelaine.data.LinkChange
import com.hazia.chatelaine.data.PresetDef
import com.hazia.chatelaine.ui.Saves
import com.hazia.chatelaine.ui.Unseen
import com.hazia.chatelaine.ui.readHere
import com.hazia.chatelaine.ui.photo.PhotoNotes
import com.hazia.chatelaine.ui.wrote

/** A place inside this one, with what it holds through its tree (places.md decision 3). */
data class InsideRow(val place: Place, val count: PlaceCount)

/** An item inside this place: [tags] are its tags' paths, joined as Search's results show them. */
data class InsideItem(val item: Item, val tags: String)

/**
 * A field on a place or an item (R43–R46): [value] as stored, and [options] a choice list's picks. A text, number, date
 * or web link field is typed into; a checkbox is ticked, a choice picked. [links] are what a link field points to.
 * [alone]: it is there only because it was added to this one place or item, which its ✕ takes it off (R46).
 */
data class FieldRow(
    val def: FieldDef,
    val value: FieldInput? = null,
    val options: List<FieldOption> = emptyList(),
    val links: List<LinkTarget> = emptyList(),
    val alone: Boolean = false,
) {
    /** The value as the row reads it in [s]'s language; a link field's, the names of what it points to. */
    fun shown(s: Strings): String =
        if (def.type == FieldType.LINK) links.joinToString(", ") { it.name } else shown(def, value, options, s)

    val typed: Boolean
        get() = def.type == FieldType.TEXT || def.type == FieldType.NUMBER || def.type == FieldType.DATE ||
            def.type == FieldType.WEB_LINK
}

/** How a row of the move picker reads (place.md decision 7). */
enum class MoveKind {
    /** A place it can move into. */
    Target,

    /** Where it is now ("now"): moving there changes nothing. */
    Now,

    /** The place itself ("This place"), greyed. */
    Self,

    /** A place it holds ("It’s inside this place"), greyed: a move there would put it inside itself (R32). */
    Inside,
}

/**
 * A row of the move picker: [depth] is its indent in the tree. A search's matches are flat (0), each read by its path
 * ([label]): two places of one name cannot be told apart without it.
 */
data class MoveRow(val place: Place, val depth: Int, val kind: MoveKind, val label: String = place.name)

/**
 * What deleting the place would do (decision 8, R152): its own [items] and [places] (what they hold goes with them).
 * [parent] is the place they move up to ([parentId] its id); null for a site ([site]) or a top-level place, whose items
 * become unplaced and whose places stay, with nothing above them (a site's) or at the top level (a top-level place's).
 * [empty] when the place holds nothing, nor what is typed on its page: the question then asks for no word (decision 9).
 */
data class PlaceDeletePreview(
    val name: String,
    val items: Int,
    val places: Int,
    val parent: String?,
    val parentId: String? = null,
    val site: Boolean = false,
    val empty: Boolean = false,
)

/** The sheet (phone) or panel (Windows) open over the page. */
sealed interface PlaceSheet {
    data object Move : PlaceSheet
    data object AddTag : PlaceSheet
    data object AddField : PlaceSheet

    /** What the link field [defId] points to, picked (fields.md decision 10). */
    data class Link(val defId: String) : PlaceSheet

    /** "Place here": a name for a new place inside this one. */
    data object NewPlace : PlaceSheet

    /** "Item here": a name for a new item in this place. */
    data object NewItem : PlaceSheet
}

/** Place here's or Item here's sheet, where a name is typed and added, one after another. */
val PlaceSheet?.addsHere: Boolean get() = this == PlaceSheet.NewPlace || this == PlaceSheet.NewItem

/** What Add in the open sheet just made: a [place], or else an item, by its [id] and the [name] typed. */
data class HereAdded(val id: String, val name: String, val place: Boolean)

/** A change of the open sheet's own that was not saved: the [name] typed for something new, or null for a tag or an Undo. */
data class SheetFailure(val name: String?)

/** The question before a photo with marks is replaced (camera.md "For the build"): its [marks]. */
data class PhotoReplace(val marks: Int)

/**
 * What the Place page shows (docs/design/place.md). [place] as stored (the last one read, kept once [gone]); [path]
 * the places above it, top first; [children] and [items] what it holds directly; [tags] with [tagLabels] their paths;
 * [fields] its fields and [addable] what Add field offers. [draftName], [draftNotes], [fieldDrafts] and [fieldSaves], as
 * the Item page's. [photo] its newest photo, if any; [askPhoto] while the question about it shows (decision 10, R31),
 * [askPlaces] the one about the photos of other places: those this one was moved out of or into, or that a mark took an
 * item from.
 * [undo] what the undo bar offers to take back, as the Item page's: a tag, a field or a link taken off.
 * [sheet] the sheet open, with the move picker's [moveText], [moveTop] and [moveRows], and the row picked
 * ([movePicked]: [movePick], null for the top level), [moveMade] the name of the place just made in it; [draft] the name typed for Place here or Item here. [deleting] while the delete
 * question shows, [typed] what its field holds and [word] the word it asks for. [gone] once the place is deleted,
 * [deletedHere] when by this page. [failed] while the last write failed, [failures] counting them;
 * [unseen] those among them that no draft keeps and the page has not shown yet.
 *
 * The photo view (camera.md decision 4): [viewingPhoto] while the photo shows full size, [deletingPhoto] while its
 * delete question shows. [photoNotes] the photos that could not be added.
 *
 * Marks (camera.md decision 6): [marks] the photo's, drawn over it; [replacing] while the question before replacing a
 * photo with marks shows.
 *
 * [cursorIn] the field just added, as the Item page's.
 *
 * Place here, Item here and Add tag stay open for the next one (decision 6; item.md decision 5): [added] what Add just
 * made, which the sheet offers to take back, and [failedHere] the sheet's own change that was not saved.
 */
data class PlacePageState(
    val loading: Boolean = true,
    val place: Place? = null,
    val path: List<Place> = emptyList(),
    val children: List<InsideRow> = emptyList(),
    val items: List<InsideItem> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val tagLabels: List<String> = emptyList(),
    val allTags: List<Tag> = emptyList(),
    val fields: List<FieldRow> = emptyList(),
    val fieldDrafts: Map<String, String> = emptyMap(),
    val fieldSaves: Map<String, FieldSave> = emptyMap(),
    val addable: AddableFields = AddableFields(),
    val draftName: String = "",
    val draftNotes: String = "",
    val nameEdit: FieldEdit<String> = FieldEdit(),
    val notesEdit: FieldEdit<String> = FieldEdit(),
    /** The saves made from this page: a read notices one made while it read. */
    internal val saved: Int = 0,
    val nameRefused: Boolean = false,
    val photo: PhotoRef? = null,
    val askPhoto: Boolean = false,
    val askPlaces: PhotoAsk? = null,
    val undo: ItemUndo? = null,
    val sheet: PlaceSheet? = null,
    val moveText: String = "",
    val moveTop: MoveKind = MoveKind.Target,
    val moveRows: List<MoveRow> = emptyList(),
    val movePicked: Boolean = false,
    val draft: String = "",
    val movePick: String? = null,
    val moveMade: String? = null,
    val deleting: PlaceDeletePreview? = null,
    val typed: String = "",
    val word: String = "",
    val gone: Boolean = false,
    val deletedHere: Boolean = false,
    val failed: Boolean = false,
    val failures: Int = 0,
    val unseen: Unseen = Unseen(),
    val viewingPhoto: Boolean = false,
    val deletingPhoto: PhotoDelete? = null,
    val photoNotes: PhotoNotes = PhotoNotes(),
    val marks: List<Mark> = emptyList(),
    val replacing: PhotoReplace? = null,
    val cursorIn: String? = null,
    val added: HereAdded? = null,
    val failedHere: SheetFailure? = null,
) {
    /** The open sheet itself says that its change was not saved; the page's foot, under it, does not. */
    val saidInSheet: Boolean get() = failed && sheet != null && failedHere != null

    /** The place the move picker offers to make, by the name typed (decision 7). */
    val moveNew: String? get() = placeToMake(moveText, moveMade)

    /** The open sheet has a line of its own to show: that failure, or what was just added. */
    val sheetSays: Boolean get() = saidInSheet || added != null

    /** The delete question's confirm acts: its word is typed, or the place is empty. */
    val deleteReady: Boolean get() = deleting != null && (deleting.empty || wordTyped(typed, word))

    /** Notes or a field's value typed and not saved yet: something the place holds, too. */
    internal val holdsDraft: Boolean
        get() = notesEdit.dirty && draftNotes.isNotBlank() || fieldDrafts.values.any { it.isNotBlank() }

    /** Whether any field holds a draft not saved yet. */
    val edited: Boolean get() = nameEdit.dirty || notesEdit.dirty || fieldDrafts.keys.any { it !in fieldSaves }

    /** Something shows over the page: a panel or sheet, a question, or the photo full size. */
    val covered: Boolean get() = sheet != null || deleting != null || viewingPhoto || replacing != null

    /** With the move picker's [rows] as they are now: a row picked that is not among them is picked no more. */
    internal fun withMoveRows(rows: List<MoveRow>): PlacePageState {
        val kept = movePicked && (movePick == null || rows.any { it.place.id == movePick })
        return copy(moveRows = rows, movePicked = kept, movePick = if (kept) movePick else null)
    }
}

/**
 * One place's page (R09, R29, R31, R43–R46, R152). The place is read again after every change to places, items, tags,
 * fields or photos, here or on another device; a read that fails leaves the last state. A field being edited keeps its
 * draft over a synced value, which goes to history when the draft is saved (as the Item page's fields).
 *
 * [onGone] is called once, when the place is deleted, here ([PlacePageState.deletedHere]) or on another device. [close]
 * ends the page's reads. [intake] adds photos (none: an add fails). [askedPhotos] is the visit it opens in (R31).
 */
class PlaceModel(
    private val app: AppData,
    val placeId: String,
    private val scope: CoroutineScope,
    private val strings: () -> Strings = { EnStrings },
    private val intake: PhotoIntake? = null,
    private val undoMillis: () -> Long = { UNDO_MILLIS },
    private val askedPhotos: AskedPhotos = AskedPhotos(),
    private val onGone: (PlacePageState) -> Unit = {},
) {
    private val job = SupervisorJob(scope.coroutineContext[Job])
    private val own = CoroutineScope(scope.coroutineContext + job)
    private val _state = MutableStateFlow(PlacePageState())
    val state: StateFlow<PlacePageState> = _state.asStateFlow()

    /** One save of a field at a time, so Enter and leaving the field never save twice. */
    private val saving = Mutex()

    /** The saves asked for by [save]. */
    private val saves = Saves(scope)

    private val linking = Linking(app, placeId, own)

    /** The picker of the link field being filled in, while its sheet is open. */
    val linkPicker: StateFlow<LinkPicker?> get() = linking.picker

    /** Every place, as the page last read them: what the move picker lists and what is typed in it filters. */
    @Volatile
    private var places: Map<String, Place> = emptyMap()

    /** This page's delete is under way: a place seen gone meanwhile was deleted here. */
    @Volatile
    private var deleting = false

    /** The page has gone to the question now open: once, so it keeps its place when it shows again (`PhotoQuestion`). */
    @Volatile
    internal var wentToQuestion = false

    private val placeAsks = PlacePhotoAsks(app, own, askedPhotos) { ask ->
        if (_state.value.askPlaces == null) wentToQuestion = false
        _state.update { it.copy(askPlaces = ask) }
    }

    init {
        askedPhotos.join(this) { _state.value.let { s -> setOfNotNull(s.photo?.id?.takeIf { s.askPhoto }) } }
        own.launch { _state.collect { if (it.askPlaces != null && !it.askPhoto) placeAsks.wasSeen() } }
        own.launch {
            app.changes(PLACE_TABLE, ITEM, TAG, ITEM_TAG, PLACE_TAG, FIELD_DEF, FIELD_OPTION, FIELD_ATTACH, FIELD_VALUE, PHOTO, PHOTO_REGION)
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
        val place = inventory.getPlace(placeId)
        if (place == null) {
            markGone(deleting)
            return true
        }
        val all = inventory.places().associateBy { it.id }
        places = all
        val path = above(place, all)
        val contents = inventory.contents(placeId)
        val counts = inventory.placeCounts(contents.places.map { it.id })
        val children = contents.places.sortedWith { a, b -> compareNames(a.name, b.name) }
            .map { InsideRow(it, counts[it.id] ?: PlaceCount(0, 0)) }
        val tree = inventory.tags().associateBy { it.id }
        val itemTags = inventory.tagsOfItems(contents.items.map { it.id })
        val items = contents.items.sortedWith { a, b -> compareNames(a.name, b.name) }.map { item ->
            InsideItem(item, itemTags[item.id].orEmpty().map { tagPath(it, tree) }.sortedWith(::compareNames).joinToString(", "))
        }
        val tags = inventory.tagsOfPlace(placeId)
            .map { it to tagPath(it, tree) }
            .sortedWith { a, b -> compareNames(a.second, b.second) }
        val fields = app.fields.fieldsForPlace(placeId)
        val alone = app.fields.addedAlone(placeId)
        val rows = fields.map { fieldRow(app, placeId, it, alone) }
        val addable = addableFields(app, fields.mapTo(HashSet()) { it.id })
        askedPhotos.begin(app)
        val photo = app.photos.of(placeId).lastOrNull()
        val regions = photo?.let { inventory.regions(it.id) }.orEmpty()
        val names = contents.items.associateTo(HashMap()) { it.id to it.name }
        // The items right here are read already; a mark's item may be deeper in, on a shelf of this place.
        inventory.items(regions.map { it.itemId }.filter { it !in names }).forEach { names[it.id] = it.name }
        val marks = regions.mapNotNull { r -> names[r.itemId]?.let { Mark(r.id, r.itemId, it, FrameBox(r.x, r.y, r.w, r.h)) } }
        _state.update { s ->
            if (s.gone || s.saved != from) return@update s
            val saves = standing(s.fieldSaves, rows)
            s.copy(
                loading = false,
                place = place,
                path = path,
                children = children,
                items = items,
                tags = tags.map { it.first },
                tagLabels = tags.map { it.second },
                allTags = tree.values.toList(),
                fields = rows,
                fieldDrafts = s.fieldDrafts.filterKeys { it !in s.fieldSaves || it in saves },
                fieldSaves = saves,
                addable = addable,
                draftName = if (s.nameEdit.keeps(place.name)) s.draftName else place.name,
                nameEdit = s.nameEdit.read(place.name),
                draftNotes = if (s.notesEdit.dirty) s.draftNotes else place.notes,
                notesEdit = if (s.notesEdit.dirty) s.notesEdit else FieldEdit(seen = place.notes),
                photo = photo,
                marks = marks,
                // Asked about the photo there was: a newer one has its answer.
                askPhoto = s.askPhoto && photo != null && photo.id == s.photo?.id && !place.photoOutdated,
                viewingPhoto = s.viewingPhoto && photo != null,
                deletingPhoto = s.deletingPhoto?.takeIf { it.photoId == photo?.id },
                moveTop = if (place.parentId == null) MoveKind.Now else MoveKind.Target,
            ).let {
                when {
                    it.sheet != PlaceSheet.Move -> it
                    // Made a site on another device meanwhile: it does not move.
                    place.isSite -> it.copy(sheet = null, moveText = "", movePicked = false, movePick = null, failedHere = null)
                    else -> it.withMoveRows(moveRows(place, all, it.moveText))
                }
            }
        }
        return _state.value.saved == from
    }

    /** The places above [place], top first; the walk stops at a place it has met, so a cycle cannot loop it. */
    private fun above(place: Place, all: Map<String, Place>): List<Place> {
        val out = ArrayDeque<Place>()
        val seen = hashSetOf(place.id)
        var at = place.parentId?.let { all[it] }
        while (at != null && seen.add(at.id)) {
            out.addFirst(at)
            at = at.parentId?.let { all[it] }
        }
        return out.toList()
    }

    /** The place is gone: the page's state says so once, and [onGone] hears of it once. */
    private fun markGone(deletedHere: Boolean) {
        while (true) {
            val s = _state.value
            if (s.gone) return
            val next = s.copy(
                gone = true, deletedHere = deletedHere, loading = false, sheet = null, deleting = null, askPhoto = false, askPlaces = null, undo = null,
                nameEdit = FieldEdit(), notesEdit = FieldEdit(), failed = false, viewingPhoto = false, deletingPhoto = null,
                replacing = null,
            )
            if (_state.compareAndSet(s, next)) {
                onGone(next)
                return
            }
        }
    }

    // ---- Name and notes (decision 1) ----

    fun editName(text: String) =
        _state.update { it.copy(draftName = text, nameRefused = false, nameEdit = it.nameEdit.copy(dirty = true)) }

    /**
     * Saves the name (Enter, leaving the field or the page); a blank name is refused and the stored one comes back. While
     * the person is still [typing], what is typed stays as typed.
     */
    suspend fun commitName(typing: Boolean = false): Boolean = saving.withLock {
        val s = _state.value
        if (!s.nameEdit.dirty) {
            // Saved as it was typed: a space at its end goes now.
            if (!typing) _state.update { if (it.nameEdit.dirty) it else it.copy(draftName = it.nameEdit.seen ?: it.draftName) }
            return true
        }
        val stored = s.place ?: return false
        val draft = s.draftName
        val trimmed = draft.trim()
        if (trimmed.isEmpty()) {
            // The name last saved here, or else the stored one: a read may not have caught up with a rename yet.
            val back = s.nameEdit.seen ?: stored.name
            _state.update {
                if (it.draftName != draft) it
                else it.copy(draftName = back, nameRefused = true, nameEdit = FieldEdit(seen = back))
            }
            return false
        }
        val seen = s.nameEdit.seen
        val same = trimmed == stored.name && seen == stored.name
        if (!same && !write(null) { app.inventory.renamePlace(placeId, trimmed, seen) }) return false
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

    /** Saves the notes (leaving the field or the page); a failed save keeps the draft. */
    suspend fun commitNotes(): Boolean = saving.withLock {
        val s = _state.value
        if (!s.notesEdit.dirty) return true
        val stored = s.place ?: return false
        val draft = s.draftNotes
        val seen = s.notesEdit.seen
        val same = draft == stored.notes && seen == stored.notes
        if (!same && !write(null) { app.inventory.setPlaceNotes(placeId, draft, seen) }) return false
        _state.update {
            if (it.draftNotes == draft) it.copy(notesEdit = FieldEdit(seen = draft))
            else it.copy(notesEdit = it.notesEdit.copy(seen = draft))
        }
        true
    }

    /** Puts back the stored name (Esc while editing it). */
    fun revertName() = _state.update {
        val place = it.place ?: return@update it
        it.copy(draftName = place.name, nameRefused = false, nameEdit = FieldEdit(seen = place.name))
    }

    /** Puts back the stored notes (Esc while editing them). */
    fun revertNotes() = _state.update {
        val place = it.place ?: return@update it
        it.copy(draftNotes = place.notes, notesEdit = FieldEdit(seen = place.notes))
    }

    // ---- Inside it (decision 6) ----

    /** "Place here": a new place inside this one; its id, or null when the name is blank or the write failed. */
    suspend fun addPlaceHere(name: String): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        var id: String? = null
        if (!write("new place ${trimmed.lowercase()}") { id = app.inventory.addPlace(trimmed, placeId) }) return null
        return id?.also(::addedHere)
    }

    /** "Item here": a new item placed here; its id, or null when the name is blank or the write failed. */
    suspend fun addItemHere(name: String): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        var id: String? = null
        if (!write("new item ${trimmed.lowercase()}") { id = app.inventory.addItem(trimmed, placeId) }) return null
        return id?.also(::addedHere)
    }

    // ---- Tags (R43) ----

    suspend fun addTag(tagId: String) {
        endUndo()
        sheetWrote(write("tag $tagId") { app.inventory.tagPlace(placeId, tagId) })
    }

    /** A top-level tag named [name] (or the one of that name already there) put on the place. */
    suspend fun addNewTag(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        endUndo()
        val done = write("new tag ${trimmed.lowercase()}") {
            val inventory = app.inventory
            val id = tagNamed(inventory.tags(), trimmed)?.id ?: inventory.addTag(trimmed)
            inventory.tagPlace(placeId, id)
        }
        sheetWrote(done)
    }

    /** Takes [tagId] off the place; the undo bar offers to put it back, as the Item page's. */
    suspend fun removeTag(tagId: String) {
        val s = _state.value
        val label = s.tagLabels.getOrNull(s.tags.indexOfFirst { it.id == tagId }) ?: return
        if (write("tag $tagId") { app.inventory.untagPlace(placeId, tagId) }) {
            offerUndo(ItemUndo.TagRemoved(tagId, label))
        }
    }

    /**
     * The undo bar's Undo: the tag back on (one deleted meanwhile has nothing to go back on), the field with its value, or
     * the link. A failed one offers Undo again.
     */
    suspend fun undo() {
        val u = _state.value.undo ?: return
        endUndo()
        val done = when (u) {
            is ItemUndo.TagRemoved -> write("tag ${u.tagId}") {
                if (app.inventory.getTag(u.tagId) != null) app.inventory.tagPlace(placeId, u.tagId)
            }
            is ItemUndo.FieldRemoved -> write("add field ${u.def.id}") {
                if (app.fields.getDef(u.def.id) != null) app.fields.attachToPlace(u.def.id, placeId)
            }
            is ItemUndo.LinkRemoved -> write("undo link ${u.change.defId}") { app.fields.undoLinks(u.change) }
            is ItemUndo.Split -> true // an item's
        }
        if (!done) offerUndo(u)
    }

    private fun offerUndo(u: ItemUndo) {
        val offer = ++undoOffers
        _state.update { it.copy(undo = u) }
        own.launch {
            delay(undoMillis())
            // Only this offer's chance ends; a later one keeps its own time.
            if (undoOffers == offer) endUndo()
        }
    }

    /** Counts the undo offers, so a timer ends only the offer it was started for. */
    private var undoOffers = 0

    private fun endUndo() = _state.update { it.copy(undo = null) }

    // ---- Fields (R44–R46) ----

    fun editField(defId: String, text: String) =
        _state.update { it.copy(fieldDrafts = it.fieldDrafts + (defId to text), fieldSaves = it.fieldSaves - defId) }

    /**
     * Esc in a typed field: its draft goes (a field saves as it loses the focus, so the drafts are the focused one's).
     * False when there was nothing to put back, or only what is saved already.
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
        if (!write(null) { app.fields.set(placeId, defId, input) }) return false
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
    suspend fun setCheck(defId: String, on: Boolean): Boolean =
        write("field $defId") { app.fields.set(placeId, defId, FieldInput.Check(on)) }

    /**
     * A choice field's [optionId] picked, or unpicked; a field that takes one pick holds only the last one picked. The
     * picks are read from the store, not the page: two quick taps would otherwise both start from the same picks.
     */
    suspend fun toggleChoice(defId: String, optionId: String): Boolean = saving.withLock {
        val row = _state.value.fields.firstOrNull { it.def.id == defId } ?: return false
        // One pick takes the place of the last; of several, each is a change of its own.
        write(if (row.def.multi) "field $defId $optionId" else "field $defId") {
            val now = (app.fields.get(placeId, defId) as? FieldInput.Choice)?.optionIds.orEmpty()
            val next = when {
                optionId in now -> now - optionId
                row.def.multi -> now + optionId
                else -> listOf(optionId)
            }
            app.fields.set(placeId, defId, FieldInput.Choice(next))
        }
    }

    /** Link it: links the field whose picker is open to the row picked, and closes the picker. */
    suspend fun confirmLink(): Boolean {
        val picker = linkPicker.value ?: return false
        val pick = picker.state.value.pick ?: return false
        closeSheet()
        return changeLink(picker.defId, pick) { app.fields.addLink(placeId, picker.defId, pick) }
    }

    /** ✕ on a link: it goes, and the undo bar offers to put it back. */
    suspend fun removeLink(defId: String, targetId: String): Boolean =
        changeLink(defId, targetId) { app.fields.removeLink(placeId, defId, targetId) }

    private suspend fun changeLink(defId: String, targetId: String, change: suspend () -> LinkChange): Boolean = saving.withLock {
        val row = _state.value.fields.firstOrNull { it.def.id == defId } ?: return false
        var made: LinkChange? = null
        if (!write(linkWrite(row, targetId)) { made = change() }) return false
        // A second tap on a ✕ finds the link gone already: the offer to put it back stays.
        if (made?.let { it.removed.isEmpty() && it.added == null } == true) return true
        val undo = made?.let { linkUndo(it, row) }
        if (undo != null) offerUndo(undo) else endUndo()
        // No question about the photo: a link is not something it shows (R31).
        true
    }

    /** "Add field": [defId] goes on this place, still empty: nothing a photo shows changed, so none is asked about. */
    suspend fun addField(defId: String) {
        closeSheet()
        endUndo()
        addingField(defId) { defId.takeIf { write("add field $defId") { app.fields.attachToPlace(defId, placeId) } } }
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

    /** "Add field" on a ready-made field (R45): it is made, as the person's own, and goes on this place. */
    suspend fun addReady(preset: PresetDef) {
        closeSheet()
        endUndo()
        val name = "${preset.module} ${preset.key}"
        addingField(name) {
            var made: String? = null
            val ok = write("add field $name") { made = app.fields.definePreset(preset).also { app.fields.attachToPlace(it, placeId) } }
            made.takeIf { ok }
        }
    }

    /** ✕ on a field added to this place alone, as on an item's page. */
    suspend fun removeField(defId: String): Boolean {
        val row = _state.value.fields.firstOrNull { it.def.id == defId && it.alone } ?: return false
        commitField(defId)
        if (defId in _state.value.fieldDrafts) return false
        if (!write("add field $defId") { app.fields.detachFromPlace(defId, placeId) }) return false
        offerUndo(ItemUndo.FieldRemoved(row.def))
        return true
    }

    // ---- Where it is (decision 3, R32) ----

    /** The box "A separate site": a top-level place becomes a site, or a site a top-level place; what is inside stays. */
    suspend fun setSite(on: Boolean): Boolean = write("site") { app.inventory.setPlaceSite(placeId, on) }

    // ---- Moving (decision 7, R29) ----

    fun openMove() {
        val place = _state.value.place ?: return
        if (place.isSite) return
        _state.update { it.copy(sheet = PlaceSheet.Move, moveText = "", movePicked = false, movePick = null, moveMade = null, failedHere = null) }
        own.launch { showMove() }
    }

    fun setMoveText(text: String) {
        _state.update { it.copy(moveText = text) }
        own.launch { showMove() }
    }

    private fun showMove() {
        val place = _state.value.place ?: return
        _state.update { if (it.sheet == PlaceSheet.Move) it.withMoveRows(moveRows(place, places, it.moveText)) else it }
    }

    /** As [showMove], the places read again first: a move just refused means the ones it showed were out of date. */
    private suspend fun refreshMove() {
        places = try {
            app.inventory.places().associateBy { it.id }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return
        }
        showMove()
    }

    /**
     * The picker's rows: with no text the tree, sites first, children under their parent, by name; with text the
     * places whose name holds it, flat. The place itself and what it holds stay in, greyed with the reason.
     */
    private fun moveRows(place: Place, all: Map<String, Place>, text: String): List<MoveRow> {
        val under = HashMap<String?, MutableList<Place>>()
        all.values.forEach { under.getOrPut(it.parentId?.takeIf { p -> p in all }) { mutableListOf() } += it }
        val inside = HashSet<String>()
        val stack = ArrayDeque(under[place.id].orEmpty())
        while (stack.isNotEmpty()) {
            val p = stack.removeLast()
            if (inside.add(p.id)) stack.addAll(under[p.id].orEmpty())
        }
        return placeTree(all, text) { p ->
            when {
                p.id == place.id -> MoveKind.Self
                p.id in inside -> MoveKind.Inside
                p.id == place.parentId -> MoveKind.Now
                else -> MoveKind.Target
            }
        }
    }

    /** A row of the picker picked ([parentId] null: the top level); Move here then moves there. */
    fun pickMove(parentId: String?) = _state.update { it.copy(movePicked = true, movePick = parentId) }

    private val making = Mutex()

    /**
     * "New place “…”" (`move-new`): makes a top-level place of the name typed and picks it. One at a time: a second quick
     * tap makes no other.
     */
    suspend fun newMovePlace(): Boolean {
        if (!making.tryLock()) return false
        try {
            val name = _state.value.moveNew ?: return false
            var id: String? = null
            sheetWrote(write("new place") { id = app.inventory.addPlace(name) })
            val made = id ?: return false
            refreshMove()
            _state.update {
                if (it.sheet == PlaceSheet.Move) it.copy(moveMade = name, movePicked = true, movePick = made).withMoveRows(it.moveRows) else it
            }
            return true
        } finally {
            making.unlock()
        }
    }

    /** Move here (`move-confirm`): to the row picked; nothing while none is. */
    suspend fun confirmMove(): Boolean {
        val s = _state.value
        if (!s.movePicked) return false
        return moveTo(s.movePick)
    }

    /**
     * Move here: the place goes into [parentId] (null: the top level). A move into itself or a place it holds is
     * refused (R32): false, nothing changes, and the picker shows its rows as they are now with nothing picked (a sync
     * can make a row it showed a place this one holds). Moving where it is closes the picker and writes nothing. The
     * place is read again first, so a move synced in meanwhile is what "where it is" means.
     */
    suspend fun moveTo(parentId: String?): Boolean {
        val place = try {
            withContext(NonCancellable) { app.inventory.getPlace(placeId) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _state.value.place
        } ?: return false
        if (place.isSite) return false
        if (parentId == place.parentId) {
            closeSheet()
            return true
        }
        var cycle = false
        val ok = try {
            withContext(NonCancellable) { app.inventory.movePlace(placeId, parentId) }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: PlaceCycle) {
            cycle = true
            false
        } catch (_: Exception) {
            false
        }
        if (cycle) {
            _state.update { it.copy(place = place, movePicked = false, movePick = null) }
            refreshMove()
            return false
        }
        written(ok, "place")
        if (ok) {
            closeSheet()
            placeAsks.moved(listOfNotNull(place.parentId, parentId))
        }
        return ok
    }

    // ---- Sheets ----

    fun openSheet(sheet: PlaceSheet) {
        if (sheet == PlaceSheet.Move) return openMove()
        _state.update { if (it.gone) it else it.copy(sheet = sheet, draft = "", cursorIn = null, added = null, failedHere = null) }
        linking.show((_state.value.sheet as? PlaceSheet.Link)?.defId)
    }

    fun closeSheet() {
        _state.update {
            it.copy(sheet = null, moveText = "", movePicked = false, movePick = null, draft = "", added = null, failedHere = null)
        }
        linking.show(null)
        if (toAskAbout.isNotEmpty()) askPhoto()
        toAskAbout.clear()
    }

    fun editDraft(text: String) = _state.update { it.copy(draft = text) }

    /** The name typed in Place here's or Item here's sheet, which leaving it asks about; one Add took is not in it any more. */
    val unsaved: Unsaved? get() = _state.value.takeIf { it.sheet.addsHere }?.let { Unsaved.name(it.draft) }

    /** Add in Place here's or Item here's sheet, in the session's scope: takes the name at once ([takeDraft]) and saves it. */
    fun submit() {
        val (sheet, name) = takeDraft() ?: return
        save { add(sheet, name) }
    }

    /** [submit], waited for: the new place's or item's id, or null when there was no name or its save failed. */
    suspend fun submitDraft(): String? = takeDraft()?.let { (sheet, name) -> add(sheet, name) }

    /**
     * The sheet and the name typed in it, the field emptied: a second quick press finds nothing to add, and the next name
     * can be typed while this one is saved (as Quick add).
     */
    private fun takeDraft(): Pair<PlaceSheet, String>? {
        val before = _state.getAndUpdate { if (it.sheet.addsHere && it.draft.isNotBlank()) it.copy(draft = "") else it }
        val sheet = before.sheet?.takeIf { it.addsHere && before.draft.isNotBlank() } ?: return null
        return sheet to before.draft
    }

    /** One add at a time, in the order they were asked for. */
    private val adding = Mutex()

    /** Adds [name]. The sheet stays open and offers to take it back; a name not saved goes back into the field, if nothing was typed there since. */
    private suspend fun add(sheet: PlaceSheet, name: String): String? = adding.withLock {
        val place = sheet == PlaceSheet.NewPlace
        val id = if (place) addPlaceHere(name) else addItemHere(name)
        sheetWrote(id != null, name.trim())
        if (id != null) offerAdded(HereAdded(id, name.trim(), place))
        else _state.update { if (it.sheet == sheet && it.draft.isEmpty()) it.copy(draft = name) else it }
        id
    }

    /** What a write of the open sheet's leaves in it: its failure, with the [name] not saved, or none any more. */
    private fun sheetWrote(ok: Boolean, name: String? = null) = _state.update {
        when {
            it.sheet == null -> it
            !ok -> it.copy(failedHere = SheetFailure(name), added = null)
            it.failed -> it
            else -> it.copy(failedHere = null)
        }
    }

    /** Offers to take back [last], for as long as every undo or until the next add; the sheet closed since, nothing is offered. */
    private fun offerAdded(last: HereAdded) {
        val offer = ++addedOffers
        _state.update { if (it.sheet.addsHere) it.copy(added = last) else it }
        own.launch {
            delay(undoMillis())
            if (addedOffers == offer) _state.update { it.copy(added = null) }
        }
    }

    private var addedOffers = 0

    /** Ctrl+Z in the empty field: takes back the name entered last, once it is saved, and not the one before it. */
    suspend fun undoLast() = adding.withLock { undoAdded() }

    /** Undo in the sheet: what Add just made is deleted, as Quick add's; the photo is not asked about for it. */
    suspend fun undoAdded() {
        val last = _state.getAndUpdate { it.copy(added = null) }.added ?: return
        toAskAbout -= last.id
        val done = write("undo add ${last.id}") {
            val inventory = app.inventory
            if (last.place) {
                if (inventory.getPlace(last.id) != null) inventory.deletePlace(last.id)
            } else if (inventory.getItem(last.id) != null) {
                inventory.deleteItem(last.id)
            }
        }
        sheetWrote(done)
        if (done) return
        addedHere(last.id)
        offerAdded(last)
    }

    // ---- The photo question (decision 10, R31) ----

    /** What the open sheet has added and not taken back: the photo is asked about once the sheet is closed. */
    private val toAskAbout = mutableSetOf<String>()

    /** [id] was added here: the photo question comes now, or as the sheet closes. */
    private fun addedHere(id: String) {
        if (_state.value.sheet.addsHere) toAskAbout += id else askPhoto()
    }

    /**
     * After an item or a place was added here: a place with a photo asks whether the photo still shows it, once in a
     * visit. Not when the photo was added in this visit, nor while it is marked outdated: the page's line says so already,
     * with its own "Still right".
     */
    private fun askPhoto() {
        val s = _state.value
        val photo = s.photo ?: return
        if (!askedPhotos.mayAsk(photo.id) || s.place?.photoOutdated == true) return
        askedPhotos.ask(setOf(photo.id))
        wentToQuestion = false
        _state.update { it.copy(askPhoto = true) }
    }

    /** Still right, or It's outdated ([outdated]): the question goes, the answer is stored. */
    suspend fun answerPhoto(outdated: Boolean) {
        closePhotoQuestion()
        if (outdated) write("outdated") { app.inventory.setPhotoOutdated(placeId, true) }
    }

    /** ✕ on the photo question: it goes, and the photo stays as it was. */
    fun closePhotoQuestion() = _state.update { it.copy(askPhoto = false) }

    /** Marking took items out of [placeIds] into this place (camera.md decision 9): asks about those places' photos. */
    suspend fun takenFrom(placeIds: Set<String>) = placeAsks.moved(placeIds)

    /** The answer about other places' photos: "Retake them" marks each outdated; either way the question goes. */
    suspend fun answerPlacePhotos(outdated: Boolean) {
        val places = placeAsks.close()
        if (outdated) write("outdated places") { placeAsks.retake(places) }
    }

    /** ✕ on that question. */
    suspend fun closePlacePhotos() {
        placeAsks.close()
    }

    // ---- The photo: adding, the outdated line, the photo view (decision 12; camera.md decisions 4 and 5) ----

    /**
     * Add photo or Replace… from the platform's picker (on Windows a file, R21): a place keeps one photo, so the new
     * one replaces the one there. A file that is not a picture, or an add that failed, shows its notice.
     */
    suspend fun addPhotoFromPicker(): PhotoAdded {
        closeSheet()
        val before = _state.value.photoNotes.count
        val result = intake?.fromPicker(null, placeId, _state.value.photo?.id) ?: PhotoAdded.Failed
        _state.update { it.copy(photoNotes = it.photoNotes.after(result, before, replacing = null)) }
        return result
    }

    /** The line of the [number]th photo not added has been on the screen. */
    fun photoNoticeShown(number: Int) = _state.update { it.copy(photoNotes = it.photoNotes.shown(number)) }

    /**
     * A new photo for the place, with the phone's camera ([openCamera]) or, without one, from the platform's picker.
     * Replacing a photo that has marks asks first (camera.md "For the build": its marks go with it); else it goes
     * straight on.
     */
    suspend fun newPhoto(openCamera: ((Route.Camera) -> Unit)?) {
        val photo = _state.value.photo
        val marks = if (photo == null) 0 else try {
            withContext(NonCancellable) { app.inventory.regionCount(photo.id) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            0
        }
        if (marks > 0) {
            _state.update { if (it.gone) it else it.copy(replacing = PhotoReplace(marks), sheet = null) }
        } else {
            goOn(openCamera)
        }
    }

    /** Replace photo: the question goes, and the new photo comes as [newPhoto] says. */
    suspend fun confirmReplace(openCamera: ((Route.Camera) -> Unit)?) {
        var asked: PhotoReplace? = null
        _state.update { asked = it.replacing; it.copy(replacing = null) }
        if (asked != null) goOn(openCamera)
    }

    /** Keep it: the question goes, the photo and its marks stay. */
    fun keepPhoto() = _state.update { it.copy(replacing = null) }

    private suspend fun goOn(openCamera: ((Route.Camera) -> Unit)?) {
        if (openCamera == null) {
            addPhotoFromPicker()
        } else {
            closePhoto()
            openCamera(Route.Camera(null, placeId, _state.value.photo?.id))
        }
    }

    /**
     * A tap on the page's photo at ([x], [y]), fractions of the whole photo (decision 6): the item of the smallest mark
     * there (R41), or null, where the photo opens full size.
     */
    suspend fun itemAt(x: Double, y: Double): String? {
        val photo = _state.value.photo ?: return null
        return try {
            own.readHere { app.inventory.itemAt(photo.id, x, y) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /** Still right on the outdated line: the mark goes without a new photo (R31). */
    suspend fun clearOutdated() {
        write("outdated") { app.inventory.setPhotoOutdated(placeId, false) }
    }

    /** The photo full size. */
    fun openPhoto() = _state.update { if (it.photo == null || it.gone) it else it.copy(viewingPhoto = true, sheet = null) }

    fun closePhoto() = _state.update { it.copy(viewingPhoto = false, deletingPhoto = null) }

    /** Delete photo…: asks first, with the marks that would go with it. */
    suspend fun askDeletePhoto() {
        val s = _state.value
        val photo = s.photo?.takeIf { s.viewingPhoto } ?: return
        val marks = try {
            withContext(NonCancellable) { app.inventory.regionCount(photo.id) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            0
        }
        _state.update { if (!it.viewingPhoto) it else it.copy(deletingPhoto = PhotoDelete(photo.id, s.place?.name.orEmpty(), marks)) }
    }

    fun cancelDeletePhoto() = _state.update { it.copy(deletingPhoto = null) }

    /** Delete photo: the photo goes with its marks (the items stay); the view closes. */
    suspend fun confirmDeletePhoto(): Boolean {
        var asked: PhotoDelete? = null
        _state.update { asked = it.deletingPhoto; it.copy(deletingPhoto = null) }
        val photo = asked ?: return false
        if (!write("photo ${photo.photoId}") { app.photos.remove(photo.photoId) }) return false
        _state.update { if (it.photo?.id == photo.photoId) it.copy(photo = null, viewingPhoto = false, askPhoto = false) else it }
        return true
    }

    // ---- Delete (decisions 8 and 9, R152) ----

    /**
     * Reads what deleting the place would do, and asks; the word field starts empty. A new name typed is saved first:
     * saved as the question takes the focus, it would bring the question back.
     */
    suspend fun requestDelete() {
        if (_state.value.gone) return
        if (_state.value.draftName.isNotBlank()) commitName(typing = true)
        val preview = preview() ?: return
        _state.update { if (it.gone) it else it.copy(deleting = preview, typed = "", word = strings().deleteWord, sheet = null) }
    }

    /** The app's language changed: an open delete question asks for its word in the new one. */
    fun refresh() = _state.update { if (it.deleting != null) it.copy(word = strings().deleteWord) else it }

    fun setTyped(text: String) = _state.update { if (it.deleting != null) it.copy(typed = text) else it }

    /** Keep it: the question goes, nothing changes. */
    fun cancelDelete() = _state.update { it.copy(deleting = null, typed = "") }

    /**
     * Delete place, only once the word is typed, unless the place is empty. The question goes in the same step as it is
     * read, so a second quick confirm does nothing. When the delete would no longer do what the question said (a sync
     * came in between), nothing is deleted and the question shows again with what it would do now, asking for the word if
     * the place holds something, its field empty. True once deleted.
     */
    suspend fun confirmDelete(): Boolean {
        var shown: PlaceDeletePreview? = null
        _state.update { s ->
            shown = s.deleting?.takeIf { s.deleteReady }
            if (shown == null) s else s.copy(deleting = null, typed = "")
        }
        val asked = shown ?: return false
        val now = preview("delete") ?: return false
        // Asked with the word and emptied since, it goes: the word is typed.
        if (now.copy(empty = asked.empty) != asked || asked.empty && !now.empty) {
            _state.update { if (it.gone) it else it.copy(deleting = now, typed = "") }
            return false
        }
        deleting = true
        var refused = false
        val ok = write("delete") {
            try {
                app.inventory.deletePlace(placeId, PlaceDeleteShape(asked.items, asked.places, asked.parentId, asked.empty))
            } catch (_: PlaceDeleteChanged) {
                // A sync landed between the check above and the write: nothing was deleted.
                refused = true
            }
        }
        if (refused) {
            deleting = false
            val again = preview("delete") ?: return false
            _state.update { if (it.gone) it else it.copy(deleting = again, typed = "") }
            return false
        }
        if (ok) markGone(deletedHere = true) else deleting = false
        return ok
    }

    /** What deleting the place would do now; null when that cannot be read, the failure of [what] (see [write]). */
    private suspend fun preview(what: String? = null): PlaceDeletePreview? = try {
        withContext(NonCancellable) {
            val inventory = app.inventory
            val place = inventory.getPlace(placeId) ?: return@withContext null
            val shape = inventory.placeDeleteShape(placeId)
            val parent = shape.parentId?.let { inventory.getPlace(it) }
            PlaceDeletePreview(
                place.name, shape.items, shape.places, parent?.name, parent?.id, place.isSite,
                empty = shape.empty && !_state.value.holdsDraft,
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        written(false, what)
        null
    }

    // ---- The page's life ----

    /**
     * The page has drawn [state]: with the failure line, and nothing over it, its failures have been seen; so they have
     * when the open sheet says it ([inSheet]).
     */
    internal fun drawn(state: PlacePageState, inSheet: Boolean = false) {
        if (!state.failed || if (inSheet) !state.saidInSheet else state.covered) return
        _state.update { s -> s.unseen.shown(state.failures).let { if (it === s.unseen) s else s.copy(unseen = it) } }
    }

    /**
     * What a closing page does first: waits for the saves under way, then saves the drafts. False when a draft is still
     * not saved, or a one-off change failed that the page has not shown: it is lost with the page, so it has to be said.
     */
    suspend fun finish(): Boolean {
        saves.ended()
        if (_state.value.gone) return true
        commitName()
        commitNotes()
        _state.value.fieldDrafts.keys.toList().forEach { commitField(it) }
        return _state.value.let { it.gone || !it.edited && !it.unseen.any }
    }

    /**
     * Saves the drafts while the page stays open (the phone's app going to the background, Windows' window losing the
     * focus): as [finish], except that a name being retyped (blank for now) and a field blank or half-typed ([savable])
     * are left as they are, and the text of what is saved stays as typed. It does not wait for the saves under way, which
     * go in their order anyway: one can be waiting for the person, as the gallery's picker does.
     */
    suspend fun saveDrafts() {
        if (_state.value.gone) return
        if (_state.value.draftName.isNotBlank()) commitName(typing = true)
        commitNotes()
        _state.value.let { savable(it.fieldDrafts, it.fields, strings()) }.forEach { commitField(it, typing = true) }
    }

    /** Runs [block] (a save the page asked for) in the session's scope, so it ends after the page has gone. */
    fun save(block: suspend PlaceModel.() -> Unit) = saves.start { block() }

    /** Runs [block] in the page's own scope (ended by [close]). */
    fun launch(block: suspend PlaceModel.() -> Unit) {
        own.launch { block() }
    }

    fun close() {
        askedPhotos.leave(this)
        placeAsks.end()
        job.cancel()
    }

    /**
     * One write, not cancelled with the page; false when it failed, which shows the failure line. [what] tells the same
     * change asked for again from any other; it is null for a field's text, which stays in its field and is saved again
     * as the page closes.
     */
    private suspend fun write(what: String?, block: suspend () -> Unit): Boolean = wrote(block).also { written(it, what) }

    /** What a write leaves: the failure line, or none, save that of another one-off change that has not been shown yet. */
    private fun written(ok: Boolean, what: String?) = _state.update {
        val n = if (ok) it.failures else it.failures + 1
        val unseen = when {
            what == null -> it.unseen
            ok -> it.unseen.done(what)
            else -> it.unseen.failed(what, n)
        }
        it.copy(failed = !ok || unseen.any, failures = n, unseen = unseen, saved = if (ok) it.saved + 1 else it.saved)
    }
}

/** The names of [placeId] and the places above it, top first, joined as a path ("Home › Bathroom"). */
internal fun placePath(placeId: String, places: Map<String, Place>): String {
    val names = ArrayDeque<String>()
    val seen = HashSet<String>()
    var at = places[placeId]
    while (at != null && seen.add(at.id)) {
        names.addFirst(at.name)
        at = at.parentId?.let { places[it] }
    }
    return names.joinToString(" › ")
}

/**
 * Whether a picker finds a place or tag named [name], at [path], by the [words] typed (each folded, `searchWords`):
 * every word is somewhere in the path, as Search matches, and at least one in the name itself, so a place's name does
 * not list all it holds. With no words, all are found.
 */
internal fun foundByPath(words: List<String>, name: String, path: String): Boolean {
    if (words.isEmpty()) return true
    val foldedPath = foldForSearch(path)
    val foldedName = foldForSearch(name)
    return words.all { it in foldedPath } && words.any { it in foldedName }
}

/**
 * The move picker's rows over [all] places: with no [text] the tree, sites first, children under their parent, by name;
 * with text the places it finds ([foundByPath]), flat, each by its path. [kind] says how each reads.
 */
internal fun placeTree(all: Map<String, Place>, text: String, kind: (Place) -> MoveKind): List<MoveRow> {
    val under = HashMap<String?, MutableList<Place>>()
    all.values.forEach { under.getOrPut(it.parentId?.takeIf { p -> p in all }) { mutableListOf() } += it }
    val words = searchWords(text)
    if (words.isNotEmpty()) {
        return all.values.map { it to placePath(it.id, all) }
            .filter { (place, path) -> foundByPath(words, place.name, path) }
            .sortedWith { a, b ->
                compareNames(a.first.name, b.first.name).let { if (it != 0) it else compareNames(a.second, b.second) }
            }
            .map { (place, path) -> MoveRow(place, 0, kind(place), path) }
    }
    val out = mutableListOf<MoveRow>()
    val seen = HashSet<String>()
    fun walk(p: Place, depth: Int) {
        if (!seen.add(p.id)) return
        out += MoveRow(p, depth, kind(p))
        under[p.id].orEmpty().sortedWith { a, b -> compareNames(a.name, b.name) }.forEach { walk(it, depth + 1) }
    }
    val tops = under[null].orEmpty()
    tops.filter { it.isSite }.sortedWith { a, b -> compareNames(a.name, b.name) }.forEach { walk(it, 0) }
    tops.filter { !it.isSite }.sortedWith { a, b -> compareNames(a.name, b.name) }.forEach { walk(it, 0) }
    return out
}

/**
 * Of the typed [drafts], by field, those to save while the person may still be typing (the app going to the
 * background): not one blank for now, nor one that does not read as its type yet, which a save would throw away, nor a
 * date whose year may be half typed ("31/3/20" on the way to 2027).
 */
internal fun savable(drafts: Map<String, String>, fields: List<FieldRow>, s: Strings): List<String> = drafts.keys.filter { id ->
    val text = drafts.getValue(id)
    val input = fields.firstOrNull { it.def.id == id }?.let { parse(it.def, text, s, it.value) }
    text.isNotBlank() && input != null && input != FieldInput.EMPTIED && !(input is FieldInput.Date && yearMayGoOn(text))
}

/**
 * A typed field saved as it stands while typing went on: the [value] saved, and the one [before] it, which a read begun
 * earlier may still bring. Typing on makes it a draft again.
 */
data class FieldSave(val value: FieldInput, val before: FieldInput?)

/** Of [saves], by field, those a read that brings [rows] leaves standing: another value has come in over the others. */
internal fun standing(saves: Map<String, FieldSave>, rows: List<FieldRow>): Map<String, FieldSave> =
    if (saves.isEmpty()) saves
    else buildMap {
        for ((id, save) in saves) {
            val row = rows.firstOrNull { it.def.id == id }
            when {
                row == null || row.value == save.before -> put(id, save)
                row.value == save.value -> put(id, FieldSave(save.value, before = save.value))
            }
        }
    }

/** The row of the field [def] on [ownerId], with its value, a choice list's options and what a link points to. */
internal suspend fun fieldRow(app: AppData, ownerId: String, def: FieldDef, alone: Set<String>): FieldRow {
    val value = app.fields.get(ownerId, def.id)
    val options = if (def.type == FieldType.CHOICE) app.fields.options(def.id) else emptyList()
    return FieldRow(def, value, options, linkTargets(app, (value as? FieldInput.Link)?.ids.orEmpty()), def.id in alone)
}
