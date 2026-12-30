package com.hazia.chatelaine.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.ui.fields.FieldOn
import com.hazia.chatelaine.ui.nav.Route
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

/**
 * Leaving a form with something typed on Windows (docs/design/look.md): ✕ never adds it; ✕, Esc and a
 * click outside ask first, Keep it (its button or Esc) goes back to the field with the text in it, Delete leaves.
 */
@OptIn(ExperimentalTestApi::class)
class UnsavedWindowsTest {

    private class Fixture(val app: LocalAppData, val session: AppSession, val failing: FailingApp) {
        val colour = runBlocking { app.fields.allDefs() }.single { it.name == "Colour" }.id
    }

    private fun withSession(check: suspend ComposeUiTest.(Fixture) -> Unit) {
        val dir = testDir()
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            runBlocking {
                val wardrobe = app.inventory.addPlace("Wardrobe", null, false)
                app.inventory.addTag("sewing")
                app.fields.attachToPlace(app.fields.define("Colour", FieldType.CHOICE), wardrobe)
            }
            val failing = FailingApp(app)
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val session = AppSession(failing, settings, scope, deviceTag = "en-GB")
            runComposeUiTest {
                setContent { ChatelaineApp(session) }
                waitFor("nav-settings")
                check(Fixture(app, session, failing))
            }
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            app.close()
            dir.deleteRecursively()
        }
    }

    /** The window itself, not onRoot(): a tooltip open over it is a root of its own. */
    private fun ComposeUiTest.window() = onAllNodes(isRoot()).onFirst()

    private fun ComposeUiTest.exists(tag: String) =
        onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.waitFor(tag: String) = waitUntil("$tag shows", 5_000) { exists(tag) }

    private fun ComposeUiTest.waitGone(tag: String) = waitUntil("$tag is gone", 5_000) { !exists(tag) }

    private fun ComposeUiTest.waitFocus(tag: String) = waitUntil("$tag has the focus", 5_000) {
        exists(tag) && onNodeWithTag(tag).fetchSemanticsNode().config.getOrElse(SemanticsProperties.Focused) { false }
    }

    private fun ComposeUiTest.textIn(tag: String) =
        onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun ComposeUiTest.press(tag: String) {
        waitFor(tag)
        onNodeWithTag(tag).performClick()
    }

    private fun ComposeUiTest.esc(tag: String) = onNodeWithTag(tag).performKeyInput { pressKey(Key.Escape) }

    private fun ComposeUiTest.ctrlN() = onNodeWithTag("fields-screen").performKeyInput {
        keyDown(Key.CtrlLeft)
        pressKey(Key.N)
        keyUp(Key.CtrlLeft)
    }

    /** A click at the window's foot, outside every panel. */
    private fun ComposeUiTest.outside() = window().performMouseInput { click(bottomCenter.copy(y = bottomCenter.y - 4f)) }

    /**
     * [field] holds [typed] (already there) and each of [exits] asks [title] and [body]: Keep it and Esc keep, the
     * field focused with its text; Delete, after the last, leaves.
     */
    private fun ComposeUiTest.asks(field: String, typed: String, title: String, body: String, exits: List<ComposeUiTest.() -> Unit>) {
        exits.forEachIndexed { i, exit ->
            exit()
            waitFor("unsaved-dialog")
            onNodeWithTag("unsaved-title", useUnmergedTree = true).assertTextEquals(title)
            onNodeWithTag("unsaved-body", useUnmergedTree = true).assertTextEquals(body)
            waitFocus("unsaved-keep")
            if (i % 2 == 0) press("unsaved-keep") else esc("unsaved-keep")
            waitGone("unsaved-dialog")
            waitFocus(field)
            assertEquals(typed, textIn(field))
        }
        exits.last()()
        press("unsaved-confirm")
        waitGone("unsaved-dialog")
        waitGone(field)
    }

    private val notSaved = "This name isn’t saved yet."

    @Test
    fun newItem() = withSession { f ->
        waitFor("search-screen")
        press("quick-add")
        waitFor("quick-field")
        onNodeWithTag("quick-field").performTextInput("Thimble")
        asks("quick-field", "Thimble", "Delete “Thimble”?", notSaved, listOf({ press("quick-close") }, { press("quick-close") }))
        assertEquals(emptyList(), runBlocking { f.app.inventory.items() })
        assertEquals(null, f.session.quickAddOpen.value)

        // Esc clears the field first (decision 9), then closes: nothing is left to ask about.
        press("quick-add")
        waitFor("quick-field")
        onNodeWithTag("quick-field").performTextInput("Thimble")
        esc("quick-field")
        waitUntil(timeoutMillis = 5_000) { textIn("quick-field") == "" }
        assertFalse(exists("unsaved-dialog"))
        press("quick-close")
        waitGone("quick-field")
    }

    @Test
    fun newPlace() = withSession { f ->
        press("nav-places")
        press("place-new")
        waitFor("new-place-field")
        onNodeWithTag("new-place-field").performTextInput(" Garage")
        asks(
            "new-place-field", " Garage", "Delete “Garage”?", notSaved,
            listOf({ press("pop-close") }, { esc("new-place-field") }, { outside() }),
        )
        assertEquals(listOf("Wardrobe"), runBlocking { f.app.inventory.places() }.map { it.name })

        // The tick alone is nothing typed.
        press("place-new")
        press("new-place-site")
        press("pop-close")
        waitGone("new-place-field")
    }

    @Test
    fun placeHereAndItemHere() = withSession { f ->
        press("nav-places")
        press("place-row-wardrobe")
        for (open in listOf("place-child-add", "place-item-add")) {
            waitFor(open)
            onNodeWithTag(open).performScrollTo().performClick()
            waitFor("new-here-field")
            onNodeWithTag("new-here-field").performTextInput("Shelf")
            asks(
                "new-here-field", "Shelf", "Delete “Shelf”?", notSaved,
                listOf({ press("pop-close") }, { esc("new-here-field") }, { outside() }),
            )
        }
        assertEquals(1, runBlocking { f.app.inventory.places() }.size)
        assertEquals(0, runBlocking { f.app.inventory.items() }.size)
    }

    @Test
    fun tagsAndKinds() = withSession { f ->
        press("nav-tags")
        val exits: (String) -> List<ComposeUiTest.() -> Unit> = { field -> listOf({ press("pop-close") }, { esc(field) }, { outside() }) }
        press("tag-new")
        waitFor("new-tag-field")
        onNodeWithTag("new-tag-field").performTextInput("linen")
        asks("new-tag-field", "linen", "Delete “linen”?", notSaved, exits("new-tag-field"))

        press("tag-row-0")
        press("tag-new-sub")
        waitFor("new-tag-field")
        onNodeWithTag("new-tag-field").performTextInput("hems")
        asks("new-tag-field", "hems", "Delete “hems”?", notSaved, exits("new-tag-field"))

        // A name left as it was is nothing typed; another says which one stays.
        press("tag-rename")
        waitFocus("rename-field")
        press("pop-close")
        waitGone("rename-field")
        press("tag-rename")
        waitFocus("rename-field")
        onNodeWithTag("rename-field").performTextReplacement("mending")
        asks("rename-field", "mending", "Delete the new name?", "The name stays “sewing”.", exits("rename-field"))
        assertEquals(listOf("sewing"), runBlocking { f.app.inventory.tags() }.map { it.name })

        val kinds = runBlocking { f.app.inventory.kinds() }.map { it.name }
        waitFor("kind-new")
        onNodeWithTag("kind-new").performScrollTo().performClick()
        waitFor("rename-field")
        onNodeWithTag("rename-field").performTextInput("Season")
        asks("rename-field", "Season", "Delete “Season”?", notSaved, exits("rename-field"))
        onNodeWithTag("kind-0-edit").performScrollTo().performClick()
        waitFocus("rename-field")
        onNodeWithTag("rename-field").performTextReplacement("Use")
        asks("rename-field", "Use", "Delete the new name?", "The name stays “Function”.", exits("rename-field"))
        assertEquals(kinds, runBlocking { f.app.inventory.kinds() }.map { it.name })
    }

    private fun ComposeUiTest.openFields() {
        press("nav-settings")
        waitFor("settings-fields")
        onNodeWithTag("settings-fields").performScrollTo().performClick()
        waitFor("field-row-0")
    }

    @Test
    fun newField() = withSession { f ->
        openFields()
        val before = runBlocking { f.app.fields.allDefs() }.map { it.name }
        press("field-new")
        waitFor("field-name")
        // Only a type picked: the form has no name to show.
        onNodeWithTag("field-type-1").performScrollTo().performClick()
        press("field-new-close")
        waitFor("unsaved-dialog")
        onNodeWithTag("unsaved-title", useUnmergedTree = true).assertTextEquals("Delete the new field?")
        press("unsaved-keep")
        waitFocus("field-name")
        onNodeWithTag("field-name").performTextInput("Weight")
        asks(
            "field-name", "Weight", "Delete “Weight”?", "This field isn’t saved yet.",
            listOf(
                { press("field-new-close") }, { esc("field-name") }, { press("field-row-0") }, { press("fields-back") },
                { ctrlN() }, { press("field-new-close") },
            ),
        )
        assertEquals(before, runBlocking { f.app.fields.allDefs() }.map { it.name })

        // Another New field starts afresh only once the first one may go.
        press("field-new")
        waitFor("field-name")
        onNodeWithTag("field-name").performTextInput("Weight")
        press("field-new")
        press("unsaved-confirm")
        waitUntil(timeoutMillis = 5_000) { exists("field-name") && textIn("field-name") == "" }
        waitFocus("field-name")
        press("field-new-close")
        waitGone("field-name")
        assertFalse(exists("unsaved-dialog"))
    }

    @Test
    fun newChoice() = withSession { f ->
        openFields()
        press("field-row-0")
        waitFor("field-choice-new")
        onNodeWithTag("field-choice-new").performScrollTo().performTextInput("Red")
        asks(
            "field-choice-new", "Red", "Delete “Red”?", notSaved,
            listOf(
                { press("field-close") }, { esc("field-choice-new") }, { press("field-row-1") }, { press("field-new") },
                { ctrlN() }, { press("field-item-0") }, { press("field-close") },
            ),
        )
        assertEquals(emptyList(), runBlocking { f.app.fields.options(f.colour) })

        press("field-row-0")
        waitFor("field-choice-new")
        assertEquals("", textIn("field-choice-new"))
        onNodeWithTag("field-choice-new").performScrollTo().performTextInput("Red")
        // The page is still there under Places: deleted is deleted.
        press("field-item-0")
        press("unsaved-confirm")
        press("places-back")
        waitFor("field-choice-new")
        assertEquals("", textIn("field-choice-new"))
        onNodeWithTag("field-choice-new").performScrollTo().performTextInput("Red")
        press("fields-back")
        press("unsaved-confirm")
        waitUntil(timeoutMillis = 5_000) { f.session.nav.stack.value.last() == Route.Settings }
        assertEquals(emptyList(), runBlocking { f.app.fields.options(f.colour) })
    }

    /** With Fields open under a place too, Back's Delete empties the one page both show. */
    @Test
    fun deletedWithFieldsFurtherDown() = withSession { f ->
        fun twice() {
            openFields()
            press("field-row-0")
            press("field-item-0")
            waitFor("places-back")
            runOnIdle { f.session.fields.startNew(FieldOn.Place(f.session.places.state.value.openId!!, "Wardrobe")); f.session.nav.open(Route.Fields) }
            waitFor("field-name")
        }
        twice()
        onNodeWithTag("field-name").performTextInput("Weight")
        press("fields-back")
        press("unsaved-confirm")
        press("places-back")
        waitFor("fields-screen")
        waitForIdle()
        assertFalse(exists("field-new-title"))

        press("field-row-0")
        press("field-item-0")
        waitFor("places-back")
        runOnIdle { f.session.fields.open(f.colour); f.session.nav.open(Route.Fields) }
        waitFor("field-choice-new")
        onNodeWithTag("field-choice-new").performScrollTo().performTextInput("Red")
        press("fields-back")
        press("unsaved-confirm")
        press("places-back")
        waitFor("field-choice-new")
        assertEquals("", textIn("field-choice-new"))
    }

    /** Renamed on another device while it asks, the tag's name in the question is the one it has now. */
    @Test
    fun theNameThatStaysIsTheOneItHasNow() = withSession { f ->
        press("nav-tags")
        press("tag-row-0")
        press("tag-rename")
        waitFocus("rename-field")
        onNodeWithTag("rename-field").performTextReplacement("hems")
        press("pop-close")
        waitFor("unsaved-body")
        onNodeWithTag("unsaved-body", useUnmergedTree = true).assertTextEquals("The name stays “sewing”.")
        runBlocking { f.app.inventory.renameTag(f.app.inventory.tags().single().id, "mending") }
        waitUntil(timeoutMillis = 5_000) {
            runCatching { onNodeWithTag("unsaved-body", useUnmergedTree = true).assertTextEquals("The name stays “mending”.") }.isSuccess
        }
    }

    /**
     * Pins still saving and about to fail, Thimble typed and deleted: Pins was not said to be lost yet, so New item stays
     * with its bar and its name, whether it fails while the question is open or after.
     */
    @Test
    fun deleteDoesNotLoseANameThatFailsMeanwhile() = withSession { f ->
        for (underTheQuestion in listOf(true, false)) {
            press("quick-add")
            waitFor("quick-field")
            f.failing.delayMillis = 1_500
            f.failing.failing = true
            onNodeWithTag("quick-field").performTextInput("Pins")
            onNodeWithTag("quick-field").performKeyInput { pressKey(Key.Enter) }
            waitUntil(timeoutMillis = 5_000) { textIn("quick-field") == "" }
            onNodeWithTag("quick-field").performTextInput("Thimble")
            press("quick-close")
            waitFor("unsaved-dialog")
            val quick = f.session.quickAdd()
            if (underTheQuestion) waitUntil(timeoutMillis = 5_000) { quick.state.value.failures == 1 }
            waitForIdle()
            assertEquals(if (underTheQuestion) 1 else 0, quick.state.value.failures)
            press("unsaved-confirm")
            waitUntil(timeoutMillis = 5_000) { exists("save-failed-text") && textIn("quick-field") == "Pins" }
            f.failing.delayMillis = 0
            f.failing.failing = false
            // Seen now: left, it is over.
            press("quick-close")
            press("unsaved-confirm")
            waitGone("quick-field")
        }
        assertEquals(emptyList(), runBlocking { f.app.inventory.items() })
    }

    /** A save that fails while it asks leaves the keys with the question: Enter keeps, and adds nothing. */
    @Test
    fun aFailedSaveLeavesTheQuestionItsKeys() = withSession { f ->
        press("quick-add")
        waitFor("quick-field")
        f.failing.delayMillis = 1_500
        f.failing.failing = true
        onNodeWithTag("quick-field").performTextInput("Pins")
        onNodeWithTag("quick-field").performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = 5_000) { textIn("quick-field") == "" }
        onNodeWithTag("quick-field").performTextInput("Thimble")
        press("quick-close")
        waitFocus("unsaved-keep")
        assertEquals(0, f.session.quickAdd().state.value.failures)
        waitUntil(timeoutMillis = 5_000) { f.session.quickAdd().state.value.failures == 1 }
        waitForIdle()
        waitFocus("unsaved-keep")
        f.failing.delayMillis = 0
        f.failing.failing = false
        onNodeWithTag("unsaved-keep").performKeyInput { pressKey(Key.Enter) }
        waitGone("unsaved-dialog")
        waitFocus("quick-field")
        assertEquals("Thimble", textIn("quick-field"))
        assertEquals(emptyList(), runBlocking { f.app.inventory.items() })
    }

    /** A second Esc right after the first keeps: the question has not the focus yet, and the screen's own Esc is held. */
    @Test
    fun escTwiceKeeps() = withSession { _ ->
        press("nav-tags")
        press("tag-new")
        waitFor("new-tag-field")
        onNodeWithTag("new-tag-field").performTextInput("linen")
        onNodeWithTag("new-tag-field").performKeyInput {
            // No time between them, unlike pressKey's.
            repeat(2) {
                keyDown(Key.Escape)
                keyUp(Key.Escape)
            }
        }
        waitGone("unsaved-dialog")
        waitFocus("new-tag-field")
        assertEquals("linen", textIn("new-tag-field"))
        assertTrue(exists("new-tag-add"))
    }
}
