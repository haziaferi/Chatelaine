package com.hazia.chatelaine.item

import com.hazia.chatelaine.data.io.bytesSource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import com.hazia.chatelaine.FailingAppData
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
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
import androidx.compose.ui.test.requestFocus
import androidx.test.core.app.ApplicationProvider
import com.hazia.chatelaine.ChatelaineApplication
import com.hazia.chatelaine.MainActivity
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.reachedByTalkBack
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
import com.hazia.chatelaine.ui.item.QUANTITY_FIELD_WIDTH
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.theme.Tokens
import androidx.activity.compose.setContent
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.hazia.chatelaine.data.Presets

/** The Item page, the phone layout (docs/design/item.md), in the app as it starts: the application's session and MainActivity. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
// Real text measuring: the legacy mode's made-up font metrics would give text another height than the phone's.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ItemPhoneTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val target = Tokens.size.getValue("target")

    private val session: AppSession by lazy {
        val app = ApplicationProvider.getApplicationContext<ChatelaineApplication>()
        runBlocking { withTimeout(10_000) { app.session.filterNotNull().first() } }
    }

    /** Pins (3, tagged sewing, with notes) and a thimble; returns Pins' id. */
    private fun sewingSet(): String = runBlocking {
        val inv = session.app.inventory
        val sewing = inv.addTag("sewing")
        val pins = inv.addItem("Pins")
        inv.tag(listOf(pins), sewing)
        inv.setQuantity(pins, 3, approx = false)
        inv.setNotes(pins, "In the tin")
        inv.addItem("Thimble")
        pins
    }

    private fun exists(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun waitGone(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun focused(tag: String) = node(tag).fetchSemanticsNode().config.getOrElse(SemanticsProperties.Focused) { false }
    private fun item(id: String) = runBlocking { session.app.inventory.getItem(id) }
    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun SemanticsNodeInteraction.isTarget() = assertHeightIsEqualTo(target)
    private fun SemanticsNodeInteraction.isSquareTarget() = assertHeightIsEqualTo(target).assertWidthIsEqualTo(target)

    /** A tap on Pins' row: its page. */
    private fun openPins() {
        waitFor("row-1")
        val row = (0..1).first { runCatching { node("row-$it").assertTextContains("Pins", substring = true) }.isSuccess }
        node("row-$row").performClick()
        waitFor("item-name")
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("item-name").assertTextEquals("Pins") }.isSuccess }
    }

    private fun picture(seed: Int) = bytesSource(ByteArray(3000) { (it * seed).toByte() })

    /** P14: two quick taps on + both count: the question waits, as it moves the buttons down. */
    @Test
    fun theQuestionDoesNotMoveTheStepsAway() {
        val id = sewingSet()
        runBlocking { session.app.photos.add(id, null, picture(7)) }
        openPins()
        waitFor("item-photo-0")
        node("qty-more").performScrollTo()
        val top = node("qty-more").getUnclippedBoundsInRoot().top
        node("qty-more").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { item(id)?.count == 4L }
        assertEquals(top, node("qty-more").getUnclippedBoundsInRoot().top)
        node("qty-more").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { item(id)?.count == 5L }
        waitFor("outdated")
    }

    /** P14: Split is at the page's end; the page goes up to the question it raises under the photos. */
    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h640dp")
    fun theQuestionAfterASplitIsInView() {
        val id = sewingSet()
        runBlocking { session.app.photos.add(id, null, picture(7)) }
        openPins()
        waitFor("item-photo-0")
        node("item-split").performScrollTo().performClick()
        waitFor("split-confirm")
        node("split-confirm").performClick()
        waitFor("outdated")
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("outdated-raise").assertIsDisplayed() }.isSuccess }
        node("outdated-text").assertIsDisplayed()
    }

    /** R31: the page goes to its question once; back from another screen, it is where it was left. */
    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h640dp")
    fun thePageGoesToItsQuestionOnlyOnce() {
        val id = sewingSet()
        runBlocking { session.app.photos.add(id, null, picture(7)) }
        openPins()
        waitFor("item-photo-0")
        node("item-split").performScrollTo().performClick()
        waitFor("split-confirm")
        node("split-confirm").performClick()
        waitFor("outdated")
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("outdated-raise").assertIsDisplayed() }.isSuccess }
        Thread.sleep(300)
        node("field-add").performScrollTo()
        node("outdated-text").assertIsNotDisplayed()
        compose.runOnUiThread { session.nav.open(Route.Settings) }
        compose.waitUntil(timeoutMillis = 5_000) { !exists("field-add") }
        compose.runOnUiThread { session.nav.back() }
        waitFor("outdated")
        compose.mainClock.advanceTimeBy(1_500)
        Thread.sleep(1_000)
        compose.waitForIdle()
        node("outdated-text").assertIsNotDisplayed()

        // Another item, then this one again: a new visit, whose question is gone to as well.
        val other = runBlocking { session.app.inventory.addItem("Lamp") }
        compose.runOnUiThread { session.nav.open(Route.Item(other)) }
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("item-name").assertTextEquals("Lamp") }.isSuccess }
        compose.runOnUiThread { session.nav.back() }
        waitFor("item-photo-0")
        compose.waitUntil(timeoutMillis = 5_000) { !exists("outdated") }
        node("field-add").performScrollTo()
        runBlocking { assertTrue(session.itemPage(id).setQuantity(9, approx = false)) }
        waitFor("outdated")
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("outdated-raise").assertIsDisplayed() }.isSuccess }
    }

    /** fields.md decision 10: Add link… lists the places and what is typed; a link opens its page, and Back comes back. */
    @Test
    fun linkAnItem() {
        val id = sewingSet()
        val field = runBlocking {
            session.app.fields.define("Goes with", FieldType.LINK).also { session.app.fields.attachToItem(it, id) }
        }
        openPins()
        waitFor("link-add-0")
        node("link-add-0").performScrollTo().performClick()
        waitFor("link-confirm")
        node("sheet-title").assertTextEquals("Link to…")
        assertFalse("the keyboard stays down", focused("link-find"))
        node("link-confirm").assertIsNotEnabled()
        // The sheet stays where it is as its list changes.
        val top = node("link-find").getUnclippedBoundsInRoot().top
        node("link-find").performTextInput("zzz")
        waitFor("link-none")
        assertEquals(top, node("link-find").getUnclippedBoundsInRoot().top)
        node("link-find").performTextReplacement("thim")
        waitFor("link-items")
        node("link-pick-0").assertTextContains("Thimble").performClick()
        node("link-confirm").performClick()
        waitFor("link-0-0")
        assertFalse(exists("link-confirm"))
        assertTrue(exists("link-change-0"))
        node("link-0-0").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("item-name").assertTextEquals("Thimble") }.isSuccess }
        back()
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("item-name").assertTextEquals("Pins") }.isSuccess }

        waitFor("link-0-0-remove")
        node("link-0-0-remove").performScrollTo().assert(hasContentDescription("Remove Thimble")).performClick()
        waitFor("undo-text")
        node("undo-text").assertTextEquals("Removed “Thimble” from “Goes with”")
        assertEquals(FieldInput.Link(emptyList()), runBlocking { session.app.fields.get(id, field) })
        compose.waitUntil(timeoutMillis = 5_000) { !exists("link-0-0") }
        node("undo").performClick()
        waitFor("link-0-0")
    }

    /** R44, R46: a date emptied and left is empty; ✕ takes the field off, and Undo brings it back with its value. */
    @Test
    fun aFieldIsEmptiedAndTakenOff() {
        val id = sewingSet()
        val field = runBlocking {
            session.app.fields.define("Best before", FieldType.DATE, itemId = id)
                .also { session.app.fields.set(id, it, FieldInput.Date(2027, 3, 31)) }
        }
        fun stored() = runBlocking { session.app.fields.get(id, field) }
        openPins()
        waitFor("field-0-remove")
        node("field-0-remove").performScrollTo().assert(hasContentDescription("Remove Best before")).isSquareTarget()
        node("field-0-remove").performClick()
        waitFor("undo-text")
        node("undo-text").assertTextEquals("Removed “Best before”")
        compose.waitUntil(timeoutMillis = 5_000) { !exists("field-0") }
        node("undo").performClick()
        waitFor("field-0")
        node("field-0").performScrollTo().assertTextContains("31 Mar 2027")

        node("field-0").performTextReplacement("")
        node("field-0").performImeAction()
        compose.waitUntil(timeoutMillis = 5_000) { stored() == FieldInput.EMPTIED }
        waitFor("field-0-earlier")
    }

    /** R28: a count, a date and notes typed right before Split, the last field not left, are what the split uses. */
    @Test
    fun whatIsTypedBeforeASplitIsOnEveryItem() {
        val id = sewingSet()
        val field = runBlocking { session.app.fields.define("Best before", FieldType.DATE, itemId = id) }
        openPins()
        node("item-notes").performScrollTo().performTextReplacement("In the blue tin")
        node("item-quantity").performScrollTo().performTextReplacement("4")
        waitFor("field-0")
        node("field-0").performScrollTo().performClick()
        node("field-0").performTextReplacement("31 Mar 2027")
        node("item-split").performScrollTo().performClick()
        waitFor("split-confirm")
        node("split-makes").assertTextEquals("Makes 4 items of 1 (How many is 4).")
        node("split-confirm").performClick()
        waitFor("undo-text")
        val pins = runBlocking { session.app.inventory.items() }.filter { it.name == "Pins" }
        assertEquals(4, pins.size)
        for (pin in pins) {
            assertEquals("In the blue tin", pin.notes)
            assertEquals(FieldInput.Date(2027, 3, 31), runBlocking { session.app.fields.get(pin.id, field) })
        }
    }

    /** Two items linked to each other: the one deleted on its second page has no first page to go back to. */
    @Test
    fun deletingAnItemReachedThroughLinks() {
        val id = sewingSet()
        val bobbins = runBlocking {
            val fields = session.app.fields
            val bobbins = session.app.inventory.addItem("Bobbins")
            val field = fields.define("Goes with", FieldType.LINK)
            for ((from, to) in listOf(id to bobbins, bobbins to id)) {
                fields.attachToItem(field, from)
                fields.addLink(from, field, to)
            }
            bobbins
        }
        compose.runOnUiThread { session.nav.open(Route.Item(id)) }
        for (name in listOf("Bobbins", "Pins")) {
            waitFor("link-0-0")
            compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("link-0-0").assertTextContains(name) }.isSuccess }
            node("link-0-0").performScrollTo().performClick()
            compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("item-name").assertTextEquals(name) }.isSuccess }
        }
        assertEquals(listOf(Route.Search, Route.Item(id), Route.Item(bobbins), Route.Item(id)), session.nav.stack.value)
        node("item-delete").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) { session.nav.stack.value == listOf(Route.Search, Route.Item(bobbins)) }
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("item-name").assertTextEquals("Bobbins") }.isSuccess }
        // The page it was opened from says so, and Search if it shows in time.
        node("gone-text").assertTextEquals("Deleted “Pins”")
        back()
        waitFor("search-field")
        node("undo-text").assertTextEquals("Deleted “Pins”")
        assertFalse(exists("gone-text"))
        node("undo").performClick()
        waitGone("undo-text")
        compose.waitUntil(timeoutMillis = 5_000) { item(id) != null }
    }

    /** An item that went and came back while another screen covered its page opens at the first tap, and stays open. */
    @Test
    fun anItemBroughtBackUnderAnotherPageOpensAgain() {
        val (cabinet, pins) = runBlocking {
            val inv = session.app.inventory
            val cabinet = inv.addPlace("Cabinet")
            cabinet to inv.addItem("Pins", cabinet)
        }
        compose.runOnUiThread { session.nav.open(Route.Item(pins)) }
        waitFor("item-delete")
        compose.runOnUiThread { session.nav.open(Route.Place(cabinet)) }
        waitGone("item-delete")
        runBlocking { session.app.inventory.trashItem(pins) }
        compose.waitUntil(timeoutMillis = 5_000) { Route.Item(pins) !in session.nav.stack.value }
        compose.waitUntil(timeoutMillis = 5_000) { session.openItemPage == null }
        runBlocking { session.app.inventory.restoreFromTrash(pins) }
        compose.runOnUiThread { session.nav.open(Route.Item(pins)) }
        waitFor("item-delete")
        compose.waitForIdle()
        assertEquals(Route.Item(pins), session.nav.stack.value.last())
    }

    /** P12: the page a deleted item was opened from has Undo on its line, beside an undo bar of its own. */
    @Test
    fun undoOnThePageADeletedItemWasOpenedFrom() {
        val (cabinet, pins) = runBlocking {
            val inv = session.app.inventory
            val cabinet = inv.addPlace("Cabinet")
            cabinet to inv.addItem("Pins", cabinet)
        }
        compose.runOnUiThread { session.nav.open(Route.Place(cabinet)); session.nav.open(Route.Item(pins)) }
        waitFor("item-delete")
        node("item-delete").performScrollTo().performClick()
        waitFor("gone-text")
        node("gone-text").assertTextEquals("Deleted “Pins”")
        assertNull(item(pins))
        node("gone-undo").isTarget().performClick()
        waitGone("gone-text")
        compose.waitUntil(timeoutMillis = 5_000) { item(pins)?.placeId == cabinet }
        assertEquals(Route.Place(cabinet), session.nav.stack.value.last())
    }

    @Test
    fun editNameNotesQuantity() {
        val id = sewingSet()
        openPins()
        node("item-title").assertTextEquals("Item")
        // The keyboard's action key saves Name.
        node("item-name").performTextReplacement("Glass head pins")
        node("item-name").performImeAction()
        compose.waitUntil(timeoutMillis = 5_000) { item(id)?.name == "Glass head pins" }

        // A blank name is refused; the stored name stays.
        node("item-name").performTextReplacement("")
        node("item-name").performImeAction()
        waitFor("name-error")
        // The page reads the new name after the store has it.
        compose.waitUntil(timeoutMillis = 5_000) {
            runCatching { node("name-error-text").assertTextEquals("An item needs a name. “Glass head pins” is kept.") }.isSuccess
        }
        assertEquals("Glass head pins", item(id)?.name)

        // How many: + and About.
        node("qty-more").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { item(id)?.count == 4L }
        node("qty-about").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { item(id)?.approx == true }

        // Notes, saved as the page is left with back.
        node("item-notes").performScrollTo()
        node("item-notes").performTextReplacement("In the tin with the red lid.")
        back()
        waitFor("search-field")
        compose.waitUntil(timeoutMillis = 5_000) { item(id)?.notes == "In the tin with the red lid." }
        assertEquals(listOf<Route>(Route.Search), session.nav.stack.value)
    }

    /** Decision 1: in Notes, Enter makes a new line; nothing is saved until the field or the page is left. */
    @Test
    fun enterInNotesMakesANewLine() {
        val id = sewingSet()
        openPins()
        node("item-notes").performScrollTo()
        node("item-notes").requestFocus()
        node("item-notes").performTextReplacement("In the tin")
        node("item-notes").performKeyInput { pressKey(Key.Enter) }
        node("item-notes").performTextInput("with the red lid")
        compose.waitUntil(timeoutMillis = 5_000) {
            session.openItemPage?.state?.value?.draftNotes == "In the tin\nwith the red lid"
        }
        assertTrue(focused("item-notes"))
        assertEquals("In the tin", item(id)?.notes)
        back()
        compose.waitUntil(timeoutMillis = 5_000) { item(id)?.notes == "In the tin\nwith the red lid" }
    }

    /** P12: at once, what was typed saved first; Search says so where its undo bar sits, and Undo brings it all back. */
    @Test
    fun deleteActsAtOnceWithUndo() {
        val id = sewingSet()
        openPins()
        node("item-name").performTextReplacement("Glass head pins")
        node("item-delete").performScrollTo().performClick()
        waitFor("search-field")
        waitFor("undo-text")
        node("undo-text").assertTextEquals("Deleted “Glass head pins”")
        assertNull(item(id))
        assertEquals(listOf<Route>(Route.Search), session.nav.stack.value)
        node("undo").isTarget().performClick()
        waitGone("undo-text")
        compose.waitUntil(timeoutMillis = 5_000) { item(id)?.name == "Glass head pins" }
        waitFor("row-1")
    }

    /** The line after a delete is newer than the bar that offers the last selection back: that one gives way to it. */
    @Test
    fun theUndoOfADeleteIsNotHiddenByAnOlderBar() {
        sewingSet()
        waitFor("row-1")
        compose.runOnUiThread { runBlocking { session.search.selection.selectAll(session.app.inventory.items().map { it.id }) } }
        compose.runOnUiThread { session.search.selection.clearWithUndo() }
        waitFor("undo-text")
        node("undo-text").assertTextEquals("Selection cleared")
        openPins()
        node("item-delete").performScrollTo().performClick()
        waitFor("search-field")
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("undo-text").assertTextEquals("Deleted “Pins”") }.isSuccess }
    }

    @Test
    fun sizesMatchTheDesign() {
        sewingSet()
        openPins()
        node("item-back").isSquareTarget()
        node("name-label").isTarget()
        node("item-name").isTarget()
        node("qty-less").isSquareTarget()
        node("qty-more").isSquareTarget()
        node("item-quantity").isTarget().assertWidthIsEqualTo(QUANTITY_FIELD_WIDTH)
        node("tag-0").isTarget()
        node("tag-0-remove").isSquareTarget()
        node("item-tag-add").isTarget()
        node("item-split").performScrollTo()
        node("item-split").isTarget()
        node("item-delete").performScrollTo()
        node("item-delete").isTarget()

        // The split sheet (Search's): a counted item splits into its count.
        node("item-split").performScrollTo()
        node("item-split").performClick()
        waitFor("sheet-title")
        node("sheet-title").assertTextEquals("Split “Pins”")
        node("split-makes").assertTextEquals("Makes 3 items of 1 (How many is 3).")
        node("sheet-close").isSquareTarget()
        node("split-confirm").isTarget()
        node("split-confirm").performClick()
        waitFor("undo-text")
        node("undo-text").assertTextEquals("Split “Pins” into 3 items")
        node("undo").isTarget()
        // A count of 1: no Split.
        waitGone("item-split")
    }

    /** A tap on the row showing [name]: its page. */
    private fun openRow(name: String) {
        var row = -1
        compose.waitUntil(timeoutMillis = 5_000) {
            row = generateSequence(0) { it + 1 }.takeWhile { exists("row-$it") }
                .firstOrNull { runCatching { node("row-$it").assertTextContains(name, substring = true) }.isSuccess } ?: -1
            row >= 0
        }
        node("row-$row").performClick()
        waitFor("item-name")
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("item-name").assertTextEquals(name) }.isSuccess }
    }

    /** Decision 10: deleted on another device while open, the page closes and Search says so where its undo bar sits. */
    @Test
    fun deletedElsewhereSaysSoOnSearchAndCloses() {
        val id = sewingSet()
        openPins()
        runBlocking { session.app.inventory.deleteItem(id) }
        waitFor("search-field")
        waitGone("item-name")
        waitFor("undo-text")
        node("undo-text").assertTextEquals("This item was deleted on another device.")
        assertFalse(exists("undo"))
        assertEquals(listOf<Route>(Route.Search), session.nav.stack.value)
    }

    /** A rotation keeps what is typed in the fields, and the page. */
    @Test
    fun rotationKeepsTypedDrafts() {
        sewingSet()
        openPins()
        node("item-quantity").performTextReplacement("12")
        node("item-notes").performScrollTo()
        node("item-notes").performTextReplacement("In the blue tin")
        node("item-name").performScrollTo()
        node("item-name").performTextReplacement("Glass head pins")

        RuntimeEnvironment.setQualifiers("+land")
        compose.activityRule.scenario.recreate()

        waitFor("item-name")
        node("item-name").assertTextEquals("Glass head pins")
        node("item-quantity").assertTextEquals("12")
        node("item-notes").performScrollTo()
        node("item-notes").assertTextEquals("In the blue tin")
        assertEquals(Route.Item(session.openItemPage!!.itemId), session.nav.stack.value.last())
    }

    /** Decision 6: a counted item's sheet says what its count makes; one with no count gets the picker, from 2. */
    @Test
    fun theSplitSheetCountedAndWithThePicker() {
        sewingSet()
        openPins()
        node("item-split").performScrollTo()
        node("item-split").performClick()
        waitFor("sheet-title")
        node("split-why").assertTextContains("“Pins” becomes separate items of 1", substring = true)
        node("split-makes").assertTextEquals("Makes 3 items of 1 (How many is 3).")
        assertFalse(exists("split-count"))
        back()
        waitGone("sheet-title")
        back()
        waitFor("search-field")

        openRow("Thimble")
        node("item-split").performScrollTo()
        node("item-split").performClick()
        waitFor("split-count")
        node("sheet-title").assertTextEquals("Split “Thimble”")
        node("split-count").assertTextEquals("2")
        node("split-less").assertIsNotEnabled()
        node("split-more").isSquareTarget()
        node("split-more").performClick()
        node("split-count").assertTextEquals("3")
        node("split-makes").assertTextEquals("3 items of 1")
        node("split-confirm").assertTextEquals("Make 3 items")
        node("split-confirm").performClick()
        waitGone("sheet-title")
        waitFor("undo-text")
        node("undo-text").assertTextEquals("Split “Thimble” into 3 items")
        compose.waitUntil(timeoutMillis = 5_000) {
            runBlocking { session.app.inventory.items() }.count { it.name == "Thimble" } == 3
        }
    }

    /** Decision 4 (R54): a name another edit replaced shows in Earlier values; Restore makes it current again. */
    @Test
    fun theEarlierValuesSheet() {
        val id = sewingSet()
        runBlocking {
            // A synced name the page never showed, then saved over: it goes to history, as a replaced value.
            session.app.inventory.rename(id, "Dressmaker pins")
            session.app.inventory.rename(id, "Glass head pins", seen = "Pins")
        }
        openRow("Glass head pins")
        waitFor("name-earlier")
        assertFalse(exists("notes-earlier") || exists("quantity-earlier"))
        node("name-earlier").performClick()
        waitFor("earlier-1")
        node("sheet-title").assertTextEquals("Earlier names")
        node("earlier-now").assertTextEquals("Now: “Glass head pins”")
        node("earlier-why").assertExists()
        // This device's own earlier name first (R52), then the replaced synced one.
        node("earlier-0").assertTextContains("Pins", substring = true)
        node("earlier-1").assertTextContains("Dressmaker pins", substring = true)
        // Where and when it was written (P13): this phone wrote it, the other device's rename replaced it.
        node("earlier-1").assertTextContains("This phone, ", substring = true)
        node("earlier-1-restore").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { item(id)?.name == "Dressmaker pins" }
        compose.waitUntil(timeoutMillis = 5_000) {
            runCatching { node("earlier-now").assertTextEquals("Now: “Dressmaker pins”") }.isSuccess
        }
    }

    /** Decision 5: Add tag opens Search's sheet for this item; a new name makes the tag and puts it on. */
    @Test
    fun theAddTagSheet() {
        val id = sewingSet()
        openPins()
        node("item-tag-add").performScrollTo()
        node("item-tag-add").performClick()
        waitFor("sheet-field")
        node("sheet-title").assertTextEquals("Add tag")
        compose.waitUntil(timeoutMillis = 5_000) { focused("sheet-field") }
        node("sheet-field").performTextInput("haberdashery")
        waitFor("pick-new")
        node("pick-new").assertTextContains("Add “haberdashery” as a new tag", substring = true)
        // Done does what a tap on that row does (search.md decision 10).
        node("sheet-field").performImeAction()
        compose.waitUntil(timeoutMillis = 5_000) { runBlocking { session.app.inventory.tagsOf(id) }.any { it.name == "haberdashery" } }
        waitFor("tag-1")
        // The sheet stays open for the next one, its field empty and with the cursor; back closes it.
        assertTrue(focused("sheet-field"))
        node("sheet-field").assertTextContains("")
        back()
        waitGone("sheet-field")
    }

    /** Decision 5: a name the item carries offers nothing, not even before the matches catch up with the typing. */
    @Test
    fun aTagTheItemCarriesOffersNothing() {
        sewingSet()
        openPins()
        node("item-tag-add").performScrollTo()
        node("item-tag-add").performClick()
        waitFor("sheet-field")
        node("sheet-field").performTextInput(" sewing")
        assertFalse(exists("pick-new"))
        // Once the matches are read (the item's own tag, left out): still nothing.
        compose.waitUntil(timeoutMillis = 5_000) {
            session.openItemPage?.tagPicker?.value?.state?.value?.pickMatches?.isNotEmpty() == true
        }
        compose.waitForIdle()
        assertFalse(exists("pick-new") || exists("pick-0"))
        assertEquals(1, runBlocking { session.app.inventory.tags() }.size)
    }

    /**
     * The language changes at once, without a restart, while the page is open; the tag's name, the person's own word,
     * is not translated. Italian uses Search's verb: "Togli".
     */
    @Test
    fun languageSwitchesTheItemPageAtOnce() {
        sewingSet()
        openPins()
        node("item-title").assertTextEquals("Item")
        runBlocking { session.settings.update { it.copy(language = "it") } }
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("item-title").assertTextEquals("Oggetto") }.isSuccess }
        node("name-label").assertTextEquals("Nome")
        node("tag-0").assertTextContains("sewing", substring = true)
        node("tag-0-remove").assert(hasContentDescription("Togli sewing"))
        node("item-name").assertTextEquals("Pins")
        node("tag-0-remove").performClick()
        waitFor("undo-text")
        node("undo-text").assertTextEquals("Tolta l’etichetta «sewing»")
    }

    /**
     * Fix round 3: while saves fail, back saves nothing and the page comes back once with its bar; back again leaves it
     * on Search's bar ("Couldn’t save changes to “Pins”." and Open). Open takes it up again, drafts kept; once saves
     * work, back saves it and the bar goes.
     */
    @Test
    fun backTwiceWhileFailingThenOpenFromSearchsBar() {
        val id = sewingSet()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val app = FailingAppData(session.app)
            val mine = AppSession(app, session.settings, scope, deviceTag = "en-GB")
            compose.runOnUiThread { compose.activity.setContent { ChatelaineApp(mine) } }
            openPins()
            node("item-notes").performScrollTo()
            node("item-notes").performTextReplacement("In the blue tin")
            app.failing = true
            back()
            compose.waitUntil(timeoutMillis = 5_000) { mine.itemPageSettles.value == 1 && exists("item-notes") }
            waitFor("save-failed-text")
            node("save-failed-text").assertTextEquals("Couldn’t save this change. It’s not lost. Try again.")
            back()
            compose.waitUntil(timeoutMillis = 5_000) { mine.itemPageSettles.value == 2 }
            waitFor("unsaved-text")
            node("unsaved-text").assertTextEquals("Couldn’t save changes to “Pins”.")
            assertEquals(listOf<Route>(Route.Search), mine.nav.stack.value)

            app.failing = false
            node("unsaved-open").performClick()
            waitFor("item-notes")
            node("item-notes").assertTextEquals("In the blue tin")
            back()
            compose.waitUntil(timeoutMillis = 5_000) { item(id)?.notes == "In the blue tin" }
            waitGone("unsaved-text")
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
        }
    }

    /** P15's page: Move here stays at the sheet's foot, under the places that scroll, however many there are. */
    @Test
    fun moveHereStaysInViewWithManyPlaces() {
        sewingSet()
        runBlocking { for (n in 1..40) session.app.inventory.addPlace("Place %02d".format(n)) }
        openPins()
        node("item-move").performScrollTo().performClick()
        waitFor("move-0")
        node("move-confirm").assertIsDisplayed()
        node("move-39").performScrollTo().performClick()
        node("move-confirm").assertIsDisplayed().performClick()
        waitFor("item-place-path-0")
        node("item-place-path-0").assertTextEquals("Place 40")
    }

    /** P10: the field just added has the cursor, also when Notes had it as Add field was tapped. */
    @Test
    fun theFieldJustAddedHasTheCursor() {
        sewingSet()
        openPins()
        node("item-notes").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) { focused("item-notes") }
        node("field-add").performScrollTo().performClick()
        waitFor("field-pick-0")
        node("field-pick-0").performScrollTo().performClick()
        waitFor("field-0")
        compose.waitUntil(timeoutMillis = 5_000) { focused("field-0") }
        node("field-0").assertIsDisplayed()
        node("field-0-label").assertIsDisplayed()
    }

    /** P10: Add field stays, with nothing left to add: its sheet still has "New field…". */
    @Test
    fun addFieldStaysWithNothingLeftToAdd() {
        val id = sewingSet()
        runBlocking {
            Presets.READY_MADE.forEach { session.app.fields.definePreset(it) }
            session.app.fields.allDefs().forEach { session.app.fields.attachToItem(it.id, id) }
        }
        openPins()
        node("field-add").performScrollTo().performClick()
        waitFor("field-new-more")
        assertTrue(!exists("field-pick-0"))
    }

    /** A screen reader finds the question, and nothing of the page behind it. */
    @Test
    fun aQuestionHidesThePageFromTalkBack() {
        sewingSet()
        openPins()
        compose.runOnUiThread { session.nav.open(Route.Tags) }
        waitFor("tag-row-0")
        node("tag-row-0").performClick()
        waitFor("tag-delete")
        node("tag-delete").performScrollTo()
        compose.waitForIdle()
        assertTrue(compose.reachedByTalkBack("tag-delete"))
        node("tag-delete").performClick()
        waitFor("delete-dialog")
        compose.waitForIdle()
        assertTrue(compose.reachedByTalkBack("delete-keep"))
        assertTrue(compose.reachedByTalkBack("delete-title"))
        assertFalse(compose.reachedByTalkBack("tag-delete"))
    }

    /** Two items on from this one and Back twice: its page is where it was left, though its model was made anew. */
    @Test
    fun backToAnItemKeepsItsScroll() {
        val (pins, cabinet, tape) = runBlocking {
            val inv = session.app.inventory
            val cabinet = inv.addPlace("Cabinet")
            val pins = inv.addItem("Pins", cabinet)
            for (n in 1..12) app(pins, "Note %02d".format(n))
            Triple(pins, cabinet, inv.addItem("Tape", cabinet))
        }
        fun open(route: Route) = compose.runOnUiThread { session.nav.open(route) }
        waitFor("search-field")
        open(Route.Item(pins))
        waitFor("field-11")
        node("item-delete").performScrollTo()
        val at = node("item-delete").getUnclippedBoundsInRoot().top
        open(Route.Place(cabinet))
        waitFor("place-name")
        open(Route.Item(tape))
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("item-name").assertTextEquals("Tape") }.isSuccess }
        back()
        waitFor("place-name")
        back()
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("item-name").assertTextEquals("Pins") }.isSuccess }
        waitFor("field-11")
        compose.waitForIdle()
        assertEquals(at, node("item-delete").getUnclippedBoundsInRoot().top)
    }

    /** A text field of its own on the item. */
    private suspend fun app(itemId: String, name: String) =
        session.app.fields.attachToItem(session.app.fields.define(name, FieldType.TEXT), itemId)

    /** P15 and place.md decision 7: recent places over all the places; a new one made of the name typed, and picked. */
    @Test
    fun recentAndNewPlacesInThePicker() {
        sewingSet()
        runBlocking {
            val inv = session.app.inventory
            inv.placeItem(inv.addItem("Lamp"), inv.addPlace("Sewing box"))
        }
        openPins()
        node("item-move").performScrollTo().performClick()
        waitFor("move-earlier-0")
        node("move-earlier-heading").assertTextEquals("Recent places")
        node("move-earlier-0").assertTextContains("Sewing box")
        node("move-field").performTextInput("Attic")
        waitFor("move-new")
        assertFalse(exists("move-earlier-0"))
        node("move-new").assertTextContains("New place “Attic”").performClick()
        waitGone("move-new")
        node("move-confirm").performClick()
        waitFor("item-place-path-0")
        node("item-place-path-0").assertTextEquals("Attic")
    }
}
