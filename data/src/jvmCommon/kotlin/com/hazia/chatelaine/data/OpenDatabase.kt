package com.hazia.chatelaine.data

import androidx.room.RoomDatabase
import androidx.room.useReaderConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import com.hazia.chatelaine.data.sync.markRecovered
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.File

/**
 * The one way the app opens its database on either platform: through [openOrRecover], so a
 * corrupt file is set aside rather than lost. Blocks while it probes; call it off the main thread.
 * [openReadOnly] opens a connection that cannot write, for the page check.
 */
internal fun openDatabase(
    file: File,
    builder: () -> RoomDatabase.Builder<ChatelaineDatabase>,
    driver: SQLiteDriver,
    openReadOnly: (String) -> SQLiteConnection,
    now: () -> Long = System::currentTimeMillis,
): DatabaseOpen<ChatelaineDatabase> {
    file.parentFile?.mkdirs()
    val tracked = TrackingDriver(driver)
    return openOrRecover(
        build = { builder().setDriver(tracked).setQueryCoroutineContext(Dispatchers.IO).addCallback(SchemaTriggers()).build() },
        probe = { db ->
            // quick_check reads every page, so damage past the schema page (a table's or an index's interior) is
            // found here, where the file can still be set aside, instead of by a later read that would leave the app
            // stuck. It runs on its own read-only connection before Room's open, which rewrites the triggers: a
            // damaged file is kept as it was found.
            checkPages(openReadOnly, file)
            // Room opens lazily; a real read forces the open, schema creation and migrations.
            runBlocking { db.useReaderConnection { it.usePrepared("SELECT count(*) FROM sqlite_master") { s -> s.step() } } }
        },
        close = {
            it.close()
            tracked.closeAll()
        },
        setAside = { setAsideDatabaseFiles(file.path, now()) },
        isUnopenable = ::isCorruptDatabase,
    ).also { open ->
        // In the database, not only in [DatabaseOpen.recovered]: a process that ends before its first sync must not
        // leave the next one to compact the own log, or back up the near-empty database, before reading it back.
        if (open.recovered) runBlocking { open.database.syncDao().markRecovered() }
    }
}

/**
 * Runs `PRAGMA quick_check` on [file] and throws [DatabaseCheckFailed] when its report shows damage to pages or trees
 * ([quickCheckShowsDamage] has the rule, which also needs the file's `PRAGMA auto_vacuum`); a lesser complaint is
 * logged and the file opens as it is. A file not there yet, or empty (a first start), has nothing to check: a read-only
 * open could not make it.
 *
 * A read-only connection cannot roll back a hot journal (a crash in the middle of a write, with the journal kept
 * beside the file): it fails with SQLITE_READONLY. Then the check is skipped, and Room's read-write open rolls the
 * journal back as it always did; damage past that is still met by the first read.
 */
private fun checkPages(openReadOnly: (String) -> SQLiteConnection, file: File) {
    if (!file.exists() || file.length() == 0L) return
    val (report, autoVacuum) = try {
        val connection = openReadOnly(file.path)
        try {
            val rows = connection.prepare("PRAGMA quick_check").use { s -> buildList { while (s.step()) add(s.getText(0)) } }
            rows to connection.prepare("PRAGMA auto_vacuum").use { s -> if (s.step()) s.getLong(0) else 0L }
        } finally {
            connection.close()
        }
    } catch (e: Exception) {
        if (!isReadOnlyFailure(e)) throw e
        System.err.println("Chatelaine: the page check needs a writer here (a journal to roll back); the open does it: $e")
        return
    }
    if (report == listOf("ok")) return
    val text = report.joinToString(" | ") { it.replace('\n', ' ') }
    if (quickCheckShowsDamage(report, autoVacuum)) throw DatabaseCheckFailed(text)
    System.err.println("Chatelaine: the database opens with a minor complaint from quick_check: $text")
}

/**
 * Remembers every connection it opens. Room keeps its connection open when its own open fails,
 * and Windows cannot rename an open file, so recovery closes them all before setting the file aside.
 */
private class TrackingDriver(private val driver: SQLiteDriver) : SQLiteDriver by driver {
    private val opened = mutableListOf<SQLiteConnection>()

    override fun open(fileName: String): SQLiteConnection =
        driver.open(fileName).also { synchronized(opened) { opened += it } }

    fun closeAll() = synchronized(opened) {
        opened.forEach { runCatching { it.close() } }
        opened.clear()
    }
}
