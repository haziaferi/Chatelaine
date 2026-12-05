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

/** A page used by nothing and listed nowhere. */
private val neverUsed = Regex("""^Page \d+:? (is )?never used$""")

/**
 * A row a CHECK constraint refuses. The schema declares none (its rules are triggers, which check writes only), so no
 * read relies on one holding: such a row reads as any other.
 */
private val checkFailed = Regex("""^CHECK constraint failed in \S+$""")

/**
 * Whether `PRAGMA quick_check`'s [report] (its rows) shows damage that sets the file aside; [autoVacuum] is the file's
 * `PRAGMA auto_vacuum` (0 none, 1 full, 2 incremental). The rule: damage to pages and trees does (a page that will not
 * read, a cell or a child out of place, a page used twice, a free list that does not add up, "malformed"): reads would
 * fail or return the wrong rows, now or after the next write. So does a NULL in a NOT NULL column: the app reads those
 * columns as never null, so every read of that row would throw (sync or a restore brings the data back). Two
 * complaints are logged and the file opens as it is, since setting a whole inventory aside for them would lose more
 * than it saves: pages used by nothing ("never used": space lost, no data), but only in a file that does not vacuum
 * itself (in one that does, the app's own, such a page is one the pointer map lost, and the next commit's vacuum can
 * fail on it), and a CHECK complaint ([checkFailed]). Any complaint not known to be harmless counts as damage, and so
 * does no answer at all.
 */
fun quickCheckShowsDamage(report: List<String>, autoVacuum: Long): Boolean {
    if (report == listOf("ok")) return false
    if (report.isEmpty()) return true
    val harmless = listOfNotNull(neverUsed.takeIf { autoVacuum == 0L }, checkFailed)
    return report.flatMap { it.lines() }
        .map { it.trim() }
        .filter { it.isNotEmpty() && it != CHECK_HEADER }
        .any { line -> harmless.none { it.matches(line) } }
}

/** True when [failure] or one of its causes reports SQLITE_CORRUPT or SQLITE_NOTADB, or is a [DatabaseCheckFailed]. */
expect fun isCorruptDatabase(failure: Throwable): Boolean

/**
 * True when [failure] or one of its causes reports SQLITE_READONLY (any of its kinds): a read-only connection that
 * met what only a writer can do, such as a hot journal to roll back.
 */
expect fun isReadOnlyFailure(failure: Throwable): Boolean

/** True when [failure] or one of its causes reports SQLITE_CONSTRAINT: a CHECK trigger, a foreign key or a unique key refused a write. */
expect fun isConstraintViolation(failure: Throwable): Boolean

/** Marks a file set aside because it would not open; not `.bak`, since the app makes no backups. */
const val UNOPENABLE_SUFFIX = ".unopenable"
