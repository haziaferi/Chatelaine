package com.hazia.chatelaine.fields

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.hazia.chatelaine.ChatelaineApplication
import com.hazia.chatelaine.MainActivity
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.fields.FieldOn
import com.hazia.chatelaine.ui.nav.Route
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.isRoot
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import com.hazia.chatelaine.ui.theme.Tokens
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Fields screen, the phone layout (docs/design/fields.md), from Settings, in the app as it starts. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FieldsPhoneTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val session: AppSession by lazy {
        val app = ApplicationProvider.getApplicationContext<ChatelaineApplication>()
        runBlocking { withTimeout(10_000) { app.session.filterNotNull().first() } }
    }

    /** Brand on Shirt, which holds "Acme" in it. */
    private fun brandOnShirt(): Pair<String, String> = runBlocking {
        val shirt = session.app.inventory.addItem("Shirt")
        val brand = session.app.fields.define("Brand", FieldType.TEXT)
        session.app.fields.attachToItem(brand, shirt)
        session.app.fields.set(shirt, brand, FieldInput.Text("Acme"))
        shirt to brand
    }

    private fun exists(tag: String) = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun waitGone(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun waitText(tag: String, text: String) = compose.waitUntil(timeoutMillis = 5_000) {
        exists(tag) && runCatching { compose.onNodeWithTag(tag, useUnmergedTree = true).assertTextEquals(text) }.isSuccess
    }
    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun openFields() {
        session
        waitFor("nav-settings")
        node("nav-settings").performClick()
        waitFor("settings-fields")
        node("settings-fields").performScrollTo().performClick()
        waitFor("fields-screen")
    }

    /** Decisions 2, 3 and 5: the list; New field's sheet; the field's page from its row; back to the list, then out. */
    @Test
    fun listNewFieldAndItsPage() {
        brandOnShirt()
        openFields()
        node("fields-title").assertTextEquals("Fields")
        waitText("field-row-0-meta", "Text · on 1 item")
        assertTrue(exists("fields-inventory-heading"))

        node("field-new").performClick()
        waitFor("field-name")
        node("field-add-confirm").performScrollTo().assertIsNotEnabled()
        node("field-name").performTextInput("Weight")
        node("field-type-1").performScrollTo().performClick()
        waitText("field-type", "Type · Number")
        node("field-unit-2").performScrollTo().performClick()
        node("field-add-confirm").performScrollTo().assertIsEnabled().performClick()
        waitText("fields-title", "Weight")
        assertEquals("kg", runBlocking { session.app.fields.allDefs() }.single { it.name == "Weight" }.unit)

        back()
        waitText("fields-title", "Fields")
        back()
        compose.waitUntil(timeoutMillis = 5_000) { session.nav.stack.value.last() == Route.Settings }
    }

    /** Decision 8: Delete field… at the page's end asks, says how many values go, and Delete field takes it. */
    @Test
    fun deleteAField() {
        val (shirt, brand) = brandOnShirt()
        openFields()
        waitFor("field-row-0")
        node("field-row-0").performClick()
        waitFor("field-delete")
        assertTrue(exists("field-item-0"))
        node("field-delete").performScrollTo().performClick()
        waitText("delete-body", "Its one value is deleted. This can’t be undone.")
        node("delete-confirm").performClick()
        waitText("fields-title", "Fields")
        assertNull(runBlocking { session.app.fields.getDef(brand) })
        assertNull(runBlocking { session.app.fields.get(shirt, brand) })
    }

    /** Decision 8: the question says so when only an item in the trash holds a value. */
    @Test
    fun deleteSaysWhenOnlyTheTrashHoldsAValue() {
        val (shirt, _) = brandOnShirt()
        runBlocking { session.app.inventory.trashItem(shirt) }
        openFields()
        waitFor("field-row-0")
        node("field-row-0").performClick()
        waitFor("field-delete")
        node("field-delete").performScrollTo().performClick()
        waitText("delete-body", "Only items in the trash have a value. This can’t be undone.")
    }

    /** Decision 6: a preset's page has no Delete, says why, and can be hidden. */
    @Test
    fun aPresetIsKept() {
        openFields()
        waitFor("field-row-0")
        node("field-row-0").performClick()
        waitFor("field-keep-why")
        assertFalse(exists("field-delete"))
        node("field-hide").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) { runBlocking { session.app.fields.allDefs() }.any { it.hidden } }
    }

    /** R45: "months after opening" shows its unit and offers no other. */
    @Test
    fun aPresetsUnitIsFixed() {
        openFields()
        waitFor("field-row-1")
        node("field-row-1").performClick()
        waitText("field-unit-fixed", "months")
        assertFalse(exists("field-unit-0"))
    }

    /** Back answers the delete question as Keep it; leaving the screen and coming back starts at the list. */
    @Test
    fun backKeepsThenLeaving() {
        val (_, brand) = brandOnShirt()
        openFields()
        waitFor("field-row-0")
        node("field-row-0").performClick()
        waitFor("field-delete")
        node("field-delete").performScrollTo().performClick()
        waitFor("delete-dialog")
        back()
        waitGone("delete-dialog")
        assertTrue(exists("field-delete"))
        assertTrue(runBlocking { session.app.fields.getDef(brand) } != null)

        compose.runOnUiThread { session.nav.back() }
        waitGone("fields-screen")
        node("settings-fields").performScrollTo().performClick()
        waitText("fields-title", "Fields")
        assertNull(session.fields.state.value.openId)
    }

    /** A taken name refused only after Fields was left too: at the foot of Settings, clear of the system's bar. */
    @Test
    fun aTakenNameLeftBehindIsSaidOnSettings() {
        brandOnShirt()
        val size = runBlocking { session.app.fields.define("Size", FieldType.TEXT) }
        openFields()
        compose.runOnUiThread { session.fields.open(size) }
        waitFor("field-name")
        node("field-name").performTextReplacement("Brand")
        // Back to the list and back again, before the list could say it.
        compose.runOnUiThread { session.fields.open(null); session.nav.back() }
        waitText("late-failed-text", "“Size” keeps its name. There’s already a field called “Brand”.")
        node("settings-screen").assertExists()
        // The system's bar below (48 dp here) is kept clear of the line, once: the screen above it leaves no room for it too.
        val bar = (48 * compose.density.density).toInt()
        compose.runOnUiThread {
            val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, bar)).build()
            compose.activity.window.decorView.dispatchApplyWindowInsets(insets.toWindowInsets()!!)
        }
        val whole = compose.onAllNodes(isRoot()).fetchSemanticsNodes().maxOf { it.boundsInRoot.bottom }
        val gap = Tokens.space.getValue("s").value * compose.density.density
        compose.waitUntil(timeoutMillis = 5_000) { node("late-failed-close").fetchSemanticsNode().boundsInRoot.bottom <= whole - bar }
        val close = node("late-failed-close").fetchSemanticsNode().boundsInRoot
        assertTrue(close.bottom >= whole - bar - 3 * gap)
        val settings = compose.onNode(hasScrollAction()).fetchSemanticsNode().boundsInRoot
        assertTrue("$settings ends at the line, $close", settings.bottom <= close.top && settings.bottom >= close.top - 3 * gap)
        node("late-failed-close").assertHeightIsAtLeast(Tokens.size.getValue("target")).performClick()
        waitGone("late-failed-text")
    }

    /** A new field that could not be saved is said in its sheet, which covers the foot; said there, it is not said again. */
    @Test
    fun aNewFieldNotSavedIsSaidInItsSheet() {
        session
        waitFor("quick-add")
        // On an item that is gone: the field cannot be put on it.
        compose.runOnUiThread { session.fields.startNew(FieldOn.Item("gone", "Shirt")); session.nav.open(Route.Fields) }
        waitFor("field-name")
        node("field-name").performTextInput("Size")
        node("field-type-0").performScrollTo().performClick()
        node("field-add-confirm").performScrollTo().performClick()
        waitText("field-new-failed-text", "Couldn’t save this change. Try again.")
        node("field-new-failed-text").assertIsDisplayed()
        // Not saved, so it is asked about (look.md, "Leaving with something typed").
        back()
        waitFor("unsaved-confirm")
        node("unsaved-confirm").performClick()
        waitGone("fields-screen")
        runBlocking { session.fields.commitPage() } // left, and its saves have ended
        compose.waitForIdle()
        assertTrue(!exists("late-failed-text"))

        // The next form starts without the line of the last one.
        compose.runOnUiThread { session.fields.startNew(); session.nav.open(Route.Fields) }
        waitFor("field-name")
        compose.waitForIdle()
        assertTrue(!exists("field-new-failed-text"))

        // A new tag not made, behind its picker over the form: said by the form once the picker is closed.
        node("field-tag-add").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) { session.fields.state.value.tagPicking }
        val before = session.fields.state.value.failures
        compose.runOnUiThread { session.fields.launch { newTag(" ") } }
        compose.waitUntil(timeoutMillis = 5_000) { session.fields.state.value.failures > before }
        compose.waitForIdle()
        assertTrue(session.fields.state.value.unseen.any)
        back()
        waitFor("field-new-failed-text")
        compose.waitForIdle()
        assertTrue(!session.fields.state.value.unseen.any)
    }

    /** Decision 4: "New field…" on the Item page's Add field; added, it is on the item and the page is back. */
    @Test
    fun newFieldFromTheItemPage() {
        val (shirt, _) = brandOnShirt()
        session
        compose.runOnUiThread { session.nav.open(Route.Item(shirt)) }
        waitFor("field-add")
        node("field-add").performScrollTo().performClick()
        waitFor("field-new-more")
        node("field-new-more").performScrollTo().performClick()
        waitText("field-on-item", "On Shirt")
        node("field-name").performTextInput("Size")
        node("field-type-0").performScrollTo().performClick()
        node("field-add-confirm").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) { session.nav.stack.value.last() == Route.Item(shirt) }
        val size = runBlocking { session.app.fields.allDefs() }.single { it.name == "Size" }.id
        assertEquals(listOf(shirt), runBlocking { session.app.fields.targets(size) }.itemIds)
        waitGone("fields-screen")
        // The cursor is in it (item.md P10).
        val row = "field-" + listOf("Brand", "Size").indexOf("Size")
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node(row).assertIsFocused().assertIsDisplayed() }.isSuccess }
    }

    /** "Add tag" on a field's page opens with its field ready to type in, as every other sheet's. */
    @Test
    fun theTagSheetsFieldIsReady() {
        brandOnShirt()
        openFields()
        waitFor("field-row-0")
        node("field-row-0").performClick()
        waitFor("field-tag-add")
        node("field-tag-add").performScrollTo().performClick()
        waitFor("sheet-field")
        compose.waitForIdle()
        node("sheet-field").assertIsFocused()
    }

    /** Back from a field's page, the list is where it was left; a page opens at its top. */
    @Test
    fun backFromAFieldKeepsThePlaceInTheList() {
        runBlocking { for (n in 1..40) session.app.fields.define("Field %02d".format(n), FieldType.TEXT) }
        openFields()
        waitFor("field-row-34")
        node("field-row-34").performScrollTo()
        val at = node("field-row-34").getUnclippedBoundsInRoot().top
        node("field-row-34").performClick()
        waitText("fields-title", "Field 35")
        waitFor("field-name")
        node("field-name").assertIsDisplayed()
        back()
        waitText("fields-title", "Fields")
        waitFor("field-row-34")
        compose.waitForIdle()
        assertEquals(at, node("field-row-34").getUnclippedBoundsInRoot().top)
        node("field-row-34").assertIsDisplayed()
    }
}
