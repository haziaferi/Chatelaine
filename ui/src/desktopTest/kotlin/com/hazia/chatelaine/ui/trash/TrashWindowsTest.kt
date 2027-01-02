package com.hazia.chatelaine.ui.trash

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.testApp
import com.hazia.chatelaine.ui.testDir
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The trash on Windows (docs/design/trash.md), reached from Settings, in the app over a real database. */
@OptIn(ExperimentalTestApi::class)
class TrashWindowsTest {

    private class Fixture(val app: LocalAppData, val session: AppSession)

    private fun withSession(seed: suspend (LocalAppData) -> Unit = {}, check: suspend ComposeUiTest.(Fixture) -> Unit) {
        val dir = testDir()
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            runBlocking { seed(app) }
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val session = AppSession(app, settings, scope, deviceTag = "en-GB")
            runComposeUiTest {
                setContent { ChatelaineApp(session) }
                waitFor("nav-settings")
                onNodeWithTag("nav-settings").performClick()
                waitFor("settings-trash")
                check(Fixture(app, session))
            }
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            app.close()
            dir.deleteRecursively()
        }
    }

    /** Bleach in Cabinet under the sink, and Pins with no place, both in the trash. */
    private suspend fun twoTrashed(app: LocalAppData) {
        val inv = app.inventory
        val cabinet = inv.addPlace("Cabinet under the sink")
        val bleach = inv.addItem("Bleach")
        inv.placeItem(bleach, cabinet)
        val pins = inv.addItem("Pins")
        inv.trashItem(bleach)
        inv.trashItem(pins)
    }

    private fun ComposeUiTest.exists(tag: String) = onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.waitFor(tag: String) = waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun ComposeUiTest.waitGone(tag: String) = waitUntil(timeoutMillis = 5_000) { !exists(tag) }

    /** Decision 1: Settings' "Items" › "Trash" with its count; the trash lists newest first, with days and place. */
    @Test
    fun settingsOpensTheTrash() = withSession(::twoTrashed) { f ->
        waitUntil(timeoutMillis = 5_000) {
            runCatching { onNodeWithTag("settings-trash-meta", useUnmergedTree = true).assertTextEquals("2 items · deleted for good after 30 days") }.isSuccess
        }
        onNodeWithTag("items-heading").assertTextEquals("Items")
        onNodeWithTag("settings-trash").performClick()
        waitFor("trash-row-1")
        assertEquals(Route.Trash, f.session.nav.stack.value.last())
        onNodeWithTag("trash-title").assertTextEquals("Trash")
        onNodeWithTag("trash-row-0-meta", useUnmergedTree = true).assertTextEquals("30 days left · Not placed")
        // That is what a reader hears; the row shows a dash.
        assertEquals("30 days left · –", rowMeta(EnStrings, TrashRow("pins", "Pins", 30, emptyList())))
        onNodeWithTag("trash-row-1-meta", useUnmergedTree = true).assertTextEquals("30 days left · Cabinet under the sink")
        assertTrue(!exists("trash-row-0-soon"))
    }

    /** Decision 3: Restore brings Bleach back; the notice says where, with Open. */
    @Test
    fun restoreShowsWhereItIsBack() = withSession(::twoTrashed) { f ->
        onNodeWithTag("settings-trash").performClick()
        waitFor("trash-restore-1")
        onNodeWithTag("trash-restore-1").performClick()
        waitFor("restored-text")
        onNodeWithTag("restored-text").assertTextEquals("Bleach is back in Cabinet under the sink")
        waitGone("trash-row-1")
        val bleach = runBlocking { f.app.inventory.items() }.single { it.name == "Bleach" }
        assertEquals("Cabinet under the sink", runBlocking { f.app.inventory.getPlace(bleach.placeId!!) }?.name)
        onNodeWithTag("restored-open").assertExists()
    }

    /** Decisions 4 and 5: Empty trash… asks; Esc keeps them; Empty trash empties it, and the empty state shows. */
    @Test
    fun emptyTheTrash() = withSession(::twoTrashed) { f ->
        onNodeWithTag("settings-trash").performClick()
        waitFor("trash-empty")
        onNodeWithTag("trash-empty").performClick()
        waitFor("empty-trash-title")
        onNodeWithTag("empty-trash-body").assertTextContains("2 items and their photos are deleted for good", substring = true)
        onNodeWithTag("empty-trash-keep").performKeyInput { pressKey(Key.Escape) }
        waitGone("empty-trash-title")
        assertEquals(Route.Trash, f.session.nav.stack.value.last())
        assertEquals(2, runBlocking { f.app.inventory.trash() }.size)

        onNodeWithTag("trash-empty").performClick()
        waitFor("empty-trash-confirm")
        onNodeWithTag("empty-trash-confirm").performClick()
        waitFor("empty-title")
        onNodeWithTag("empty-title").assertTextEquals("The trash is empty")
        assertTrue(!exists("trash-empty"))
        assertTrue(runBlocking { f.app.inventory.trash() }.isEmpty())
    }

    /** The notice's Open shows the item in Search's pane: Windows has no Item screen (item.md W1). */
    @Test
    fun openAfterARestoreShowsTheItemInSearch() = withSession(::twoTrashed) { f ->
        onNodeWithTag("settings-trash").performClick()
        waitFor("trash-restore-1")
        onNodeWithTag("trash-restore-1").performClick()
        waitFor("restored-open")
        onNodeWithTag("restored-open").performClick()
        waitUntil(timeoutMillis = 5_000) { f.session.nav.stack.value == listOf<Route>(Route.Search) }
        val bleach = runBlocking { f.app.inventory.items() }.single { it.name == "Bleach" }.id
        assertEquals(bleach, f.session.search.pane.value.openId)
        waitFor("item-name")
    }

    private fun ComposeUiTest.press(key: Key) {
        waitForIdle()
        onNode(isFocused()).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    /** Decision 6: the arrows reach each Restore, one after another as rows go, and Esc goes back to Settings. */
    @Test
    fun theTrashByKeyboard() = withSession({ app ->
        twoTrashed(app)
        app.inventory.trashItem(app.inventory.addItem("Scarf"))
    }) { f ->
        onNodeWithTag("settings-trash").performClick()
        waitFor("trash-restore-2")
        press(Key.DirectionDown)
        onNodeWithTag("trash-restore-0").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("trash-restore-1").assertIsFocused()
        press(Key.DirectionUp)
        onNodeWithTag("trash-restore-0").assertIsFocused()
        press(Key.DirectionDown)
        press(Key.Enter)
        waitGone("trash-row-2")
        waitForIdle()
        onNodeWithTag("trash-restore-1").assertIsFocused()
        press(Key.Enter)
        waitGone("trash-row-1")
        waitForIdle()
        onNodeWithTag("trash-restore-0").assertIsFocused()
        press(Key.Enter)
        waitFor("empty-title")
        press(Key.Escape)
        assertEquals(Route.Settings, f.session.nav.stack.value.last())
    }

    /** Decisions 4 and 6: Keep them chosen with Enter leaves the keys with the screen. */
    @Test
    fun theKeysWorkAfterKeepThem() = withSession(::twoTrashed) { f ->
        onNodeWithTag("settings-trash").performClick()
        waitFor("trash-empty")
        onNodeWithTag("trash-empty").performClick()
        waitFor("empty-trash-keep")
        press(Key.Enter)
        waitGone("empty-trash-title")
        press(Key.Escape)
        assertEquals(Route.Settings, f.session.nav.stack.value.last())
    }

    /** Each row's Restore says which item it brings back. */
    @Test
    fun eachRestoreNamesItsItem() = withSession(::twoTrashed) {
        onNodeWithTag("settings-trash").performClick()
        waitFor("trash-restore-1")
        onNodeWithTag("trash-restore-0").assertContentDescriptionEquals("Restore Pins")
        onNodeWithTag("trash-restore-1").assertContentDescriptionEquals("Restore Bleach")
    }
}
