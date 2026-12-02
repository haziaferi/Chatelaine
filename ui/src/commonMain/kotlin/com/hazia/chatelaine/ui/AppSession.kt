package com.hazia.chatelaine.ui

import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.SettingsStore
import com.hazia.chatelaine.data.app.SyncRunner
import com.hazia.chatelaine.data.sync.SyncFolder
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.item.ItemModel
import com.hazia.chatelaine.ui.item.ItemPageState
import com.hazia.chatelaine.ui.item.ItemPages
import com.hazia.chatelaine.ui.item.UnsavedItem
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.quickadd.QuickAddModel
import com.hazia.chatelaine.ui.quickadd.QuickAddVisits
import com.hazia.chatelaine.ui.search.SearchModel
import com.hazia.chatelaine.ui.search.SearchNotice
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock

/** At most this many closed Item pages are held unsaved; one more releases the oldest. */
const val MAX_UNSAVED = 3

/** The table the database's triggers fill with each local change waiting for export: what starts a sync. */
private const val SYNC_OUTBOX = "sync_outbox"

/**
 * What the app holds while its process lives (on the phone, in the Application), so a rotation or a new window keeps
 * the query, the filters and the selection: the [nav]igation, the [language] (the stored choice, else the device's
 * [deviceTag]), the screens' models (Quick add's for the length of a visit), and the folder [sync], started here.
 * Later screens add their models here.
 *
 * [syncFolderOf] turns the stored `settings.syncFolder` (a path on Windows, a tree URI on the phone) into the folder
 * the sync uses; one object per folder name, so the sync keeps what it read with it. [scope] should allow blocking
 * file access (the sync's rounds run in it).
 */
class AppSession(
    val app: AppData,
    val settings: SettingsStore,
    private val scope: CoroutineScope,
    deviceTag: String,
    private val syncFolderOf: (String) -> SyncFolder? = { null },
    private val undoMillis: Long = UNDO_MILLIS,
) : QuickAddVisits, ItemPages {
    val nav = Navigator()

    val language: StateFlow<AppLanguage> = settings.settings
        .map { AppLanguage.resolve(it.language, deviceTag) }
        .stateIn(scope, SharingStarted.Eagerly, AppLanguage.resolve(settings.settings.value.language, deviceTag))

    val search = SearchModel(app, scope, undoMillis)

    private val quickAddVisit = MutableStateFlow<QuickAddModel?>(null)

    /** Quick add's model while a visit lasts, else null: on Windows, whether the visit is open in Search's pane. */
    override val quickAddOpen: StateFlow<QuickAddModel?> = quickAddVisit.asStateFlow()

    /**
     * This visit's Quick add model: a fresh one when no visit is open, else the same one, so a rotation, the Item page
     * or (on Windows) a result shown in the pane keeps the visit's list. The visit ends with [endQuickAdd]; on the
     * phone, when Quick add's screen leaves the back stack (`ChatelaineApp`, by the screen's own model).
     */
    /*
     * How a visit ends. Each end asked for makes its own [EndToken] and puts it in the model's `endToken`: the newest
     * one is current, and an older one's waiter does nothing. [quickAdd] takes the visit up again by clearing the token
     * (one compare-and-set), and a waiter ends the visit only by turning its own token into [Closing] (one
     * compare-and-set), so the two never both win. [Closing] is final: a quickAdd that meets it helps clear the visit
     * and starts a new one, never returning a model that is being closed.
     */

    /** One end of a visit: the failures counted when it was asked for, and whether a late failure shows Quick add again. */
    private class EndToken(val failuresBefore: Int, val reopen: Boolean)

    /** The token of a visit whose end has won: it is being closed. */
    private object Closing

    override fun quickAdd(): QuickAddModel {
        while (true) {
            val open = quickAddVisit.value
            if (open == null) {
                val made = QuickAddModel(app, scope, undoMillis)
                if (quickAddVisit.compareAndSet(null, made)) return made
                made.close()
                continue
            }
            val token = open.endToken.value
            if (token === Closing) {
                // Its end is under way: clear it (the waiter may not have yet), then start a new visit.
                quickAddVisit.compareAndSet(open, null)
                continue
            }
            // Taken up again: a pending end (the phone's New item within a save's time) is called off.
            if (open.endToken.compareAndSet(token, null)) return open
        }
    }

    /** Ends the Quick add visit, if one is open, as [endQuickAdd] (model) does: the next [quickAdd] starts empty. */
    override fun endQuickAdd() {
        quickAddVisit.value?.let { endQuickAdd(it) }
    }

    /**
     * Ends the visit of [model] only: a newer visit, opened since, stays open. A save still pending (Esc or ✕ right
     * after Enter) is waited for first; if it fails, the visit stays open with the failure bar and the name back in the
     * field, as for any failure, and when any end of it came from leaving Quick add's route ([reopen], the phone), that
     * screen shows again. A [quickAdd] meanwhile takes the visit up again and calls the end off.
     */
    fun endQuickAdd(model: QuickAddModel, reopen: Boolean = false) {
        // Read before the pending check: a save failing between the two reads is then seen as a failure.
        val failuresBefore = model.state.value.failures
        var token: EndToken
        while (true) {
            val previous = model.endToken.value
            if (previous === Closing) return
            // Once an end of this visit asked to show the screen again, a later one does too.
            token = EndToken(failuresBefore, reopen || (previous as? EndToken)?.reopen == true)
            if (model.endToken.compareAndSet(previous, token)) break
        }
        if (!model.savePending) {
            finishEnd(model, token)
            return
        }
        scope.launch {
            model.awaitSaves()
            finishEnd(model, token)
        }
    }

    /** What [token]'s end does once no save is pending, if it is still the current one. */
    private fun finishEnd(model: QuickAddModel, token: EndToken) {
        if (model.state.value.failures != token.failuresBefore) {
            // A failure since: the visit stays open, its bar and the name in the field.
            if (model.endToken.compareAndSet(token, null) && token.reopen && quickAddVisit.value === model) {
                nav.open(Route.QuickAdd)
            }
        } else if (model.endToken.compareAndSet(token, Closing)) {
            quickAddVisit.compareAndSet(model, null)
            model.close()
        }
    }

    /** Whether the open visit has an end waiting for a pending save (tests wait for it). */
    val quickAddEnding: Boolean get() = quickAddVisit.value?.endToken?.value is EndToken

    /**
     * For tests only: ends the open visit, if any, and starts a new one with [model], such as one over a write that
     * fails on demand. The app itself opens visits with [quickAdd].
     */
    fun startQuickAdd(model: QuickAddModel = QuickAddModel(app, scope, undoMillis)): QuickAddModel {
        quickAddVisit.getAndUpdate { model }?.close()
        return model
    }

    /*
     * The Item pages, as one small state machine ([Pages], changed only by compare-and-set). A page is open (at most
     * one), held, or ended. Opening an item ends the open page; ending a page holds it under a fresh token while its
     * saves finish ([ItemModel.finish]). Only the finish holding the current token decides (an older one, from before
     * the page was taken up again, does nothing): saved, the page ends; failed, it is opened again where items open,
     * but only when no page is open there (and on Windows, Quick add is not in the pane), so an automatic reopen never
     * ends the open page; otherwise it stays held, unsaved, and Search offers it with "Open". Taking a held page up
     * again ([itemPage]) drops its token.
     *
     * Held unsaved pages are released when the item is deleted, when taken up again and then saved, or when more than
     * [MAX_UNSAVED] are held: the oldest goes, its drafts dropped.
     */

    /** A page being ended ([unsaved] false: its finish runs) or held unsaved; [token] names its current end. */
    private class Held(val model: ItemModel, val token: Any, val unsaved: Boolean)

    private data class Pages(val open: ItemModel? = null, val held: Map<String, Held> = emptyMap())

    private val pages = MutableStateFlow(Pages())

    /** The open Item page's model, or null: on the phone, its screen's; on Windows, the item in Search's pane. */
    val openItemPage: ItemModel? get() = pages.value.open

    private val _unsaved = MutableStateFlow<List<UnsavedItem>>(emptyList())
    override val unsavedItems: StateFlow<List<UnsavedItem>> = _unsaved.asStateFlow()

    /** Sets [pages] from [from] to [to] if no one changed it meanwhile; then the unsaved list follows. */
    private fun move(from: Pages, to: Pages): Boolean {
        if (!pages.compareAndSet(from, to)) return false
        _unsaved.value = pages.value.held.values.filter { it.unsaved }.map {
            UnsavedItem(it.model.itemId, it.model.state.value.item?.name.orEmpty())
        }
        return true
    }

    /**
     * The Item page's model for [itemId]: the open one when it is that item's (a rotation, back to Search's pane, or a
     * recomposition after it was deleted, so its notice stays), the held one for it, else a new one. The page open
     * before it is ended.
     */
    override fun itemPage(itemId: String): ItemModel {
        var made: ItemModel? = null
        while (true) {
            val p = pages.value
            p.open?.let { if (it.itemId == itemId) return it.also { made?.close() } }
            val model = p.held[itemId]?.model ?: made ?: newPage(itemId).also { made = it }
            val ending = p.open
            val token = Any()
            var held = p.held - itemId
            if (ending != null) held = held + (ending.itemId to Held(ending, token, unsaved = false))
            if (move(p, Pages(model, held))) {
                if (made != null && made !== model) made.close()
                if (ending != null) finishLater(ending, token)
                return model
            }
        }
    }

    override fun closeItemPage(itemId: String?) {
        while (true) {
            val p = pages.value
            val open = p.open ?: return
            if (itemId != null && open.itemId != itemId) return
            val token = Any()
            if (move(p, Pages(null, p.held + (open.itemId to Held(open, token, unsaved = false))))) {
                finishLater(open, token)
                return
            }
        }
    }

    override fun openUnsaved(itemId: String) {
        if (itemOpensInPane) search.showInPane(itemId, focusName = true) else nav.open(Route.Item(itemId))
    }

    private fun newPage(itemId: String) = ItemModel(app, itemId, scope, undoMillis) { gone -> itemGone(itemId, gone) }

    /** Ends [model]'s page once its saves are done and its drafts saved, if [token] is still its current end. */
    private fun finishLater(model: ItemModel, token: Any) {
        scope.launch { settle(model, token, model.finish()) }
    }

    private fun settle(model: ItemModel, token: Any, saved: Boolean) {
        val id = model.itemId
        while (true) {
            val p = pages.value
            if (p.held[id]?.token !== token) return
            if (saved || model.state.value.gone) {
                if (move(p, p.copy(held = p.held - id))) {
                    model.close()
                    return
                }
                continue
            }
            val quickInPane = itemOpensInPane && quickAddVisit.value != null && !search.pane.value.overQuickAdd
            if (p.open == null && !quickInPane) {
                // Nothing open where items open: the page comes back, with its bar and drafts.
                if (move(p, Pages(model, p.held - id))) {
                    if (itemOpensInPane) search.showInPane(id) else nav.open(Route.Item(id))
                    return
                }
                continue
            }
            var held = p.held - id + (id to Held(model, token, unsaved = true))
            val unsaved = held.values.filter { it.unsaved }
            val dropped = if (unsaved.size > MAX_UNSAVED) unsaved.first().model else null
            if (dropped != null) held = held - dropped.itemId
            if (move(p, p.copy(held = held))) {
                dropped?.close()
                return
            }
        }
    }

    /** Whether a page for [itemId] is being ended, its saves still running (tests wait for it). */
    fun itemPageClosing(itemId: String): Boolean = pages.value.held[itemId]?.unsaved == false

    /**
     * An item with a page was deleted (item.md decisions 7 and 10): Search says so where its undo bar sits, and
     * Windows' pane empties; the phone's page closes itself. A held page of it is released.
     */
    private fun itemGone(itemId: String, gone: ItemPageState) {
        search.showNotice(
            if (gone.deletedHere) SearchNotice.Deleted(gone.item?.name.orEmpty()) else SearchNotice.DeletedElsewhere,
        )
        search.closePane(itemId)
        while (true) {
            val p = pages.value
            val h = p.held[itemId]?.takeIf { it.unsaved } ?: return
            if (move(p, p.copy(held = p.held - itemId))) {
                h.model.close()
                return
            }
        }
    }

    private var folder: Pair<String, SyncFolder?>? = null

    val sync = SyncRunner(
        sync = app::sync,
        folder = ::currentFolder,
        localWrites = app.changes(SYNC_OUTBOX),
        pending = app::pendingExport,
        scope = scope,
        wallMillis = { Clock.System.now().toEpochMilliseconds() },
    ).also { it.start() }

    /** The folder `settings.syncFolder` names, made once per name; null while none is picked. */
    private fun currentFolder(): SyncFolder? {
        val name = settings.settings.value.syncFolder ?: return null
        folder?.let { (n, f) -> if (n == name) return f }
        return syncFolderOf(name).also { folder = name to it }
    }
}
