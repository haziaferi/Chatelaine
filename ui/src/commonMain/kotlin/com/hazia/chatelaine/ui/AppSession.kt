package com.hazia.chatelaine.ui

import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.SettingsStore
import com.hazia.chatelaine.data.app.SyncRunner
import com.hazia.chatelaine.data.sync.SyncFolder
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.item.ItemModel
import com.hazia.chatelaine.ui.item.ItemPageState
import com.hazia.chatelaine.ui.item.ItemPages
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

    private val openItem = MutableStateFlow<ItemModel?>(null)

    /** The open Item page's model, or null: on the phone, its screen's; on Windows, the item in Search's pane. */
    val itemPageOpen: StateFlow<ItemModel?> = openItem.asStateFlow()

    /** Pages being closed, by item id: each waits for its saves; one whose save fails is taken up again. */
    private val closing = MutableStateFlow<Map<String, ItemModel>>(emptyMap())

    /** Takes [itemId]'s closing page out, if any: it is open again. */
    private fun resume(itemId: String): ItemModel? {
        var taken: ItemModel? = null
        closing.update {
            taken = it[itemId]
            it - itemId
        }
        return taken
    }

    /** Takes [model] out of the closing pages if it is still there; whether it was. */
    private fun ended(model: ItemModel): Boolean {
        var was = false
        closing.update {
            was = it[model.itemId] === model
            if (was) it - model.itemId else it
        }
        return was
    }

    /**
     * The Item page's model for [itemId]: the open one when it is that item's (a rotation, back to Search's pane, or a
     * recomposition after it was deleted, so its notice stays), the one still closing for it, else a new one; the page
     * open before it closes ([closeItemPage]'s way).
     */
    override fun itemPage(itemId: String): ItemModel {
        while (true) {
            val open = openItem.value
            if (open != null && open.itemId == itemId) return open
            val resumed = resume(itemId)
            val made = resumed ?: ItemModel(app, itemId, scope, undoMillis) { gone -> itemGone(itemId, gone) }
            if (openItem.compareAndSet(open, made)) {
                open?.let(::endPage)
                return made
            }
            if (resumed != null) closing.update { it + (itemId to resumed) } else made.close()
        }
    }

    override fun closeItemPage(itemId: String?) {
        val open = openItem.value ?: return
        if (itemId != null && open.itemId != itemId) return
        if (openItem.compareAndSet(open, null)) endPage(open)
    }

    /**
     * Closes [model]'s page once its saves are done and its drafts saved (as Quick add's end waits for its save). If a
     * write fails, the page stays with its failure bar and drafts: the phone shows its Item screen again, Windows
     * shows the item in the pane again. A page taken up again meanwhile ([itemPage]) is left open.
     */
    private fun endPage(model: ItemModel) {
        closing.update { it + (model.itemId to model) }
        scope.launch {
            val ok = model.finish()
            if (closing.value[model.itemId] !== model) return@launch
            if (ok || model.state.value.gone) {
                if (ended(model)) model.close()
            } else if (itemOpensInPane) {
                search.showInPane(model.itemId)
            } else {
                nav.open(Route.Item(model.itemId))
            }
        }
    }

    /** Whether a page closing for [itemId] still waits for its saves (tests wait for it). */
    fun itemPageClosing(itemId: String): Boolean = itemId in closing.value

    /**
     * The open item was deleted (item.md decisions 7 and 10): Search says so where its undo bar sits, and Windows' pane
     * empties. The phone's page closes itself.
     */
    private fun itemGone(itemId: String, gone: ItemPageState) {
        search.showNotice(
            if (gone.deletedHere) SearchNotice.Deleted(gone.item?.name.orEmpty()) else SearchNotice.DeletedElsewhere,
        )
        search.closePane(itemId)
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
