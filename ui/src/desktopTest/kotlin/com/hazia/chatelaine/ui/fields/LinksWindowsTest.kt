package com.hazia.chatelaine.ui.fields

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.test.v2.runComposeUiTest
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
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
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A link field in Search's item pane and Places' place pane on Windows (docs/design/fields.md decision 10). */
@OptIn(ExperimentalTestApi::class)
class LinksWindowsTest {

    private class Home(val app: LocalAppData, val session: AppSession, val cabinet: String, val bleach: String, val cloths: String, val goesWith: String)

    /** Bleach and Rubber gloves in Home › Cabinet; Window cloths nowhere. */
    private fun withHome(check: suspend ComposeUiTest.(Home) -> Unit) {
        val dir = testDir()
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val session = AppSession(app, FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json")), scope, deviceTag = "en-GB")
            val home = runBlocking {
                val inv = app.inventory
                val cabinet = inv.addPlace("Cabinet", inv.addPlace("Home", isSite = true))
                val bleach = inv.addItem("Bleach", cabinet)
                inv.setQuantity(inv.addItem("Rubber gloves", cabinet), 3, approx = true)
                val cloths = inv.addItem("Window cloths")
                val goesWith = app.fields.define("Goes with", FieldType.LINK, multi = true)
                app.fields.attachToItem(goesWith, bleach)
                app.fields.attachToPlace(goesWith, cabinet)
                Home(app, session, cabinet, bleach, cloths, goesWith)
            }
            runComposeUiTest {
                setContent { ChatelaineApp(session) }
                waitFor("nav-places")
                check(home)
            }
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            app.close()
            dir.deleteRecursively()
        }
    }

    /** The window itself, not onRoot(): a tooltip open over it is a root of its own. */
    private fun ComposeUiTest.window() = onAllNodes(isRoot()).onFirst()

    private fun ComposeUiTest.exists(tag: String) = onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.waitFor(tag: String) = waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun ComposeUiTest.waitGone(tag: String) = waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun links(h: Home, owner: String) = runBlocking { (h.app.fields.get(owner, h.goesWith) as? FieldInput.Link)?.ids }

    /** Typed, picked and linked with the keyboard alone; Esc closes the list; the row opens what it links to. */
    @Test
    fun linkingFromTheKeyboard() = withHome { h ->
        runOnIdle { h.session.nav.open(Route.Item(h.bleach)) }
        waitFor("link-add-0")
        onNodeWithTag("link-add-0").performScrollTo().performClick()
        waitFor("link-pick-0")
        waitForIdle()
        onNodeWithTag("link-find").assertIsFocused()
        onNodeWithTag("link-here").assertTextEquals("In this place")
        // A reader hears the count in words, not "≈3".
        onNodeWithTag("link-pick-0").assertTextEquals("Rubber gloves", "about 3")
        onNodeWithTag("link-confirm").assertIsNotEnabled()
        onNodeWithTag("link-find").performKeyInput { pressKey(Key.Escape) }
        waitGone("link-find")

        onNodeWithTag("link-add-0").performClick()
        waitFor("link-find")
        onNodeWithTag("link-find").performTextInput("window")
        waitFor("link-items")
        // Nothing is picked: Enter does nothing.
        onNodeWithTag("link-find").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertNull(links(h, h.bleach))
        onNodeWithTag("link-find").performKeyInput { pressKey(Key.Tab) }
        onNodeWithTag("link-pick-0").assertIsFocused().assertTextContains("Window cloths").performKeyInput { pressKey(Key.Enter) }
        onNodeWithTag("link-pick-0-check", useUnmergedTree = true).assertExists()
        onNodeWithTag("link-confirm").assertIsEnabled()
        onNodeWithTag("link-pick-0").performKeyInput { pressKey(Key.Enter) }
        waitFor("link-0-0")
        assertFalse(exists("link-find"))
        assertEquals(listOf(h.cloths), links(h, h.bleach))
        onNodeWithTag("link-0-0").assertTextContains("Window cloths").assertTextContains("not placed")

        onNodeWithTag("link-0-0").performScrollTo().performClick()
        waitUntil(timeoutMillis = 5_000) { runCatching { onNodeWithTag("item-name").assertTextEquals("Window cloths") }.isSuccess }
    }

    @Test
    fun onAPlace() = withHome { h ->
        runOnIdle { h.session.nav.open(Route.Places) }
        waitFor("place-row-home")
        onNodeWithTag("place-row-home").performClick()
        waitFor("place-child-cabinet")
        onNodeWithTag("place-child-cabinet").performClick()
        waitFor("link-add-0")
        onNodeWithTag("link-add-0").performScrollTo().performClick()
        waitFor("link-pick-0")
        // This place itself is greyed.
        onNodeWithTag("link-pick-3").assertTextContains("this place").assertIsNotEnabled()
        // The panel keeps its place as its list changes.
        val open = onNodeWithTag("place-panel").getBoundsInRoot()
        onNodeWithTag("link-find").performTextInput("zzz")
        waitFor("link-none")
        assertEquals(open, onNodeWithTag("place-panel").getBoundsInRoot())
        onNodeWithTag("link-find").performTextReplacement("glov")
        waitFor("link-items")
        onNodeWithTag("link-pick-0").performClick()
        // Back in the field, Enter links what is picked.
        onNodeWithTag("link-find").performClick().performKeyInput { pressKey(Key.Enter) }
        waitFor("link-0-0")
        onNodeWithTag("link-0-0-remove").performScrollTo().performClick()
        waitGone("link-0-0")
        waitFor("undo-text")
        onNodeWithTag("undo-text").assertTextEquals("Removed “Rubber gloves” from “Goes with”")
        onNodeWithTag("undo").performClick()
        waitFor("link-0-0")
        onNodeWithTag("link-0-0").performScrollTo().performClick()
        waitUntil(timeoutMillis = 5_000) { runCatching { onNodeWithTag("item-name").assertTextEquals("Rubber gloves") }.isSuccess }
    }

    /** R46: ✕ beside the name of a field added here takes it off, from the keyboard too; one from a tag has none. */
    @Test
    fun aFieldIsTakenOff() = withHome { h ->
        runBlocking {
            val inv = h.app.inventory
            val tag = inv.addTag("cleaning")
            inv.tag(listOf(h.bleach), tag)
            inv.tagPlace(h.cabinet, tag)
            h.app.fields.define("Amount", FieldType.TEXT, tagIds = listOf(tag))
            h.app.fields.addLink(h.bleach, h.goesWith, h.cloths)
        }
        runOnIdle { h.session.nav.open(Route.Item(h.bleach)) }
        waitFor("field-1-remove")
        onNodeWithTag("field-0-label").assertTextEquals("Amount")
        assertFalse(exists("field-0-remove"))
        waitFor("link-1-0")
        onNodeWithTag("field-1-remove").performScrollTo().assertContentDescriptionEquals("Remove Goes with")
        onNodeWithTag("field-1-remove").requestFocus()
        onNodeWithTag("field-1-remove").performKeyInput { pressKey(Key.Enter) }
        waitGone("field-1-label")
        waitFor("undo-text")
        onNodeWithTag("undo-text").assertTextEquals("Removed “Goes with”")
        assertTrue(exists("field-0-label"))
        // The pane has the keys again: Ctrl+Z is Undo.
        waitForIdle()
        window().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        waitFor("link-1-0")
        onNodeWithTag("link-1-0").assertTextContains("Window cloths")

        runOnIdle { h.session.places.open(h.cabinet); h.session.nav.open(Route.Places) }
        waitFor("field-1-remove")
        assertFalse(exists("field-0-remove"))
        onNodeWithTag("field-1-remove").performScrollTo().performClick()
        waitGone("field-1-label")
        waitFor("undo")
        onNodeWithTag("undo").performClick()
        waitFor("field-1-remove")
        waitGone("undo")
        onNodeWithTag("field-1-remove").requestFocus()
        onNodeWithTag("field-1-remove").performKeyInput { pressKey(Key.Enter) }
        waitGone("field-1-label")
        waitForIdle()
        window().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        waitFor("field-1-label")
    }

    /** R44: a date's text deleted and the field left, the date is gone, on an item's and a place's pane; Esc instead keeps it. */
    @Test
    fun aDateIsEmptied() = withHome { h ->
        val fields = h.app.fields
        val date = FieldInput.Date(2027, 3, 31)
        val cleaned = runBlocking { fields.define("Last cleaned", FieldType.DATE, itemId = h.bleach, placeId = h.cabinet) }
        for (owner in listOf(h.bleach, h.cabinet)) {
            runBlocking { fields.set(owner, cleaned, date) }
            runOnIdle {
                if (owner == h.bleach) h.session.nav.open(Route.Item(owner)) else { h.session.places.open(owner); h.session.nav.open(Route.Places) }
            }
            waitFor("field-1-remove")
            waitUntil(timeoutMillis = 5_000) { runCatching { onNodeWithTag("field-1").assertTextContains("31 Mar 2027") }.isSuccess }
            onNodeWithTag("field-1").performScrollTo().performClick()
            onNodeWithTag("field-1").performTextReplacement("")
            onNodeWithTag("field-1").performKeyInput { pressKey(Key.Escape) }
            waitForIdle()
            onNodeWithTag("field-1").assertTextContains("31 Mar 2027")
            assertEquals(date, runBlocking { fields.get(owner, cleaned) })
            onNodeWithTag("field-1").performClick()
            onNodeWithTag("field-1").performTextReplacement("")
            onNodeWithTag("field-1").performKeyInput { pressKey(Key.Tab) }
            waitUntil(timeoutMillis = 5_000) { runBlocking { fields.get(owner, cleaned) } == FieldInput.EMPTIED }
        }
    }

    /** From an item's pane, a link to a place opens it in Places; the panel keeps its place as its list changes. */
    @Test
    fun aLinkedPlaceOpens() = withHome { h ->
        runBlocking { h.app.fields.addLink(h.bleach, h.goesWith, h.cabinet) }
        runOnIdle { h.session.nav.open(Route.Item(h.bleach)) }
        waitFor("link-add-0")
        onNodeWithTag("link-add-0").performScrollTo().performClick()
        waitFor("link-pick-0")
        val open = onNodeWithTag("item-panel").getBoundsInRoot()
        onNodeWithTag("link-find").performTextInput("zzz")
        waitFor("link-none")
        assertEquals(open, onNodeWithTag("item-panel").getBoundsInRoot())
        onNodeWithTag("pop-close").performClick()
        waitGone("link-find")
        onNodeWithTag("link-0-0").performScrollTo().performClick()
        waitFor("place-pane")
        waitUntil(timeoutMillis = 5_000) { runCatching { onNodeWithTag("place-name").assertTextContains("Cabinet") }.isSuccess }
    }
}
