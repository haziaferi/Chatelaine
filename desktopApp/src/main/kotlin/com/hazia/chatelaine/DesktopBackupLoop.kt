package com.hazia.chatelaine

import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.SettingsStore
import com.hazia.chatelaine.data.app.backupIfDue
import com.hazia.chatelaine.data.sync.SyncFolder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** How often Windows checks whether the day's backup is due while the app runs. */
const val BACKUP_CHECK_MILLIS = 60L * 60 * 1000

/**
 * Windows' daily backup (R60): [backupIfDue] at start and every [everyMillis] while the app runs, into the folder the
 * settings name, opened through [folderOf]; [backupNow] makes one at once (a backup folder just picked). A backup that
 * fails is recorded in the settings by [backupIfDue] (Settings says so) and tried again at the next check. Runs in
 * [scope], whose dispatcher should allow blocking file access.
 */
class DesktopBackupLoop(
    private val app: AppData,
    private val settings: SettingsStore,
    private val folderOf: (String) -> SyncFolder,
    private val scope: CoroutineScope,
    private val wallMillis: () -> Long = System::currentTimeMillis,
    private val everyMillis: Long = BACKUP_CHECK_MILLIS,
) {
    private val asked = Channel<Unit>(Channel.CONFLATED)

    fun start(): Job = scope.launch {
        var force = false
        while (isActive) {
            backup(force)
            force = withTimeoutOrNull(everyMillis) { asked.receive() } != null
        }
    }

    /** A backup now, whatever the day's: the first one into a folder just picked. */
    fun backupNow() {
        asked.trySend(Unit)
    }

    private suspend fun backup(force: Boolean) {
        try {
            backupIfDue(app, settings, folderOf, wallMillis(), force)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Recorded for Settings; the next check tries again.
        }
    }
}
