package com.hazia.chatelaine.ui.settings

import com.hazia.chatelaine.data.FIELD_DEF
import com.hazia.chatelaine.data.ITEM
import com.hazia.chatelaine.data.Presets
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.RecoveryState
import com.hazia.chatelaine.data.app.Settings
import com.hazia.chatelaine.data.app.SettingsStore
import com.hazia.chatelaine.data.app.SyncRunner
import com.hazia.chatelaine.data.app.SyncStatus
import com.hazia.chatelaine.data.backup.BackupAheadOfClockException
import com.hazia.chatelaine.data.backup.isBackupFileName
import com.hazia.chatelaine.data.sync.ImportReport
import com.hazia.chatelaine.ui.FolderClash
import com.hazia.chatelaine.ui.PlatformFiles
import com.hazia.chatelaine.ui.i18n.AppLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock

/** The database's table of the own-log mark (`OwnLogEntity`): a change to it may change the recovery's state. */
internal const val OWN_LOG_TABLE = "sync_own_log"

/**
 * The recovery note as Settings shows it (settings.md, States): [recovery] while backups are held, with or without a
 * kept file (one deleted meanwhile must not leave backups off with nothing said), or when it is due and not hidden for
 * every kept file ([dismissed]); else null.
 */
fun dueNotice(recovery: RecoveryState?, dismissed: Set<String>): RecoveryState? =
    recovery?.takeIf { r -> r.backupsHeld || (r.due && !r.keptFiles.all { it in dismissed }) }

/** How backups went on after a recovery (settings.md, "Which 'backups go on' text"). */
enum class ResumedBy { OwnLog, Restore, StartBackups }

/**
 * The recovery note's state (settings.md decision 2): backups wait and the items are [ReadBack] from the sync folder;
 * backups wait with no sync folder, so a [Restore] brings them back; or backups go on ([Resumed]).
 */
enum class NoticeKind { ReadBack, Restore, Resumed }

/** The section a picked folder belongs to. */
enum class FolderKind { Sync, Backup }

/**
 * Why the last restore failed: a file that is not a backup (its [name]), a backup that could not be read or merged, or
 * one newer than this device's clock ([ClockBehind]: the date and time are to be checked first).
 */
sealed interface RestoreFailure {
    data class NotBackup(val name: String) : RestoreFailure
    data object Unreadable : RestoreFailure
    data object ClockBehind : RestoreFailure
}

/**
 * What Settings shows (docs/design/settings.md). The folders by their names ([syncFolderName], [backupFolderName]),
 * null while none is picked; the sync's [sync] status; the last backup ([lastBackupMillis]) and whether the last try
 * failed ([backupFailure]); the stored [language] choice (null: the device's, [deviceLanguage]). [notice] is the
 * recovery note's state, null when not due or hidden for every kept file; [resumedBy] how backups went on, null while
 * they wait. [pickFailed]: the section where a picked folder was not taken, because it could not be opened or, when
 * [pickClash], because it is the other section's folder, inside it or holding it; [restoring] while a restore runs,
 * [restoreFailure] after one failed; [askingStartBackups] while the "Start backups now?" question is open.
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
    val pickClash: FolderClash? = null,
    /** The recovery's state has been read at least once: until then [notice] says nothing either way. */
    val recoveryKnown: Boolean = false,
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
    val pickClash: FolderClash? = null,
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
    private val deviceLanguage: StateFlow<AppLanguage> = MutableStateFlow(AppLanguage.EN),
    private val onBackupsStarted: () -> Unit = {},
) {
    private val recovery = MutableStateFlow<RecoveryState?>(null)
    private val local = MutableStateFlow(Local())
    private val names = HashMap<String, String>()

    val state: StateFlow<SettingsState> = combine(settings.settings, sync.status, recovery, local, deviceLanguage) { s, status, r, l, device ->
        derive(s, status, r, l, device)
    }.stateIn(scope, SharingStarted.Eagerly, derive(settings.settings.value, sync.status.value, null, Local(), deviceLanguage.value))

    private val _trashCount = MutableStateFlow<Int?>(null)

    /** How many items the trash holds, for the row "Trash" (decision 16); null until read. */
    val trashCount: StateFlow<Int?> = _trashCount

    private val _fieldsCount = MutableStateFlow<Pair<Int, Int>?>(null)

    /** How many fields there are, your own and the Inventory presets, for the row "Fields"; null until read. */
    val fieldsCount: StateFlow<Pair<Int, Int>?> = _fieldsCount

    init {
        scope.launch {
            app.changes(FIELD_DEF).collectLatest {
                try {
                    val defs = app.fields.allDefs()
                    _fieldsCount.value = defs.count { !it.ofModule } to defs.count { it.presetModule == Presets.INVENTORY }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The last count stays; the next change reads again.
                }
            }
        }
        scope.launch {
            app.changes(OWN_LOG_TABLE).collect { readRecovery() }
        }
        scope.launch {
            app.changes(ITEM).collectLatest {
                try {
                    // As the Trash lists them: one whose days are over waits, unlisted, for the next sync to purge it.
                    _trashCount.value = app.inventory.trashCount(Clock.System.now().toEpochMilliseconds())
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The last count stays; the next change reads again.
                }
            }
        }
    }

    private suspend fun readRecovery() {
        val read = try {
            app.recovery()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return // The last state stays; the next change reads again.
        }
        // Marks for kept files no longer there go: a later damage can reuse the name, and must not find the note
        // hidden or backups marked as started for it.
        val kept = read.keptFiles.toSet()
        val s = settings.settings.value
        // Only from a listing that worked: a folder that could not be listed says nothing about which files are gone.
        if (read.keptFilesListed && (!kept.containsAll(s.dismissedNotices) || !kept.containsAll(s.backupsStartedFor))) {
            try {
                settings.update {
                    it.copy(dismissedNotices = it.dismissedNotices intersect kept, backupsStartedFor = it.backupsStartedFor intersect kept)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Tried again at the next read.
            }
        }
        recovery.value = read
    }

    private fun nameOf(ref: String): String = synchronized(names) {
        names.getOrPut(ref) { runCatching { files.displayName(ref) }.getOrDefault(ref) }
    }

    private fun derive(s: Settings, status: SyncStatus, r: RecoveryState?, l: Local, device: AppLanguage): SettingsState {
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
            pickClash = l.pickClash.takeIf { l.pickFailed != null },
            restoring = l.restoring,
            recoveryKnown = r != null,
            // A restore's failure is about the hold: it goes with it.
            restoreFailure = l.restoreFailure.takeIf { notice?.backupsHeld == true },
            // The question goes with the hold it asks about.
            askingStartBackups = l.asking && notice?.backupsHeld == true,
            deviceLanguage = device,
        )
    }

    /**
     * Runs [block] in the screen's scope. Nothing it throws ends the app (settings that cannot be written, a scheduler
     * not ready): the screen says what the record has a line for (a pick, a restore), and the rest ends quietly.
     */
    fun launch(block: suspend SettingsModel.() -> Unit): Job = scope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Nothing to say beyond what the block said; the screen shows the settings as they are.
        }
    }

    /**
     * The folder picker; a folder that can be opened becomes the sync folder and is synced at once, and what was said
     * of the last folder goes. One that cannot be opened, or settings that cannot be written, is said in the section
     * (`pickFolderFailed`), and the folder stays as it was. Nothing picked changes nothing.
     */
    suspend fun pickSyncFolder() {
        val ref = pickOpenable(FolderKind.Sync) ?: return
        val before = settings.settings.value.syncFolder
        if (!store(FolderKind.Sync) { it.copy(syncFolder = ref) }) return letGo(ref)
        if (before != ref) sync.forget()
        letGo(before)
        sync.syncNow()
    }

    /** Stop syncing (decision 7): the setting is cleared; the folder and its files stay as they are. */
    suspend fun clearSyncFolder() {
        local.update { it.copy(pickFailed = null, pickClash = null) }
        val before = settings.settings.value.syncFolder
        settings.update { it.copy(syncFolder = null) }
        sync.forget()
        letGo(before)
    }

    /** As [pickSyncFolder], for the backup folder: the daily backup is then scheduled, its first one at once. */
    suspend fun pickBackupFolder() {
        val ref = pickOpenable(FolderKind.Backup) ?: return
        val before = settings.settings.value.backupFolder
        // Another folder starts with no backup in it, and none failing: the last one made is in the old folder.
        val stored = store(FolderKind.Backup) {
            if (it.backupFolder == ref) it.copy(backupFailedMillis = null)
            else it.copy(backupFolder = ref, backupFailedMillis = null, lastBackupMillis = null)
        }
        if (!stored) return letGo(ref)
        letGo(before)
        tell { onBackupFolderChanged(ref) }
    }

    /** Stop backups (decision 7): the setting is cleared and the daily backup cancelled; the backups made stay. */
    suspend fun clearBackupFolder() {
        local.update { it.copy(pickFailed = null, pickClash = null) }
        val before = settings.settings.value.backupFolder
        settings.update { it.copy(backupFolder = null, backupFailedMillis = null) }
        letGo(before)
        tell { onBackupFolderChanged(null) }
    }

    /** Stores [change]; settings that cannot be written are said in [kind]'s section (false). */
    private suspend fun store(kind: FolderKind, change: (Settings) -> Settings): Boolean = try {
        settings.update(change)
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        local.update { it.copy(pickFailed = kind, pickClash = null) }
        false
    }

    /** [ref], once neither the sync nor the backup folder, is let go of (the phone's kept grant). */
    private fun letGo(ref: String?) {
        if (ref == null) return
        val now = settings.settings.value
        // Only an identical reference shares the grant: a folder inside another has its own.
        if (ref != now.syncFolder && ref != now.backupFolder) runCatching { files.release(ref) }
    }

    /** Tells the platform; one that fails (a scheduler not ready) is not the screen's to show. */
    private fun tell(call: () -> Unit) {
        try {
            call()
        } catch (_: Exception) {
            // The setting is stored: the phone schedules again at the next start, Windows backs up at the next check.
        }
    }

    private suspend fun pickOpenable(kind: FolderKind): String? {
        val ref = try {
            files.pickFolder()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            local.update { it.copy(pickFailed = kind, pickClash = null) }
            return null
        } ?: return null
        // The sync folder is never the backup folder, nor inside it or holding it (either way round): every device
        // would carry every backup.
        val current = settings.settings.value
        val other = if (kind == FolderKind.Sync) current.backupFolder else current.syncFolder
        val clash = other?.let { runCatching { files.clash(ref, it) }.getOrElse { if (ref == other) FolderClash.Same else null } }
        if (clash != null) {
            local.update { it.copy(pickFailed = kind, pickClash = clash) }
            // Its access is the other section's only when it is the very same reference.
            letGo(ref)
            return null
        }
        val opens = try {
            files.folder(ref).list("")
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        local.update { it.copy(pickFailed = if (opens) null else kind, pickClash = null) }
        // The picker kept access to it (the phone's grant): a folder not taken lets it go.
        if (!opens) letGo(ref)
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
                // Picked, but its bytes cannot be read (a locked file, a provider gone).
                local.update { it.copy(restoreFailure = RestoreFailure.Unreadable) }
                return null
            } ?: return null
            local.update { it.copy(restoring = true, restoreFailure = null) }
            return try {
                app.restore(picked.source)
            } catch (e: CancellationException) {
                throw e
            } catch (_: IllegalArgumentException) {
                // Restoring ends in the same update the failure is said, so no state shows both at once. A file named
                // as a backup is one that was damaged or cut short, not some other file.
                val failure = if (isBackupFileName(picked.name)) RestoreFailure.Unreadable else RestoreFailure.NotBackup(picked.name)
                local.update { it.copy(restoring = false, restoreFailure = failure) }
                null
            } catch (_: BackupAheadOfClockException) {
                local.update { it.copy(restoring = false, restoreFailure = RestoreFailure.ClockBehind) }
                null
            } catch (_: Exception) {
                local.update { it.copy(restoring = false, restoreFailure = RestoreFailure.Unreadable) }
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
     * files, so the note says backups started from what this device has now, and with a backup folder set a backup is
     * made at once ([onBackupsStarted]). Earlier changes are still read back. Nothing when the hold has already ended
     * (a restore just ended it: the note keeps saying so).
     */
    suspend fun startBackups() {
        local.update { it.copy(asking = false) }
        val now = app.recovery()
        if (!now.backupsHeld) {
            readRecovery()
            return
        }
        // Marked first, so no reading of the ended hold finds it unmarked ("restored"); the names this call added go
        // again when it did not end the hold (a restore ended it first, or it failed).
        var added = emptySet<String>()
        settings.update {
            added = now.keptFiles.toSet() - it.backupsStartedFor
            it.copy(backupsStartedFor = it.backupsStartedFor + added)
        }
        val ended = try {
            app.startBackups()
        } catch (e: Exception) {
            unmark(added)
            readRecovery()
            throw e
        }
        if (!ended) unmark(added)
        readRecovery()
        if (ended && settings.settings.value.backupFolder != null) tell(onBackupsStarted)
    }

    /** Takes back the started-backups marks [names] this call added; one that cannot be written stays (said as started). */
    private suspend fun unmark(names: Set<String>) {
        if (names.isEmpty()) return
        try {
            settings.update { it.copy(backupsStartedFor = it.backupsStartedFor - names) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The next damage's own read drops marks for files that are gone; this one stays meanwhile.
        }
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
