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

/** How many times a failed backup is tried again, as the phone's work does. */
const val BACKUP_RETRIES = 3

/** The first wait before a failed backup is tried again; each later one doubles (15, 30, 60 minutes). */
const val BACKUP_RETRY_MILLIS = 15L * 60 * 1000

/**
 * Windows' daily backup (R60): [backupIfDue] at start and every [everyMillis] while the app runs, into the folder the
 * settings name, opened through [folderOf]; [backupNow] makes one at once (a backup folder just picked, backups
 * started). A backup that fails is recorded in the settings by [backupIfDue] at once (Settings says so) and, when it is
 * the first failure since a backup was made, tried again [BACKUP_RETRIES] times, after [retryMillis], then twice and
 * four times that; after that each hourly check tries once (SPEC R60). Runs in [scope], whose dispatcher should allow
 * blocking file access.
 */
class DesktopBackupLoop(
    private val app: AppData,
    private val settings: SettingsStore,
    private val folderOf: (String) -> SyncFolder,
    private val scope: CoroutineScope,
    private val wallMillis: () -> Long = System::currentTimeMillis,
    private val everyMillis: Long = BACKUP_CHECK_MILLIS,
    private val retryMillis: Long = BACKUP_RETRY_MILLIS,
) {
    private val asked = Channel<Unit>(Channel.CONFLATED)

    fun start(): Job = scope.launch {
        var force = false
        while (isActive) {
            // The retries follow only the first failure since a backup was made; later failures wait for the next
            // check (a recorded failure keeps the backup due, so each check tries once).
            val firstFailure = settings.settings.value.backupFailedMillis == null
            var made = backup(force)
            var wait = retryMillis
            var retries = 0
            while (!made && firstFailure && retries < BACKUP_RETRIES) {
                // A request meanwhile (another folder picked) tries at once.
                withTimeoutOrNull(wait) { asked.receive() }
                made = backup(force = true)
                retries++
                wait *= 2
            }
            force = withTimeoutOrNull(everyMillis) { asked.receive() } != null
        }
    }

    /** A backup now, whatever the day's: the first one into a folder just picked, or after backups were started. */
    fun backupNow() {
        asked.trySend(Unit)
    }

    /** One try; false when it failed (recorded for Settings by [backupIfDue]). */
    private suspend fun backup(force: Boolean): Boolean = try {
        backupIfDue(app, settings, folderOf, wallMillis(), force)
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }
}
