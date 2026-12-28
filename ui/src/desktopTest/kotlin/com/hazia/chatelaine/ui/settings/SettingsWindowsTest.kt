package com.hazia.chatelaine.ui.settings

import com.hazia.chatelaine.data.io.bytesSource
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.UNOPENABLE_SUFFIX
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.sync.DirectorySyncFolder
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
import com.hazia.chatelaine.ui.PickedFile
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.components.BUTTON_MIN
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.testApp
import com.hazia.chatelaine.ui.testDir
import com.hazia.chatelaine.ui.theme.Tokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Settings on Windows (docs/design/settings.md, W1 to W4), in the app over a real database, the pickers faked. */
@OptIn(ExperimentalTestApi::class)
class SettingsWindowsTest {

    private val size = Tokens.size
    private val target = size.getValue("target")
    private val kept = "$DATABASE_NAME$UNOPENABLE_SUFFIX"

    private class Fixture(val app: LocalAppData, val session: AppSession, val files: FakeFiles, val dir: File) {
        fun folder(name: String): String = File(dir, name).also { it.mkdirs() }.path
    }

    /** A database file that will not open: the app makes a new one, keeps the old, and holds backups (R50). */
    private fun damaged(dir: File) = File(dir, DATABASE_NAME).writeBytes(Random(7).nextBytes(4096))

    private fun withSettings(
        before: (File) -> Unit = {},
        wrap: (LocalAppData) -> com.hazia.chatelaine.data.app.AppData = { it },
        check: suspend ComposeUiTest.(Fixture) -> Unit,
    ) {
        val dir = testDir()
        before(dir)
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val files = FakeFiles()
            val session = AppSession(wrap(app), settings, scope, deviceTag = "en-GB", files = files)
            runComposeUiTest {
                setContent { ChatelaineApp(session) }
                waitFor("nav-settings")
                onNodeWithTag("nav-settings").performClick()
                waitFor("settings-screen")
                check(Fixture(app, session, files, dir))
            }
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            app.close()
            dir.deleteRecursively()
        }
    }

    private fun ComposeUiTest.exists(tag: String) = onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.waitFor(tag: String) = waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun ComposeUiTest.waitGone(tag: String) = waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun ComposeUiTest.waitText(tag: String, text: String, substring: Boolean = false) = waitUntil(timeoutMillis = 5_000) {
        exists(tag) && runCatching {
            if (substring) onNodeWithTag(tag).assertTextContains(text, substring = true) else onNodeWithTag(tag).assertTextEquals(text)
        }.isSuccess
    }

    private fun SemanticsNodeInteraction.isTarget() = assertHeightIsEqualTo(target)
    private fun SemanticsNodeInteraction.isSquareTarget() = assertHeightIsEqualTo(target).assertWidthIsEqualTo(target)

    @Test
    fun pickAndClearBothFolders() = withSettings { f ->
        // A new install: neither folder, each section saying what its folder is for.
        onNodeWithTag("settings-title").assertTextEquals("Settings")
        onNodeWithTag("sync-none").assertTextContains("No folder yet.", substring = true)
        onNodeWithTag("backup-none").assertTextContains("No folder yet.", substring = true)

        runBlocking { f.app.inventory.addItem("Pins") }
        val sync = f.folder("Chatelaine sync")
        f.files.nextFolder = sync
        onNodeWithTag("sync-pick").performClick()
        waitText("sync-folder-name", "Chatelaine sync")
        waitText("sync-folder-when", "Synced today", substring = true)
        onNodeWithTag("sync-change").assertTextEquals("Change folder")

        val backups = f.folder("Chatelaine backups")
        f.files.nextFolder = backups
        onNodeWithTag("backup-pick").performClick()
        waitText("backup-folder-name", "Chatelaine backups")
        onNodeWithTag("backup-folder-when").assertTextEquals("No backup yet")
        onNodeWithTag("backup-why").assertTextEquals("One backup a day; the last 7 are kept.")

        // A folder that cannot be opened: said in its section; the folder stays.
        val gone = f.folder("gone")
        f.files.unreadable += gone
        f.files.nextFolder = gone
        onNodeWithTag("backup-change").performClick()
        waitFor("pick-failed")
        onNodeWithTag("pick-failed-text").assertTextContains("can’t be opened", substring = true)
        onNodeWithTag("backup-folder-name").assertTextEquals("Chatelaine backups")

        onNodeWithTag("sync-clear").performClick()
        waitFor("sync-none")
        onNodeWithTag("backup-clear").performClick()
        waitFor("backup-none")
        assertNull(f.session.settings.settings.value.syncFolder)
        assertNull(f.session.settings.settings.value.backupFolder)
        assertTrue(File(sync, "devices").isDirectory, "the folder and its files stay")
    }

    @Test
    fun noticeAndRestore() = withSettings(before = ::damaged) { f ->
        // No sync folder: "a backup brings your items back", Restore the primary.
        waitText("notice-title", "A backup brings your items back")
        onNodeWithTag("notice-body").assertTextContains("the old one is kept as “$kept”", substring = true)
        onNodeWithTag("backup-heading").assertExists()
        assertTrue(!exists("notice-dismiss"), "no Hide while backups wait")

        // A file that is not a backup: said under the note's text, the note as it was.
        f.files.nextZip = PickedFile("notes.zip", bytesSource("hello".encodeToByteArray()))
        onNodeWithTag("notice-restore").performClick()
        waitFor("restore-failed")
        onNodeWithTag("restore-failed-text").assertTextEquals(
            "“notes.zip” isn’t a Chatelaine backup. Pick a file named like “chatelaine-backup-2026-11-30.zip”.",
        )

        // A real backup: merged, and backups go on; Hide this note then hides it.
        val other = testDir()
        val zip = testApp(other).use { b ->
            val folder = File(other, "backups")
            val name = runBlocking { b.inventory.addItem("Pins"); b.backup(DirectorySyncFolder(folder.toPath()), 1_800_000_000_000L) }
            File(folder, name!!).readBytes()
        }
        other.deleteRecursively()
        f.files.nextZip = PickedFile("chatelaine-backup-2027-01-15.zip", bytesSource(zip))
        onNodeWithTag("notice-restore").performClick()
        waitText("notice-title", "Backups go on")
        onNodeWithTag("notice-body").assertTextEquals(
            "A backup was restored, so your earlier items are back. The damaged file is still kept as “$kept”.",
        )
        assertTrue(!exists("restore-failed"))
        assertEquals(listOf("Pins"), runBlocking { f.app.inventory.items() }.map { it.name })
        onNodeWithTag("notice-dismiss").performClick()
        waitGone("recovery-notice")
    }

    /** Decision 4 and W3/W4: the question, Keep waiting focused; Esc closes it first, then goes back to Search. */
    @Test
    fun startBackupsAsksFirst() = withSettings(before = ::damaged) { f ->
        waitFor("recovery-notice") // it moves what is under it
        f.files.nextFolder = f.folder("sync")
        onNodeWithTag("sync-pick").performClick()
        waitText("notice-title", "Your items are being read back")
        onNodeWithTag("notice-start-backups").performClick()
        waitFor("start-backups-dialog")
        onNodeWithTag("start-backups-title").assertTextEquals("Start backups now?")
        onNodeWithTag("start-backups-body").assertTextContains("Backups start again from what this device has now.", substring = true)
        waitUntil(timeoutMillis = 5_000) { runCatching { onNodeWithTag("start-backups-keep").assertIsFocused() }.isSuccess }
        onNodeWithTag("start-backups-keep").assertWidthIsAtLeast(BUTTON_MIN)
        onNodeWithTag("start-backups-dialog").assertWidthIsEqualTo(size.getValue("panel-wide"))
        onNodeWithTag("settings-screen").performKeyInput { pressKey(Key.Escape) }
        waitGone("start-backups-dialog")
        assertEquals(Route.Settings, f.session.nav.stack.value.last(), "Esc closed the question only")

        // Opened with the keyboard, it gives it back to its button.
        waitForIdle()
        onNodeWithTag("notice-start-backups").requestFocus()
        waitForIdle()
        onNodeWithTag("settings-screen").performKeyInput { pressKey(Key.Enter) }
        waitFor("start-backups-dialog")
        onNodeWithTag("settings-screen").performKeyInput { pressKey(Key.Escape) }
        waitGone("start-backups-dialog")
        waitForIdle()
        onNodeWithTag("notice-start-backups").assertIsFocused()

        onNodeWithTag("notice-start-backups").performClick()
        waitFor("start-backups-confirm")
        onNodeWithTag("start-backups-confirm").performClick()
        waitText("notice-title", "Backups go on")
        onNodeWithTag("notice-body").assertTextContains("Backups start from what this device has now", substring = true)

        onNodeWithTag("settings-screen").performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = 5_000) { f.session.nav.stack.value == listOf<Route>(Route.Search) }
    }

    /** Several kept files (a second damage): the newest named, set aside with a time in its name, the other counted. */
    @Test
    fun severalKeptFilesNameTheNewest() = withSettings(before = { dir ->
        File(dir, kept).writeText("an earlier damaged file")
        damaged(dir)
    }) {
        waitFor("notice-body")
        onNodeWithTag("notice-body").assertTextContains("the old one is kept as “$kept-", substring = true)
        onNodeWithTag("notice-body").assertTextContains("” (and 1 older one).", substring = true)
    }

    /** Fix round 5 (L1): while a restore runs, Restore reads "Restoring…" and Start backups is not offered. */
    private val restoreGate = java.util.concurrent.CountDownLatch(1)

    @Test
    fun startBackupsWaitsWhileARestoreRuns() = withSettings(before = ::damaged, wrap = { real ->
        object : com.hazia.chatelaine.data.app.AppData by real {
            override suspend fun restore(zip: com.hazia.chatelaine.data.io.ByteSource): com.hazia.chatelaine.data.sync.ImportReport {
                kotlinx.coroutines.withContext(Dispatchers.IO) { restoreGate.await(10, java.util.concurrent.TimeUnit.SECONDS) }
                return real.restore(zip)
            }
        }
    }) { f ->
        waitFor("notice-start-backups")
        f.files.nextZip = PickedFile("notes.zip", bytesSource("hello".encodeToByteArray()))
        onNodeWithTag("notice-restore").performClick()
        try {
            waitText("notice-restore", "Restoring…")
            onNodeWithTag("notice-start-backups").assertIsNotEnabled()
        } finally {
            restoreGate.countDown()
        }
        waitFor("restore-failed")
        onNodeWithTag("notice-start-backups").assertIsEnabled()
    }

    /** Fix round 1 (M3): the kept file deleted while backups wait: the note stays, without its kept-file sentence. */
    @Test
    fun theHoldShowsWithNoKeptFile() = withSettings(before = ::damaged) { f ->
        waitText("notice-title", "A backup brings your items back")
        assertTrue(File(f.dir, kept).delete())
        runBlocking {
            f.session.settings.update { it.copy(backupFolder = f.folder("backups")) }
            f.session.settingsScreen.refresh()
        }
        waitText(
            "notice-body",
            "Restore a backup, or pick the sync folder your other devices use. Until then, backups wait, so they don’t " +
                "replace good ones.",
        )
        waitText("backup-folder-when", "No backup yet · backups wait")
        onNodeWithTag("notice-restore").assertExists()
        onNodeWithTag("notice-start-backups").assertExists()
    }

    /** Decision 8: the device's language first, then each language in its own name; a pick applies at once. */
    @Test
    fun languageRows() = withSettings { f ->
        onNodeWithTag("language-0").assertTextEquals("Same as the device (English)").assertIsSelected()
        onNodeWithTag("language-1").assertTextEquals("English").assertIsNotSelected()
        onNodeWithTag("language-2").assertTextEquals("Italiano")
        onNodeWithTag("language-2").performClick()
        waitText("settings-title", "Impostazioni")
        onNodeWithTag("language-2").assertIsSelected()
        onNodeWithTag("language-0").assertTextEquals("Come il dispositivo (English)")
        assertEquals(AppLanguage.IT, f.session.language.value)
    }

    /** States: a failing sync and a failing backup each show their line under the folder's row. */
    @Test
    fun failuresShowUnderTheirFolder() = withSettings { f ->
        val gone = f.folder("gone")
        f.files.unreadable += gone
        runBlocking {
            f.session.settings.update { it.copy(syncFolder = gone, backupFolder = gone, backupFailedMillis = 1L) }
        }
        f.session.sync.syncNow()
        waitFor("sync-failed")
        onNodeWithTag("sync-failed-text").assertTextContains("The last sync couldn’t finish.", substring = true)
        waitText("sync-folder-when", "Not synced yet")
        onNodeWithTag("backup-failed-text").assertTextContains("The last backup couldn’t be written", substring = true)
    }

    /** Every size from the tokens: targets, the column, the language list, the note's edge and icon. */
    @Test
    fun sizesMatchTheDesign() = withSettings(before = ::damaged) { f ->
        waitFor("recovery-notice") // it moves what is under it
        f.files.nextFolder = f.folder("sync")
        onNodeWithTag("sync-pick").performClick()
        waitFor("sync-folder")
        onNodeWithTag("settings-back").isSquareTarget().assert(hasContentDescription("Back to Search"))
        onNodeWithTag("sync-change").isTarget()
        onNodeWithTag("sync-clear").isTarget()
        onNodeWithTag("backup-pick").isTarget()
        onNodeWithTag("notice-restore").isTarget()
        onNodeWithTag("notice-start-backups").isTarget()
        onNodeWithTag("sync-folder").assertHeightIsAtLeast(target)
        onNodeWithTag("notice-icon").assertWidthIsEqualTo(size.getValue("icon"))
        (0..2).forEach { onNodeWithTag("language-$it").isTarget().assertWidthIsEqualTo(size.getValue("panel")) }
        onNodeWithTag("settings-column").assertWidthIsEqualTo(size.getValue("content"))
        val gutter = Tokens.space.getValue("gutter")
        assertEquals(gutter, onNodeWithTag("recovery-notice").getUnclippedBoundsInRoot().left)

        // The note's edge: `size-rule-strong` in `colour-info` (the palette is the system's, light or dark).
        val image = onNodeWithTag("recovery-notice").captureToImage().toPixelMap()
        val y = image.height / 2
        val edge = image[(0.5f * density.density).toInt(), y]
        assertTrue(edge == Tokens.light.info || edge == Tokens.dark.info, "edge $edge")
    }
}
