package com.hazia.chatelaine.ui.trash

import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.PLACE_TABLE
import com.hazia.chatelaine.data.TRASH_DAYS
import com.hazia.chatelaine.data.TrashChanged
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.ui.ScreenReads
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
import com.hazia.chatelaine.ui.wrote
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
import kotlinx.coroutines.withContext
import kotlin.time.Clock

private const val DAY = 86_400_000L

/** Three days left or fewer: the row's warning icon (trash.md decision 2). */
const val TRASH_SOON_DAYS = 3

/**
 * One row of the trash (trash.md decision 2): the item's [name], the [daysLeft] before it goes for good, and [place],
 * the last two parts of the place it had (empty for none).
 */
data class TrashRow(val itemId: String, val name: String, val daysLeft: Int, val place: List<String>) {
    val soon: Boolean get() = daysLeft <= TRASH_SOON_DAYS
}

/**
 * The notice after a restore (decision 3): [name] is back in [place]; with no place, [placeLost] says whether it had
 * one that was deleted meanwhile.
 */
data class Restored(val itemId: String, val name: String, val place: String?, val placeLost: Boolean)

/**
 * What the trash screen shows (docs/design/trash.md). [rows] newest deleted first; [asking] while "Empty the trash?"
 * shows; [restored] the last restore's notice, for [UNDO_MILLIS]; [failed] while the last write failed.
 */
data class TrashState(
    val loading: Boolean = true,
    val rows: List<TrashRow> = emptyList(),
    val asking: Boolean = false,
    val restored: Restored? = null,
    val notices: Int = 0,
    val failed: Boolean = false,
    val failures: Int = 0,
) {
    val empty: Boolean get() = !loading && rows.isEmpty()
}

/**
 * The trash (R152): what it holds, read while its screen is on screen ([reads]), again after every change to items or
 * places, here or on another device; a restore, whole, to its place; emptying it, asked first. [now] is the wall clock,
 * for the days left. [purges]: whether this deletes for good what is past its 30 days, at the start and as it reads the
 * trash: only with no sync folder, where no sync does it.
 */
class TrashModel(
    private val app: AppData,
    private val scope: CoroutineScope,
    private val undoMillis: () -> Long = { UNDO_MILLIS },
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val purges: () -> Boolean = { true },
) {
    private val _state = MutableStateFlow(TrashState())
    val state: StateFlow<TrashState> = _state.asStateFlow()

    /** The list, read while the screen is on screen. */
    internal val reads = ScreenReads(scope, { app.changes(ITEM, PLACE_TABLE) }) { read() }

    init {
        // At each start too, whether or not the trash is ever looked at (R152); a failure is tried again at the next one.
        scope.launch { if (purges()) runCatching { purge() } }
    }

    private suspend fun purge() = withContext(NonCancellable) { app.inventory.purgeExpiredTrash(now()) }

    private suspend fun tryRead() = try {
        read()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // The write before it is done; the last good state stays, and the next change reads again.
    }

    private suspend fun read() {
        val at = now()
        var trash = app.inventory.trash()
        // An item whose 30 days are over goes for good (R152) and is never offered for a restore the data would refuse.
        // With a sync folder it only leaves the list: a sync purges it 7 days later, once it has read the folder, as a
        // restore made on another device may still be on its way.
        val over = trash.filter { it.isOver(at) }
        if (over.isNotEmpty() && purges()) {
            withContext(NonCancellable) { app.inventory.purgeExpiredTrash(at) }
            trash = app.inventory.trash()
        } else {
            trash = trash - over.toSet()
        }
        val rows = trash.map { t ->
            // trashedAt is a clock stamp that can run a little ahead of this device's time: never more than 30 days.
            val left = t.trashedAt + TRASH_DAYS * DAY - at
            TrashRow(t.item.id, t.item.name, ((left + DAY - 1) / DAY).toInt().coerceIn(0, TRASH_DAYS), t.placePath.orEmpty().takeLast(2))
        }
        _state.update { it.copy(loading = false, rows = rows) }
    }

    /**
     * Brings [itemId] back whole (decision 3), to its place, or where its place's items went, or unplaced; the
     * notice says where. A restore refused (its days are over, or it failed) shows the failure line.
     */
    suspend fun restore(itemId: String) {
        val inventory = app.inventory
        val ok = write {
            val had = inventory.trash().firstOrNull { it.item.id == itemId } ?: return@write
            inventory.restoreFromTrash(itemId)
            val back = inventory.getItem(itemId) ?: return@write
            val place = back.placeId?.let { inventory.getPlace(it)?.name }
            show(Restored(itemId, back.name, place, placeLost = place == null && had.placeLost))
        }
        if (ok) tryRead()
    }

    fun askEmpty() = _state.update { it.copy(asking = it.rows.isNotEmpty()) }

    fun keep() = _state.update { it.copy(asking = false) }

    /**
     * "Empty trash": every item it showed goes for good. One trashed or restored meanwhile refuses it all, and the
     * list shows what the trash holds now, to be asked again.
     */
    suspend fun empty() {
        val shown = _state.value.rows.map { it.itemId }.toSet()
        _state.update { it.copy(asking = false) }
        if (shown.isEmpty()) return
        try {
            withContext(NonCancellable) { app.inventory.emptyTrash(shown, now()) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: TrashChanged) {
            // The list reads again with the change; nothing went.
        } catch (_: Exception) {
            failed()
        }
        tryRead()
    }

    /** Runs [block] (a write the screen asked for) in the session's scope. */
    fun launch(block: suspend TrashModel.() -> Unit) {
        scope.launch { block() }
    }

    private suspend fun write(block: suspend () -> Unit): Boolean {
        val ok = wrote(block)
        if (ok) _state.update { it.copy(failed = false) } else failed()
        return ok
    }

    /** A delete's line has come (item.md P12): a "… is back" here is older, may be of the same item, and ends. */
    fun noticeShown() = _state.update { if (it.restored == null) it else it.copy(restored = null) }

    private fun show(notice: Restored) {
        val mine = _state.updateAndGet { it.copy(restored = notice, notices = it.notices + 1) }.notices
        scope.launch {
            delay(undoMillis())
            _state.update { if (it.notices == mine) it.copy(restored = null) else it }
        }
    }

    private fun failed() {
        val mine = _state.updateAndGet { it.copy(failed = true, failures = it.failures + 1, restored = null) }.failures
        scope.launch {
            delay(undoMillis())
            _state.update { if (it.failures == mine) it.copy(failed = false) else it }
        }
    }
}
