package com.hazia.chatelaine.ui.item

import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.ITEM_TAG
import com.hazia.chatelaine.data.Item
import com.hazia.chatelaine.data.EarlierValue
import com.hazia.chatelaine.data.TAG
import com.hazia.chatelaine.data.Tag
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.compareNames
import com.hazia.chatelaine.ui.selection.tagNamed
import com.hazia.chatelaine.ui.search.tagPath
import com.hazia.chatelaine.ui.selection.SelectionModel
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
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

/** The item's field groups that keep the values another device's later edit replaced (R54); [key] is the data's. */
enum class ItemGroup(val key: String) { NAME("name"), NOTES("notes"), QUANTITY("quantity") }

/** What the page's undo bar offers to take back (record decisions 5 and 6), for [UNDO_MILLIS]. */
sealed interface ItemUndo {
    /** A tag row's ✕: [label] is the tag's path as its row showed it. */
    data class TagRemoved(val tagId: String, val label: String) : ItemUndo

    /** A split into [parts] items: the [copies] it made, and the item's count and About before it. */
    data class Split(val name: String, val parts: Int, val copies: List<String>, val count: Long?, val approx: Boolean) : ItemUndo
}

/** The sheet (phone) or panel (Windows) open over the page. */
sealed interface ItemSheet {
    data object Split : ItemSheet
    data object AddTag : ItemSheet
    data class Earlier(val group: ItemGroup) : ItemSheet
}

/**
 * A field being edited: while [dirty], its draft is kept over synced values; [seen] is the stored value it is edited
 * from (a synced value it never showed goes to history on saving, `Inventory.rename`'s `seen`).
 */
data class FieldEdit<T>(val dirty: Boolean = false, val seen: T? = null)

/**
 * What the Item page shows (docs/design/item.md). [item] is the item as stored (the last one read, kept once it is
 * [gone], for its name); [draftName], [draftNotes] and [draftCount] what the fields hold, and [nameEdit], [notesEdit]
 * and [countEdit] whether each is being edited and from what. [tags] are its tags by name and [tagLabels] their paths
 * from the root ("sewing › red skirt"), in the same order. [hasEarlier] names the groups that have values another
 * device's later edit replaced. [confirmingDelete] while the delete question shows; [gone] once the item is deleted
 * anywhere ([deletedHere] when by this page); [nameRefused] while a blank name's message shows. [undo] is what the undo
 * bar takes back. [failure] while the last write failed: a change kept in a field ([ItemFailure.Change]) or a one-off
 * action ([ItemFailure.Action]); its bar shows where the undo bar sits, and [failures] counts the failed writes, so each
 * one is announced anew. [loading] until the first read. [sheet] is the sheet or panel open
 * over the page (kept here, so a rotation, or Windows' keys from Search, find it).
 */
data class ItemPageState(
    val item: Item? = null,
    val draftName: String = "",
    val draftNotes: String = "",
    val tags: List<Tag> = emptyList(),
    val hasEarlier: Set<ItemGroup> = emptySet(),
    val confirmingDelete: Boolean = false,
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
    val countEdit: FieldEdit<Pair<Long?, Boolean>> = FieldEdit(),
    val failure: ItemFailure? = null,
    val failures: Int = 0,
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
    val edited: Boolean get() = nameEdit.dirty || notesEdit.dirty || countEdit.dirty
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

/**
 * One item's page (R25, R26, R28, R54, R152). The item is read again after every change to items, tags or their
 * links, here or elsewhere; a read that fails leaves the last state. A field being edited keeps its draft when a sync
 * changes it (the other fields take the synced values); saving makes the draft the newest edit, and the value the sync
 * brought goes to history.
 *
 * Saves and deletes run in [scope], the session's, so they outlive the page ([save]). A write that fails keeps the draft
 * and shows [ItemPageState.saveFailed]; the same save again (Enter, leaving the field, the next close) tries again.
 * [finish] waits for pending saves and saves the drafts, as a closing page does; [close] then ends the page's reads and
 * timers. [onGone] is called once, when the item is deleted, here or elsewhere.
 */
class ItemModel(
    private val app: AppData,
    val itemId: String,
    private val scope: CoroutineScope,
    private val undoMillis: Long = UNDO_MILLIS,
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

    /** One save of a field at a time, so Enter and leaving the field never save twice. */
    private val saves = Mutex()

    /** Saves asked for by [save] and not ended yet. */
    private val pending = MutableStateFlow(0)

    init {
        own.launch {
            app.changes(ITEM, TAG, ITEM_TAG).collectLatest {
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
        if (_state.value.gone) return
        val inventory = app.inventory
        val item = inventory.getItem(itemId)
        if (item == null) {
            markGone(deletedHere = deleting)
            return
        }
        val tags = inventory.tagsOf(itemId)
        val tree = if (tags.isEmpty()) emptyMap() else inventory.tags().associateBy { it.id }
        val labelled = tags.map { it to tagPath(it, tree) }.sortedWith { a, b -> compareNames(a.second, b.second) }
        val groups = app.history.groupsWithEarlier(ITEM, itemId)
        val earlier = ItemGroup.entries.filter { it.key in groups }.toSet()
        _state.update { s ->
            if (s.gone) return@update s
            // A field not being edited takes the stored value, and is edited from it next.
            s.copy(
                item = item,
                draftName = if (s.nameEdit.dirty) s.draftName else item.name,
                nameEdit = if (s.nameEdit.dirty) s.nameEdit else FieldEdit(seen = item.name),
                draftNotes = if (s.notesEdit.dirty) s.draftNotes else item.notes,
                notesEdit = if (s.notesEdit.dirty) s.notesEdit else FieldEdit(seen = item.notes),
                draftCount = if (s.countEdit.dirty) s.draftCount else item.countText(),
                countEdit = if (s.countEdit.dirty) s.countEdit else FieldEdit(seen = item.count to item.approx),
                tags = labelled.map { it.first },
                tagLabels = labelled.map { it.second },
                hasEarlier = earlier,
                loading = false,
            )
        }
    }

    /** The item is gone: the page's state says so once, and [onGone] hears of it once. */
    private fun markGone(deletedHere: Boolean) {
        while (true) {
            val s = _state.value
            if (s.gone) return
            val next = s.copy(
                gone = true, deletedHere = deletedHere, confirmingDelete = false, undo = null, loading = false, sheet = null,
                nameEdit = FieldEdit(), notesEdit = FieldEdit(), countEdit = FieldEdit(), failure = null,
            )
            if (_state.compareAndSet(s, next)) {
                onGone(next)
                return
            }
        }
    }

    // ---- Name and notes (decisions 1 and 2) ----

    fun editName(text: String) =
        _state.update { it.copy(draftName = text, nameRefused = false, nameEdit = it.nameEdit.copy(dirty = true)) }

    /**
     * Saves the name being edited (Enter, leaving the field or the page). A blank name is refused: false, the stored
     * name back in the field and [ItemPageState.nameRefused] set. Nothing to save, or saved: true. A save that fails
     * keeps the draft for the next try: false.
     */
    suspend fun commitName(): Boolean = saves.withLock {
        val s = _state.value
        if (!s.nameEdit.dirty) return true
        val stored = s.item ?: return false
        val draft = s.draftName
        val trimmed = draft.trim()
        if (trimmed.isEmpty()) {
            _state.update {
                if (it.draftName != draft) it
                else it.copy(draftName = stored.name, nameRefused = true, nameEdit = FieldEdit(seen = stored.name))
            }
            return false
        }
        val seen = s.nameEdit.seen
        if (!(trimmed == stored.name && seen == stored.name) && !write(ItemFailure.Change) { app.inventory.rename(itemId, trimmed, seen) }) {
            return false
        }
        // Clean unless typed into since; what was saved is what any further edit starts from.
        _state.update {
            if (it.draftName == draft) it.copy(draftName = trimmed, nameEdit = FieldEdit(seen = trimmed))
            else it.copy(nameEdit = it.nameEdit.copy(seen = trimmed))
        }
        true
    }

    fun editNotes(text: String) = _state.update { it.copy(draftNotes = text, notesEdit = it.notesEdit.copy(dirty = true)) }

    /** Saves the notes being edited (leaving the field or the page); a failed save keeps the draft. */
    suspend fun commitNotes(): Boolean = saves.withLock {
        val s = _state.value
        if (!s.notesEdit.dirty) return true
        val stored = s.item ?: return false
        val draft = s.draftNotes
        val seen = s.notesEdit.seen
        if (!(draft == stored.notes && seen == stored.notes) && !write(ItemFailure.Change) { app.inventory.setNotes(itemId, draft, seen) }) {
            return false
        }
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
    suspend fun commitCount(): Boolean = saves.withLock { saveCount() }

    /** [commitCount]'s save, under [saves]. */
    private suspend fun saveCount(): Boolean {
        val s = _state.value
        if (!s.countEdit.dirty) return true
        val stored = s.item ?: return false
        val draft = s.draftCount
        val count = draft.toLongOrNull()
        val about = stored.approx && count != null && count > 0
        val seen = s.countEdit.seen
        val same = stored.count == count && stored.approx == about && seen == (stored.count to stored.approx)
        // A new count ends the undo bar (a split's would write the count from before the split over it).
        if (!same) endUndo()
        if (!same && !write(ItemFailure.Change) { app.inventory.setQuantity(itemId, count, about, seen) }) return false
        _state.update {
            if (it.draftCount == draft) it.copy(countEdit = FieldEdit(seen = count to about))
            else it.copy(countEdit = it.countEdit.copy(seen = count to about))
        }
        return true
    }

    /** The count the field holds now: the typed one while typed, else the stored one. */
    private fun ItemPageState.fieldCount(): Long? = if (countEdit.dirty) draftCount.toLongOrNull() else item?.count

    /**
     * − or + (decision 3): one less or more than the field holds now (+ after typing 7 saves 8), − stopping at 0. The
     * field shows the new count, saved as a typed count is; a failed save keeps it there, to try again.
     */
    suspend fun stepCount(delta: Int): Boolean = saves.withLock {
        val s = _state.value
        if (s.item == null) return false
        val next = ((s.fieldCount() ?: 0L) + delta).coerceAtLeast(0L)
        _state.update { it.copy(draftCount = next.toString(), countEdit = it.countEdit.copy(dirty = true)) }
        saveCount()
    }

    /** About on or off (decision 3), for the count the field holds; About needs a number above 0. */
    suspend fun setAbout(on: Boolean): Boolean = saves.withLock {
        val s = _state.value
        val stored = s.item ?: return false
        val count = s.fieldCount()
        val about = on && count != null && count > 0
        if (stored.count == count && stored.approx == about) return true
        val draft = s.draftCount
        val typed = s.countEdit.dirty
        endUndo()
        if (!write(ItemFailure.Action) { app.inventory.setQuantity(itemId, count, about, s.countEdit.seen) }) return false
        _state.update {
            if (!typed || it.draftCount == draft) it.copy(countEdit = FieldEdit(seen = count to about)) else it
        }
        true
    }

    /**
     * Sets how many to [count] and About at once, the field's typed count dropped for it (the field then follows the
     * store). About needs a number above 0, so it goes off at 0 or with no number.
     */
    suspend fun setQuantity(count: Long?, approx: Boolean): Boolean = saves.withLock {
        val c = count?.coerceAtLeast(0)
        val about = approx && c != null && c > 0
        val now = _state.value.item ?: return false
        if (now.count == c && now.approx == about) return true
        endUndo()
        if (!write(ItemFailure.Action) { app.inventory.setQuantity(itemId, c, about) }) return false
        _state.update { it.copy(draftCount = c?.toString() ?: "", countEdit = FieldEdit(seen = c to about)) }
        true
    }

    // ---- Split (decision 6, R28) ----

    /**
     * Splits the item into [parts] items of 1; the undo bar offers to take it back. The item's id first, then the
     * copies'; nothing when the split failed (its bar shows).
     */
    suspend fun split(parts: Int): List<String> {
        val before = _state.value.item ?: return emptyList()
        var ids = emptyList<String>()
        if (!write(ItemFailure.Action) { ids = app.inventory.splitItem(itemId, parts) }) return emptyList()
        offerUndo(ItemUndo.Split(before.name, parts, ids.drop(1), before.count, before.approx))
        return ids
    }

    // ---- Tags (decision 5, R05) ----

    suspend fun addTag(tagId: String) {
        endUndo()
        write(ItemFailure.Action) { app.inventory.tag(listOf(itemId), tagId) }
    }

    /**
     * Makes a top-level tag named [name] and puts it on the item: one action for the person. A top-level tag of that name
     * (made meanwhile, on another device) is put on instead (`tagNamed`); a sub-tag of that name is not.
     */
    suspend fun addNewTag(name: String) {
        endUndo()
        write(ItemFailure.Action) {
            val inventory = app.inventory
            val id = tagNamed(inventory.tags(), name)?.id ?: inventory.addTag(name.trim())
            inventory.tag(listOf(itemId), id)
        }
    }

    /** Takes [tagId] off the item; the undo bar offers to put it back. */
    suspend fun removeTag(tagId: String) {
        val s = _state.value
        val label = s.tagLabels.getOrNull(s.tags.indexOfFirst { it.id == tagId }) ?: return
        if (write(ItemFailure.Action) { app.inventory.untag(listOf(itemId), tagId) }) offerUndo(ItemUndo.TagRemoved(tagId, label))
    }

    /**
     * The undo bar's Undo: the tag back on, or the split taken back (one write). A failed one offers Undo again. A tag
     * deleted meanwhile has nothing to go back on: the bar ends, as Search's does (`SelectionModel.undoRemoval`).
     */
    suspend fun undo() {
        val u = _state.value.undo ?: return
        endUndo()
        val done = when (u) {
            is ItemUndo.TagRemoved -> write(ItemFailure.Action) {
                if (app.inventory.getTag(u.tagId) != null) app.inventory.tag(listOf(itemId), u.tagId)
            }
            is ItemUndo.Split -> write(ItemFailure.Action) { app.inventory.undoSplit(itemId, u.copies, u.count, u.approx) }
        }
        if (!done) offerUndo(u)
    }

    private fun offerUndo(u: ItemUndo) {
        val offer = ++undoOffers
        _state.update { it.copy(undo = u) }
        own.launch {
            delay(undoMillis)
            // Only this offer's chance ends; a later one keeps its own time, the same undo offered again after a
            // failed Undo too.
            if (undoOffers == offer) _state.update { it.copy(undo = null) }
        }
    }

    /** Counts the undo offers, so a timer ends only the offer it was started for. */
    private var undoOffers = 0

    private fun endUndo() = _state.update { it.copy(undo = null) }

    // ---- Earlier values (decision 4, R54) ----

    /** The values of [group] this device's own edits or another device's later edit replaced (R52, R54), oldest first. */
    suspend fun earlier(group: ItemGroup): List<EarlierValue> = app.history.earlier(ITEM, itemId, group.key)

    /**
     * Makes [lost] current again, everywhere; the field takes the restored value. False when the data layer refuses it
     * (restored already, or the item gone): nothing changes then, and the sheet closes (no failure bar: nothing to retry).
     */
    suspend fun restore(lost: EarlierValue): Boolean {
        _state.update {
            when (lost.group) {
                ItemGroup.NAME.key -> it.copy(nameEdit = it.nameEdit.copy(dirty = false))
                ItemGroup.NOTES.key -> it.copy(notesEdit = it.notesEdit.copy(dirty = false))
                ItemGroup.QUANTITY.key -> it.copy(countEdit = it.countEdit.copy(dirty = false))
                else -> it
            }
        }
        return try {
            withContext(NonCancellable) { app.history.restore(lost) }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    // ---- Sheets and panels ----

    /** Opens [sheet] over the page: Split only while there is something to split; the tag picker's text starts empty. */
    fun openSheet(sheet: ItemSheet) {
        var opened = false
        _state.update {
            opened = !(it.gone || (sheet == ItemSheet.Split && !it.canSplit))
            if (opened) it.copy(sheet = sheet) else it
        }
        if (opened) {
            if (sheet == ItemSheet.AddTag) openPicker() else closePicker()
        }
    }

    fun closeSheet() {
        _state.update { it.copy(sheet = null) }
        closePicker()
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

    // ---- Delete (decisions 7 and 10, R152) ----

    fun requestDelete() {
        _state.update { if (it.gone) it else it.copy(confirmingDelete = true, sheet = null) }
        closePicker()
    }

    fun cancelDelete() = _state.update { it.copy(confirmingDelete = false) }

    /** Moves the item to the trash (R152); the page then closes ([ItemPageState.gone]). A failed delete keeps everything. */
    suspend fun confirmDelete() {
        if (_state.value.gone) return
        _state.update { it.copy(confirmingDelete = false) }
        // Set before the write: the read that follows the delete may see the item gone before the write returns, and
        // must not call this page's own delete one on another device.
        deleting = true
        if (write(ItemFailure.Action) { app.inventory.trashItem(itemId) }) markGone(deletedHere = true) else deleting = false
    }

    /** This page's delete is under way: an item seen gone meanwhile was deleted here. */
    @Volatile
    private var deleting = false

    // ---- The page's life ----

    /** Runs [block] (a save or an undo the page asked for) in the session's scope, so it ends after the page has gone. */
    fun save(block: suspend ItemModel.() -> Unit) {
        // Counted before it starts, so a close asked for right after waits for it.
        pending.update { it + 1 }
        scope.launch {
            try {
                block()
            } finally {
                pending.update { it - 1 }
            }
        }
    }

    /**
     * What a closing page does first: waits for the saves under way, then saves the drafts. True when nothing failed
     * meanwhile (the page may close); false when a write failed: the page stays, with its bar and its drafts. A blank
     * name is refused, not failed: the stored name stays, and the page may close.
     */
    suspend fun finish(): Boolean {
        val before = _state.value.failures
        pending.first { it == 0 }
        if (_state.value.gone) return true
        commitName()
        commitNotes()
        commitCount()
        return _state.value.failures == before
    }

    /**
     * Saves the drafts while the page stays open (the phone's app going to the background, where Android may end it):
     * as [finish], except that a name or count being retyped (blank for now) is left as it is: saving it would refuse
     * the name, and write the count as not counted, About lost with it.
     */
    suspend fun saveDrafts() {
        pending.first { it == 0 }
        if (_state.value.gone) return
        if (_state.value.draftName.isNotBlank()) commitName()
        commitNotes()
        if (_state.value.draftCount.isNotBlank()) commitCount()
    }

    /** Ends the page's reads and timers. Call after [finish]. */
    fun close() = job.cancel()

    /**
     * One write, not cancelled with the page; false when it failed (one transaction: nothing half done), which shows
     * the failure bar and counts the failure; a write that succeeds takes the bar away.
     */
    private suspend fun write(kind: ItemFailure, block: suspend () -> Unit): Boolean {
        val ok = try {
            withContext(NonCancellable) { block() }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        _state.update { if (ok) it.copy(failure = null) else it.copy(failure = kind, failures = it.failures + 1) }
        return ok
    }
}
