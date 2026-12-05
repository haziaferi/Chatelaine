package com.hazia.chatelaine.data

import java.io.File

class DatabaseOpen<T>(
    val database: T,
    /** True when [openOrRecover] set an unopenable file aside to get here. */
    val recovered: Boolean,
    /** Where the unopenable file was kept; null when nothing was set aside. */
    val keptAs: File? = null,
)

/**
 * Builds the database and proves it opens; if the probe fails in a way [isUnopenable] accepts,
 * closes it, sets its file aside (never deletes it) and builds once more. [setAside] returns the
 * file the old database was kept as.
 *
 * [probe] must run a real statement: Room opens lazily, so a broken file only throws on first
 * use. Any other failure (a locked file, a full disk) is rethrown with the file untouched, and so
 * is a second failure, because a fresh database that will not open means the old file was not
 * the problem.
 */
fun <T> openOrRecover(
    build: () -> T,
    probe: (T) -> Unit,
    close: (T) -> Unit,
    setAside: () -> File,
    isUnopenable: (Throwable) -> Boolean,
): DatabaseOpen<T> {
    val first = build()
    val failure = runCatching { probe(first) }.exceptionOrNull()
        ?: return DatabaseOpen(first, recovered = false)

    // A failed close must not stop recovery, nor hide the original failure.
    runCatching { close(first) }
    if (!isUnopenable(failure)) throw failure
    val kept = setAside()

    val second = build()
    runCatching { probe(second) }.onFailure {
        runCatching { close(second) }
        throw it
    }
    return DatabaseOpen(second, recovered = true, keptAs = kept)
}

/**
 * The open check (`PRAGMA quick_check`) found damage that no statement has hit yet, such as a table's
 * interior page. [isCorruptDatabase] accepts it, so the file is set aside like any other corrupt one.
 */
class DatabaseCheckFailed(val report: String) : RuntimeException("PRAGMA quick_check: $report")

/** What starts each first complaint about a database's pages; the complaint itself follows it. */
private const val CHECK_HEADER = "*** in database main ***"

/** Complaints that lose no data and break no read: pages listed nowhere (lost space), a stored value a rule refuses. */
private val harmless = listOf(
    Regex("""^Page \d+:? (is )?never used$"""),
    Regex("""^NULL value in \S+$"""),
    Regex("""^CHECK constraint failed in \S+$"""),
)

/**
 * Whether `PRAGMA quick_check`'s [report] (its rows) shows damage that sets the file aside. The rule: only damage to
 * pages and trees does (a page that will not read, a cell or a child out of place, a page used twice, a free list
 * that does not add up, "malformed"): reads would fail or return the wrong rows, now or after the next write. Pages
 * used by nothing ("never used": space lost, no data) and a value a NOT NULL or CHECK rule refuses are logged and the
 * file opens as it is, since setting a whole inventory aside for them would lose more than it saves. Any complaint
 * not known to be harmless counts as damage, and so does no answer at all.
 */
fun quickCheckShowsDamage(report: List<String>): Boolean {
    if (report == listOf("ok")) return false
    if (report.isEmpty()) return true
    return report.flatMap { it.lines() }
        .map { it.trim() }
        .filter { it.isNotEmpty() && it != CHECK_HEADER }
        .any { line -> harmless.none { it.matches(line) } }
}

/** True when [failure] or one of its causes reports SQLITE_CORRUPT or SQLITE_NOTADB, or is a [DatabaseCheckFailed]. */
expect fun isCorruptDatabase(failure: Throwable): Boolean

/** True when [failure] or one of its causes reports SQLITE_CONSTRAINT: a CHECK trigger, a foreign key or a unique key refused a write. */
expect fun isConstraintViolation(failure: Throwable): Boolean

/** Marks a file set aside because it would not open; not `.bak`, since the app makes no backups. */
const val UNOPENABLE_SUFFIX = ".unopenable"
