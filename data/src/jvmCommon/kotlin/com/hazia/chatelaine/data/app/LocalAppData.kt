package com.hazia.chatelaine.data.app

import com.hazia.chatelaine.core.sync.HybridClock
import com.hazia.chatelaine.data.ChatelaineDatabase
import com.hazia.chatelaine.data.DEVICE_ID_DIR
import com.hazia.chatelaine.data.DatabaseOpen
import com.hazia.chatelaine.data.Fields
import com.hazia.chatelaine.data.Devices
import com.hazia.chatelaine.data.History
import com.hazia.chatelaine.data.Inventory
import com.hazia.chatelaine.data.PHOTO
import com.hazia.chatelaine.data.Photos
import com.hazia.chatelaine.data.KeptFile
import com.hazia.chatelaine.data.LocalWrites
import com.hazia.chatelaine.data.UNOPENABLE_SUFFIX
import com.hazia.chatelaine.data.backup.Backup
import com.hazia.chatelaine.data.backup.ZipBackup
import com.hazia.chatelaine.data.blob.BlobStore
import com.hazia.chatelaine.data.blob.BlobSync
import com.hazia.chatelaine.data.blob.DirectoryBlobStore
import com.hazia.chatelaine.data.clearOwedId
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.renewDeviceIdIfRecovered
import com.hazia.chatelaine.data.sync.FolderSync
import com.hazia.chatelaine.data.sync.ImportLock
import com.hazia.chatelaine.data.sync.ImportReport
import com.hazia.chatelaine.data.sync.PlainLines
import com.hazia.chatelaine.data.sync.SyncFolder
import com.hazia.chatelaine.data.sync.backupRestored
import com.hazia.chatelaine.data.sync.loadClock
import com.hazia.chatelaine.data.sync.markRecovered
import com.hazia.chatelaine.data.syncedTables
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import java.io.File

/**
 * The unopenable database files kept beside [dbFile] (R50): the names in its folder that start with
 * `<name>.unopenable`, sorted. What the recovery notice keys on. Null when the folder could not be listed (gone,
 * unreadable): "none" told from "unknown".
 */
fun keptFilesBesideOrNull(dbFile: File): List<String>? {
    val prefix = "${dbFile.name}$UNOPENABLE_SUFFIX"
    val files = dbFile.absoluteFile.parentFile?.listFiles { f -> f.name.startsWith(prefix) } ?: return null
    return files.map { it.name }.sorted()
}

/** [keptFilesBesideOrNull] with each file's size and time, as the device id renewal tells one kept file from another. */
fun keptFileRecordsBeside(dbFile: File): List<KeptFile> {
    val prefix = "${dbFile.name}$UNOPENABLE_SUFFIX"
    val files = dbFile.absoluteFile.parentFile?.listFiles { f -> f.name.startsWith(prefix) }.orEmpty()
    return files.sortedBy { it.name }.map { KeptFile(it.name, it.length(), it.lastModified()) }
}

/**
 * The app's data on this device: the database [dbFile], its device id in `identity/` and its photo files in `photos/`
 * under [filesDir], one clock resumed from the database, and one [ImportLock] shared by the folder sync and the
 * backup, so an import and a restore never overlap. The app opens it once per process, through [shared].
 */
class LocalAppData private constructor(
    private val db: ChatelaineDatabase,
    private val dbFile: File,
    private val identityDir: File,
    override val deviceId: String,
    private val clock: HybridClock,
    private val photoFiles: BlobStore,
    private val wallMillis: () -> Long,
) : AppData, AutoCloseable {
    private val writes = LocalWrites(db, clock)
    override val inventory = Inventory(db, writes)
    override val fields = Fields(db, writes)
    override val history = History(db, writes)
    override val devices = Devices(db, writes)
    override val photos = Photos(db, inventory, photoFiles)
    private val lock = ImportLock()
    private val backups = Backup(db, photoFiles, clock, ZipBackup, wallMillis, importLock = lock)
    private var current: Pair<SyncFolder, FolderSync>? = null

    /** Counts the photo files synced in, and the backups restored, which bring some too. */
    private val filesIn = MutableStateFlow(0)

    override fun changes(vararg tables: String): Flow<Unit> {
        val commits = db.invalidationTracker.createFlow(*tables)
        return if (PHOTO in tables) combine(commits, filesIn) { _, _ -> } else commits.map { }
    }

    override suspend fun sync(folder: SyncFolder): Int {
        // One FolderSync per folder; what it read, and whether the own log is still to be read back, is in the database.
        val s = current?.takeIf { it.first === folder }?.second ?: FolderSync(
            db, folder, deviceId, clock, db.syncedTables(), PlainLines, wallMillis, importLock = lock,
        ).also { current = folder to it }
        var rounds = 0
        // An export that fails (a file of the own log that would not open) still lets the round read the peers' files;
        // the failure is said once the rounds end, and the outbox keeps the lines for the next sync.
        var exportFailure: Exception? = null
        do {
            rounds++
            try {
                s.export()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (exportFailure == null) exportFailure = e
            }
            val changed = s.import().changed
            BlobSync(db, folder, photoFiles, onStored = { filesIn.update { it + 1 } }, wallMillis).exchange()
        } while (changed > 0 && rounds < MAX_ROUNDS)
        exportFailure?.let { throw it }
        // Items whose days in the trash, and the 7 more a folder gives, are over, here or on a peer whose trash this sync
        // brought in; the next sync carries the purge out (R152).
        inventory.purgeExpiredTrash(wallMillis(), withFolder = true)
        // The read-back ended: should the database be corrupted before the next start, a renewal waits for this id's
        // log, not for an older one already read.
        if (db.syncDao().ownLog() == null) clearOwedId(identityDir)
        return rounds
    }

    override suspend fun pendingExport(): Int = db.syncDao().outboxCount()

    override suspend fun backup(folder: SyncFolder, now: Long, tag: String?): String? = backups.daily(folder, now, tag = tag)

    override suspend fun restore(zip: ByteSource): ImportReport = try {
        backups.restore(zip)
    } finally {
        // Also when it failed: the photo files it brought before that are here.
        filesIn.update { it + 1 }
    }

    // Under the import lock, as a backup's check of the hold and a restore's end of it are.
    override suspend fun startBackups(): Boolean = lock.mutex.withLock {
        val held = db.syncDao().ownLog()?.backupsHeld == true
        if (held) db.syncDao().backupRestored()
        held
    }

    override suspend fun recovery(): RecoveryState {
        val ownLog = db.syncDao().ownLog()
        val kept = keptFilesBesideOrNull(dbFile)
        return RecoveryState(
            keptFiles = kept.orEmpty(),
            waitingForOwnLog = ownLog?.recovered == true,
            backupsHeld = ownLog?.backupsHeld == true,
            keptFilesListed = kept != null,
        )
    }

    /** Closes the database; closing the [shared] instance lets the next [shared] call open it anew. */
    override fun close() {
        synchronized(sharedLock) {
            if (sharedOne?.second === this) sharedOne = null
        }
        db.close()
    }

    companion object {
        private const val MAX_ROUNDS = 10
        private val sharedLock = Any()
        private var sharedOne: Pair<File, LocalAppData>? = null

        /**
         * Opens the database through [open] (blocking: call it off the main thread), then takes the device id,
         * renewed when a kept unopenable file beside [dbFile] has no renewal yet and the database has not read its own
         * log back (`renewDeviceIdIfRecovered`), and only then resumes the clock under that id. The trash is not
         * purged here: a restore made on another device may wait in the sync folder, so [sync] purges after it has
         * read it, and with no folder the trash's own screen model does (R152).
         */
        fun open(
            dbFile: File,
            filesDir: File,
            open: () -> DatabaseOpen<ChatelaineDatabase>,
            wallMillis: () -> Long = System::currentTimeMillis,
        ): LocalAppData {
            val db = open().database
            val identityDir = File(filesDir, DEVICE_ID_DIR)
            try {
                val (deviceId, clock) = runBlocking {
                    val id = renewDeviceIdIfRecovered(
                        identityDir,
                        keptFileRecordsBeside(dbFile),
                        ownLogPending = db.syncDao().ownLog() != null,
                        markRecovered = { db.syncDao().markRecovered(it) },
                    )
                    // Resumed from the database: a fresh clock would stamp the next edit below a version already seen
                    // from a peer whose clock runs ahead, and that edit would lose everywhere but here.
                    id to db.syncDao().loadClock(id, wallMillis)
                }
                return LocalAppData(
                    db, dbFile, identityDir, deviceId, clock, DirectoryBlobStore(File(filesDir, "photos").toPath()), wallMillis,
                ).also { app ->
                    // The Inventory module's fields are there from the first start (R45).
                    runBlocking { app.fields.ensureInventoryPresets() }
                }
            } catch (e: Throwable) {
                db.close()
                throw e
            }
        }

        /**
         * The one [LocalAppData] of this process: opened by the first call, the same instance for every later call
         * with the same [dbFile] until it is closed. Another file is refused (`IllegalStateException`): two openers of
         * one database in one process would each hold a clock and an import lock of their own.
         */
        fun shared(dbFile: File, filesDir: File, open: () -> DatabaseOpen<ChatelaineDatabase>): LocalAppData = synchronized(sharedLock) {
            val key = dbFile.absoluteFile
            sharedOne?.let { (file, app) ->
                check(file == key) { "this process already opened ${file.path}; it cannot open ${key.path} too" }
                return app
            }
            LocalAppData.open(dbFile, filesDir, open).also { sharedOne = key to it }
        }
    }
}
