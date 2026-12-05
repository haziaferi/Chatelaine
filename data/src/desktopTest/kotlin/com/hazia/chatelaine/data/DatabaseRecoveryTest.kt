package com.hazia.chatelaine.data

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.hazia.chatelaine.core.sync.HybridClock
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DatabaseRecoveryTest {

    private fun tempDir(): File = Files.createTempDirectory("chatelaine-db").toFile().also { it.deleteOnExit() }

    private fun SQLiteConnection.names(sql: String): List<String> =
        prepare(sql).use { s -> buildList { while (s.step()) add(s.getText(0)) } }

    /** R50: a corrupt file is set aside whole, never deleted, and a new empty database opens. */
    @Test
    fun corruptFileIsSetAsideAndKept() {
        val dir = tempDir()
        val file = File(dir, DATABASE_NAME)
        val garbage = Random(7).nextBytes(4096)
        file.writeBytes(garbage)

        val open = openChatelaineDatabase(file)
        try {
            assertTrue(open.recovered)
            assertTrue(file.exists(), "a new database was not created")
            val aside = File(dir, "chatelaine.db$UNOPENABLE_SUFFIX")
            assertTrue(aside.exists(), "the corrupt file was not kept")
            assertContentEquals(garbage, aside.readBytes())
        } finally {
            open.database.close()
        }

        val again = openChatelaineDatabase(file)
        try {
            assertFalse(again.recovered, "the new file must open as it is")
        } finally {
            again.database.close()
        }
    }

    @Test
    fun aSecondCorruptFileDoesNotReplaceTheFirstOneKept() {
        val dir = tempDir()
        val file = File(dir, DATABASE_NAME)
        val first = Random(1).nextBytes(4096)
        val second = Random(2).nextBytes(4096)

        file.writeBytes(first)
        openChatelaineDatabase(file).database.close()
        file.writeBytes(second)
        val open = openChatelaineDatabase(file)
        open.database.close()

        assertTrue(open.recovered)
        val kept = dir.listFiles { f -> f.name.startsWith("chatelaine.db$UNOPENABLE_SUFFIX") }!!.map { it.readBytes().toList() }
        assertEquals(setOf(first.toList(), second.toList()), kept.toSet())
    }

    /** The outbox: one insert, update and delete trigger per synced table, and a purge queues too. */
    @Test
    fun outboxTriggersExistAfterOpen() {
        val dir = tempDir()
        val file = File(dir, DATABASE_NAME)
        openChatelaineDatabase(file).database.close()

        val driver = BundledSQLiteDriver()
        val real = driver.open(file.path)
        try {
            val triggers = real.names("SELECT name FROM sqlite_master WHERE type = 'trigger'").toSet()
            val perTable = SYNCED_TABLES.flatMap { t -> listOf("insert", "update", "delete").map { "${t}_outbox_$it" } }
            assertEquals((perTable + listOf("purge_outbox_insert", "purge_outbox_update")).toSet(), triggers)
        } finally {
            real.close()
        }

        // The registry is empty until data tables exist: a table registered here gets all three.
        val scratch = driver.open(File(dir, "registry.db").path)
        try {
            scratch.execSQL("CREATE TABLE sync_base (id TEXT, grp TEXT)")
            scratch.execSQL("CREATE TABLE sync_ask (id TEXT, grp TEXT)")
            scratch.execSQL("CREATE TABLE sync_outbox (n INTEGER PRIMARY KEY AUTOINCREMENT, id TEXT, tbl TEXT)")
            scratch.execSQL("CREATE TABLE purge_registry (id TEXT)")
            scratch.execSQL("CREATE TABLE widget (id TEXT PRIMARY KEY)")
            SchemaTriggers(listOf("widget")).onOpen(scratch)
            val widget = scratch.names("SELECT name FROM sqlite_master WHERE type = 'trigger' AND tbl_name = 'widget'").toSet()
            assertEquals(setOf("widget_outbox_insert", "widget_outbox_update", "widget_outbox_delete"), widget)

            scratch.execSQL("INSERT INTO widget(id) VALUES ('a')")
            assertEquals(listOf("widget"), scratch.names("SELECT tbl FROM sync_outbox"))
        } finally {
            scratch.close()
        }
    }

    @Test
    fun aSideFileKeptAloneDoesNotBlockTheSetAside() {
        val dir = tempDir()
        val file = File(dir, DATABASE_NAME)
        val old = byteArrayOf(9)
        File(dir, "chatelaine.db-wal$UNOPENABLE_SUFFIX").writeBytes(old)
        val garbage = Random(3).nextBytes(4096)
        file.writeBytes(garbage)

        val open = openChatelaineDatabase(file, now = { 5 })
        open.database.close()

        assertTrue(open.recovered)
        assertContentEquals(garbage, open.keptAs!!.readBytes())
        assertContentEquals(old, File(dir, "chatelaine.db-wal$UNOPENABLE_SUFFIX").readBytes())
        assertFalse(open.keptAs!!.name == "chatelaine.db$UNOPENABLE_SUFFIX", "the suffix was not free for every file")
    }

    @Test
    fun aFailedRenameRollsTheMovedFilesBack() {
        val dir = tempDir()
        val base = File(dir, DATABASE_NAME)
        val names = listOf("", "-journal", "-wal")
        names.forEachIndexed { i, s -> File(base.path + s).writeBytes(byteArrayOf(i.toByte())) }

        val failure = runCatching {
            setAsideDatabaseFiles(base.path, 1, rename = { from, to -> from.name != DATABASE_NAME && from.renameTo(to) })
        }.exceptionOrNull()

        assertIs<IllegalStateException>(failure)
        names.forEachIndexed { i, s -> assertContentEquals(byteArrayOf(i.toByte()), File(base.path + s).readBytes()) }
        assertEquals(setOf(DATABASE_NAME, "$DATABASE_NAME-journal", "$DATABASE_NAME-wal"), dir.list()!!.toSet())
    }

    /** A file whose header and schema read fine but whose table pages are damaged: Room's own open fails. */
    @Test
    fun aDatabaseCorruptPastItsSchemaPageIsSetAsideToo() {
        val dir = tempDir()
        val file = File(dir, DATABASE_NAME)
        openChatelaineDatabase(file).database.close()
        val bytes = file.readBytes()
        val pageSize = ((bytes[16].toInt() and 0xFF) shl 8) or (bytes[17].toInt() and 0xFF)
        for (i in pageSize until bytes.size) bytes[i] = 0x5A
        file.writeBytes(bytes)

        val open = openChatelaineDatabase(file)
        open.database.close()

        assertTrue(open.recovered)
        assertContentEquals(bytes, File(file.path + UNOPENABLE_SUFFIX).readBytes())
    }

    /**
     * Only the item table's root page is damaged: the header, the schema page and Room's own tables read fine, so a
     * probe of sqlite_master alone passes and only a later read of the items would fail. The open check must find it.
     */
    @Test
    fun aDatabaseDamagedOnlyInOneTablesPageIsSetAside() {
        val dir = tempDir()
        val file = File(dir, DATABASE_NAME)
        openChatelaineDatabase(file).database.let { db ->
            val inventory = Inventory(db, LocalWrites(db, HybridClock("x", System::currentTimeMillis)))
            runBlocking { repeat(200) { inventory.addItem("item $it with a name long enough to fill pages") } }
            db.close()
        }
        val itemRoot = BundledSQLiteDriver().open(file.path).use { c ->
            c.prepare("SELECT rootpage FROM sqlite_master WHERE type = 'table' AND name = '$ITEM'").use { s -> s.step(); s.getLong(0).toInt() }
        }
        val bytes = file.readBytes()
        val pageSize = ((bytes[16].toInt() and 0xFF) shl 8) or (bytes[17].toInt() and 0xFF)
        assertTrue(itemRoot > 1 && itemRoot * pageSize <= bytes.size, "item root page $itemRoot")
        for (i in (itemRoot - 1) * pageSize until itemRoot * pageSize) bytes[i] = 0x5A
        file.writeBytes(bytes)

        // The old probe, on a copy so the file under test stays byte for byte: the damage is invisible to it.
        val copy = File(tempDir(), DATABASE_NAME).apply { writeBytes(bytes) }
        BundledSQLiteDriver().open(copy.path).use { c ->
            c.prepare("SELECT count(*) FROM sqlite_master").use { s -> assertTrue(s.step()) }
        }

        val open = openChatelaineDatabase(file)
        try {
            assertTrue(open.recovered)
            assertContentEquals(bytes, File(file.path + UNOPENABLE_SUFFIX).readBytes())
            val fresh = Inventory(open.database, LocalWrites(open.database, HybridClock("x", System::currentTimeMillis)))
            assertTrue(runBlocking { fresh.items() }.isEmpty())
        } finally {
            open.database.close()
        }
    }

    /**
     * Pages lost from the free list of a file that does not vacuum itself (auto_vacuum 0: space no table uses, no data
     * lost): quick_check complains, but the file is not damaged where it matters. It opens as it is, with its items,
     * nothing is set aside, and it takes writes.
     */
    @Test
    fun aFreeListComplaintAloneOpensWithTheItems() {
        val dir = tempDir()
        val file = File(dir, DATABASE_NAME)
        openChatelaineDatabase(file).database.let { db ->
            val inventory = Inventory(db, LocalWrites(db, HybridClock("x", System::currentTimeMillis)))
            runBlocking { repeat(5) { inventory.addItem("item $it") } }
            db.close()
        }
        val freePages = BundledSQLiteDriver().open(file.path).use { c ->
            // Every change in the file itself (no WAL left over), so the header patched below is the one read.
            c.prepare("PRAGMA journal_mode = DELETE").use { it.step() }
            // Room's file vacuums itself; a file that does not keeps freed pages on its free list.
            c.execSQL("PRAGMA auto_vacuum = NONE")
            c.execSQL("VACUUM")
            c.execSQL("CREATE TABLE filler(b BLOB)")
            repeat(20) { c.execSQL("INSERT INTO filler VALUES (zeroblob(4000))") }
            c.execSQL("DROP TABLE filler")
            c.prepare("PRAGMA freelist_count").use { s -> s.step(); s.getLong(0) }
        }
        assertTrue(freePages > 0, "no free pages to lose")
        // The free list forgotten: its pages are now used by nothing and listed nowhere ("never used").
        val bytes = file.readBytes()
        for (i in 32 until 40) bytes[i] = 0
        file.writeBytes(bytes)
        val report = BundledSQLiteDriver().open(file.path).use { c ->
            c.prepare("PRAGMA quick_check").use { s -> buildList { while (s.step()) add(s.getText(0)) } }
        }
        assertTrue(report != listOf("ok") && report.any { "never used" in it }, "the setup made no free-list complaint: $report")
        assertFalse(quickCheckShowsDamage(report, autoVacuum = 0), "$report")

        val open = openChatelaineDatabase(file)
        try {
            assertFalse(open.recovered)
            assertFalse(dir.list()!!.any { UNOPENABLE_SUFFIX in it })
            val inventory = Inventory(open.database, LocalWrites(open.database, HybridClock("x", System::currentTimeMillis)))
            assertEquals(5, runBlocking { inventory.items() }.size)
            // The file takes writes as before: the lost pages are only space.
            runBlocking { inventory.addItem("one more") }
            assertEquals(6, runBlocking { inventory.items() }.size)
        } finally {
            open.database.close()
        }
    }

    /**
     * N1: the app's own files vacuum themselves (auto_vacuum FULL, the default on both platforms). There a page used by
     * nothing is one the pointer map has lost track of, and the next commit's vacuum can fail on it: set aside.
     */
    @Test
    fun aPageNeverUsedInAVacuumingFileIsSetAside() {
        val dir = tempDir()
        val file = File(dir, DATABASE_NAME)
        openChatelaineDatabase(file).database.let { db ->
            val inventory = Inventory(db, LocalWrites(db, HybridClock("x", System::currentTimeMillis)))
            runBlocking { repeat(5) { inventory.addItem("item $it") } }
            db.close()
        }
        val mode = BundledSQLiteDriver().open(file.path).use { c ->
            c.prepare("PRAGMA auto_vacuum").use { s -> s.step(); s.getLong(0) }
        }
        assertEquals(1L, mode, "the app's file is expected to vacuum itself")
        // One page more, used by nothing: the header's page count says the file holds it.
        val bytes = file.readBytes()
        val pageSize = ((bytes[16].toInt() and 0xFF) shl 8) or (bytes[17].toInt() and 0xFF)
        val pages = bytes.size / pageSize + 1
        for ((i, shift) in listOf(24, 16, 8, 0).withIndex()) bytes[28 + i] = (pages ushr shift).toByte()
        val grown = bytes + ByteArray(pageSize)
        file.writeBytes(grown)
        val report = BundledSQLiteDriver().open(file.path).use { c ->
            c.prepare("PRAGMA quick_check").use { s -> buildList { while (s.step()) add(s.getText(0)) } }
        }
        assertTrue(report.any { "never used" in it }, "the setup made no never-used complaint: $report")

        val open = openChatelaineDatabase(file)
        open.database.close()

        assertTrue(open.recovered)
        assertContentEquals(grown, File(file.path + UNOPENABLE_SUFFIX).readBytes())
    }

    /**
     * N2: a crash in the middle of a write left a hot rollback journal (a phone low on memory keeps its journal beside
     * the file). The read-only check cannot roll it back; the open must, as it always did, and keep what was committed.
     */
    @Test
    fun aHotJournalIsRolledBackAndNothingIsSetAside() {
        val dir = tempDir()
        val file = File(dir, DATABASE_NAME)
        openChatelaineDatabase(file).database.let { db ->
            val inventory = Inventory(db, LocalWrites(db, HybridClock("x", System::currentTimeMillis)))
            runBlocking { repeat(5) { inventory.addItem("item $it") } }
            db.close()
        }
        val crashed = File(tempDir(), DATABASE_NAME)
        BundledSQLiteDriver().open(file.path).use { c ->
            c.prepare("PRAGMA journal_mode = DELETE").use { it.step() }
            c.execSQL("PRAGMA cache_size = 2")
            c.execSQL("BEGIN IMMEDIATE")
            c.execSQL("UPDATE $ITEM SET name = 'never committed'")
            c.execSQL("CREATE TABLE filler(b BLOB)")
            repeat(50) { c.execSQL("INSERT INTO filler VALUES (zeroblob(4000))") }
            // The files as a crash now would leave them: the journal beside a file part written.
            File(file.path).copyTo(crashed)
            File(file.path + "-journal").copyTo(File(crashed.path + "-journal"))
            c.execSQL("ROLLBACK")
        }
        assertTrue(File(crashed.path + "-journal").length() > 0, "no journal was written")

        val open = openChatelaineDatabase(crashed)
        try {
            assertFalse(open.recovered, "a hot journal is not damage")
            assertFalse(crashed.parentFile.list()!!.any { UNOPENABLE_SUFFIX in it })
            val inventory = Inventory(open.database, LocalWrites(open.database, HybridClock("x", System::currentTimeMillis)))
            val names = runBlocking { inventory.items() }.map { it.name }.sorted()
            assertEquals((0 until 5).map { "item $it" }, names)
        } finally {
            open.database.close()
        }
    }

    /**
     * Which quick_check complaints set the file aside: damage to pages or trees, and a NULL in a column the app reads
     * as never null (N4: every read of that row would throw). Not lost space in a file that does not vacuum, nor a
     * CHECK the schema does not have.
     */
    @Test
    fun onlyPageAndTreeDamageCountsAsDamage() {
        val header = "*** in database main ***\n"
        assertFalse(quickCheckShowsDamage(listOf("ok"), autoVacuum = 1))
        assertFalse(quickCheckShowsDamage(listOf(header + "Page 7: never used", "Page 8: never used"), autoVacuum = 0))
        assertFalse(quickCheckShowsDamage(listOf(header + "Page 7 is never used"), autoVacuum = 0))
        assertTrue(quickCheckShowsDamage(listOf(header + "Page 7: never used"), autoVacuum = 1))
        assertTrue(quickCheckShowsDamage(listOf(header + "Page 7: never used"), autoVacuum = 2))
        assertTrue(quickCheckShowsDamage(listOf("NULL value in item.name"), autoVacuum = 0))
        assertFalse(quickCheckShowsDamage(listOf("CHECK constraint failed in item"), autoVacuum = 1))
        assertTrue(quickCheckShowsDamage(listOf(header + "Tree 5 page 5 cell 0: invalid page number 99"), autoVacuum = 0))
        assertTrue(quickCheckShowsDamage(listOf(header + "Page 7: never used", "On tree page 9 cell 2: 2nd reference to page 12"), autoVacuum = 0))
        assertTrue(quickCheckShowsDamage(listOf(header + "Freelist: size is 3 but should be 5"), autoVacuum = 0))
        assertTrue(quickCheckShowsDamage(listOf("database disk image is malformed"), autoVacuum = 0))
        assertTrue(quickCheckShowsDamage(listOf("something no SQLite version has said yet"), autoVacuum = 0), "unknown complaints count as damage")
        assertTrue(quickCheckShowsDamage(emptyList(), autoVacuum = 0), "no answer at all is not ok")
    }

    @Test
    fun theOpenCheckFailureCountsAsCorruption() {
        assertTrue(isCorruptDatabase(DatabaseCheckFailed("*** in database main ***")))
        assertTrue(isCorruptDatabase(IllegalStateException("wrapped", DatabaseCheckFailed("x"))))
    }

    @Test
    fun aLockedDatabaseIsRethrownAndLeftInPlace() {
        val dir = tempDir()
        val file = File(dir, DATABASE_NAME)
        val holder = BundledSQLiteDriver().open(file.path)
        holder.execSQL("CREATE TABLE t(x)")
        holder.execSQL("BEGIN EXCLUSIVE")
        holder.execSQL("INSERT INTO t VALUES (1)")

        val failure = runCatching { openChatelaineDatabase(file).database.close() }.exceptionOrNull()
        holder.execSQL("ROLLBACK")
        holder.close()

        val messages = generateSequence(failure) { it.cause }.mapNotNull { it.message }.toList()
        assertTrue(messages.any { "database is locked" in it }, "expected the busy failure, got $failure")
        assertFalse(dir.list()!!.any { UNOPENABLE_SUFFIX in it })
    }

    @Test
    fun theJournalWalAndShmFilesMoveWithTheDatabase() {
        val base = File(tempDir(), DATABASE_NAME)
        val bytes = mapOf("" to 0, "-journal" to 1, "-wal" to 2, "-shm" to 3)
        bytes.forEach { (suffix, b) -> File(base.path + suffix).writeBytes(byteArrayOf(b.toByte())) }

        setAsideDatabaseFiles(base.path, stamp = 7)

        bytes.forEach { (suffix, b) ->
            assertContentEquals(byteArrayOf(b.toByte()), File(base.path + suffix + UNOPENABLE_SUFFIX).readBytes())
            assertFalse(File(base.path + suffix).exists())
        }
    }

    @Test
    fun aFreshDatabaseThatFailsToOpenIsClosedBeforeTheFailureIsRethrown() {
        val f = Fixture(failures = 2)
        runCatching { f.open() }
        assertEquals(listOf("build", "probe(1)", "close(1)", "setAside", "build", "probe(2)", "close(2)"), f.events)
    }

    /** A fake database whose probe fails for the first [failures] builds. */
    private class Fixture(
        private val failures: Int,
        private val failure: (Int) -> Throwable = { IllegalStateException("generation $it will not open") },
        private val closeThrows: Boolean = false,
        private val isUnopenable: (Throwable) -> Boolean = { true },
    ) {
        val events = mutableListOf<String>()
        private var builds = 0

        fun open() = openOrRecover(
            build = { events += "build"; ++builds },
            probe = { generation ->
                events += "probe($generation)"
                if (generation <= failures) throw failure(generation)
            },
            close = { events += "close($it)"; if (closeThrows) error("already closed") },
            setAside = { events += "setAside"; File("aside") },
            isUnopenable = isUnopenable,
        )
    }

    @Test
    fun aDatabaseThatOpensIsUsedAndNothingIsSetAside() {
        val f = Fixture(failures = 0)
        val result = f.open()

        assertFalse(result.recovered)
        assertEquals(1, result.database)
        assertEquals(listOf("build", "probe(1)"), f.events)
    }

    @Test
    fun aFailedProbeClosesBeforeSettingAsideThenRebuilds() {
        val f = Fixture(failures = 1)
        val result = f.open()

        assertTrue(result.recovered)
        assertEquals(2, result.database)
        assertEquals(listOf("build", "probe(1)", "close(1)", "setAside", "build", "probe(2)"), f.events)
    }

    @Test
    fun aFreshDatabaseThatStillFailsIsRethrownNotRecoveredAgain() {
        val f = Fixture(failures = 2)

        assertIs<IllegalStateException>(runCatching { f.open() }.exceptionOrNull())
        assertEquals(1, f.events.count { it == "setAside" })
        assertEquals(2, f.events.count { it == "build" })
    }

    @Test
    fun aFailureThatIsNotCorruptionIsRethrownWithTheFileLeftAlone() {
        val busy = IllegalStateException("database is locked")
        val f = Fixture(failures = 1, failure = { busy }, isUnopenable = { it !== busy })

        assertSame(busy, runCatching { f.open() }.exceptionOrNull())
        assertEquals(listOf("build", "probe(1)", "close(1)"), f.events)
    }

    @Test
    fun aDatabaseThatCannotBeClosedIsStillRecovered() {
        val f = Fixture(failures = 1, closeThrows = true)
        val result = f.open()

        assertTrue(result.recovered)
        assertEquals(2, result.database)
        assertEquals(listOf("build", "probe(1)", "close(1)", "setAside", "build", "probe(2)"), f.events)
    }
}
