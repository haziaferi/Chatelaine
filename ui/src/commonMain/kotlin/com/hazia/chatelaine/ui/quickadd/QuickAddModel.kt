package com.hazia.chatelaine.ui.quickadd

import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.Item
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.withSharedName
import com.hazia.chatelaine.ui.Drawn
import com.hazia.chatelaine.ui.Saves
import com.hazia.chatelaine.ui.components.Unsaved
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.getAndUpdate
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

/**
 * What Quick add shows (docs/design/quick-add.md). [added] are this visit's items, newest first, as they are now (one
 * deleted elsewhere leaves the list); [sameName] the ids among them whose name another item also has (decision 4).
 * [lastAdd] is the add the undo bar offers to take back, for [UNDO_MILLIS] or until the next add (decision 5).
 * [failedName] is the name whose save failed, while the failure bar shows (decision 12); [failures] counts the failed
 * attempts, so each one is announced anew. [text] is what the field holds.
 */
data class QuickAddState(
    val added: List<Item> = emptyList(),
    val sameName: Set<String> = emptySet(),
    val lastAdd: Item? = null,
    val failedName: String? = null,
    val text: String = "",
    val failures: Int = 0,
)

/**
 * One visit to Quick add (R25, R29): items added by name only, so each is unplaced (R30). The rows are read again
 * after every change to items, here or elsewhere; a read that fails leaves the last state. [close] ends the visit's
 * own work (the reads and the undo timer).
 */
class QuickAddModel(private val app: AppData, private val scope: CoroutineScope, private val undoMillis: () -> Long = { UNDO_MILLIS }) {
    private val job = SupervisorJob(scope.coroutineContext[Job])
    private val own = CoroutineScope(scope.coroutineContext + job)
    private val _state = MutableStateFlow(QuickAddState())
    val state: StateFlow<QuickAddState> = _state.asStateFlow()

    /** This visit's item ids, newest first. */
    private var ids: List<String> = emptyList()

    /** One read or add at a time, so a read begun before an add cannot drop its row. */
    private val lock = Mutex()

    init {
        own.launch {
            app.changes(ITEM).collectLatest {
                try {
                    lock.withLock { read() }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The last good state stays; the next change reads again.
                }
            }
        }
    }

    fun setText(text: String) = _state.update { it.copy(text = text) }

    /**
     * Adds an item named [name], trimmed, and returns its id; a blank name adds nothing and returns null. The item is
     * listed first and offered for undo; the field is cleared when it still holds that name. A save that fails keeps
     * the field as it is, reports [name] in [QuickAddState.failedName] and counts the attempt; null then. The save
     * itself is not cancelled with the visit (F2): an item asked for is an item kept.
     */
    suspend fun add(name: String = _state.value.text): String? = save(name, fromField = false, _state.value.failures)

    /**
     * Enter or Add: takes the field's text and empties the field at once, so a second Enter adds nothing and what is
     * typed next starts afresh; then saves it in the session's scope, so neither leaving the screen nor ending the
     * visit loses it. A failed save puts the name back into the field, if the field is still empty.
     */
    fun submit() {
        val before = _state.getAndUpdate { if (it.text.isBlank()) it else it.copy(text = "") }
        if (before.text.isBlank()) return
        saves.start { save(before.text, fromField = true, before.failures) }
    }

    /**
     * The session's mark for how this visit's end stands (`AppSession`): null while the visit simply goes on, the
     * current end's token while it waits for a pending save, or the final "closing" mark. Only the session changes it.
     */
    internal val endToken = MutableStateFlow<Any?>(null)

    /** The saves asked for by [submit]. */
    private val saves = Saves(scope)

    private val seen = Drawn()

    /** The failures the screen has shown: one more, and leaving it now would lose a name the person thinks is saved. */
    internal val failuresSeen: Int get() = seen.count

    /**
     * Empties the field: Delete, asked on leaving. A name whose save failed under the question takes its place, as its bar
     * was not seen and it is there to be added again; a save still pending finds the field empty for it.
     */
    internal fun letGo() = _state.update { it.copy(text = it.failedName?.takeIf { _ -> it.failures > seen.count }.orEmpty()) }

    /** The screen has drawn [state]: with the failure bar, its failures have been seen ([failuresSeen]). */
    internal fun drawn(state: QuickAddState) {
        if (state.failedName != null) seen.drawn(state.failures)
    }

    /** Whether a [submit]ted save is still pending. */
    val savePending: Boolean get() = saves.any

    /** Waits until every [submit]ted save has ended, saved or failed. */
    suspend fun awaitSaves() = saves.ended()

    /** [failuresBefore]: how many saves had failed when this one was asked for. */
    private suspend fun save(name: String, fromField: Boolean, failuresBefore: Int): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val id = try {
            withContext(NonCancellable) { app.inventory.addItem(trimmed) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _state.update {
                it.copy(
                    lastAdd = null,
                    failedName = trimmed,
                    failures = it.failures + 1,
                    text = if (fromField && it.text.isEmpty()) name else it.text,
                )
            }
            return null
        }
        lock.withLock {
            ids = listOf(id) + ids
            try {
                read()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Saved; its row comes with the next read.
            }
        }
        val item = _state.value.added.firstOrNull { it.id == id }
        // Asked for after its own name's failure, this was the second try: that failure is over, drawn or not.
        _state.value.let { if (it.failedName == trimmed && it.failures == failuresBefore) seen.drawn(it.failures) }
        // Through submit the field was emptied already; what is in it now was typed since.
        _state.update { s ->
            // Another add's failure not shown yet keeps its bar: this one being saved says nothing about it.
            val failedName = s.failedName.takeIf { s.failures > seen.count }
            s.copy(lastAdd = item, failedName = failedName, text = if (!fromField && s.text == name) "" else s.text)
        }
        if (item != null) endUndoLater(item)
        return id
    }

    /** Deletes the last add's item and drops its row (decision 5); nothing when there is no add to take back. */
    suspend fun undoLast() {
        val last = _state.value.lastAdd ?: return
        _state.update { it.copy(lastAdd = null) }
        try {
            lock.withLock {
                if (app.inventory.getItem(last.id) != null) app.inventory.deleteItem(last.id)
                ids = ids - last.id
                read()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Nothing half done (one write); the row stays.
        }
    }

    /**
     * A row of the list opens [itemId]'s page (decision 5): when it is the last add's item, its undo bar ends, so Undo
     * never deletes an item edited since on its page (whose own delete goes to the trash, R152: this one does not).
     */
    fun opening(itemId: String) = _state.update { if (it.lastAdd?.id == itemId) it.copy(lastAdd = null) else it }

    /**
     * Search's line after a delete ("Deleted “Pins”") has come: it is newer than any add before it, so the undo bar
     * ends and the line shows in its place (decision 5: the most recent event wins). An add after it has its own bar.
     */
    fun noticeShown() = _state.update { if (it.lastAdd == null) it else it.copy(lastAdd = null) }

    /** Whether the visit has no bar of its own, neither an add's nor a failure's: Search's line shows in its place. */
    val noBar: Boolean get() = _state.value.let { it.lastAdd == null && it.failedName == null }

    /** [undoLast] in the session's scope, so a visit ended meanwhile still takes the add back. */
    fun undo() {
        scope.launch { undoLast() }
    }

    /** The name in the field, which leaving asks about (decision 3); a name [submit]ted is not in it any more. */
    val unsaved: Unsaved? get() = Unsaved.name(_state.value.text)

    /** Ends the visit's reads and timers; a save or undo already asked for still ends. */
    fun close() = job.cancel()

    private fun endUndoLater(item: Item) {
        own.launch {
            delay(undoMillis())
            // Only this add's chance ends; a later add keeps its own time.
            _state.update { if (it.lastAdd?.id == item.id) it.copy(lastAdd = null) else it }
        }
    }

    /** Reads this visit's items as they are now, and which of them share a name. Call under [lock]. */
    private suspend fun read() {
        val wanted = ids
        if (wanted.isEmpty()) {
            _state.update { it.copy(added = emptyList(), sameName = emptySet(), lastAdd = null) }
            return
        }
        // One read of the items per change: the rows and the same-name flags both come from it.
        val all = app.inventory.items()
        val byId = all.filter { it.id in wanted }.associateBy { it.id }
        val added = wanted.mapNotNull(byId::get)
        val shared = withSharedName(all, byId.keys)
        _state.update { s ->
            s.copy(added = added, sameName = shared, lastAdd = s.lastAdd?.takeIf { it.id in byId })
        }
    }
}
