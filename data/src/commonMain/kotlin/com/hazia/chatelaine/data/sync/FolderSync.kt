package com.hazia.chatelaine.data.sync

import com.hazia.chatelaine.core.sync.HybridClock
import com.hazia.chatelaine.core.sync.Merger
import com.hazia.chatelaine.data.ASK_GROUPS
import com.hazia.chatelaine.data.ChatelaineDatabase
import com.hazia.chatelaine.data.KEEP_LOSER_GROUPS
import com.hazia.chatelaine.data.LocalWrites
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

/**
 * What one import did: rows and purges it changed, and folder lines it skipped: unreadable, for a table this version
 * lacks (read again once the synced tables change), refused by a table's rules (a photo with two owners, a region
 * outside its photo), or naming a purged parent or owner. [waiting] counts lines set aside because they are stamped
 * too far ahead ([LineGuard]). They are read again on the next import, and a conflict copy holding one is kept until
 * then. (A line that names a parent not here yet is held in the database and retried after every import; it is not
 * counted here.)
 */
data class ImportReport(val changed: Int, val skipped: Int, val waiting: Int = 0)

/**
 * Folder sync (R51): each device writes only `devices/<device>/`, log segments it appends to and, every
 * [snapshotEvery] segments, a snapshot of its whole state that replaces them. It reads every other device's files
 * from where it last stopped, and merges then deletes any conflict copy of a file-sync tool ([ConflictCopies]),
 * wherever it is. No database file is ever in the folder (R53).
 *
 * Every line it writes is a [RecordCodec] record passed through [seal], and every line it reads is opened by it
 * first. A record stamped more than a day past [wallMillis] waits ([LineGuard]).
 *
 * After every import it ends the parent cycles that two devices made together ([repairParentCycles]) and runs
 * [afterImport].
 *
 * Import and export are serialised: neither runs while the other does.
 */
internal class FolderSync(
    private val db: ChatelaineDatabase,
    private val folder: SyncFolder,
    private val device: String,
    private val clock: HybridClock,
    private val tables: Map<String, RowTable>,
    private val seal: LineSeal = PlainLines,
    /** This device's wall clock, in epoch milliseconds: what [LineGuard] measures a stamp against. */
    private val wallMillis: () -> Long,
    private val segmentBytes: Int = 16 * 1024,
    private val snapshotEvery: Int = 64,
    /**
     * Runs after every import and the cycle repair, inside the import's lock: rules that follow from what peers
     * wrote. It runs whether or not this import changed anything, so a step a crash cut short is done next time.
     */
    private val afterImport: suspend () -> Unit = {},
    /** Shared with the database's `Backup`, so an import and a restore never overlap. */
    private val importLock: ImportLock = ImportLock(),
) {
    private val dao = db.syncDao()
    private val writes = LocalWrites(db, clock)
    private val importer = RecordImport(db, tables, clock, Merger(clock, ASK_GROUPS, KEEP_LOSER_GROUPS), seal, wallMillis)

    /**
     * Reads what peers wrote since the last import, and this device's own files too while the database has not read
     * them back ([OwnLogEntity]): so what a database made anew wrote before comes back from the folder even with no
     * peer. When it takes back a purge (a row edited after it), the rows under that row, which the purge took here
     * through the foreign keys, are in files already read: every file, this device's own too, is read again from its
     * start, which the merge takes without change for what it already holds.
     */
    suspend fun import(): ImportReport = importLock.mutex.withLock {
        importer.undidPurge = false
        var report = readFiles()
        if (importer.undidPurge) {
            dao.clearReads()
            dao.rereadOwnLog()
            // The second pass reads every line again: what it skipped or set aside is the import's
            // count, not an addition to the first pass's.
            val again = readFiles()
            report = ImportReport(report.changed + again.changed, again.skipped, again.waiting)
        }
        (report + importer.retryWaiting()).also {
            importer.finish(writes)
            afterImport()
        }
    }

    private suspend fun readFiles(): ImportReport {
        forgetReadsIfTablesChanged()
        val ownLog = dao.ownLog()
        // The log to read back: this device's own, or, after a recovery gave the device a new id, the old id's, which
        // is merged as a peer's files are while the new id's own files are skipped.
        val readBack = ownLog?.previousDevice ?: device
        val readOwn = ownLog != null && readBack == device
        val held = dao.reads().associate { it.path to it.readBytes }
        val present = mutableListOf<String>()
        var report = ImportReport(0, 0)
        var ownFiles = 0
        var ownMissed = false
        for (owner in folder.list(FolderLayout.DEVICES)) {
            val dir = FolderLayout.dir(owner)
            val sizes = folder.sizes(dir)
            val names = sizes.keys
            // A clash in this device's own files means another device writes under the same id: the
            // winning side of the clash is then not this device's writing, so read all of it.
            val shared = owner == device && names.any(ConflictCopies::isCopy)
            for (name in names) {
                val path = "$dir/$name"
                val copy = ConflictCopies.isCopy(name)
                val data = FolderLayout.segmentSeq(name) != null || FolderLayout.snapshotSeq(name) != null
                if (owner == readBack && data) ownFiles++
                if (copy || (data && shared)) {
                    val merged = importer.merge(completeLines(folder.read(path) ?: run { if (owner == readBack) ownMissed = true; null } ?: continue, 0), path = null, from = 0)
                    report += merged
                    // A copy holding a line set aside (too far ahead) is kept, and read whole again next
                    // time, until that line applies.
                    if (copy && merged.waiting == 0) folder.delete(path)
                } else if (data && (owner != device || readOwn)) {
                    present += path
                    val from = held[path] ?: 0
                    // Unchanged since the last read: a peer's snapshot is read once, not on every import.
                    if ((sizes[name] ?: folder.size(path)) == from) continue
                    val bytes = folder.read(path) ?: run { if (owner == readBack) ownMissed = true; null } ?: continue
                    // Shorter than what was read: rewritten under us (a torn SAF write); read it again.
                    val start = if (bytes.size < from) 0 else from.toInt()
                    report += importer.merge(completeLines(bytes, start), path, start)
                }
            }
        }
        // An empty listing (a storage hiccup) keeps the positions held; otherwise every file would be read again from 0.
        if (present.isNotEmpty()) dao.keepReads(present)
        // The own log counts as read back when every file of it opened, and, for a database made anew after a corrupt
        // one, only once some of it was there: an empty or partial listing (not arrived yet, a storage hiccup) keeps it
        // reading the log, and compaction waiting. Any other new database with no own log here is a new device.
        if (ownLog != null && !ownMissed && (ownFiles > 0 || !ownLog.recovered)) dao.ownLogRead()
        return report
    }

    /** True while the database has not yet read its own log back ([OwnLogEntity]); compaction waits meanwhile. */
    suspend fun readingOwnLog(): Boolean = dao.ownLog() != null

    private suspend fun forgetReadsIfTablesChanged() {
        val names = tables.keys.sorted().joinToString(",")
        if (dao.knownTables() == names) return
        dao.clearReads()
        dao.saveKnownTables(KnownTablesEntity(names = names))
    }

    /** Appends every row and purge in the outbox to this device's log, then compacts it if due. */
    suspend fun export(): Unit = importLock.mutex.withLock {
        val pending = dao.outbox()
        if (pending.isEmpty()) return
        val dir = FolderLayout.dir(device)
        val names = folder.list(dir)
        names.filter { it.startsWith(TEMP_PREFIX) }.forEach { folder.delete("$dir/$it") }
        val segments = names.mapNotNull(FolderLayout::segmentSeq).sorted()
        val snapshots = names.mapNotNull(FolderLayout::snapshotSeq)
        var ownLog = dao.ownLog()
        // A new database, not one made anew after a corrupt one, with no log of its own here yet: a new device, with
        // nothing to read back. Settled before its first lines go in, or it would read them back as an old log.
        if (ownLog != null && !ownLog.recovered && segments.isEmpty() && snapshots.isEmpty()) {
            dao.ownLogRead()
            ownLog = null
        }

        val first = segments.lastOrNull() ?: snapshots.maxOrNull()?.plus(1) ?: 0
        var seq = first
        // A listed segment that does not open (a storage hiccup) stops the export: writing only the new lines over it
        // would lose what it held. The outbox keeps them for the next round.
        val start = folder.read(FolderLayout.segment(device, seq))
            ?: if (segments.isEmpty()) ByteArray(0) else error("could not read ${FolderLayout.segment(device, seq)}")
        val segment = mutableListOf(start)
        var size = segment.single().size
        for (line in encode(pending)) {
            if (size > 0 && size + line.size > segmentBytes) {
                folder.replace(FolderLayout.segment(device, seq++), concat(segment))
                segment.clear()
                size = 0
            }
            segment += line
            size += line.size
        }
        folder.replace(FolderLayout.segment(device, seq), concat(segment))
        // Only once the lines are in the folder: a crash before here exports them again, harmlessly.
        dao.clearOutbox(upTo = pending.maxOf { it.n })

        val held = segments.toSet() + (first..seq)
        // A database that has not read its own files back yet ([OwnLogEntity]): a snapshot of it now would replace the
        // segments that hold its history, so compaction waits for the import that reads them. After a recovery gave the
        // device a new id, the files to read back are the old id's ([OwnLogEntity.previousDevice]): the new id's log
        // holds no older history of its own, so it compacts even while the old log has not arrived.
        if (held.size >= snapshotEvery && (ownLog == null || ownLog.previousDevice != null)) {
            // Never an existing snapshot's name (crashes mid-compaction can leave several): a peer holds a read position in it,
            // and new content under the old name would be read from that position, or skipped at the same size.
            val name = maxOf(seq, (snapshots.maxOrNull() ?: -1) + 1)
            folder.replace(FolderLayout.snapshot(device, name), snapshotOfEverything())
            held.forEach { folder.delete(FolderLayout.segment(device, it)) }
            snapshots.filter { it != name }.forEach { folder.delete(FolderLayout.snapshot(device, it)) }
        }
    }

    /** One line per id: its row if a table holds it, else its purge. An id can be queued with and without its table. */
    private suspend fun encode(pending: List<OutboxEntity>): List<ByteArray> {
        val ids = pending.map { it.id }.distinct()
        val purges = ids.chunked(StagedStore.CHUNK).flatMap { dao.purges(it) }.associate { it.id to it.stamp() }
        val rows = pending.mapNotNull { e -> e.table?.takeIf { it in tables }?.let { it to e.id } }
            .groupBy({ it.first }, { it.second })
            .flatMap { (t, tableIds) -> tableIds.distinct().chunked(StagedStore.CHUNK).flatMap { tables.getValue(t).load(it) } }
            .associateBy { it.id }
        return ids.mapNotNull { id -> rows[id]?.let { RowRecord(it) } ?: purges[id]?.let { PurgeRecord(id, it) } }.map(::line)
    }

    private suspend fun snapshotOfEverything(): ByteArray {
        val lines = mutableListOf<ByteArray>()
        tables.values.forEach { t -> t.all().forEach { lines += line(RowRecord(it)) } }
        dao.purges().forEach { lines += line(PurgeRecord(it.id, it.stamp())) }
        return concat(lines)
    }

    /** One folder line: the record sealed, which holds no newline, then a newline. */
    private fun line(record: Record) = (seal.seal(RecordCodec.encode(record).encodeToByteArray()) + "\n").encodeToByteArray()

}

internal operator fun ImportReport.plus(other: ImportReport) =
    ImportReport(changed + other.changed, skipped + other.skipped, waiting + other.waiting)

private fun concat(parts: List<ByteArray>): ByteArray {
    val out = ByteArray(parts.sumOf { it.size })
    var at = 0
    for (p in parts) {
        p.copyInto(out, at)
        at += p.size
    }
    return out
}

/** A line of a folder file, and the byte offset just past its newline. */
internal data class Line(val text: String, val end: Int)

/**
 * The newline-terminated lines of [bytes] from [from]. A last line with no newline yet is still
 * being written (or was torn), so it is left for a later read.
 */
internal fun completeLines(bytes: ByteArray, from: Int): List<Line> {
    val lines = mutableListOf<Line>()
    var start = from
    for (i in from until bytes.size) {
        if (bytes[i] != '\n'.code.toByte()) continue
        if (i > start) lines += Line(bytes.decodeToString(start, i), i + 1)
        start = i + 1
    }
    return lines
}

/** Runs [action] once [touches] has been quiet for [quietMillis], so a burst of writes makes one export. */
@OptIn(FlowPreview::class)
internal fun CoroutineScope.exportAfterQuiet(touches: Flow<Unit>, quietMillis: Long, action: suspend () -> Unit): Job =
    launch { touches.debounce(quietMillis).collect { action() } }
