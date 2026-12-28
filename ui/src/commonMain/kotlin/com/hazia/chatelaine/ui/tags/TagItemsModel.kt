package com.hazia.chatelaine.ui.tags

import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.ITEM_TAG
import com.hazia.chatelaine.data.SearchQuery
import com.hazia.chatelaine.data.TAG
import com.hazia.chatelaine.data.Tag
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.ui.search.SearchModel
import com.hazia.chatelaine.ui.search.TAG_PATH_SEPARATOR
import com.hazia.chatelaine.ui.search.tagPath
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The picking screen of a tag's "Add items…" (tags.md, "Adding items from a tag"). [tag] is the tag, null until read;
 * [gone] once it was deleted (the screen leaves). [carriers] carry it themselves (accepted): they show ticked, and
 * unticking one puts it in [toRemove]. [through] carry it only through a sub-tag, by item id with that sub-tag's path
 * below this tag ("red skirt"): ticked, not changeable here. [toAdd] are the items ticked here. [saved] once the picks
 * were written (the screen goes back); [writeFailed] while the last save failed, [failures] counting them.
 */
data class TagItemsState(
    val tag: Tag? = null,
    val gone: Boolean = false,
    val carriers: Set<String> = emptySet(),
    val through: Map<String, String> = emptyMap(),
    val toAdd: Set<String> = emptySet(),
    val toRemove: Set<String> = emptySet(),
    val saving: Boolean = false,
    val saved: Boolean = false,
    val writeFailed: Boolean = false,
    val failures: Int = 0,
) {
    val changes: Boolean get() = toAdd.isNotEmpty() || toRemove.isNotEmpty()

    /** Whether [itemId]'s box shows ticked: carried and not unticked, carried through a sub-tag, or picked here. */
    fun ticked(itemId: String) = (itemId in carriers && itemId !in toRemove) || itemId in through || itemId in toAdd

    /** The picks the shown [results] leave out: "3 not shown". */
    fun hidden(results: Collection<String>): Int {
        val shown = results.toHashSet()
        return toAdd.count { it !in shown } + toRemove.count { it !in shown }
    }
}

/**
 * Picks items for one tag, then saves the picks in one write (owner, 2026-12-06). [search] is a Search of its own (text,
 * tag filters, results): the picks stay whatever it shows, so items can be gathered from several searches. Carriers are
 * read again after every change to items, tags or their links, made here or on another device: a pick that has become
 * true meanwhile is dropped, and an item deleted leaves the picks. Its work runs in a scope of its own, ended by [close].
 */
class TagItemsModel(
    private val app: AppData,
    scope: CoroutineScope,
    val tagId: String,
    private val undoMillis: () -> Long = { UNDO_MILLIS },
) {
    private val job = SupervisorJob(scope.coroutineContext[Job])
    private val own = CoroutineScope(scope.coroutineContext + job)

    val search = SearchModel(app, own, undoMillis)

    private val _state = MutableStateFlow(TagItemsState())
    val state: StateFlow<TagItemsState> = _state.asStateFlow()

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

    /**
     * Ticks or unticks [itemId]: a carrier goes to (or leaves) [TagItemsState.toRemove], another item [TagItemsState.toAdd].
     * Nothing while a save runs: the screen leaves when it ends, and a tick made meanwhile would be lost unsaid.
     */
    fun toggle(itemId: String) = _state.update {
        when {
            it.saving || itemId in it.through -> it
            itemId in it.carriers -> it.copy(toRemove = it.toRemove.flip(itemId), writeFailed = false)
            else -> it.copy(toAdd = it.toAdd.flip(itemId), writeFailed = false)
        }
    }

    /** Saves the picks in one write; [TagItemsState.saved] then, or [TagItemsState.writeFailed] with nothing changed. */
    fun save() {
        val now = _state.value
        if (!now.changes || now.saving) return
        _state.update { it.copy(saving = true, writeFailed = false) }
        own.launch {
            try {
                // Ends even when the page is left (close) or the window closes meanwhile.
                withContext(NonCancellable) { app.inventory.retag(tagId, now.toAdd.toList(), now.toRemove.toList()) }
                _state.update { it.copy(saving = false, saved = true, toAdd = it.toAdd - now.toAdd, toRemove = it.toRemove - now.toRemove) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Nothing half done (one write); the screen says so, for the undo bar's time at most.
                val mine = _state.updateAndGet { it.copy(saving = false, writeFailed = true, failures = it.failures + 1) }.failures
                delay(undoMillis())
                _state.update { if (it.failures == mine) it.copy(writeFailed = false) else it }
            }
        }
    }

    fun close() = job.cancel()

    private suspend fun read() {
        val inventory = app.inventory
        val tree = inventory.tags().associateBy { it.id }
        val tag = tree[tagId]
        if (tag == null) {
            _state.update { it.copy(gone = true) }
            return
        }
        val under = inventory.search(SearchQuery("", setOf(tagId), false)).map { it.id }
        val tagsOf = inventory.tagsOfItems(under)
        val prefix = tagPath(tag, tree) + TAG_PATH_SEPARATOR
        val carriers = HashSet<String>()
        val through = HashMap<String, String>()
        for (id in under) {
            val on = tagsOf[id].orEmpty()
            if (on.any { it.id == tagId }) {
                carriers += id
            } else {
                val sub = on.map { tagPath(it, tree) }.filter { it.startsWith(prefix) }.minOrNull() ?: continue
                through[id] = sub.removePrefix(prefix)
            }
        }
        val picked = _state.value.toAdd
        val gone = picked - inventory.liveIds(picked)
        _state.update {
            it.copy(
                tag = tag,
                carriers = carriers,
                through = through,
                // A pick that has come true meanwhile, or whose item went, is dropped.
                toAdd = it.toAdd.filterTo(HashSet()) { id -> id !in gone && id !in carriers && id !in through },
                toRemove = it.toRemove.filterTo(HashSet()) { id -> id in carriers },
            )
        }
    }
}

private fun Set<String>.flip(id: String) = if (id in this) this - id else this + id
