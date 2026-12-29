package com.hazia.chatelaine

import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.quickadd.QuickAddModel
import java.util.concurrent.CountDownLatch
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
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Leaving a form with something typed on the phone (docs/design/look.md): ✕ never adds it; ✕, back and
 * a tap outside, and Esc on a keyboard, ask first, Keep it (its button, back or Esc) goes back to the field with the text in it, Delete leaves.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UnsavedPhoneTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val session: AppSession by lazy {
        val app = ApplicationProvider.getApplicationContext<ChatelaineApplication>()
        runBlocking { withTimeout(10_000) { app.session.filterNotNull().first() } }
    }

    private fun exists(tag: String) = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(tag: String) = compose.waitUntil("$tag shows", 5_000) { exists(tag) }

    private fun waitGone(tag: String) = compose.waitUntil("$tag is gone", 5_000) { !exists(tag) }

    private fun node(tag: String) = compose.onNodeWithTag(tag)

    private fun focused(tag: String) =
        exists(tag) && node(tag).fetchSemanticsNode().config.getOrElse(SemanticsProperties.Focused) { false }

    private fun waitFocus(tag: String) = compose.waitUntil("$tag has the focus", 5_000) { focused(tag) }

    private fun textIn(tag: String) = node(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    private fun press(tag: String) {
        waitFor(tag)
        node(tag).performClick()
    }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    /** Esc on a keyboard as Android sends it: to the view that has the focus, if one has. */
    private fun escKey() = compose.runOnUiThread {
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            compose.activity.window.decorView.dispatchKeyEvent(KeyEvent(action, KeyEvent.KEYCODE_ESCAPE))
        }
    }

    /** A tap at the screen's top, above every sheet. */
    private fun outside() {
        compose.onRoot().performTouchInput { click(topCenter.copy(y = topCenter.y + 4f)) }
    }

    private val sheet: List<() -> Unit> = listOf({ press("sheet-close") }, { back() }, { outside() })

    /**
     * [field] holds [typed] (already there) and each of [exits] asks [title] and [body]: Keep it and back keep, the
     * field focused with its text; Delete, after the last, leaves.
     */
    private fun asks(field: String, typed: String, title: String, body: String, exits: List<() -> Unit> = sheet) {
        waitFocus(field)
        (listOf({ node(field).performKeyInput { pressKey(Key.Escape) } }) + exits).forEachIndexed { i, exit ->
            exit()
            waitFor("unsaved-dialog")
            // Without the focus the keyboard closes, and its Add with it.
            compose.waitUntil("$field gives the keyboard up", 5_000) { !focused(field) }
            compose.onNodeWithTag("unsaved-title", useUnmergedTree = true).assertTextEquals(title)
            compose.onNodeWithTag("unsaved-body", useUnmergedTree = true).assertTextEquals(body)
            when (i % 3) {
                0 -> press("unsaved-keep")
                1 -> back()
                else -> escKey()
            }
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
    fun newItem() {
        session
        press("quick-add")
        waitFor("quick-field")
        node("quick-field").performTextInput("Thimble")
        asks("quick-field", "Thimble", "Delete “Thimble”?", notSaved, listOf({ press("quick-close") }, { back() }))
        waitFor("search-field")
        assertEquals(emptyList<Any>(), runBlocking { session.app.inventory.items() })

        // An empty field is left at once.
        press("quick-add")
        waitFor("quick-field")
        assertEquals("", textIn("quick-field"))
        press("quick-close")
        waitGone("quick-field")
    }

    /**
     * Pins still saving and about to fail, Thimble typed and deleted: New item stays or comes back with Pins and its bar,
     * whether it fails while the question is open or after.
     */
    @Test
    fun deleteDoesNotLoseANameThatFailsMeanwhile() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val app = FailingAppData(session.app)
            for (underTheQuestion in listOf(true, false)) {
                waitFor("quick-add")
                val quick = QuickAddModel(app, scope)
                session.startQuickAdd(quick)
                compose.runOnUiThread { session.nav.open(Route.QuickAdd) }
                waitFor("quick-field")
                val gate = CountDownLatch(1)
                app.gate = gate
                app.failing = true
                node("quick-field").performTextInput("Pins")
                node("quick-add-item").performClick()
                compose.waitUntil(timeoutMillis = 5_000) { textIn("quick-field") == "" }
                node("quick-field").performTextInput("Thimble")
                press("quick-close")
                waitFor("unsaved-dialog")
                if (underTheQuestion) {
                    gate.countDown()
                    compose.waitUntil(timeoutMillis = 5_000) { quick.state.value.failures == 1 }
                    compose.waitForIdle()
                }
                press("unsaved-confirm")
                waitGone("unsaved-dialog")
                gate.countDown()
                compose.waitUntil("Pins is back", 5_000) { exists("save-failed-text") && textIn("quick-field") == "Pins" }
                app.gate = null
                app.failing = false
                compose.waitForIdle()
                press("quick-close")
                press("unsaved-confirm")
                waitGone("quick-field")
            }
            assertEquals(emptyList<Any>(), runBlocking { session.app.inventory.items() })
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
        }
    }

    @Test
    fun newPlaceAndItsSheets() {
        val inv = session.app.inventory
        press("nav-places")
        press("place-new")
        waitFor("new-place-field")
        node("new-place-field").performTextInput("Garage")
        asks("new-place-field", "Garage", "Delete “Garage”?", notSaved)
        assertEquals(0, runBlocking { inv.places() }.size)

        runBlocking { inv.addPlace("Wardrobe", null, false) }
        press("place-row-wardrobe")
        for (open in listOf("place-child-add", "place-item-add")) {
            waitFor(open)
            node(open).performScrollTo().performClick()
            waitFor("new-here-field")
            node("new-here-field").performTextInput("Shelf")
            asks("new-here-field", "Shelf", "Delete “Shelf”?", notSaved)
        }
        assertEquals(1, runBlocking { inv.places() }.size)
        assertEquals(0, runBlocking { inv.items() }.size)
    }

    @Test
    fun tagsAndKinds() {
        val inv = session.app.inventory
        runBlocking { inv.addTag("sewing") }
        val kinds = runBlocking { inv.kinds() }.map { it.name }
        press("nav-tags")
        press("tag-new")
        waitFor("new-tag-field")
        node("new-tag-field").performTextInput("linen")
        asks("new-tag-field", "linen", "Delete “linen”?", notSaved)

        waitFor("kind-new")
        node("kind-new").performScrollTo().performClick()
        waitFor("rename-field")
        node("rename-field").performTextInput("Season")
        asks("rename-field", "Season", "Delete “Season”?", notSaved)
        node("kind-0-edit").performScrollTo().performClick()
        waitFocus("rename-field")
        node("rename-field").performTextReplacement("Use")
        asks("rename-field", "Use", "Delete the new name?", "The name stays “Function”.")
        assertEquals(kinds, runBlocking { inv.kinds() }.map { it.name })

        waitFor("tag-row-0")
        node("tag-row-0").performScrollTo().performClick()
        press("tag-new-sub")
        waitFor("new-tag-field")
        node("new-tag-field").performTextInput("hems")
        asks("new-tag-field", "hems", "Delete “hems”?", notSaved)
        press("tag-rename")
        waitFocus("rename-field")
        node("rename-field").performTextReplacement("mending")
        asks("rename-field", "mending", "Delete the new name?", "The name stays “sewing”.")
        assertEquals(listOf("sewing"), runBlocking { inv.tags() }.map { it.name })
    }

    @Test
    fun newFieldAndNewChoice() {
        val colour = runBlocking {
            val wardrobe = session.app.inventory.addPlace("Wardrobe", null, false)
            session.app.fields.define("Colour", FieldType.CHOICE).also { session.app.fields.attachToPlace(it, wardrobe) }
        }
        val before = runBlocking { session.app.fields.allDefs() }.map { it.name }
        press("nav-settings")
        waitFor("settings-fields")
        node("settings-fields").performScrollTo().performClick()
        press("field-new")
        waitFor("field-name")
        node("field-name").performTextInput("Weight")
        asks("field-name", "Weight", "Delete “Weight”?", "This field isn’t saved yet.")
        assertEquals(before, runBlocking { session.app.fields.allDefs() }.map { it.name })

        press("field-row-0")
        waitFor("field-choice-new")
        node("field-choice-new").performScrollTo().performTextInput("Red")
        asks("field-choice-new", "Red", "Delete “Red”?", notSaved, listOf({ press("field-item-0") }, { press("fields-back") }, { back() }))
        press("field-row-0")
        waitFor("field-choice-new")
        assertEquals("", textIn("field-choice-new"))
        // The page is still there under the place's: deleted is deleted.
        node("field-choice-new").performScrollTo().performTextInput("Red")
        press("field-item-0")
        press("unsaved-confirm")
        waitGone("field-choice-new")
        back()
        waitFor("field-choice-new")
        assertEquals("", textIn("field-choice-new"))
        assertEquals(emptyList<Any>(), runBlocking { session.app.fields.options(colour) })
        press("fields-back")
        waitGone("field-choice-new")
        assertFalse(exists("unsaved-dialog"))
    }
}
