package com.hazia.chatelaine.data.app

import com.hazia.chatelaine.data.Devices
import com.hazia.chatelaine.data.Fields
import com.hazia.chatelaine.data.History
import com.hazia.chatelaine.data.Inventory
import com.hazia.chatelaine.data.Photos
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.sync.ImportReport
import com.hazia.chatelaine.data.sync.SyncFolder
import kotlinx.coroutines.flow.Flow

/**
 * One device's data as the app uses it: the database behind [inventory], [fields] and [history], its folder sync,
 * photo files and backups. One per process (`LocalAppData.shared`).
 */
interface AppData {
    /** This device's sync identity; a new one after a recovery (`renewDeviceIdIfRecovered`). */
    val deviceId: String
    val inventory: Inventory
    val fields: Fields
    val history: History

    /** The devices that write to this inventory, by kind (R52's "where from"). */
    val devices: Devices

    /** The photos with their files: a picture taken in is stored and recorded in one call. */
    val photos: Photos

    /**
     * Emits once at start, then after each commit that touches one of [tables] (by their table names); with the photos'
     * table among them, also when a photo's file has come in, which no table tells.
     */
    fun changes(vararg tables: String): Flow<Unit>

    /**
     * Exports, imports and exchanges photo files with [folder], until an import changes nothing, at most ten rounds;
     * returns the rounds.
     */
    suspend fun sync(folder: SyncFolder): Int

    /** Rows and purges waiting to be exported: what the next sync would write. */
    suspend fun pendingExport(): Int

    /**
     * Today's backup in [folder], named with this install's [tag] (`Settings.backupTag`; null: an untagged name), the
     * last seven of this device kept and other devices' left alone; its name, or null while a database made anew after
     * a corrupt one has neither read its own log back nor had a backup restored.
     */
    suspend fun backup(folder: SyncFolder, now: Long, tag: String? = null): String?

    /** Merges the backup in [zip] as a peer's changes (R61); [zip] is read as a stream, twice. */
    suspend fun restore(zip: ByteSource): ImportReport

    /**
     * Ends the backup hold after a recovery without a restore (settings.md decision 4, "Start backups"): backups go on
     * from what this device has now. Only the hold ends: the wait for the own log stays, so earlier changes that arrive
     * later are still read back. Nothing when backups are not held. True when this call ended the hold (checked under
     * the import lock, so a restore that ended it first makes this false).
     */
    suspend fun startBackups(): Boolean

    suspend fun recovery(): RecoveryState
}

/**
 * Where a recovery stands. [keptFiles] are the unopenable database files kept beside the database (R50), whose
 * presence alone makes the recovery notice [due], also after a crash that left the database unmarked;
 * [waitingForOwnLog] while the database made anew has not read its old log back; [backupsHeld] while backups wait for
 * that log or for a restored backup. [keptFilesListed] is false when the database's folder could not be listed:
 * [keptFiles] is then empty for want of knowing, not because none is there.
 */
data class RecoveryState(
    val keptFiles: List<String>,
    val waitingForOwnLog: Boolean,
    val backupsHeld: Boolean,
    val keptFilesListed: Boolean = true,
) {
    val due: Boolean get() = keptFiles.isNotEmpty()
}
