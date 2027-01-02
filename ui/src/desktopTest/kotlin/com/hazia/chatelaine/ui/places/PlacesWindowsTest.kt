package com.hazia.chatelaine.ui.places

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
import com.hazia.chatelaine.ui.FailingApp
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Places screen on Windows (docs/design/places.md), in the app over a real database. */
@OptIn(ExperimentalTestApi::class)
class PlacesWindowsTest {

    private class Fixture(val app: LocalAppData, val session: AppSession, val failing: FailingApp)

    private fun withSession(seed: suspend (LocalAppData) -> Unit = {}, check: suspend ComposeUiTest.(Fixture) -> Unit) {
        val dir = testDir()
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            runBlocking { seed(app) }
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val failing = FailingApp(app)
            val session = AppSession(failing, settings, scope, deviceTag = "en-GB")
            runComposeUiTest {
                setContent { ChatelaineApp(session) }
                waitFor("nav-places")
                onNodeWithTag("nav-places").performClick()
                waitFor("places-screen")
                check(Fixture(app, session, failing))
            }
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            app.close()
            dir.deleteRecursively()
        }
    }

    /** Home (a site) holding Hallway with two items; Cellar, a top-level place, empty. */
    private suspend fun homeSet(app: LocalAppData) {
        val inv = app.inventory
        val home = inv.addPlace("Home", isSite = true)
        val hallway = inv.addPlace("Hallway", home)
        inv.addItem("Umbrella", hallway)
        inv.addItem("Keys", hallway)
        inv.addPlace("Cellar")
    }

    private fun ComposeUiTest.exists(tag: String) = onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.waitFor(tag: String) = waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun ComposeUiTest.waitGone(tag: String) = waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun ComposeUiTest.waitText(tag: String, text: String) = waitUntil(timeoutMillis = 5_000) {
        exists(tag) && runCatching { onNodeWithTag(tag).assertTextEquals(text) }.isSuccess
    }

    private fun ComposeUiTest.press(key: Key) = onNodeWithTag("places-screen").performKeyInput { pressKey(key) }

    /** Decision 2: sites first, then places, each row with what it holds through the tree; "Pick a place" in the pane. */
    @Test
    fun sitesThenPlaces() = withSession(::homeSet) {
        waitFor("place-row-home")
        onNodeWithTag("sites-heading").assertTextEquals("Sites")
        onNodeWithTag("places-heading").assertTextEquals("Places")
        onNodeWithTag("place-row-home").assertTextContains("2 items · 1 place", substring = true)
        onNodeWithTag("place-row-cellar").assertTextContains("Empty", substring = true)
        onNodeWithTag("place-pane-empty").assertWidthIsEqualTo(Tokens.size.getValue("pane"))
        assertTrue(!exists("place-pane"))
    }

    /** In Italian the second heading says "other" only under the sites. */
    @Test
    fun placesAreOthersOnlyUnderSites() = withSession({ it.inventory.addPlace("Cantina") }) { f ->
        runBlocking { f.session.settings.update { it.copy(language = "it") } }
        waitText("places-heading", "Posti")
        assertTrue(!exists("sites-heading"))
        f.app.inventory.addPlace("Casa", isSite = true)
        waitText("sites-heading", "Luoghi indipendenti")
        waitText("places-heading", "Altri posti")
    }

    /** R09 on the screens: Places, Home, Bathroom, the cabinet under the sink, and the scale remover is seen there. */
    @Test
    fun beforeBuyingTheCabinetIsLookedUp() = withSession({ app ->
        val inv = app.inventory
        val cabinet = inv.addPlace("Sink cabinet", inv.addPlace("Bathroom", inv.addPlace("Home", isSite = true)))
        inv.addItem("Scale remover", cabinet)
        inv.addItem("Bleach", cabinet)
        inv.addItem("Hammer", inv.addPlace("Cellar"))
    }) {
        for (step in listOf("place-row-home", "place-child-bathroom", "place-child-sink-cabinet")) {
            waitFor(step)
            onNodeWithTag(step).performClick()
        }
        waitText("place-path-1", "Bathroom")
        waitFor("place-item-1")
        onNodeWithTag("place-item-0").assertTextContains("Bleach", substring = true)
        onNodeWithTag("place-item-1").assertTextContains("Scale remover", substring = true)
        assertTrue(!exists("place-item-2"))
    }

    /** Decision 4: New place adds a place (or a site) and opens it in the pane; Add place waits for a name. */
    @Test
    fun newPlaceOpensInThePane() = withSession {
        waitFor("empty-title")
        onNodeWithTag("empty-title").assertTextEquals("No places yet")
        onNodeWithTag("place-new").performClick()
        waitFor("new-place-field")
        onNodeWithTag("places-panel").assertExists()
        onNodeWithTag("new-place-add").assertIsNotEnabled()
        onNodeWithTag("new-place-field").performTextInput("Garage")
        onNodeWithTag("new-place-add").assertIsEnabled()
        onNodeWithTag("new-place-add").performClick()
        waitGone("places-panel")
        waitFor("place-row-garage")
        waitFor("place-name")
        onNodeWithTag("place-name").assertTextContains("Garage", substring = true)
        onNodeWithTag("place-path").assertTextEquals("Top level")
        onNodeWithTag("place-row-garage").performClick()

        // A site: no Move place… on its page.
        onNodeWithTag("place-new").performClick()
        waitFor("new-place-field")
        onNodeWithTag("new-place-field").performTextInput("Allotment")
        waitText("new-place-where", "A top-level place. Move it into another from its page.")
        onNodeWithTag("new-place-site").performClick()
        waitText("new-place-where", "A separate site: it is not inside any other.")
        onNodeWithTag("new-place-add").performClick()
        waitFor("place-row-allotment")
        waitText("place-path", "A site")
        assertTrue(!exists("place-move"))
    }

    /** The keys: the arrows show the next place in the pane, Esc closes the pane, then goes back to Search. */
    @Test
    fun keysWalkTheList() = withSession(::homeSet) { f ->
        waitFor("place-row-home")
        press(Key.DirectionDown)
        waitFor("place-pane")
        waitText("place-path", "A site")
        press(Key.DirectionDown)
        waitText("place-path", "Top level")
        press(Key.Escape)
        waitGone("place-pane")
        assertEquals(null, f.session.places.state.value.openId)
        press(Key.Escape)
        waitFor("search-field")
        assertEquals(listOf<Route>(Route.Search), f.session.nav.stack.value)
    }

    /** Decision 6 (place.md 11): a place deleted on the other device closes its pane and Places says so. */
    @Test
    fun deletedElsewhereClosesThePane() = withSession(::homeSet) { f ->
        waitFor("place-row-cellar")
        onNodeWithTag("place-row-cellar").performClick()
        waitFor("place-pane")
        val cellar = runBlocking { f.app.inventory.topLevelPlaces() }.single { it.name == "Cellar" }.id
        runBlocking { f.app.inventory.deletePlace(cellar) }
        waitGone("place-pane")
        waitFor("place-deleted")
        onNode(hasText("This place was deleted on another device.")).assertExists()
        waitGone("place-row-cellar")
    }

    /** Decision 4: "A site of its own" is one check box, on or off, its words with it. */
    @Test
    fun theSiteCheckIsOneControl() = withSession { _ ->
        onNodeWithTag("place-new").performClick()
        waitFor("new-place-site")
        onNodeWithTag("new-place-site").assertIsOff().performClick()
        waitForIdle()
        onNodeWithTag("new-place-site").assertIsOn()
        val toggles = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState), useUnmergedTree = true)
        assertEquals(1, toggles.fetchSemanticsNodes().size)
    }

    private fun ComposeUiTest.focused(tag: String) = runCatching { onNodeWithTag(tag).assertIsFocused() }.isSuccess

    /** Decision 7: the field at the top finds a place anywhere in the tree, by its path; a click opens it, the field empty again shows all. */
    @Test
    fun aPlaceIsFoundByItsPath() = withSession(::homeSet) {
        waitFor("place-row-home")
        onNodeWithTag("places-find").performTextInput("home hall")
        waitFor("place-row-hallway")
        onNodeWithTag("place-row-hallway").assertTextContains("Home › Hallway", substring = true).assertTextContains("2 items", substring = true)
        for (tag in listOf("place-row-home", "place-row-cellar", "sites-heading", "places-heading")) assertTrue(!exists(tag), tag)

        onNodeWithTag("place-row-hallway").performClick()
        waitText("place-path-0", "Home")
        assertTrue(exists("place-row-hallway"), "the places found stay as one opens")
        onNodeWithTag("places-find").performTextClearance()
        waitFor("place-row-cellar")
        waitFor("sites-heading")

        onNodeWithTag("places-find").performTextInput("attic")
        waitText("empty-title", "Nothing matches “attic”")
        assertTrue(!exists("place-row-home"))
    }

    /** Decision 7, the field's keys as Search's: Ctrl+F, the arrows and Enter from the field, Delete its own, Esc step by step. */
    @Test
    fun theFindFieldsKeys() = withSession(::homeSet) { f ->
        waitFor("place-row-home")
        onNodeWithTag("places-screen").performKeyInput { keyDown(Key.CtrlLeft); pressKey(Key.F); keyUp(Key.CtrlLeft) }
        waitUntil(timeoutMillis = 5_000) { focused("places-find") }
        fun key(key: Key) = onNodeWithTag("places-find").performKeyInput { pressKey(key) }

        onNodeWithTag("places-find").performTextInput("ho")
        waitFor("place-row-home")
        waitGone("place-row-cellar")
        key(Key.Enter)
        waitText("place-path", "A site")
        waitForIdle()
        assertTrue(focused("places-find"), "opening from the field leaves the cursor in it")
        key(Key.Delete)
        waitForIdle()
        assertTrue(!exists("delete-dialog"), "Delete in the field is the field's")

        onNodeWithTag("places-find").performTextClearance()
        waitFor("place-row-cellar")
        key(Key.DirectionDown)
        waitText("place-path", "Top level")
        waitForIdle()
        assertTrue(focused("places-find"))

        onNodeWithTag("places-find").performTextInput("home")
        waitGone("place-row-cellar")
        key(Key.Escape)
        waitGone("place-pane")
        assertTrue(!exists("place-row-cellar"))
        key(Key.Escape)
        waitFor("place-row-cellar")
        assertEquals(Route.Places, f.session.nav.stack.value.last())
        key(Key.Escape)
        waitFor("search-field")
    }

    /** A name whose save failed is not thrown away by Esc in the field: Esc closes the pane, which saves it again. */
    @Test
    fun escInTheFieldKeepsAnUnsavedName() = withSession(::homeSet) { f ->
        waitFor("place-row-cellar")
        onNodeWithTag("place-row-cellar").performClick()
        waitFor("place-name")
        onNodeWithTag("place-name").performTextClearance()
        onNodeWithTag("place-name").performTextInput("Wine cellar")
        f.failing.failing = true
        onNodeWithTag("places-find").performClick()
        f.failing.awaitFailure()
        waitUntil(timeoutMillis = 5_000) { focused("places-find") }
        f.failing.failing = false
        onNodeWithTag("places-find").performKeyInput { pressKey(Key.Escape) }
        waitGone("place-pane")
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.places() }.any { it.name == "Wine cellar" } }
    }

    /** A place just added is in view, whatever was typed to find another; Places opened again shows them all. */
    @Test
    fun theFieldIsEmptyAfterANewPlaceAndAfterLeaving() = withSession(::homeSet) { f ->
        waitFor("place-row-home")
        onNodeWithTag("places-find").performTextInput("home")
        waitGone("place-row-cellar")
        onNodeWithTag("place-new").performClick()
        waitFor("new-place-field")
        onNodeWithTag("new-place-field").performTextInput("Garage")
        onNodeWithTag("new-place-add").performClick()
        waitFor("place-row-garage")
        waitFor("place-row-cellar")

        onNodeWithTag("places-find").performTextInput("home")
        waitGone("place-row-cellar")
        onNodeWithTag("places-back").performClick()
        waitFor("nav-places")
        onNodeWithTag("nav-places").performClick()
        waitFor("place-row-cellar")

        // Left from a screen over it, as an item opened from Mark items or Fields does: both go in one step. Back on
        // Places from there, the text is still in the field.
        val nav = f.session.nav
        onNodeWithTag("places-find").performTextInput("home")
        waitGone("place-row-cellar")
        runOnIdle { nav.open(Route.Fields) }
        waitGone("places-screen")
        runOnIdle { nav.back() }
        waitFor("place-row-home")
        assertFalse(exists("place-row-cellar"))
        runOnIdle { nav.open(Route.Fields) }
        waitGone("places-screen")
        runOnIdle { while (nav.stack.value.last() != Route.Search) nav.back() }
        waitFor("nav-places")
        onNodeWithTag("nav-places").performClick()
        waitFor("place-row-cellar")
    }
}
