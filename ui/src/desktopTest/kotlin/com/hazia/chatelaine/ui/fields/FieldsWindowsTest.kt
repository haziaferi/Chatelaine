package com.hazia.chatelaine.ui.fields

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.KeyInjectionScope
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsMatcher.Companion.expectValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Fields screen on Windows (docs/design/fields.md, decision 9), from Settings, in the app over a real database. */
@OptIn(ExperimentalTestApi::class)
class FieldsWindowsTest {

    private class Fixture(val app: LocalAppData, val session: AppSession)

    private fun withSession(seed: suspend (LocalAppData) -> Unit = ::brandAndShirt, check: suspend ComposeUiTest.(Fixture) -> Unit) {
        val dir = testDir()
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            runBlocking {
                app.fields.ensureInventoryPresets()
                seed(app)
            }
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val session = AppSession(app, settings, scope, deviceTag = "en-GB")
            runComposeUiTest {
                setContent { ChatelaineApp(session) }
                waitFor("nav-settings")
                check(Fixture(app, session))
            }
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            app.close()
            dir.deleteRecursively()
        }
    }

    /** Brand, on the tag clothes and on Shirt, which holds "Acme" in it. */
    private suspend fun brandAndShirt(app: LocalAppData) {
        val inv = app.inventory
        val clothes = inv.addTag("clothes")
        val shirt = inv.addItem("Shirt")
        val brand = app.fields.define("Brand", FieldType.TEXT)
        app.fields.attachToTag(brand, clothes)
        app.fields.attachToItem(brand, shirt)
        app.fields.set(shirt, brand, FieldInput.Text("Acme"))
    }

    private fun ComposeUiTest.exists(tag: String) =
        onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.waitFor(tag: String) = waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun ComposeUiTest.waitGone(tag: String) = waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun ComposeUiTest.waitText(tag: String, text: String) = waitUntil(timeoutMillis = 5_000) {
        exists(tag) && runCatching { onNodeWithTag(tag, useUnmergedTree = true).assertTextEquals(text) }.isSuccess
    }
    private fun ComposeUiTest.keys(block: KeyInjectionScope.() -> Unit) = onNodeWithTag("fields-screen").performKeyInput(block)

    private fun ComposeUiTest.openFields() {
        onNodeWithTag("nav-settings").performClick()
        waitFor("settings-fields")
        onNodeWithTag("settings-fields").performScrollTo().performClick()
        waitFor("fields-screen")
        // The list is read once the screen is open.
        waitFor("field-row-0")
    }

    /** Decisions 1 and 2: Settings' "Fields" with its count; the two sections, each row with what and where. */
    @Test
    fun settingsOpensTheListInTwoSections() = withSession { _ ->
        onNodeWithTag("nav-settings").performClick()
        waitFor("settings-fields")
        waitText("settings-fields-meta", "1 of your own · 3 from Inventory")
        onNodeWithTag("settings-fields").performScrollTo().performClick()
        waitFor("fields-yours-heading")
        assertTrue(exists("fields-inventory-heading"))
        waitText("field-row-0-meta", "Text · on the tag clothes and 1 item")
        assertTrue(exists("field-row-3"))
        assertTrue(exists("field-pane-empty"))
    }

    /** Decision 9: a row opens in the pane, marked; Delete asks; Keep it keeps; Delete field takes it whole. */
    @Test
    fun aFieldOpensInThePaneAndIsDeleted() = withSession { f ->
        openFields()
        onNodeWithTag("field-row-0").performClick()
        waitFor("field-pane")
        waitText("field-pane-title", "Brand")
        assertTrue(exists("field-tag-0"))
        assertTrue(exists("field-item-0"))

        keys { pressKey(Key.Delete) }
        waitFor("delete-dialog")
        waitText("delete-body", "Its one value is deleted. This can’t be undone.")
        onNodeWithTag("delete-keep").performClick()
        waitGone("delete-dialog")

        onNodeWithTag("field-delete").performClick()
        waitFor("delete-dialog")
        onNodeWithTag("delete-confirm").performClick()
        waitFor("field-pane-empty")
        waitGone("fields-yours-heading")
        assertNull(runBlocking { f.app.fields.allDefs() }.firstOrNull { it.name == "Brand" })
    }

    /** Decision 6: a preset has no Delete; Delete with it open asks nothing; it can be hidden. */
    @Test
    fun aPresetHasNoDelete() = withSession { f ->
        openFields()
        waitFor("field-row-1")
        onNodeWithTag("field-row-1").performClick()
        waitFor("field-hide")
        assertTrue(!exists("field-delete"))
        assertTrue(exists("field-keep-why"))
        keys { pressKey(Key.Delete) }
        waitForIdle()
        assertTrue(!exists("delete-dialog"))
        onNodeWithTag("field-hide").performScrollTo().performClick()
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.fields.allDefs() }.count { it.hidden } == 1 }
    }

    /** Decision 3 and 9: Ctrl+N opens the new field in the pane; a choice list made there opens once added. */
    @Test
    fun ctrlNMakesANewField() = withSession { f ->
        openFields()
        keys {
            keyDown(Key.CtrlLeft)
            pressKey(Key.N)
            keyUp(Key.CtrlLeft)
        }
        waitFor("field-new-title")
        onNodeWithTag("field-name").performTextInput("Shelf")
        onNodeWithTag("field-type-3").performScrollTo().performClick()
        waitText("field-type", "Type · Choice list")
        onNodeWithTag("field-choice-0").performScrollTo().performTextInput("Top")
        onNodeWithTag("field-add-confirm").performScrollTo().performClick()
        waitText("field-pane-title", "Shelf")
        val shelf = runBlocking { f.app.fields.allDefs() }.single { it.name == "Shelf" }
        assertEquals(listOf("Top"), runBlocking { f.app.fields.options(shelf.id) }.map { it.name })
    }

    /** Decision 3: a name another field has is said under the name, and Add field makes nothing. */
    @Test
    fun aTakenNameIsSaid() = withSession { f ->
        openFields()
        onNodeWithTag("field-new").performClick()
        waitFor("field-name")
        onNodeWithTag("field-name").performTextInput("brand")
        onNodeWithTag("field-type-0").performScrollTo().performClick()
        onNodeWithTag("field-add-confirm").performScrollTo().performClick()
        // look.md's status colours: a warning icon beside words in ink, read out at once.
        waitText("field-name-taken-text", "There’s already a field called “Brand”.")
        assertTrue(exists("field-name-taken-icon"))
        onNodeWithTag("field-name-taken").assert(expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Assertive))
        assertEquals(1, runBlocking { f.app.fields.allDefs() }.count { it.presetModule == null })
    }

    /** Decision 9: Esc closes the new field, then the open field, then goes back to Settings. */
    @Test
    fun escClosesInOrder() = withSession { f ->
        openFields()
        onNodeWithTag("field-row-0").performClick()
        waitFor("field-pane")
        keys { pressKey(Key.Escape) }
        waitFor("field-pane-empty")
        onNodeWithTag("field-new").performClick()
        waitFor("field-new-title")
        keys { pressKey(Key.Escape) }
        waitGone("field-new-title")
        keys { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = 5_000) { f.session.nav.stack.value.lastOrNull() == Route.Settings }
    }

    /** Decision 4: "New field…" on an item's Add field opens the new field for it; added, it is on the item. */
    @Test
    fun newFieldFromAnItem() = withSession { f ->
        val shirt = runBlocking { f.app.inventory.items() }.single { it.name == "Shirt" }.id
        runOnIdle { f.session.fields.startNew(FieldOn.Item(shirt, "Shirt")); f.session.nav.open(Route.Fields) }
        waitText("field-on-item", "On Shirt")
        assertTrue(!exists("field-tags"))
        onNodeWithTag("field-name").performTextInput("Size")
        onNodeWithTag("field-type-0").performScrollTo().performClick()
        onNodeWithTag("field-add-confirm").performScrollTo().performClick()
        waitUntil(timeoutMillis = 5_000) { f.session.nav.stack.value.lastOrNull() == Route.Search }
        val size = runBlocking { f.app.fields.allDefs() }.single { it.name == "Size" }.id
        assertEquals(listOf(shirt), runBlocking { f.app.fields.targets(size) }.itemIds)
    }

    /** Decision 9, as the Item page's W2: Esc puts back the name or choice being typed, then closes the pane. */
    @Test
    fun escPutsTheNameBackThenCloses() = withSession { f ->
        openFields()
        val id = runBlocking { f.app.fields.allDefs() }.first { it.presetModule == null }.id
        f.session.fields.open(id)
        waitFor("field-pane")
        onNodeWithTag("field-name").performTextReplacement("Maker")
        onNodeWithTag("field-name").performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = 5_000) { f.session.fields.state.value.page?.name == "Brand" }
        assertTrue(exists("field-pane"))
        onNodeWithTag("field-name").performKeyInput { pressKey(Key.Escape) }
        waitGone("field-pane")
        assertEquals("Brand", runBlocking { f.app.fields.getDef(id) }?.name)
    }

    /** Decision 5: left by its ✕, the pane saves the name typed. */
    @Test
    fun theCloseButtonSavesTheNameTyped() = withSession { f ->
        openFields()
        val id = runBlocking { f.app.fields.allDefs() }.first { it.presetModule == null }.id
        f.session.fields.open(id)
        waitFor("field-pane")
        onNodeWithTag("field-name").performTextReplacement("Maker")
        onNodeWithTag("field-close").performClick()
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.fields.getDef(id) }?.name == "Maker" }
    }

    /** A name another field has, typed and then left: the field keeps its own, and the list says why. */
    @Test
    fun aTakenNameLeftIsSaidOnTheList() = withSession { f ->
        openFields()
        val size = runBlocking { f.app.fields.define("Size", FieldType.TEXT) }
        f.session.fields.open(size)
        waitFor("field-pane")
        onNodeWithTag("field-name").performTextReplacement("Brand")
        onNodeWithTag("field-close").performClick()
        waitText("fields-refused-text", "“Size” keeps its name. There’s already a field called “Brand”.")
        assertEquals("Size", runBlocking { f.app.fields.getDef(size) }?.name)
    }

    /** Decision 9: the question answered or the tag picker closed, the keys are the screen's again: Esc closes the pane. */
    @Test
    fun theKeysWorkAfterAQuestionAndThePicker() = withSession {
        openFields()
        onNodeWithTag("field-row-0").performClick()
        waitFor("field-pane")
        onNodeWithTag("field-delete").performClick()
        waitFor("delete-keep")
        waitForIdle()
        onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitGone("delete-dialog")
        onNodeWithTag("field-tag-add").performScrollTo().performClick()
        waitFor("fields-panel")
        onNodeWithTag("pop-close").performClick()
        waitGone("fields-panel")
        onNode(isFocused()).performKeyInput { pressKey(Key.Escape) }
        waitFor("field-pane-empty")
    }

    /** A check row is one control with its state; every row on the page shows the focus ring. */
    @Test
    fun theRowsShowTheirStateAndTheFocus() = withSession {
        fun ring(tag: String) {
            onNodeWithTag(tag).performScrollTo().performSemanticsAction(SemanticsActions.RequestFocus)
            waitForIdle()
            val picture = onNodeWithTag(tag).captureToImage().toPixelMap()
            // The app follows this PC's light or dark theme.
            val edge = picture[(1 * density.density).toInt(), picture.height / 2]
            assertTrue(edge == Tokens.light.accent || edge == Tokens.dark.accent, "the ring of $tag: $edge")
        }
        openFields()
        waitFor("field-row-3")
        onNodeWithTag("field-row-0").performClick()
        waitFor("field-item-0")
        ring("field-item-0")
        // Opened on: a preset with its date's form and "Hide this field".
        onNode(hasText("Opened on", substring = true) and hasClickAction()).performScrollTo().performClick()
        waitFor("field-hide")
        onNodeWithTag("field-hide").performScrollTo().assertIsOff().performClick()
        waitUntil(timeoutMillis = 5_000) { runCatching { onNodeWithTag("field-hide").assertIsOn() }.isSuccess }
        val toggles = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState), useUnmergedTree = true)
        assertEquals(1, toggles.fetchSemanticsNodes().size)
        ring("field-hide")
        ring("field-date-0")
    }
}
