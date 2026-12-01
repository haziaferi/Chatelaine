package com.hazia.chatelaine.ui

import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.SettingsStore
import com.hazia.chatelaine.data.app.SyncRunner
import com.hazia.chatelaine.data.sync.SyncFolder
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.quickadd.QuickAddModel
import com.hazia.chatelaine.ui.quickadd.QuickAddVisits
import com.hazia.chatelaine.ui.search.SearchModel
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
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
) : QuickAddVisits {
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
    override fun quickAdd(): QuickAddModel {
        quickAddVisit.value?.let {
            // Taken up again while its end waits for a save: the visit goes on, and that end is called off.
            ending.compareAndSet(it, null)
            return it
        }
        val made = QuickAddModel(app, scope, undoMillis)
        return if (quickAddVisit.compareAndSet(null, made)) made else {
            made.close()
            quickAddVisit.value ?: quickAdd()
        }
    }

    /** Ends the Quick add visit, if one is open, as [endQuickAdd] (model) does: the next [quickAdd] starts empty. */
    override fun endQuickAdd() {
        quickAddVisit.value?.let { endQuickAdd(it) }
    }

    /**
     * Ends the visit of [model] only: a newer visit, opened since, stays open. A save still pending (Esc or ✕ right
     * after Enter) is waited for first; if it fails, the visit stays open with the failure bar and the name back in the
     * field, as for any failure, and [onKeptOpen] runs (the phone shows Quick add again). A [quickAdd] meanwhile takes
     * the visit up again (the phone's New item within the save's time): that end is called off and the visit stays
     * live, with its list.
     */
    fun endQuickAdd(model: QuickAddModel, onKeptOpen: () -> Unit = {}) {
        // Read before the pending check: a save failing between the two reads is then seen as a failure.
        val failuresBefore = model.state.value.failures
        if (!model.savePending) {
            if (model.state.value.failures == failuresBefore) {
                if (quickAddVisit.compareAndSet(model, null)) model.close()
            } else if (quickAddVisit.value === model) {
                onKeptOpen()
            }
            return
        }
        ending.value = model
        scope.launch {
            model.awaitSaves()
            // Called off by a quickAdd() since, or by a newer end of the same visit: nothing to do here.
            if (!ending.compareAndSet(model, null)) return@launch
            if (model.state.value.failures != failuresBefore) {
                if (quickAddVisit.value === model) onKeptOpen()
            } else if (quickAddVisit.compareAndSet(model, null)) {
                model.close()
            }
        }
    }

    /** The visit whose end waits for a pending save, until it ends or is taken up again. */
    private val ending = MutableStateFlow<QuickAddModel?>(null)

    /**
     * For tests only: ends the open visit, if any, and starts a new one with [model], such as one over a write that
     * fails on demand. The app itself opens visits with [quickAdd].
     */
    fun startQuickAdd(model: QuickAddModel = QuickAddModel(app, scope, undoMillis)): QuickAddModel {
        quickAddVisit.getAndUpdate { model }?.close()
        return model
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
