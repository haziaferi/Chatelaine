package com.hazia.chatelaine.ui.quickadd

import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.Item
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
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

/**
 * What Quick add shows (docs/design/quick-add.md). [added] are this visit's items, newest first, as they are now (one
 * deleted elsewhere leaves the list); [sameName] the ids among them whose name another item also has (decision 4).
 * [lastAdd] is the add the undo bar offers to take back, for [UNDO_MILLIS] or until the next add (decision 5).
 * [failedName] is the name whose save failed, while the failure bar shows (decision 12). [text] is what the field holds.
 */
data class QuickAddState(
    val added: List<Item> = emptyList(),
    val sameName: Set<String> = emptySet(),
    val lastAdd: Item? = null,
    val failedName: String? = null,
    val text: String = "",
)

/**
 * One visit to Quick add (R25, R29): items added by name only, so each is unplaced (R30). The rows are read again
 * after every change to items, here or elsewhere; a read that fails leaves the last state. [close] ends the visit's
 * own work (the reads and the undo timer).
 */
class QuickAddModel(private val app: AppData, scope: CoroutineScope, private val undoMillis: Long = UNDO_MILLIS) {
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
     * the field as it is and reports [name] in [QuickAddState.failedName]; null then.
     */
    suspend fun add(name: String = _state.value.text): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val id = try {
            app.inventory.addItem(trimmed)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _state.update { it.copy(lastAdd = null, failedName = trimmed) }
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
        _state.update { s -> s.copy(lastAdd = item, failedName = null, text = if (s.text == name) "" else s.text) }
        if (item != null) endUndoLater(item)
        return id
    }

    /** [add]s what the field holds, in the model's scope, so it ends even when the screen goes. */
    fun submit() {
        own.launch { add() }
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

    /** [undoLast] in the model's scope. */
    fun undo() {
        own.launch { undoLast() }
    }

    /** Ends the visit's reads and timers. */
    fun close() = job.cancel()

    private fun endUndoLater(item: Item) {
        own.launch {
            delay(undoMillis)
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
        val inventory = app.inventory
        val byId = inventory.items().filter { it.id in wanted }.associateBy { it.id }
        val added = wanted.mapNotNull(byId::get)
        val shared = inventory.withSharedName(byId.keys)
        _state.update { s ->
            s.copy(added = added, sameName = shared, lastAdd = s.lastAdd?.takeIf { it.id in byId })
        }
    }
}
