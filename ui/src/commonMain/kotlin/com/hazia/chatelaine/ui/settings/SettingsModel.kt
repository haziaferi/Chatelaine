package com.hazia.chatelaine.ui.settings

import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.RecoveryState
import com.hazia.chatelaine.data.app.Settings
import com.hazia.chatelaine.data.app.SettingsStore
import com.hazia.chatelaine.data.app.SyncRunner
import com.hazia.chatelaine.data.app.SyncStatus
import com.hazia.chatelaine.data.sync.ImportReport
import com.hazia.chatelaine.ui.PlatformFiles
import com.hazia.chatelaine.ui.i18n.AppLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The database's table of the own-log mark (`OwnLogEntity`): a change to it may change the recovery's state. */
internal const val OWN_LOG_TABLE = "sync_own_log"

/**
 * The recovery note as Settings shows it (settings.md, States): [recovery] when it is due and not hidden for every kept
 * file ([dismissed]), else null.
 */
fun dueNotice(recovery: RecoveryState?, dismissed: Set<String>): RecoveryState? =
    recovery?.takeIf { r -> r.due && !r.keptFiles.all { it in dismissed } }

/** How backups went on after a recovery (settings.md, "Which 'backups go on' text"). */
enum class ResumedBy { OwnLog, Restore, StartBackups }

/**
 * The recovery note's state (settings.md decision 2): backups wait and the items are [ReadBack] from the sync folder;
 * backups wait with no sync folder, so a [Restore] brings them back; or backups go on ([Resumed]).
 */
enum class NoticeKind { ReadBack, Restore, Resumed }

/** The section a picked folder belongs to. */
enum class FolderKind { Sync, Backup }

/** Why the last restore failed: a file that is not a backup (its [name]), or a backup that could not be read or merged. */
sealed interface RestoreFailure {
    data class NotBackup(val name: String) : RestoreFailure
    data object Unreadable : RestoreFailure
}

/**
 * What Settings shows (docs/design/settings.md). The folders by their names ([syncFolderName], [backupFolderName]),
 * null while none is picked; the sync's [sync] status; the last backup ([lastBackupMillis]) and whether the last try
 * failed ([backupFailure]); the stored [language] choice (null: the device's, [deviceLanguage]). [notice] is the
 * recovery note's state, null when not due or hidden for every kept file; [resumedBy] how backups went on, null while
 * they wait. [pickFailed]: a picked folder that could not be opened; [restoring] while a restore runs, [restoreFailure]
 * after one failed; [askingStartBackups] while the "Start backups now?" question is open.
 */
data class SettingsState(
    val syncFolderName: String? = null,
    val sync: SyncStatus = SyncStatus(),
    val backupFolderName: String? = null,
    val lastBackupMillis: Long? = null,
    val language: String? = null,
    val notice: RecoveryState? = null,
    val backupFailure: Boolean = false,
    val resumedBy: ResumedBy? = null,
    val pickFailed: FolderKind? = null,
    val restoring: Boolean = false,
    val restoreFailure: RestoreFailure? = null,
    val askingStartBackups: Boolean = false,
    val deviceLanguage: AppLanguage = AppLanguage.EN,
) {
    /** Backups wait for a recovery: the note offers Restore and Start backups, and cannot be hidden (decision 5). */
    val backupsHeld: Boolean get() = notice?.backupsHeld == true

    /** The note's state, null while there is no note. */
    val noticeKind: NoticeKind?
        get() = when {
            notice == null -> null
            !notice.backupsHeld -> NoticeKind.Resumed
            syncFolderName != null -> NoticeKind.ReadBack
            else -> NoticeKind.Restore
        }
}

/** What only this screen knows, not the settings or the data. */
private data class Local(
    val pickFailed: FolderKind? = null,
    val restoring: Boolean = false,
    val restoreFailure: RestoreFailure? = null,
    val asking: Boolean = false,
)

/**
 * Settings (docs/design/settings.md): the sync folder (R51), the backup folder (R60), the language (R18) and the recovery
 * note (R50, R61). The folders are picked through [files] and kept in [settings]; a sync folder picked is synced at once
 * through [sync]; a backup folder picked or stopped is told to [onBackupFolderChanged] (the phone schedules or cancels
 * its daily work, Windows backs up at once). The recovery's state is read again after each change to the own-log mark.
 */
class SettingsModel(
    private val app: AppData,
    private val settings: SettingsStore,
    private val files: PlatformFiles,
    private val sync: SyncRunner,
    private val scope: CoroutineScope,
    private val onBackupFolderChanged: (String?) -> Unit,
    private val deviceLanguage: AppLanguage = AppLanguage.EN,
) {
    private val recovery = MutableStateFlow<RecoveryState?>(null)
    private val local = MutableStateFlow(Local())
    private val names = HashMap<String, String>()

    val state: StateFlow<SettingsState> = combine(settings.settings, sync.status, recovery, local) { s, status, r, l ->
        derive(s, status, r, l)
    }.stateIn(scope, SharingStarted.Eagerly, derive(settings.settings.value, sync.status.value, null, Local()))

    init {
        scope.launch {
            app.changes(OWN_LOG_TABLE).collect { readRecovery() }
        }
    }

    private suspend fun readRecovery() {
        try {
            recovery.value = app.recovery()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The last state stays; the next change reads again.
        }
    }

    private fun nameOf(ref: String): String = synchronized(names) {
        names.getOrPut(ref) { runCatching { files.displayName(ref) }.getOrDefault(ref) }
    }

    private fun derive(s: Settings, status: SyncStatus, r: RecoveryState?, l: Local): SettingsState {
        val notice = dueNotice(r, s.dismissedNotices)
        val resumedBy = when {
            notice == null || notice.backupsHeld -> null
            !notice.waitingForOwnLog -> ResumedBy.OwnLog
            notice.keptFiles.all { it in s.backupsStartedFor } -> ResumedBy.StartBackups
            else -> ResumedBy.Restore
        }
        return SettingsState(
            syncFolderName = s.syncFolder?.let(::nameOf),
            sync = status,
            backupFolderName = s.backupFolder?.let(::nameOf),
            lastBackupMillis = s.lastBackupMillis,
            language = s.language,
            notice = notice,
            backupFailure = s.backupFolder != null && s.backupFailedMillis != null,
            resumedBy = resumedBy,
            pickFailed = l.pickFailed,
            restoring = l.restoring,
            restoreFailure = l.restoreFailure,
            // The question goes with the hold it asks about.
            askingStartBackups = l.asking && notice?.backupsHeld == true,
            deviceLanguage = deviceLanguage,
        )
    }

    /** Runs [block] in the screen's scope. */
    fun launch(block: suspend SettingsModel.() -> Unit) {
        scope.launch { block() }
    }

    /**
     * The folder picker; a folder that can be opened becomes the sync folder and is synced at once. One that cannot is
     * said in the section (`pickFolderFailed`), and the folder stays as it was. Nothing picked changes nothing.
     */
    suspend fun pickSyncFolder() {
        val ref = pickOpenable(FolderKind.Sync) ?: return
        settings.update { it.copy(syncFolder = ref) }
        sync.syncNow()
    }

    /** Stop syncing (decision 7): the setting is cleared; the folder and its files stay as they are. */
    suspend fun clearSyncFolder() {
        local.update { it.copy(pickFailed = null) }
        settings.update { it.copy(syncFolder = null) }
    }

    /** As [pickSyncFolder], for the backup folder: the daily backup is then scheduled, its first one at once. */
    suspend fun pickBackupFolder() {
        val ref = pickOpenable(FolderKind.Backup) ?: return
        settings.update { it.copy(backupFolder = ref, backupFailedMillis = null) }
        onBackupFolderChanged(ref)
    }

    /** Stop backups (decision 7): the setting is cleared and the daily backup cancelled; the backups made stay. */
    suspend fun clearBackupFolder() {
        local.update { it.copy(pickFailed = null) }
        settings.update { it.copy(backupFolder = null, backupFailedMillis = null) }
        onBackupFolderChanged(null)
    }

    private suspend fun pickOpenable(kind: FolderKind): String? {
        val ref = try {
            files.pickFolder()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            local.update { it.copy(pickFailed = kind) }
            return null
        } ?: return null
        val opens = try {
            files.folder(ref).list("")
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        local.update { it.copy(pickFailed = if (opens) null else kind) }
        return ref.takeIf { opens }
    }

    /** The app's language (R18): a language's tag, or null for the device's. It applies at once. */
    suspend fun setLanguage(choice: String?) {
        settings.update { it.copy(language = choice) }
    }

    /**
     * Restore a backup… (R61): the file picker, then the backup merged as a peer's changes; backups held after a recovery
     * go on. A file that is not a backup, or one that cannot be read or merged, is said under the note's text; nothing
     * picked changes nothing. One at a time: a second call while one runs does nothing. Returns what the merge did.
     */
    suspend fun restoreBackup(): ImportReport? {
        if (!takeRestore()) return null
        try {
            val picked = try {
                files.pickBackupZip()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            } ?: return null
            local.update { it.copy(restoring = true, restoreFailure = null) }
            return try {
                app.restore(picked.bytes)
            } catch (e: CancellationException) {
                throw e
            } catch (_: IllegalArgumentException) {
                local.update { it.copy(restoreFailure = RestoreFailure.NotBackup(picked.name)) }
                null
            } catch (_: Exception) {
                local.update { it.copy(restoreFailure = RestoreFailure.Unreadable) }
                null
            } finally {
                readRecovery()
            }
        } finally {
            local.update { it.copy(restoring = false) }
            busy.value = false
        }
    }

    private val busy = MutableStateFlow(false)

    private fun takeRestore() = busy.compareAndSet(expect = false, update = true)

    /** "Start backups now…": the question first (decision 4). Only while backups are held. */
    fun askStartBackups() {
        if (state.value.backupsHeld) local.update { it.copy(asking = true) }
    }

    /** Keep waiting, back or Esc: the question closes and nothing changes. */
    fun cancelStartBackups() = local.update { it.copy(asking = false) }

    /**
     * Start backups (decision 4): the hold ends without a restore ([AppData.startBackups]) and is marked for the kept
     * files, so the note says backups started from what this device has now. Earlier changes are still read back.
     */
    suspend fun startBackups() {
        local.update { it.copy(asking = false) }
        val kept = (recovery.value ?: app.recovery()).keptFiles
        settings.update { it.copy(backupsStartedFor = it.backupsStartedFor + kept) }
        app.startBackups()
        readRecovery()
    }

    /**
     * Hide this note (decision 5): hidden for every kept file there now; a later kept file shows it again. Refused while
     * backups are held (false).
     */
    suspend fun dismissNotice(): Boolean {
        val notice = state.value.notice ?: return false
        if (notice.backupsHeld) return false
        settings.update { it.copy(dismissedNotices = it.dismissedNotices + notice.keptFiles) }
        return true
    }

    /** For tests: reads the recovery's state again now. */
    suspend fun refresh() = readRecovery()
}
