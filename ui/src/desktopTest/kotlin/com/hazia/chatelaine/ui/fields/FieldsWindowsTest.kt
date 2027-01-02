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
import androidx.compose.ui.test.assertIsFocused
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
import com.hazia.chatelaine.data.app.AppData
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
import com.hazia.chatelaine.ui.FailingApp
import com.hazia.chatelaine.ui.SlowFields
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

    private fun withSession(
        seed: suspend (LocalAppData) -> Unit = ::brandAndShirt,
        wrap: (LocalAppData) -> AppData = { it },
        check: suspend ComposeUiTest.(Fixture) -> Unit,
    ) {
        val dir = testDir()
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            runBlocking {
                app.fields.ensureInventoryPresets()
                seed(app)
            }
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val session = AppSession(wrap(app), settings, scope, deviceTag = "en-GB")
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

    /** Decision 8: the question says so when only an item in the trash holds a value, and does not say it holds none. */
    @Test
    fun deleteSaysWhenOnlyTheTrashHoldsAValue() = withSession { f ->
        openFields()
        onNodeWithTag("field-row-0").performClick()
        waitText("field-pane-title", "Brand")
        runBlocking { f.app.inventory.items().forEach { f.app.inventory.trashItem(it.id) } }
        waitGone("field-item-0")
        onNodeWithTag("field-delete").performClick()
        waitText("delete-body", "Only items in the trash have a value. This can’t be undone.")
        // Out of the trash while the question shows, it is counted again.
        runBlocking { f.app.inventory.trash().forEach { f.app.inventory.restoreFromTrash(it.item.id) } }
        waitText("delete-body", "Its one value is deleted. This can’t be undone.")
    }

    /** Decision 9: Delete asks while a chip has the focus, as only a text field keeps the key to itself. */
    @Test
    fun deleteAsksAfterAChip() = withSession(seed = { it.fields.define("Size", FieldType.NUMBER) }) { _ ->
        openFields()
        onNodeWithTag("field-row-0").performClick()
        waitFor("field-unit-1")
        onNodeWithTag("field-unit-1").performScrollTo().performClick()
        onNodeWithTag("field-unit-1").assertIsFocused().performKeyInput { pressKey(Key.Delete) }
        waitFor("delete-dialog")
        onNodeWithTag("delete-keep").performClick()
        waitGone("delete-dialog")

        onNodeWithTag("field-name").performClick()
        onNodeWithTag("field-name").assertIsFocused().performKeyInput { pressKey(Key.Delete) }
        waitForIdle()
        assertTrue(!exists("delete-dialog"))
    }

    /** Decision 9: the row of a choice just added does not take Delete from "Add choice", which still has the focus. */
    @Test
    fun deleteStaysInAddChoiceAfterAnAdd() = withSession(seed = { it.fields.define("Colour", FieldType.CHOICE) }) { _ ->
        openFields()
        onNodeWithTag("field-row-0").performClick()
        waitFor("field-choice-new")
        onNodeWithTag("field-choice-new").performScrollTo().performClick()
        onNodeWithTag("field-choice-new").performTextInput("red")
        onNodeWithTag("field-choice-new").performKeyInput { pressKey(Key.Enter) }
        waitFor("field-choice-0")
        onNodeWithTag("field-choice-new").assertIsFocused().performKeyInput { pressKey(Key.Delete) }
        waitForIdle()
        assertTrue(!exists("delete-dialog"))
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

    /** Left for Settings instead of the list, which can no longer say it: the line is at the foot of Settings. */
    @Test
    fun aTakenNameLeftForSettingsIsSaidThere() = withSession { f ->
        openFields()
        val size = runBlocking { f.app.fields.define("Size", FieldType.TEXT) }
        f.session.fields.open(size)
        waitFor("field-pane")
        onNodeWithTag("field-name").performTextReplacement("Brand")
        onNodeWithTag("fields-back").performClick()
        waitText("late-failed-text", "“Size” keeps its name. There’s already a field called “Brand”.")
        assertEquals(Route.Settings, f.session.nav.stack.value.last())
        assertNull(f.session.fields.state.value.refused, "said once: not again on the list")
        onNodeWithTag("late-failed-close").performClick()
        waitGone("late-failed-text")
    }

    /** The field given another name since: the line that it keeps the old one goes by itself. */
    @Test
    fun aLateLineOnANameEndsWithTheNextRename() = withSession { f ->
        openFields()
        val size = runBlocking { f.app.fields.define("Size", FieldType.TEXT) }
        f.session.fields.open(size)
        waitFor("field-pane")
        onNodeWithTag("field-name").performTextReplacement("Brand")
        onNodeWithTag("fields-back").performClick()
        waitFor("late-failed-text")
        onNodeWithTag("settings-fields").performScrollTo().performClick()
        waitFor("fields-screen")
        f.session.fields.open(size)
        waitFor("field-pane")
        onNodeWithTag("field-name").performTextReplacement("Length")
        onNodeWithTag("field-close").performClick()
        waitGone("late-failed-text")
        assertEquals("Length", runBlocking { f.app.fields.getDef(size) }?.name)
    }

    /** One the list has said is not said again on Settings. */
    @Test
    fun aTakenNameSeenOnTheListIsNotSaidAgain() = withSession { f ->
        openFields()
        val size = runBlocking { f.app.fields.define("Size", FieldType.TEXT) }
        f.session.fields.open(size)
        waitFor("field-pane")
        onNodeWithTag("field-name").performTextReplacement("Brand")
        onNodeWithTag("field-close").performClick()
        waitFor("fields-refused-text")
        onNodeWithTag("fields-back").performClick()
        waitUntil(timeoutMillis = 5_000) { f.session.nav.stack.value.last() == Route.Settings }
        waitForIdle()
        runBlocking { f.session.fields.commitPage() } // its saves have ended
        waitForIdle()
        assertTrue(!exists("late-failed-text"))
    }

    /** The form closed while its field is being added goes back once: to the page it was opened from, not past it. */
    @Test
    fun closingTheFormWhileItsFieldIsAddedGoesBackOnce() {
        lateinit var slow: SlowFields
        withSession(wrap = { SlowFields(it).also { s -> slow = s } }) { f ->
            val shelf = runBlocking { f.app.inventory.addPlace("Shelf") }
            runOnIdle {
                f.session.nav.open(Route.Places)
                f.session.fields.startNew(FieldOn.Place(shelf, "Shelf"))
                f.session.nav.open(Route.Fields)
            }
            waitFor("field-name")
            onNodeWithTag("field-name").performTextInput("Size")
            onNodeWithTag("field-type-0").performScrollTo().performClick()
            val gate = java.util.concurrent.CountDownLatch(1)
            slow.gate = gate
            onNodeWithTag("field-add-confirm").performScrollTo().performClick()
            slow.awaitEntered()
            onNodeWithTag("field-new-close").performClick()
            waitForIdle()
            assertEquals(Route.Places, f.session.nav.stack.value.last())
            slow.gate = null
            gate.countDown()
            runBlocking { f.session.fields.commitPage() } // its saves have ended
            waitForIdle()
            assertEquals(listOf(Route.Search, Route.Places), f.session.nav.stack.value)
            assertTrue(runBlocking { f.app.fields.allDefs() }.any { it.name == "Size" })
        }
    }

    /** The form closed while the name is still checked, and the name is taken: with no form to say it, the foot does. */
    @Test
    fun aNameTakenAfterTheFormWasClosedIsSaid() {
        lateinit var slow: SlowFields
        withSession(wrap = { SlowFields(it).also { s -> slow = s } }) { f ->
            val shelf = runBlocking { f.app.inventory.addPlace("Shelf") }
            newFieldFor(f, FieldOn.Place(shelf, "Shelf"), "brand")
            val gate = java.util.concurrent.CountDownLatch(1)
            slow.gate = gate
            onNodeWithTag("field-add-confirm").performScrollTo().performClick()
            slow.awaitEntered()
            onNodeWithTag("field-new-close").performClick()
            waitForIdle()
            slow.gate = null
            gate.countDown()
            waitText("late-failed-text", "There’s already a field called “Brand”.")
            assertEquals(listOf(Route.Search, Route.Places), f.session.nav.stack.value)
        }
    }

    /** Places, then the new field's form for [on] with [name] and a type. */
    private fun ComposeUiTest.newFieldFor(f: Fixture, on: FieldOn, name: String) {
        runOnIdle {
            f.session.nav.open(Route.Places)
            f.session.fields.startNew(on)
            f.session.nav.open(Route.Fields)
        }
        waitFor("field-name")
        onNodeWithTag("field-name").performTextInput(name)
        onNodeWithTag("field-type-0").performScrollTo().performClick()
    }

    /** A second form, opened while the first one's field is still being added, stays open with what is typed in it. */
    @Test
    fun aFieldAddedLateLeavesTheNextFormOpen() {
        lateinit var slow: SlowFields
        withSession(wrap = { SlowFields(it).also { s -> slow = s } }) { f ->
            val shelf = runBlocking { f.app.inventory.addPlace("Shelf") }
            newFieldFor(f, FieldOn.Place(shelf, "Shelf"), "Size")
            val gate = java.util.concurrent.CountDownLatch(1)
            slow.gate = gate
            onNodeWithTag("field-add-confirm").performScrollTo().performClick()
            slow.awaitEntered()
            onNodeWithTag("field-new-close").performClick()
            waitForIdle()
            newFieldFor(f, FieldOn.Place(shelf, "Shelf"), "Colour")
            slow.gate = null
            gate.countDown()
            runBlocking { f.session.fields.commitPage() } // its saves have ended
            waitForIdle()
            assertTrue(runBlocking { f.app.fields.allDefs() }.any { it.name == "Size" })
            assertEquals(Route.Fields, f.session.nav.stack.value.last())
            assertEquals("Colour", f.session.fields.state.value.draft?.name)
            onNodeWithTag("field-add-confirm").performScrollTo().performClick()
            waitUntil(timeoutMillis = 5_000) { f.session.nav.stack.value.last() == Route.Places }
            assertTrue(runBlocking { f.app.fields.allDefs() }.any { it.name == "Colour" })
        }
    }

    /** A new tag that was not saved: the picker keeps its name, and Enter tries again. */
    @Test
    fun enterTriesAgainForATagNotSaved() {
        lateinit var failing: FailingApp
        withSession(wrap = { real -> FailingApp(real).also { failing = it } }) { f ->
            openFields()
            onNodeWithTag("field-row-0").performClick()
            waitFor("field-pane")
            onNodeWithTag("field-tag-add").performScrollTo().performClick()
            waitFor("pop-field")
            waitUntil(timeoutMillis = 5_000) { f.session.fields.state.value.allTags != null }
            onNodeWithTag("pop-field").performTextInput("glass")
            failing.failing = true
            onNodeWithTag("pop-field").performKeyInput { pressKey(Key.Enter) }
            waitUntil(timeoutMillis = 5_000) { f.session.fields.state.value.failures == 1 }
            failing.failing = false
            waitForIdle()
            onNodeWithTag("pop-field").performKeyInput { pressKey(Key.Enter) }
            waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.tags() }.any { it.name == "glass" } }
        }
    }

    /** "+ Add tag" takes Enter as every Add tag does (search.md decision 10): the tag of that name, or a new one, once. */
    @Test
    fun enterInAddTagPutsTheFieldOnIt() = withSession { f ->
        openFields()
        onNodeWithTag("field-row-0").performClick()
        waitFor("field-pane")
        val id = f.session.fields.state.value.openId!!
        val had = runBlocking { f.app.fields.targets(id) }.tagIds.size
        for (name in listOf("glass", "Glass")) {
            onNodeWithTag("field-tag-add").performScrollTo().performClick()
            waitFor("pop-field")
            // The second time, with the tag just made among them and on the field: the tags of the time before may still be there.
            waitUntil(timeoutMillis = 5_000) {
                val now = f.session.fields.state.value
                if (name == "glass") now.allTags != null
                else now.allTags.orEmpty().any { it.name == "glass" } && now.page?.tags.orEmpty().any { it.name == "glass" }
            }
            onNodeWithTag("pop-field").performTextInput(name)
            onNodeWithTag("pop-field").performKeyInput { pressKey(Key.Enter); pressKey(Key.Enter) }
            if (name == "glass") waitGone("pop-field")
            waitForIdle()
        }
        // On it already: the picker stays, and nothing is made twice.
        onNodeWithTag("pop-field").assertExists()
        assertEquals(1, runBlocking { f.app.inventory.tags() }.count { it.name.equals("glass", ignoreCase = true) })
        assertEquals(had + 1, runBlocking { f.app.fields.targets(id) }.tagIds.size)
        assertEquals(0, f.session.fields.state.value.failures)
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

    /** A choice removed by sync above the one being renamed: the cursor stays in its choice. */
    @Test
    fun aChoiceGoneAboveLeavesTheCursorInItsChoice() = withSession(
        seed = { it.fields.define("Size", FieldType.CHOICE, options = listOf("Small", "Large")) },
    ) { f ->
        openFields()
        onNodeWithTag("field-row-0").performClick()
        waitFor("field-choice-1")
        onNodeWithTag("field-choice-1").performScrollTo().performClick()
        onNodeWithTag("field-choice-1").performTextReplacement("Larg")
        val size = runBlocking { f.app.fields.allDefs() }.single { it.name == "Size" }.id
        runBlocking { f.app.fields.removeOption(size, f.app.fields.options(size).first().id) }
        waitGone("field-choice-1")
        waitForIdle()
        onNodeWithTag("field-choice-0").assertIsFocused()
        onNode(isFocused()).performTextInput("est")
        onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.fields.options(size) }.map { it.name } == listOf("Largest") }
    }
}
