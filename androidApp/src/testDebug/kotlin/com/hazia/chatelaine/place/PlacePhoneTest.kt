package com.hazia.chatelaine.place

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import com.hazia.chatelaine.data.io.ByteSource
import com.hazia.chatelaine.data.io.bytesInput
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import com.hazia.chatelaine.ChatelaineApplication
import com.hazia.chatelaine.MainActivity
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.Presets
import com.hazia.chatelaine.reachedByTalkBack
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.theme.Tokens
import com.hazia.chatelaine.useKeyboard
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Places and the Place page, the phone layout (docs/design/places.md, place.md), in the app as it starts. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
// Real text measuring: the legacy mode's made-up font metrics would give text another height than the phone's.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlacePhoneTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val target = Tokens.size.getValue("target")

    private val session: AppSession by lazy {
        val app = ApplicationProvider.getApplicationContext<ChatelaineApplication>()
        runBlocking { withTimeout(10_000) { app.session.filterNotNull().first() } }
    }

    /** Home (a site) › Bathroom holding Towel. */
    private fun homeSet() = runBlocking {
        val inv = session.app.inventory
        val home = inv.addPlace("Home", isSite = true)
        val bathroom = inv.addPlace("Bathroom", home)
        inv.addItem("Towel", bathroom)
    }

    private fun exists(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun waitGone(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun waitText(tag: String, text: String) = compose.waitUntil(timeoutMillis = 5_000) {
        exists(tag) && runCatching { node(tag).assertTextEquals(text) }.isSuccess
    }
    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun openPlaces() {
        session // the session first, so a seed lands before the list reads
        waitFor("nav-places")
        node("nav-places").performClick()
        waitFor("places-screen")
    }

    /** Decisions 2 and 4: the list, New place's sheet, and the page a row opens; back goes back to the list. */
    @Test
    fun listNewPlaceAndItsPage() {
        homeSet()
        openPlaces()
        node("places-title").assertTextEquals("Places")
        waitFor("place-row-home")
        node("place-row-home").assertTextContains("1 item · 1 place", substring = true)
        node("place-new").performClick()
        waitFor("new-place-field")
        node("sheet-title").assertTextEquals("New place")
        node("new-place-add").assertIsNotEnabled()
        node("new-place-field").performTextInput("Garage")
        node("new-place-add").assertIsEnabled().performClick()
        // Decision 4: once added, its page opens.
        waitFor("place-screen")
        waitText("place-path", "Top level")
        node("place-name").assertTextContains("Garage")
        assertFalse(exists("new-place-field"))
        back()
        waitFor("place-row-garage")

        node("place-row-home").performClick()
        waitFor("place-screen")
        node("place-title").assertTextEquals("Place")
        node("place-back").assertHeightIsEqualTo(target)
        waitFor("place-path")
        node("place-path").assertTextEquals("A site")
        assertFalse(exists("place-move"))
        node("place-child-bathroom").performClick()
        waitText("place-path-0", "Home")
        node("place-item-0").assertTextContains("Towel", substring = true)
        assertEquals(Route.Place::class, session.nav.stack.value.last()::class)

        back()
        waitText("place-path", "A site")
        back()
        waitFor("places-screen")
        assertEquals(Route.Places, session.nav.stack.value.last())
    }

    /** R09 on the screens: Places, Home, Bathroom, the cabinet under the sink, and the scale remover is seen there. */
    @Test
    fun beforeBuyingTheCabinetIsLookedUp() {
        runBlocking {
            val inv = session.app.inventory
            val cabinet = inv.addPlace("Sink cabinet", inv.addPlace("Bathroom", inv.addPlace("Home", isSite = true)))
            inv.addItem("Scale remover", cabinet)
            inv.addItem("Bleach", cabinet)
            inv.addItem("Hammer", inv.addPlace("Cellar"))
        }
        openPlaces()
        for (step in listOf("place-row-home", "place-child-bathroom", "place-child-sink-cabinet")) {
            waitFor(step)
            node(step).performScrollTo().performClick()
        }
        waitText("place-path-1", "Bathroom")
        waitFor("place-item-1")
        node("place-item-0").assertTextContains("Bleach", substring = true)
        node("place-item-1").assertTextContains("Scale remover", substring = true)
        assertFalse(exists("place-item-2"))
    }

    /** Decisions 8 and 9: Delete place… waits for the typed word, its field focused; the items move up a level. */
    @Test
    fun theDeleteWaitsForTheWord() {
        homeSet()
        openPlaces()
        waitFor("place-row-home")
        node("place-row-home").performClick()
        waitFor("place-child-bathroom")
        node("place-child-bathroom").performClick()
        waitText("place-path-0", "Home")
        node("place-delete").performScrollTo().performClick()
        waitFor("delete-dialog")
        node("delete-title").assertTextEquals("Delete “Bathroom”?")
        node("delete-type-label").assertTextEquals("Type DELETE to go ahead.")
        node("delete-type").assertIsFocused()
        node("delete-confirm").assertIsNotEnabled()
        node("delete-type").performTextInput("Delete ")
        node("delete-confirm").assertIsEnabled().performClick()
        // Back on the page it was opened from, Home's, with Towel moved up into it.
        waitText("place-path", "A site")
        val inv = session.app.inventory
        val home = runBlocking { inv.sites() }.single()
        assertEquals(Route.Place(home.id), session.nav.stack.value.last())
        waitFor("place-children-none")
        assertEquals(emptyList<String>(), runBlocking { inv.childrenOfPlace(home.id) }.map { it.name })
        assertEquals(listOf("Towel"), runBlocking { inv.items() }.filter { it.placeId == home.id }.map { it.name })
    }

    /**
     * By touch a button takes no focus: the question holds it, so the page's field behind it has neither the cursor nor
     * the keyboard. A name typed just before is saved, and the question asks about the place under it, once.
     */
    @Test
    fun theQuestionTakesTheCursorFromThePage() {
        runBlocking { session.app.inventory.addPlace("Garage") }
        openPlaces()
        waitFor("place-row-garage")
        node("place-row-garage").performClick()
        waitFor("place-delete")
        node("place-name").performClick()
        node("place-name").assertIsFocused().performTextReplacement("Shed")
        node("place-delete").performScrollTo().performClick()
        waitFor("delete-dialog")
        compose.waitForIdle()
        node("place-name").assertIsNotFocused()
        node("delete-title").assertTextEquals("Delete “Shed”?")
        node("delete-confirm").performClick()
        waitFor("places-screen")
        assertEquals(emptyList<String>(), runBlocking { session.app.inventory.places() }.map { it.name })
    }

    /**
     * Decision 9: an empty place gets the plain question: no word, Keep it focused, so Enter on a keyboard keeps, and
     * TalkBack finds its two buttons.
     */
    @Test
    fun anEmptyPlaceIsDeletedWithoutTheWord() {
        runBlocking { session.app.inventory.addPlace("Garage") }
        openPlaces()
        waitFor("place-row-garage")
        node("place-row-garage").performClick()
        waitFor("place-delete")
        compose.useKeyboard()
        node("place-delete").performScrollTo().performClick()
        waitFor("delete-dialog")
        node("delete-body").assertTextEquals("This can’t be undone.")
        assertFalse(exists("delete-type"))
        compose.waitForIdle()
        node("delete-keep").assertIsFocused().performKeyInput { pressKey(Key.Enter) }
        waitGone("delete-dialog")
        assertEquals(listOf("Garage"), runBlocking { session.app.inventory.places() }.map { it.name })

        node("place-delete").performScrollTo().performClick()
        waitFor("delete-dialog")
        compose.waitForIdle()
        assertTrue(compose.reachedByTalkBack("delete-body"))
        assertTrue(compose.reachedByTalkBack("delete-keep"))
        assertTrue(compose.reachedByTalkBack("delete-confirm"))
        node("delete-confirm").assertIsEnabled().performClick()
        waitFor("places-screen")
        assertEquals(emptyList<String>(), runBlocking { session.app.inventory.places() }.map { it.name })
    }

    /** R44, R46: a field added to this place is emptied, and its ✕ takes it off; Undo brings it back. */
    @Test
    fun aFieldIsEmptiedAndTakenOff() {
        homeSet()
        val fields = session.app.fields
        val home = runBlocking { session.app.inventory.sites() }.single().id
        val filter = runBlocking {
            fields.define("Filter changed", FieldType.DATE, placeId = home).also { fields.set(home, it, FieldInput.Date(2027, 3, 31)) }
        }
        openPlaces()
        waitFor("place-row-home")
        node("place-row-home").performClick()
        waitFor("field-0-remove")
        node("field-0").performScrollTo().performTextReplacement("")
        node("field-0").performImeAction()
        compose.waitUntil(timeoutMillis = 5_000) { runBlocking { fields.get(home, filter) } == FieldInput.EMPTIED }
        node("field-0-remove").performScrollTo().assertHeightIsEqualTo(target).performClick()
        waitText("undo-text", "Removed “Filter changed”")
        waitGone("field-0")
        node("undo").performClick()
        waitFor("field-0-remove")
    }

    /** Places decision 5: with no places yet, the empty state and New place. */
    @Test
    fun noPlacesYet() {
        openPlaces()
        waitFor("empty-title")
        node("empty-body").assertExists()
        node("place-new").assertHeightIsEqualTo(target)
    }

    /** Decision 7 on the phone: Move place… opens the picker; Move here waits for a pick; the path follows. */
    @Test
    fun moveAPlace() {
        homeSet()
        openPlaces()
        waitFor("place-row-home")
        node("place-row-home").performClick()
        waitFor("place-child-bathroom")
        node("place-child-bathroom").performClick()
        waitText("place-path-0", "Home")
        node("place-move").assertHeightIsEqualTo(target).performClick()
        waitFor("move-field")
        node("move-confirm").assertIsNotEnabled()
        node("move-top").performClick()
        node("move-confirm").assertIsEnabled().performClick()
        waitGone("move-field")
        waitText("place-path", "Top level")
    }

    /** Decision 11: the place deleted on another device closes its page; Places says so. */
    @Test
    fun deletedElsewhereClosesThePage() {
        homeSet()
        openPlaces()
        waitFor("place-row-home")
        node("place-row-home").performClick()
        waitFor("place-child-bathroom")
        node("place-child-bathroom").performClick()
        waitText("place-path-0", "Home")
        val inv = session.app.inventory
        val bathroom = runBlocking { inv.places() }.single { it.name == "Bathroom" }.id
        // Not through the page: to the page this is a delete it did not make, as a synced one is.
        runBlocking { inv.deletePlace(bathroom) }
        waitText("place-path", "A site")
        assertFalse(session.nav.stack.value.contains(Route.Place(bathroom)))
        assertTrue(session.places.state.value.deletedElsewhere)
    }

    /** Decision 7's page: Move here stays at the sheet's foot, under the places that scroll. */
    @Test
    fun moveHereStaysInViewWithManyPlaces() {
        homeSet()
        runBlocking { for (n in 1..40) session.app.inventory.addPlace("Place %02d".format(n)) }
        openPlaces()
        waitFor("place-row-home")
        node("place-row-home").performClick()
        waitFor("place-child-bathroom")
        node("place-child-bathroom").performClick()
        waitText("place-path-0", "Home")
        node("place-move").performClick()
        waitFor("move-41")
        node("move-confirm").assertIsDisplayed()
        node("move-41").performScrollTo().performClick()
        node("move-confirm").assertIsDisplayed().performClick()
        waitText("place-path-0", "Place 40")
    }

    /** P10 on a place: Add field stays with nothing left to add, for "New field…"; a tag taken off can be put back. */
    @Test
    fun addFieldStaysAndATagComesBack() {
        homeSet()
        val inv = session.app.inventory
        runBlocking {
            val home = inv.sites().single().id
            Presets.READY_MADE.forEach { session.app.fields.definePreset(it) }
            session.app.fields.allDefs().forEach { session.app.fields.attachToPlace(it.id, home) }
            inv.tagPlace(home, inv.addTag("warm"))
        }
        openPlaces()
        waitFor("place-row-home")
        node("place-row-home").performClick()
        waitFor("tag-0-remove")
        node("tag-0-remove").performScrollTo().performClick()
        waitText("undo-text", "Removed “warm”")
        node("undo").performClick()
        waitFor("tag-0-remove")
        node("field-add").performScrollTo().performClick()
        waitFor("field-new-more")
        assertFalse(exists("field-pick-0"))
    }

    /** Item.md P10 and search.md decision 10 on a place: the field just added has the cursor; Done puts the tag typed on. */
    @Test
    fun theAddedFieldHasTheCursorAndDoneAddsTheTag() {
        homeSet()
        runBlocking { session.app.inventory.addTag("warm") }
        openPlaces()
        waitFor("place-row-home")
        node("place-row-home").performClick()
        waitFor("field-add")
        node("field-add").performScrollTo().performClick()
        waitFor("field-pick-0")
        node("field-pick-0").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("field-0").assertIsFocused().assertIsDisplayed() }.isSuccess }

        node("tag-add").performScrollTo().performClick()
        waitFor("sheet-field")
        node("sheet-field").performTextInput("Warm")
        node("sheet-field").performImeAction()
        waitFor("tag-0-remove")
        node("sheet-field").assertIsFocused().assertTextContains("")
        back()
        waitGone("sheet-field")
        val home = runBlocking { session.app.inventory.places() }.single { it.name == "Home" }.id
        assertEquals(listOf("warm"), runBlocking { session.app.inventory.tagsOfPlace(home) }.map { it.name })
        assertEquals(1, runBlocking { session.app.inventory.tags() }.size)
    }

    /**
     * Decision 6: Item here stays open for the next name, the cursor in the empty field, and offers to take back the last
     * one over the field, not where Add was; back closes it, and only then the photo is asked about.
     */
    @Test
    fun itemHereStaysOpenForTheNextOne() {
        homeSet()
        val home = runBlocking { session.app.inventory.places() }.single { it.name == "Home" }.id
        runBlocking { session.app.photos.add(null, home, ByteSource { bytesInput(ByteArray(3000) { (it * 7).toByte() }) }) }
        openPlaces()
        waitFor("place-row-home")
        node("place-row-home").performClick()
        waitFor("place-photo")
        node("place-item-add").performScrollTo().performClick()
        waitFor("new-here-field")
        node("new-here-field").performTextInput("Soap")
        val add = node("new-here-add").getUnclippedBoundsInRoot()
        node("new-here-field").performImeAction()
        waitText("added-text", "Added “Soap”")
        assertTrue(node("added-undo").getUnclippedBoundsInRoot().bottom <= add.top)
        node("new-here-field").assertIsFocused().performTextInput("Sope")
        node("new-here-add").performClick()
        waitText("added-text", "Added “Sope”")
        node("added-undo").performClick()
        waitGone("added-text")
        compose.waitUntil(timeoutMillis = 5_000) { runBlocking { session.app.inventory.items() }.map { it.name }.toSet() == setOf("Towel", "Soap") }
        node("new-here-field").assertIsFocused()
        assertFalse(exists("outdated-close"))
        back()
        waitGone("new-here-field")
        waitFor("outdated-close")
    }

    /** Fields decision 4 and item.md P10: "New field…" made for the place comes back to it, the cursor in the field. */
    @Test
    fun aFieldMadeForThePlaceHasTheCursor() {
        homeSet()
        openPlaces()
        waitFor("place-row-home")
        node("place-row-home").performClick()
        waitFor("field-add")
        node("field-add").performScrollTo().performClick()
        waitFor("field-new-more")
        node("field-new-more").performScrollTo().performClick()
        waitText("field-on-item", "On Home")
        node("field-name").performTextInput("Size")
        node("field-type-0").performScrollTo().performClick()
        node("field-add-confirm").performScrollTo().performClick()
        waitText("field-0-label", "Size")
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("field-0").assertIsFocused().assertIsDisplayed() }.isSuccess }
    }

    /** The place picker opens on its places, as the Item page's and Search's do: the field takes no focus, so no keyboard. */
    @Test
    fun theMovePickerOpensWithoutTheKeyboard() {
        homeSet()
        openPlaces()
        waitFor("place-row-home")
        node("place-row-home").performClick()
        waitFor("place-child-bathroom")
        node("place-child-bathroom").performClick()
        waitText("place-path-0", "Home")
        node("place-move").performClick()
        waitFor("move-field")
        compose.waitForIdle()
        node("move-field").assertIsNotFocused()
    }

    /** places.md decision 7: "Find a place" at the foot; a tap opens, back shows the places found, then all, then Search. */
    @Test
    fun aPlaceIsFoundByItsPath() {
        homeSet()
        runBlocking { session.app.inventory.addPlace("Cellar") }
        openPlaces()
        waitFor("place-row-home")
        node("places-find").assertHeightIsEqualTo(target).performTextInput("home bath")
        waitFor("place-row-bathroom")
        node("place-row-bathroom").assertTextContains("Home › Bathroom", substring = true)
        for (tag in listOf("place-row-home", "place-row-cellar", "sites-heading", "places-heading")) assertFalse(tag, exists(tag))

        node("place-row-bathroom").performClick()
        waitText("place-path-0", "Home")
        back()
        waitFor("place-row-bathroom")
        assertFalse(exists("place-row-cellar"))
        back()
        waitFor("place-row-cellar")
        waitFor("sites-heading")
        assertEquals(Route.Places, session.nav.stack.value.last())

        node("places-find").performTextInput("attic")
        waitText("empty-title", "Nothing matches “attic”")
        node("places-back").performClick()
        waitFor("place-row-home")
        node("places-back").performClick()
        waitFor("quick-add")
    }

    /** Decision 3: the box "A separate site" on a top-level place's page, on and off, what is inside staying. */
    @Test
    fun aSiteIsMadeATopLevelPlaceAndBack() {
        homeSet()
        openPlaces()
        waitFor("place-row-home")
        node("place-row-home").performClick()
        waitText("place-path", "A site")
        node("place-site").assertIsOn().assertHeightIsAtLeast(target).performClick()
        waitText("place-path", "Top level")
        node("place-site").assertIsOff()
        waitFor("place-child-bathroom")
        node("place-site").performClick()
        waitText("place-path", "A site")
        node("place-child-bathroom").performClick()
        waitText("place-path-0", "Home")
        assertFalse(exists("place-site"))
    }

    /** Decision 7: the picker's last row makes a top-level place of the name typed and picks it. */
    @Test
    fun aNewPlaceFromThePickerIsPicked() {
        homeSet()
        openPlaces()
        waitFor("place-row-home")
        node("place-row-home").performClick()
        waitFor("place-child-bathroom")
        node("place-child-bathroom").performClick()
        waitText("place-path-0", "Home")
        node("place-move").performClick()
        waitFor("move-field")
        node("move-field").performTextInput("Attic")
        waitText("move-new", "New place “Attic”")
        node("move-new").assertHeightIsEqualTo(target).performClick()
        waitGone("move-new")
        node("move-confirm").assertIsEnabled().performClick()
        waitText("place-path-0", "Attic")
    }
}
