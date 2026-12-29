package com.hazia.chatelaine.settings

import androidx.lifecycle.Lifecycle
import com.hazia.chatelaine.data.io.bytesSource
import androidx.activity.compose.setContent
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.hazia.chatelaine.ChatelaineApplication
import com.hazia.chatelaine.MainActivity
import com.hazia.chatelaine.data.DATABASE_NAME
import com.hazia.chatelaine.data.UNOPENABLE_SUFFIX
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.RecoveryState
import com.hazia.chatelaine.data.sync.DirectorySyncFolder
import com.hazia.chatelaine.data.sync.ImportReport
import com.hazia.chatelaine.data.sync.SyncFolder
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
import com.hazia.chatelaine.ui.PickedFile
import com.hazia.chatelaine.ui.PlatformFiles
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.theme.Tokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Settings, the phone layout (docs/design/settings.md), in the app as it starts, the system's pickers answered by the test. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
// Real text measuring: the legacy mode's made-up font metrics would give text another height than the phone's.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsPhoneTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val target = Tokens.size.getValue("target")
    private val kept = "$DATABASE_NAME$UNOPENABLE_SUFFIX"
    private val application: ChatelaineApplication get() = ApplicationProvider.getApplicationContext()

    private val session: AppSession by lazy {
        runBlocking { withTimeout(10_000) { application.session.filterNotNull().first() } }
    }

    /** The pickers as the test answers them; a folder is a directory under the app's files. */
    private class TestFiles(private val root: File) : PlatformFiles {
        @Volatile var nextFolder: String? = null
        @Volatile var nextZip: PickedFile? = null
        override suspend fun pickFolder(): String? = nextFolder
        override suspend fun pickBackupZip(): PickedFile? = nextZip
        /** How often a sync folder's devices were listed: once a round. */
        @Volatile var rounds = 0
        override fun folder(ref: String): SyncFolder {
            val real = DirectorySyncFolder(File(ref).toPath())
            return object : SyncFolder by real {
                override fun list(dir: String): List<String> = real.list(dir).also { if (dir == "devices") rounds++ }
            }
        }
        override fun displayName(ref: String): String = File(ref).name
        fun folderNamed(name: String): String = File(root, name).also { it.mkdirs() }.path
    }

    /** [real] after a recovery: a kept file, backups held until a restore or Start backups. */
    private class HeldAppData(private val real: AppData, private val kept: String) : AppData by real {
        @Volatile var held = true
        override suspend fun recovery() = RecoveryState(listOf(kept), waitingForOwnLog = true, backupsHeld = held)
        override suspend fun restore(zip: com.hazia.chatelaine.data.io.ByteSource): ImportReport = real.restore(zip).also { held = false }
        override suspend fun startBackups(): Boolean = held.also { held = false }
    }

    private lateinit var files: TestFiles

    @Before
    fun pickers() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            application, Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        files = TestFiles(File(application.filesDir, "picked"))
        application.files.replacement = files
    }

    private fun exists(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun waitGone(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun waitText(tag: String, text: String) = compose.waitUntil(timeoutMillis = 5_000) {
        exists(tag) && runCatching { node(tag).assertTextEquals(text) }.isSuccess
    }
    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun SemanticsNodeInteraction.isTarget() = assertHeightIsEqualTo(target)
    private fun SemanticsNodeInteraction.isSquareTarget() = assertHeightIsEqualTo(target).assertWidthIsEqualTo(target)

    /** Search's Settings button. */
    private fun openSettings() {
        waitFor("nav-settings")
        node("nav-settings").performClick()
        waitFor("settings-screen")
    }

    /** The app over [HeldAppData], on the activity in place of the application's session. */
    private fun heldSession(scope: CoroutineScope): Pair<HeldAppData, AppSession> {
        val data = HeldAppData(session.app, kept)
        val mine = AppSession(data, session.settings, scope, deviceTag = "en-GB", files = files)
        compose.runOnUiThread { compose.activity.setContent { ChatelaineApp(mine) } }
        return data to mine
    }

    @Test
    fun pickAndClearBothFolders() {
        session
        openSettings()
        node("settings-title").assertTextEquals("Settings")
        node("sync-none").assertTextContains("No folder yet.", substring = true)

        runBlocking { session.app.inventory.addItem("Pins") }
        val sync = files.folderNamed("Chatelaine sync")
        files.nextFolder = sync
        node("sync-pick").performClick()
        waitText("sync-folder-name", "Chatelaine sync")
        compose.waitUntil(timeoutMillis = 5_000) {
            runCatching { node("sync-folder-when").assertTextContains("Synced today", substring = true) }.isSuccess
        }

        val backups = files.folderNamed("Chatelaine backups")
        files.nextFolder = backups
        node("backup-pick").performScrollTo().performClick()
        waitText("backup-folder-name", "Chatelaine backups")
        node("backup-why").assertTextEquals("One backup a day; the last 7 are kept.")
        assertEquals(backups, session.settings.settings.value.backupFolder)

        node("sync-clear").performScrollTo().performClick()
        waitFor("sync-none")
        node("backup-clear").performScrollTo().performClick()
        waitFor("backup-none")
        assertNull(session.settings.settings.value.syncFolder)
        assertNull(session.settings.settings.value.backupFolder)
        assertTrue("the folder and its files stay", File(sync, "devices").isDirectory)
    }

    @Test
    fun noticeAndRestore() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val zip = runBlocking {
                session.app.inventory.addItem("Pins")
                val folder = File(application.filesDir, "made")
                val name = session.app.backup(DirectorySyncFolder(folder.toPath()), System.currentTimeMillis())
                File(folder, name!!).readBytes()
            }
            val (_, mine) = heldSession(scope)
            openSettings()
            waitText("notice-title", "A backup brings your items back")
            node("notice-body").assertTextContains("the old one is kept as “$kept”", substring = true)

            // The question: back closes it, nothing changed.
            node("notice-start-backups").performClick()
            waitFor("start-backups-dialog")
            node("start-backups-title").assertTextEquals("Start backups now?")
            back()
            waitGone("start-backups-dialog")
            assertEquals(Route.Settings, mine.nav.stack.value.last())

            files.nextZip = PickedFile("notes.zip", bytesSource("hello".encodeToByteArray()))
            node("notice-restore").performClick()
            waitFor("restore-failed")
            node("restore-failed-text").assertTextContains("“notes.zip” isn’t a Chatelaine backup.", substring = true)

            files.nextZip = PickedFile("chatelaine-backup-2027-01-15.zip", bytesSource(zip))
            node("notice-restore").performClick()
            waitText("notice-title", "Backups go on")
            node("notice-dismiss").performClick()
            waitGone("recovery-notice")
            back()
            compose.waitUntil(timeoutMillis = 5_000) { mine.nav.stack.value == listOf<Route>(Route.Search) }
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
        }
    }

    /** The phone's sizes from the tokens: targets, the rows, the question's buttons. */
    @Test
    fun sizesMatchTheDesign() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            heldSession(scope)
            files.nextFolder = files.folderNamed("sync")
            openSettings()
            node("sync-pick").performClick()
            waitFor("sync-folder")
            node("settings-back").isSquareTarget()
            node("notice-restore").isTarget()
            node("notice-start-backups").isTarget()
            node("sync-folder").assertHeightIsAtLeast(target)
            node("sync-change").isTarget()
            node("sync-clear").isTarget()
            node("notice-icon").assertWidthIsEqualTo(Tokens.size.getValue("icon"))
            (0..2).forEach { node("language-$it").performScrollTo().isTarget() }

            node("notice-start-backups").performScrollTo().performClick()
            waitFor("start-backups-keep")
            node("start-backups-keep").isTarget()
            node("start-backups-confirm").isTarget()
            node("start-backups-confirm").performClick()
            waitText("notice-title", "Backups go on")
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
        }
    }

    /** R51: what the PC changed meanwhile is looked for as the app comes back, not up to five minutes later. */
    @Test
    fun comingBackToTheAppSyncs() {
        val sync = files.folderNamed("sync")
        runBlocking { session.settings.update { it.copy(syncFolder = sync) } }
        session.sync.syncNow()
        fun settled() = runBlocking {
            session.sync.status.value.let { it.lastDoneMillis != null && !it.running } && session.app.pendingExport() == 0
        }
        // This device's own record is written as the session opens, and its sync may come right after the first one: only
        // half a second with no round tells that none is left.
        var before = files.rounds
        var since = System.currentTimeMillis()
        compose.waitUntil(timeoutMillis = 15_000) {
            val known = runBlocking { session.app.deviceId in session.app.devices.kinds() }
            if (!known || !settled() || files.rounds != before) {
                before = files.rounds
                since = System.currentTimeMillis()
            }
            System.currentTimeMillis() - since >= 500
        }

        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)

        compose.waitUntil(timeoutMillis = 5_000) { files.rounds > before }
    }
}
