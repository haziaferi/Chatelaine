package com.hazia.chatelaine.ui

import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.SettingsStore
import com.hazia.chatelaine.data.app.SyncRunner
import com.hazia.chatelaine.data.sync.SyncFolder
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.search.SearchModel
import com.hazia.chatelaine.ui.selection.UNDO_MILLIS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Clock

/** The table the database's triggers fill with each local change waiting for export: what starts a sync. */
private const val SYNC_OUTBOX = "sync_outbox"

/**
 * What the app holds while its process lives (on the phone, in the Application), so a rotation or a new window keeps
 * the query, the filters and the selection: the [nav]igation, the [language] (the stored choice, else the device's
 * [deviceTag]), the screens' models, and the folder [sync], started here. Later screens add their models here.
 *
 * [syncFolderOf] turns the stored `settings.syncFolder` (a path on Windows, a tree URI on the phone) into the folder
 * the sync uses; one object per folder name, so the sync keeps what it read with it. [scope] should allow blocking
 * file access (the sync's rounds run in it).
 */
class AppSession(
    val app: AppData,
    val settings: SettingsStore,
    scope: CoroutineScope,
    deviceTag: String,
    private val syncFolderOf: (String) -> SyncFolder? = { null },
    undoMillis: Long = UNDO_MILLIS,
) {
    val nav = Navigator()

    val language: StateFlow<AppLanguage> = settings.settings
        .map { AppLanguage.resolve(it.language, deviceTag) }
        .stateIn(scope, SharingStarted.Eagerly, AppLanguage.resolve(settings.settings.value.language, deviceTag))

    val search = SearchModel(app, scope, undoMillis)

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
