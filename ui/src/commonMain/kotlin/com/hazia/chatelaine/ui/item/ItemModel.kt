package com.hazia.chatelaine.ui.item

import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.ITEM_TAG
import com.hazia.chatelaine.data.Item
import com.hazia.chatelaine.data.LostValue
import com.hazia.chatelaine.data.TAG
import com.hazia.chatelaine.data.Tag
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.compareNames
import com.hazia.chatelaine.ui.search.tagPath
import com.hazia.chatelaine.ui.selection.SelectionModel
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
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
 * What the Item page shows (docs/design/item.md). [item] is the item as stored (the last one read, kept once it is
 * [gone], for its name); [draftName] and [draftNotes] what the fields hold. [tags] are its tags by name and [tagLabels]
 * their paths from the root ("sewing › red skirt"), in the same order. [hasEarlier] names the groups that have values
 * another device's later edit replaced. [confirmingDelete] while the delete question shows; [gone] once the item is
 * deleted anywhere ([deletedHere] when by this page); [nameRefused] while a blank name's message shows. [undo] is what
 * the undo bar takes back. [loading] until the first read. [sheet] is the sheet or panel open over the page (kept here,
 * so a rotation, or Windows' keys from Search, find it).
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
) {
    /** Decision 6: Split shows while there is something to split: a count of 2 or more, an "about" count, or none. */
    val canSplit: Boolean
        get() {
            val it = item ?: return false
            val count = it.count
            return count == null || it.approx || count >= 2
        }

    /** Whether a split takes the count as it is (an exact count), or a picked number (none, or "about"). */
    val splitsIntoCount: Boolean get() = item.let { it != null && it.count != null && !it.approx }
}

/**
 * One item's page (R25, R26, R28, R54, R152). The item is read again after every change to items, tags or their
 * links, here or elsewhere; a read that fails leaves the last state. A field being edited keeps its draft when a sync
 * changes it (the other fields take the synced values); saving makes the draft the newest edit, and the value the sync
 * brought goes to history (`Inventory.rename`'s `seen`).
 *
 * Saves and deletes run in [scope], the session's, so they outlive the page; [close] ends the page's reads and
 * timers, saving the drafts first. [onGone] is called once, when the item is deleted, here or elsewhere.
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

    /**
     * The tag picker for this one item (decision 5): Search's selection model, holding only this item, so its
     * type-ahead counts what the item carries. Made when Add tag first opens, so a page that adds no tag does not
     * read for it on every change.
     */
    val tagPicker: SelectionModel by lazy { SelectionModel(app, own, undoMillis).also { it.toggle(itemId) } }

    /** A field being edited: its draft is kept over synced values, and [seen] is the stored value it was edited from. */
    private class Edit(var dirty: Boolean = false, var seen: String? = null)

    private val name = Edit()
    private val notes = Edit()

    /** One save of a field at a time, so Enter and leaving the field never save twice. */
    private val saves = Mutex()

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
            markGone(deletedHere = false)
            return
        }
        val tags = inventory.tagsOf(itemId)
        val tree = if (tags.isEmpty()) emptyMap() else inventory.tags().associateBy { it.id }
        val labelled = tags.map { it to tagPath(it, tree) }.sortedWith { a, b -> compareNames(a.second, b.second) }
        val earlier = ItemGroup.entries.filter { app.history.overwritten(ITEM, itemId, it.key).isNotEmpty() }.toSet()
        // A field not being edited takes the stored value, and is edited from it next.
        if (!name.dirty) name.seen = item.name
        if (!notes.dirty) notes.seen = item.notes
        _state.update { s ->
            if (s.gone) return@update s
            s.copy(
                item = item,
                draftName = if (name.dirty) s.draftName else item.name,
                draftNotes = if (notes.dirty) s.draftNotes else item.notes,
                tags = labelled.map { it.first },
                tagLabels = labelled.map { it.second },
                hasEarlier = earlier,
                loading = false,
            )
        }
    }

    /** The item is gone: the page's state says so once, and [onGone] hears of it once. */
    private fun markGone(deletedHere: Boolean) {
        name.dirty = false
        notes.dirty = false
        while (true) {
            val s = _state.value
            if (s.gone) return
            val next = s.copy(
                gone = true, deletedHere = deletedHere, confirmingDelete = false, undo = null, loading = false, sheet = null,
            )
            if (_state.compareAndSet(s, next)) {
                onGone(next)
                return
            }
        }
    }

    // ---- Name and notes (decisions 1 and 2) ----

    fun editName(text: String) {
        name.dirty = true
        _state.update { it.copy(draftName = text, nameRefused = false) }
    }

    /**
     * Saves the name being edited (Enter, leaving the field or the page). A blank name is refused: false, the stored
     * name back in the field and [ItemPageState.nameRefused] set. Nothing to save, or saved: true. A save that fails
     * keeps the draft for the next try: false.
     */
    suspend fun commitName(): Boolean = saves.withLock {
        if (!name.dirty) return true
        val s = _state.value
        val stored = s.item ?: return false
        val draft = s.draftName
        val trimmed = draft.trim()
        if (trimmed.isEmpty()) {
            name.dirty = false
            _state.update { it.copy(draftName = stored.name, nameRefused = true) }
            return false
        }
        val seen = name.seen
        if (trimmed == stored.name && seen == stored.name) {
            name.dirty = false
            _state.update { if (it.draftName == draft) it.copy(draftName = trimmed) else it }
            return true
        }
        if (!write { app.inventory.rename(itemId, trimmed, seen) }) return false
        afterSave(name, trimmed) { st, v -> if (st.draftName == draft) st.copy(draftName = v) else null }
        true
    }

    fun editNotes(text: String) {
        notes.dirty = true
        _state.update { it.copy(draftNotes = text) }
    }

    /** Saves the notes being edited (leaving the field or the page); a failed save keeps the draft. */
    suspend fun commitNotes(): Boolean = saves.withLock {
        if (!notes.dirty) return true
        val s = _state.value
        val stored = s.item ?: return false
        val draft = s.draftNotes
        val seen = notes.seen
        if (draft == stored.notes && seen == stored.notes) {
            notes.dirty = false
            return true
        }
        if (!write { app.inventory.setNotes(itemId, draft, seen) }) return false
        afterSave(notes, draft) { st, v -> if (st.draftNotes == draft) st.copy(draftNotes = v) else null }
        true
    }

    /**
     * After [edit]'s save of [value]: the field is clean unless typed into since ([change] gives null then), and the
     * saved value is what any further edit starts from.
     */
    private inline fun afterSave(edit: Edit, value: String, change: (ItemPageState, String) -> ItemPageState?) {
        edit.seen = value
        var clean = false
        _state.update { st ->
            val next = change(st, value)
            clean = next != null
            next ?: st
        }
        if (clean) edit.dirty = false
    }

    /** Puts back the stored name (Esc while editing it); nothing is saved. */
    fun revertName() {
        name.dirty = false
        _state.update { it.copy(draftName = it.item?.name ?: it.draftName, nameRefused = false) }
    }

    /** Puts back the stored notes (Esc while editing them); nothing is saved. */
    fun revertNotes() {
        notes.dirty = false
        _state.update { it.copy(draftNotes = it.item?.notes ?: it.draftNotes) }
    }

    /** Whether the name or the notes have a draft not saved yet. */
    val nameEdited: Boolean get() = name.dirty
    val notesEdited: Boolean get() = notes.dirty

    // ---- How many (decision 3, R26) ----

    /** Sets how many; About needs a number above 0, so it goes off at 0 or with no number. */
    suspend fun setQuantity(count: Long?, approx: Boolean) {
        val c = count?.coerceAtLeast(0)
        val about = approx && c != null && c > 0
        val now = _state.value.item
        if (now != null && now.count == c && now.approx == about) return
        endUndo()
        write { app.inventory.setQuantity(itemId, c, about) }
    }

    // ---- Split (decision 6, R28) ----

    /**
     * Splits the item into [parts] items of 1; the undo bar offers to take it back. The item's id first, then the
     * copies'; nothing when the split is refused.
     */
    suspend fun split(parts: Int): List<String> {
        val before = _state.value.item ?: return emptyList()
        val ids = try {
            withContext(NonCancellable) { app.inventory.splitItem(itemId, parts) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return emptyList()
        }
        offerUndo(ItemUndo.Split(before.name, parts, ids.drop(1), before.count, before.approx))
        return ids
    }

    // ---- Tags (decision 5, R05) ----

    suspend fun addTag(tagId: String) {
        endUndo()
        write { app.inventory.tag(listOf(itemId), tagId) }
    }

    /** Makes a tag named [name] and puts it on the item: one action for the person. */
    suspend fun addNewTag(name: String) {
        endUndo()
        write {
            val id = app.inventory.addTag(name.trim())
            app.inventory.tag(listOf(itemId), id)
        }
    }

    /** Takes [tagId] off the item; the undo bar offers to put it back. */
    suspend fun removeTag(tagId: String) {
        val s = _state.value
        val label = s.tagLabels.getOrNull(s.tags.indexOfFirst { it.id == tagId }) ?: return
        if (write { app.inventory.untag(listOf(itemId), tagId) }) offerUndo(ItemUndo.TagRemoved(tagId, label))
    }

    /** The undo bar's Undo: the tag back on, or the split taken back (one write). */
    suspend fun undo() {
        val u = _state.value.undo ?: return
        endUndo()
        when (u) {
            is ItemUndo.TagRemoved -> write {
                if (app.inventory.getTag(u.tagId) != null) app.inventory.tag(listOf(itemId), u.tagId)
            }
            is ItemUndo.Split -> write { app.inventory.undoSplit(itemId, u.copies, u.count, u.approx) }
        }
    }

    private fun offerUndo(u: ItemUndo) {
        _state.update { it.copy(undo = u) }
        own.launch {
            delay(undoMillis)
            // Only this one's chance ends; a later one keeps its own time.
            _state.update { if (it.undo === u) it.copy(undo = null) else it }
        }
    }

    private fun endUndo() = _state.update { it.copy(undo = null) }

    // ---- Earlier values (decision 4, R54) ----

    /** The values of [group] another device's later edit replaced, oldest first. */
    suspend fun earlier(group: ItemGroup): List<LostValue> = app.history.overwritten(ITEM, itemId, group.key)

    /**
     * Makes [lost] current again, everywhere. False when the data layer refuses it (restored already, or the item
     * gone): nothing changes then.
     */
    suspend fun restore(lost: LostValue): Boolean {
        when (lost.group) {
            ItemGroup.NAME.key -> name.dirty = false
            ItemGroup.NOTES.key -> notes.dirty = false
        }
        return write { app.history.restore(lost) }
    }

    // ---- Sheets and panels ----

    /** Opens [sheet] over the page: Split only while there is something to split; the tag picker's text starts empty. */
    fun openSheet(sheet: ItemSheet) {
        if (sheet == ItemSheet.AddTag) tagPicker.setPickText("")
        _state.update { if (it.gone || (sheet == ItemSheet.Split && !it.canSplit)) it else it.copy(sheet = sheet) }
    }

    fun closeSheet() = _state.update { it.copy(sheet = null) }

    // ---- Delete (decisions 7 and 10, R152) ----

    fun requestDelete() = _state.update { if (it.gone) it else it.copy(confirmingDelete = true, sheet = null) }

    fun cancelDelete() = _state.update { it.copy(confirmingDelete = false) }

    /** Deletes the item for good; the page then closes ([ItemPageState.gone]). */
    suspend fun confirmDelete() {
        if (_state.value.gone) return
        _state.update { it.copy(confirmingDelete = false) }
        name.dirty = false
        notes.dirty = false
        if (write { app.inventory.deleteItem(itemId) }) markGone(deletedHere = true)
    }

    // ---- The page's life ----

    /** Runs [block] (a save or an undo the page asked for) in the session's scope, so it ends after the page has gone. */
    fun save(block: suspend ItemModel.() -> Unit) {
        scope.launch { block() }
    }

    /**
     * Ends the page: the drafts are saved first (in the session's scope), then its reads and timers stop. A blank name
     * is not saved.
     */
    fun close() {
        if (name.dirty || notes.dirty) {
            scope.launch {
                commitName()
                commitNotes()
            }
        }
        job.cancel()
    }

    /** One write, not cancelled with the page; false when it failed (one transaction: nothing half done). */
    private suspend fun write(block: suspend () -> Unit): Boolean = try {
        withContext(NonCancellable) { block() }
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }
}
