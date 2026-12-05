package com.hazia.chatelaine

import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.openChatelaineDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Windows' daily backup while the app runs (R60): at start when due, and at once for a folder just picked. */
class DesktopBackupLoopTest {

    @Test
    fun backsUpAtStartWhenDueAndAtOnceWhenAsked() {
        val dir = Files.createTempDirectory("chatelaine-backups").toFile()
        val backups = File(dir, "backups").apply { mkdirs() }
        val db = File(dir, DATABASE_NAME)
        val app = LocalAppData.open(db, dir, open = { openChatelaineDatabase(db) })
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val day = 86_400_000L
            var now = 1_800_000_000_000L
            runBlocking {
                app.inventory.addItem("Pins")
                settings.update { it.copy(backupFolder = backups.path, lastBackupMillis = now - 2 * day) }
            }
            val loop = DesktopBackupLoop(app, settings, DesktopFiles { null }::folder, scope, wallMillis = { now })
            loop.start()
            runBlocking { withTimeout(10_000) { settings.settings.first { it.lastBackupMillis == now } } }
            assertEquals(1, backups.list()!!.size, "one backup at start")

            // Not due again the same day, but a folder just picked gets one at once.
            now += 60_000
            loop.backupNow()
            runBlocking { withTimeout(10_000) { settings.settings.first { it.lastBackupMillis == now } } }
            assertTrue(backups.list()!!.all { it.startsWith("chatelaine-backup-") })
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            app.close()
            dir.deleteRecursively()
        }
    }

    /**
     * Round 3 (owner): a failed backup is said at once and tried again 3 times with doubling waits, then not until the
     * next check.
     */
    @Test
    fun aFailedBackupIsTriedAgainThreeTimes() {
        val dir = Files.createTempDirectory("chatelaine-backups").toFile()
        val db = File(dir, DATABASE_NAME)
        val app = LocalAppData.open(db, dir, open = { openChatelaineDatabase(db) })
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            runBlocking { settings.update { it.copy(backupFolder = File(dir, "gone").path) } }
            val tries = java.util.concurrent.atomic.AtomicInteger()
            val failing = { ref: String -> tries.incrementAndGet(); throw java.io.IOException("$ref is gone") }
            DesktopBackupLoop(app, settings, failing, scope, everyMillis = 60_000, retryMillis = 50).start()
            runBlocking {
                withTimeout(10_000) { settings.settings.first { it.backupFailedMillis != null } }
                withTimeout(10_000) { while (tries.get() < 4) kotlinx.coroutines.delay(10) }
                kotlinx.coroutines.delay(1_000) // the next try is a minute away
            }
            assertEquals(4, tries.get(), "the first try and 3 more")
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            app.close()
            dir.deleteRecursively()
        }
    }

    /**
     * Fix round 5: a forced backup that fails with a good one under a day old (a folder just picked) is still tried
     * again: 3 retries, then once at each check, without starting the retries again.
     */
    @Test
    fun aFailedForcedBackupIsTriedAgainAtEachCheck() {
        val dir = Files.createTempDirectory("chatelaine-backups").toFile()
        val db = File(dir, DATABASE_NAME)
        val app = LocalAppData.open(db, dir, open = { openChatelaineDatabase(db) })
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val now = 1_800_000_000_000L
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            runBlocking { settings.update { it.copy(backupFolder = File(dir, "gone").path, lastBackupMillis = now - 3_600_000) } }
            val tries = java.util.concurrent.atomic.AtomicInteger()
            val failing = { ref: String -> tries.incrementAndGet(); throw java.io.IOException("$ref is gone") }
            val loop = DesktopBackupLoop(app, settings, failing, scope, wallMillis = { now }, everyMillis = 1_500, retryMillis = 20)
            loop.start()
            runBlocking {
                kotlinx.coroutines.delay(300)
                assertEquals(0, tries.get(), "not due at start: the last backup is an hour old")
                loop.backupNow()
                withTimeout(10_000) { while (tries.get() < 4) kotlinx.coroutines.delay(5) }
                withTimeout(10_000) { while (tries.get() < 5) kotlinx.coroutines.delay(5) }
                kotlinx.coroutines.delay(500) // retries would come within 140 ms
            }
            assertEquals(5, tries.get(), "the forced try, 3 retries, then one at the next check")
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            app.close()
            dir.deleteRecursively()
        }
    }
}
