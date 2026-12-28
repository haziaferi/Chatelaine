package com.hazia.chatelaine.data.app

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/**
 * The directory, under the app's files, that holds this device's own settings (`local/settings.json`): the folders
 * picked on this device and the time of its last backup mean nothing elsewhere, so Android's backup rules exclude it.
 */
const val LOCAL_DIR = "local"

/**
 * This device's settings: not synced and not in the database. Folders are as the platform names them (a path, a tree
 * URI). [dismissedNotices] are the kept files the recovery note was hidden for; [backupsStartedFor] the kept files for
 * which backups were started without a restore ("Start backups", settings.md), so the note says which way they went on.
 * [backupFailedMillis] is when the last backup try failed, null once one is made (`backupIfDue`). [backupTag] names
 * this install's backups (`chatelaine-backup-<date>-<tag>.zip`), made once by the first backup: kept here, outside the
 * database, it outlives a database made anew after damage, so the new database prunes the old one's backups as its own.
 * [photoFolder] is the folder the last photo was added from (Windows), where the next one is looked for.
 * [androidLanguage] is the [language] Android and the app last agreed on (R18): which of the two changed since is told by it.
 */
@Serializable
data class Settings(
    val syncFolder: String? = null,
    val backupFolder: String? = null,
    val language: String? = null,
    val lastBackupMillis: Long? = null,
    val dismissedNotices: Set<String> = emptySet(),
    val backupsStartedFor: Set<String> = emptySet(),
    val backupFailedMillis: Long? = null,
    val backupTag: String? = null,
    val photoFolder: String? = null,
    val androidLanguage: String? = null,
)

interface SettingsStore {
    val settings: StateFlow<Settings>

    /** Applies [change] to the settings, stores the result and returns it. */
    suspend fun update(change: (Settings) -> Settings): Settings
}
