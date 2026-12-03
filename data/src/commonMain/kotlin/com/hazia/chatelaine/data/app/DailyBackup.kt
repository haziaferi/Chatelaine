package com.hazia.chatelaine.data.app

import com.hazia.chatelaine.data.backup.BackupSchedule
import com.hazia.chatelaine.data.backup.isBackupTag
import com.hazia.chatelaine.data.backup.newBackupTag
import com.hazia.chatelaine.data.sync.SyncFolder
import kotlinx.coroutines.CancellationException

/**
 * The daily backup check (R60): [AppData.backup] into the backup folder
 * of [settings], opened through [folderOf], when one is set and a day has passed since the last backup
 * ([BackupSchedule.due]) or the last try failed, or whenever [force]. Only a backup made records [now] as the last one, so a device that was
 * off for days makes one at start, and one held after a recovery is tried again next time. Returns its name, or null
 * when none was made. A backup that throws (the folder gone, its permission withdrawn) records [now] as
 * [Settings.backupFailedMillis] (the first failure's time, kept through retries), which Settings shows, and the error
 * goes on to the caller, which retries; the next one made clears it. The backup is named with this install's
 * [Settings.backupTag], made here the first time one is needed: kept with the settings, outside the database, so a
 * database made anew after damage keeps it (R61).
 */
suspend fun backupIfDue(app: AppData, settings: SettingsStore, folderOf: (String) -> SyncFolder, now: Long, force: Boolean = false): String? {
    val current = settings.settings.value
    val folder = current.backupFolder ?: return null
    // A recorded failure makes it due, so a forced backup that failed (a folder just picked) is tried again at the
    // next check even with a good backup under a day old.
    if (!force && current.backupFailedMillis == null && !BackupSchedule.due(current.lastBackupMillis, now)) return null
    // A stored tag of another shape (edited by hand, damaged) would not be pruned as this device's: a new one is made.
    val tag = current.backupTag?.takeIf(::isBackupTag)
        ?: settings.update { it.copy(backupTag = it.backupTag?.takeIf(::isBackupTag) ?: newBackupTag()) }.backupTag
    val name = try {
        app.backup(folderOf(folder), now, tag)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Only for the folder that failed: one picked meanwhile starts without the failure.
        settings.update { if (it.backupFolder == folder) it.copy(backupFailedMillis = it.backupFailedMillis ?: now) else it }
        throw e
    } ?: return null
    // Credited only to the folder it was made in: one picked meanwhile gets its own.
    settings.update { if (it.backupFolder == folder) it.copy(lastBackupMillis = now, backupFailedMillis = null) else it }
    return name
}
