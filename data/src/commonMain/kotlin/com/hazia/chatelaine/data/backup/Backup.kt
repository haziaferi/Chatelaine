package com.hazia.chatelaine.data.backup

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.hazia.chatelaine.core.sync.HybridClock
import com.hazia.chatelaine.core.sync.Merger
import com.hazia.chatelaine.core.sync.Row
import com.hazia.chatelaine.data.ASK_GROUPS
import com.hazia.chatelaine.data.ChatelaineDatabase
import com.hazia.chatelaine.data.KEEP_LOSER_GROUPS
import com.hazia.chatelaine.data.LocalWrites
import com.hazia.chatelaine.data.blob.BlobName
import com.hazia.chatelaine.data.blob.BlobStore
import com.hazia.chatelaine.data.blob.isIntact
import com.hazia.chatelaine.data.io.ByteInput
import com.hazia.chatelaine.data.io.ByteOutput
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.bytesInput
import com.hazia.chatelaine.data.sync.ImportLock
import com.hazia.chatelaine.data.sync.ImportReport
import com.hazia.chatelaine.data.sync.LineGuard
import com.hazia.chatelaine.data.sync.PlainLines
import com.hazia.chatelaine.data.sync.PurgeRecord
import com.hazia.chatelaine.data.sync.RecordCodec
import com.hazia.chatelaine.data.sync.RecordImport
import com.hazia.chatelaine.data.sync.RowRecord
import com.hazia.chatelaine.data.sync.StagedStore
import com.hazia.chatelaine.data.sync.SyncFolder
import com.hazia.chatelaine.data.sync.TEMP_PREFIX
import com.hazia.chatelaine.data.sync.backupRestored
import com.hazia.chatelaine.data.sync.completeLines
import com.hazia.chatelaine.data.sync.plus
import com.hazia.chatelaine.data.sync.repairParentCycles
import com.hazia.chatelaine.data.sync.rereadOwnLog
import com.hazia.chatelaine.data.sync.stamp
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.random.Random
import kotlin.time.Instant

/** One entry of a backup zip: its [name], and its bytes as a stream opened when the entry is written (null: left out). */
class ArchiveEntry(val name: String, val open: () -> ByteInput?)

/** What [BackupArchive.index] reads of a backup zip: the two record files, and the photo hashes it holds. */
class ArchiveIndex(val records: ByteArray?, val purges: ByteArray?, val blobs: List<String>)

/**
 * The zip of a backup: `records.jsonl`, `purges.jsonl` and `blobs/<hash>`, read and written as streams, so photo files
 * never sit in memory together. Platform code.
 */
interface BackupArchive {
    /** Writes the zip of [entries], in their order, to [out]; one entry's bytes are read at a time. */
    fun pack(out: ByteOutput, entries: List<ArchiveEntry>)

    /**
     * Reads [source] once, keeping the record files and the names of its photo entries; null when it is not a complete
     * zip, or holds an entry a backup does not.
     */
    fun index(source: ByteSource): ArchiveIndex?

    /**
     * Reads [source] again and hands each photo entry to [each] as a stream, one at a time. An entry that turns out
     * damaged while it is read is skipped; [each] decides what an undamaged one holds.
     */
    fun eachBlob(source: ByteSource, each: (hash: String, ByteInput) -> Unit)
}

/** What [Backup.rollBack] did: groups written back, and values skipped for a parent that is gone or an owner that was purged. */
data class RollBackReport(val written: Int, val missingParent: Int, val purgedOwner: Int)

/**
 * A restore refused before anything was written: the backup holds records stamped more than a day past this device's
 * clock ([LineGuard]). Applied, they would win every later edit; the clock is to be set right first.
 */
class BackupAheadOfClockException(message: String) : IllegalStateException(message)

/** A new device tag for backup names: 6 lowercase base-36 characters, made once per install (`Settings.backupTag`). */
fun newBackupTag(random: Random = Random.Default): String {
    val alphabet = "0123456789abcdefghijklmnopqrstuvwxyz"
    return String(CharArray(6) { alphabet[random.nextInt(alphabet.length)] })
}

/** [tag] has a backup tag's shape: 6 lowercase base-36 characters, as [newBackupTag] makes them. */
fun isBackupTag(tag: String): Boolean = TAG.matches(tag)

private val TAG = Regex("[0-9a-z]{6}")

/** A backup's file name: its date, and the tag of the device that made it, if any. */
private val BACKUP_NAME = Regex("""chatelaine-backup-(\d{4}-\d{2}-\d{2})(?:-([0-9a-z]{6}))?\.zip""")

/** [name] is named as a backup is, with or without a device tag (`chatelaine-backup-2026-11-30-k3x9q2.zip`). */
fun isBackupFileName(name: String): Boolean = BACKUP_NAME.matches(name)

/**
 * Backup, export, restore and roll back (R60, R61).
 *
 * A backup is one zip, `chatelaine-backup-YYYY-MM-DD-<tag>.zip`: the date of `now` on this device's calendar, as the
 * person reads it, and this install's tag ([newBackupTag]), so devices that share one backup folder never take each
 * other's places among the kept seven. Without a tag (the debug harness, backups made before tags) the name is
 * `chatelaine-backup-YYYY-MM-DD.zip`. It holds
 * - `records.jsonl`: every row of every synced table as one [RecordCodec] line with all its groups and their sync
 *   stamps, parents before children, the very lines a sync folder holds;
 * - `purges.jsonl`: the purge registry, as [RecordCodec] purge lines;
 * - `blobs/<sha256>`: the photo file of each hash a photo row names, when this device holds it undamaged (stored,
 *   not deflated).
 *
 * The manual export is [write] to a folder the user picks; the daily backup is [daily]: [write], then [prune].
 *
 * [restore] merges the zip like a peer's lines ([RecordImport], the path a sync import takes), so what was edited
 * after the backup survives it; [rollBack] is the deliberate way back to the backup's values.
 *
 * [write], [restore] and [rollBack] share [importLock] with `FolderSync`, so none runs during an import or export.
 * The zip is written and read as a stream: the record files are held in memory, the photo files one at a time.
 *
 * @param archive packs the entries into a zip (`ZipBackup`).
 * @param wallMillis this device's wall clock in epoch milliseconds, against which [restore] checks stamps.
 * @param afterImport runs at the end of every [restore], as `FolderSync`'s step of that name does after an import.
 * @param importLock the database's one lock for imports; pass the one given to its `FolderSync`.
 */
class Backup(
    private val db: ChatelaineDatabase,
    private val blobs: BlobStore,
    private val clock: HybridClock,
    private val archive: BackupArchive,
    private val wallMillis: () -> Long,
    private val afterImport: suspend () -> Unit = {},
    private val importLock: ImportLock = ImportLock(),
) {
    private val dao = db.syncDao()
    private val writes = LocalWrites(db, clock)
    private val tables = writes.tables
    private val importer = RecordImport(db, tables, clock, Merger(clock, ASK_GROUPS, KEEP_LOSER_GROUPS), PlainLines, wallMillis)

    /** A test seam: runs inside [write]'s snapshot after each table is read, with its name. */
    internal var afterTableRead: suspend (String) -> Unit = {}

    /**
     * Writes the backup of everything held now to [target] as `chatelaine-backup-<date of [now]>-<[tag]>.zip` (no tag:
     * `chatelaine-backup-<date>.zip`) and returns its name; null, and nothing written, while a database made anew after
     * a corrupt one has not read its own folder files back nor had a backup restored (`OwnLogEntity.backupsHeld`, kept
     * in the database): it would miss what those hold, and seven such days would rotate out every good backup. Rows,
     * purges and photo hashes are read in one transaction, so the backup is one moment of the database; the photo
     * files are read after it. The file takes its name only through [SyncFolder.replace], so a crash leaves the old
     * file of that name or the whole new one; temp files an earlier crash left in [target] are deleted first, this
     * device's and untagged ones only (another device sharing the folder may be writing its own).
     * Writing on the same day again replaces the day's file.
     */
    suspend fun write(target: SyncFolder, now: Long, tag: String? = null): String? = importLock.mutex.withLock {
        if (dao.ownLog()?.backupsHeld == true) return@withLock null
        target.list("").filter { it.startsWith(TEMP_PREFIX) && isOwn(it.removePrefix(TEMP_PREFIX), tag) }
            .forEach { target.delete(it) }

        val rows = StringBuilder()
        val purges = StringBuilder()
        val hashes = db.useWriterConnection { connection ->
            connection.immediateTransaction {
                for ((name, table) in tables) {
                    for (row in table.all()) rows.append(RecordCodec.encode(RowRecord(row))).append('\n')
                    afterTableRead(name)
                }
                for (p in dao.purges().sortedBy { it.id }) purges.append(RecordCodec.encode(PurgeRecord(p.id, p.stamp()))).append('\n')
                db.photoDao().photoHashes()
            }
        }
        val records = rows.toString().encodeToByteArray()
        val purged = purges.toString().encodeToByteArray()
        val entries = mutableListOf(ArchiveEntry(RECORDS) { bytesInput(records) }, ArchiveEntry(PURGES) { bytesInput(purged) })
        // A photo is read twice, once to check it and once into the zip, so a damaged one is left out and only one
        // photo's bytes are ever in flight.
        for (hash in hashes.filter { BlobName.isValid(it) }.sorted()) {
            if (blobs.isIntact(hash)) entries += ArchiveEntry("$BLOBS$hash") { blobs.open(hash) }
        }
        val name = fileName(now, tag)
        target.replaceWith(name) { out -> archive.pack(out, entries) }
        name
    }

    /**
     * Deletes all but the newest [keep] of this device's backups in [target]: those tagged [tag], and untagged ones
     * (made before tags, or by the debug harness), newest by the date in the name; [protect], the file just written,
     * is never deleted even when its date sorts oldest (it takes one of the [keep] places). Another device's backups
     * (another tag), sync-tool conflict copies and other files are left alone. A file already gone (another prune of
     * the same set, such as the phone's one-off backup beside its daily one) is no failure.
     */
    fun prune(target: SyncFolder, keep: Int = 7, protect: String? = null, tag: String? = null) {
        require(keep >= 1) { "keep at least one backup" }
        // By date, newest first; on one date the tagged name (the longer) before the untagged one.
        val names = target.list("").filter { isOwn(it, tag) }
            .sortedWith(compareByDescending<String> { dateOf(it) }.thenByDescending { it.length })
        val others = names.filter { it != protect }
        val room = if (protect != null && protect in names) keep - 1 else keep
        others.drop(room).forEach { name ->
            try {
                target.delete(name)
            } catch (e: Exception) {
                if (target.size(name) != null) throw e
            }
        }
    }

    /** [write], then [prune], both as [tag]'s: what the daily backup does. Null when [write] made none. */
    suspend fun daily(target: SyncFolder, now: Long, keep: Int = 7, tag: String? = null): String? =
        write(target, now, tag)?.also { prune(target, keep, protect = it, tag = tag) }

    /**
     * Merges the backup in [zip] into this database as a peer's changes: per group the newer stamp wins, and a version
     * that loses is kept in History, so an edit made after the backup survives, here and, through sync, on every
     * device. Rows the backup lacks are kept. A row purged here stays purged unless the backup holds a newer edit of
     * it. Photo files the backup holds and this device lacks are stored first, one at a time as [zip] is read again,
     * each checked against its hash. A database made anew after a corrupt one backs up again once a restore is done
     * (`SyncDao.backupRestored`).
     *
     * @throws IllegalArgumentException when [zip] is not a complete backup.
     * @throws BackupAheadOfClockException before anything is written, when a record is stamped more than a day past
     *   this device's clock ([LineGuard]): applied, it would win every later edit; fix the clock and restore again.
     */
    suspend fun restore(zip: ByteSource): ImportReport = importLock.mutex.withLock {
        val index = indexOf(zip)
        val lines = completeLines(index.purges!!, 0) + completeLines(index.records!!, 0)
        val wall = wallMillis()
        val ahead = lines.count { line -> importer.readable(line.text)?.let { LineGuard.isAhead(it, wall) } == true }
        if (ahead > 0) {
            throw BackupAheadOfClockException(
                "the backup holds $ahead records stamped more than a day ahead of this device's clock; set the clock right and restore again",
            )
        }
        // What this device holds whole is found from its own file names; the zip's names are only compared with them.
        val inZip = index.blobs.toSet()
        val held = blobs.list().filter { it in inZip && blobs.isIntact(it) }.toSet()
        if (inZip.any { it !in held }) {
            archive.eachBlob(zip) { hash, input -> if (hash !in held) blobs.writeFrom(hash, input) }
        }
        importer.undidPurge = false
        var report = importer.merge(lines, path = null, from = 0)
        if (importer.undidPurge) {
            // A purge taken back: rows under it went with it here, and are in the same backup. Read it all again, and
            // every folder file on the next import, this device's own too, as FolderSync does.
            val again = importer.merge(lines, path = null, from = 0)
            report = ImportReport(report.changed + again.changed, again.skipped, again.waiting)
            dao.clearReads()
            dao.rereadOwnLog()
        }
        report = report + importer.retryWaiting()
        importer.finish(writes)
        dao.backupRestored()
        afterImport()
        report
    }

    /**
     * Brings the backup's values back as new local edits: each group whose value in [zip] differs from the one held
     * now is written with a fresh stamp (so it wins on every device), and the value it replaced goes to History, from
     * where it can be restored. One transaction.
     *
     * Not undone by this: rows that exist now and not in the backup are left alone, not deleted; a row purged since
     * the backup is not brought back; a value is skipped when it names a row that is gone (a parent, or a place, tag
     * or kind purged since, [com.hazia.chatelaine.data.sync.RowTable.refs]), or one whose owner was purged (counted in
     * the result). Photo files are not touched.
     *
     * @throws IllegalArgumentException when [zip] is not a complete backup.
     */
    suspend fun rollBack(zip: ByteSource): RollBackReport = importLock.mutex.withLock {
        val backed = rowsOf(indexOf(zip))
        var plan = Plan(emptyList(), 0, 0)
        writes.write({
            plan = planFor(backed)
            plan.edits.groupBy({ it.table }, { it.id })
        }) { store, _ ->
            for (edit in plan.edits) {
                val row = requireNotNull(store.row(edit.id)) { "no ${edit.table} row ${edit.id}" }
                var next = row
                for ((group, values) in edit.groups) {
                    row.groups[group]?.let { store.lost(row, group, it) }
                    next = next.set(group, clock.tick(), values)
                }
                store.put(next)
            }
        }
        // A restored parent can close a cycle with one a peer made since: end it as an import does.
        repairParentCycles(tables, writes)
        RollBackReport(plan.edits.sumOf { it.groups.size }, plan.missingParent, plan.purgedOwner)
    }

    private class RowEdit(val table: String, val id: String, val groups: Map<String, Map<String, Any?>>)

    private class Plan(val edits: List<RowEdit>, val missingParent: Int, val purgedOwner: Int)

    /** The groups of [backed] that differ from the rows held now, for rows still here and not purged, less those left without a parent or an owner. */
    private suspend fun planFor(backed: List<Row>): Plan {
        val ids = backed.map { it.id }.distinct()
        val purged = ids.chunked(StagedStore.CHUNK).flatMap { dao.purges(it) }.map { it.id }.toSet()
        val now = mutableMapOf<String, Row>()
        for ((name, rows) in backed.groupBy { it.table }) {
            rows.map { it.id }.filter { it !in purged }.chunked(StagedStore.CHUNK)
                .forEach { chunk -> tables.getValue(name).load(chunk).forEach { now[it.id] = it } }
        }
        val edits = mutableListOf<RowEdit>()
        var missingParent = 0
        var purgedOwner = 0
        for (row in backed) {
            var held = now[row.id] ?: continue
            val table = tables.getValue(row.table)
            val changed = mutableMapOf<String, Map<String, Any?>>()
            for ((group, theirs) in row.groups) {
                val mine = held.groups[group] ?: continue
                if (mine.values == theirs.values) continue
                val candidate = held.set(group, mine.stamp, theirs.values)
                // A place, parent tag, home or kind the value names that was deleted since is as gone as a parent:
                // the delete moved the row off it (R152). Only ids the value brings back count, not ones held now.
                val named = table.refs(candidate) - table.refs(held).toSet()
                if (table.parents(candidate).any { (t, id) -> tables.getValue(t).load(listOf(id)).isEmpty() } ||
                    (named.isNotEmpty() && dao.purges(named).isNotEmpty())
                ) {
                    missingParent++
                    continue
                }
                val owners = table.owners(candidate)
                if (owners.isNotEmpty() && dao.purges(owners).isNotEmpty()) {
                    purgedOwner++
                    continue
                }
                held = candidate
                changed[group] = theirs.values
            }
            if (changed.isNotEmpty()) edits += RowEdit(row.table, row.id, changed)
        }
        return Plan(edits, missingParent, purgedOwner)
    }

    /** The rows of a backup, in this version's groups, those this version can read (the importer's own reading). */
    private fun rowsOf(index: ArchiveIndex): List<Row> =
        completeLines(index.records!!, 0).mapNotNull { importer.readable(it.text) }.filterIsInstance<RowRecord>().map { it.row }

    /**
     * The record files and photo names of [zip]; refused when it is not a complete backup. A file that cannot be
     * opened at all throws its own error, not this one: it may be a whole backup out of reach.
     */
    private fun indexOf(zip: ByteSource): ArchiveIndex {
        val index = archive.index(zip)
        require(index?.records != null && index.purges != null) { "not a complete Chatelaine backup: it needs $RECORDS and $PURGES" }
        return index
    }

    private fun fileName(now: Long, tag: String?): String {
        val date = Instant.fromEpochMilliseconds(now).toLocalDateTime(TimeZone.currentSystemDefault()).date
        return if (tag == null) "$FILE_PREFIX$date.zip" else "$FILE_PREFIX$date-$tag.zip"
    }

    private companion object {
        const val RECORDS = "records.jsonl"
        const val PURGES = "purges.jsonl"
        const val BLOBS = "blobs/"
        const val FILE_PREFIX = "chatelaine-backup-"

        val NAME = BACKUP_NAME

        /** [name] is a backup this device keeps among its seven: tagged [tag], or untagged. */
        fun isOwn(name: String, tag: String?): Boolean {
            val m = NAME.matchEntire(name) ?: return false
            val its = m.groupValues[2]
            return its.isEmpty() || its == tag
        }

        fun dateOf(name: String): String = NAME.matchEntire(name)?.groupValues?.get(1).orEmpty()
    }
}
