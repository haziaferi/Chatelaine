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
}
