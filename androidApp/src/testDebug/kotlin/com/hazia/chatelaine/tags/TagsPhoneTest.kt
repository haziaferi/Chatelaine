package com.hazia.chatelaine.tags

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.hazia.chatelaine.ChatelaineApplication
import com.hazia.chatelaine.MainActivity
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Tags screen, the phone layout (docs/design/tags.md), in the app as it starts: the application's session and MainActivity. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
// Real text measuring: the legacy mode's made-up font metrics would give text another height than the phone's.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TagsPhoneTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val target = Tokens.size.getValue("target")

    private val session: AppSession by lazy {
        val app = ApplicationProvider.getApplicationContext<ChatelaineApplication>()
        runBlocking { withTimeout(10_000) { app.session.filterNotNull().first() } }
    }

    /** sewing (Function) with red skirt under it, gifts with no kind; Pins and Hem tape on red skirt, Thimble on sewing. */
    private fun sewingSet() = runBlocking {
        val inv = session.app.inventory
        val function = inv.kinds().first().id
        val sewing = inv.addTag("sewing", kindId = function)
        val skirt = inv.addTag("red skirt", sewing, kindId = function)
        inv.addTag("gifts")
        val ids = listOf("Pins", "Hem tape", "Thimble").map { inv.addItem(it) }
        inv.tag(ids.take(2), skirt)
        inv.tag(ids.drop(2), sewing)
    }

    private fun exists(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun waitGone(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun waitText(tag: String, text: String) = compose.waitUntil(timeoutMillis = 5_000) {
        exists(tag) && runCatching { node(tag).assertTextEquals(text) }.isSuccess
    }
    private fun node(tag: String) = compose.onNodeWithTag(tag)

    /** Add on a new tag's sheet, once it can be used: the tags are read first, for a name already taken. */
    private fun addNewTag() {
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("new-tag-add").assertIsEnabled() }.isSuccess }
        node("new-tag-add").performClick()
    }
    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun SemanticsNodeInteraction.isTarget() = assertHeightIsEqualTo(target)
    private fun SemanticsNodeInteraction.isSquareTarget() = assertHeightIsEqualTo(target).assertWidthIsEqualTo(target)

    /** Search's "Tags": the list. */
    private fun openTags() {
        session // the session first, so a seed lands before the list reads
        waitFor("nav-tags")
        node("nav-tags").performClick()
        waitFor("tags-screen")
    }

    /** R34, R81: New tag, New sub-tag on its page, then "Show its items" lists its sub-tag's items in Search. */
    @Test
    fun nestAndOpenATag() {
        openTags()
        node("tags-title").assertTextEquals("Tags")
        node("tag-new").performClick()
        waitFor("new-tag-field")
        node("sheet-title").assertTextEquals("New tag")
        node("new-tag-add").assertIsNotEnabled()
        node("new-tag-field").performTextInput("sewing")
        addNewTag()
        waitGone("new-tag-field")
        waitFor("tag-row-0")
        node("kind-group-0").assertTextEquals("No kind")
        node("tag-row-0").performClick()
        waitText("tag-title", "sewing")
        node("tag-count").assertTextEquals("No items carry it yet.")

        node("tag-new-sub").performClick()
        waitFor("new-tag-field")
        node("sheet-title").assertTextEquals("New sub-tag")
        node("new-tag-field").performTextInput("red skirt")
        addNewTag()
        waitFor("subtag-row-0")

        val inv = session.app.inventory
        val tags = runBlocking { inv.tags() }
        val sewing = tags.single { it.name == "sewing" }.id
        runBlocking {
            val ids = listOf("Pins", "Hem tape").map { inv.addItem(it) }
            inv.addItem("Scarf")
            inv.tag(ids, tags.single { it.name == "red skirt" }.id)
        }
        waitText("tag-items", "Show its 2 items")
        node("tag-items").performClick()
        waitFor("search-field")
        assertEquals(listOf<Route>(Route.Search), session.nav.stack.value)
        val s = session.search.state
        compose.waitUntil(timeoutMillis = 5_000) { s.value.filters.map { it.id } == listOf(sewing) && s.value.results.size == 2 }
        assertEquals(setOf("Pins", "Hem tape"), s.value.results.map { it.name }.toSet())
        // Back clears the filter from when it is on the screen; before that it leaves the app.
        waitFor("filter-tag")

        // Back from there shows the whole list, not the app closing (phone walk, 2026-12-06).
        back()
        compose.waitUntil(timeoutMillis = 5_000) { s.value.filters.isEmpty() && s.value.results.size == 3 }
        assertFalse(compose.activity.isFinishing)
        assertEquals(listOf<Route>(Route.Search), session.nav.stack.value)
    }

    /** R37, decision 1: a kind is a heading over its top-level tags, "No kind" last; Kind: … changes it. */
    @Test
    fun kindShowsAsTheRecordSays() {
        sewingSet()
        openTags()
        waitText("kind-group-0", "Function")
        node("kind-group-1").assertTextEquals("No kind")
        node("tag-row-0").assertTextContains("1 item · 1 sub-tag", substring = true)
        node("tag-row-0").performClick()
        waitFor("tag-kind")
        node("tag-path").assertTextEquals("Top level")
        node("tag-count").assertTextEquals("1 carries “sewing”, 2 more through its sub-tags")
        node("tag-kind").performScrollTo()
        node("tag-kind").assertTextContains("Kind: Function", substring = true)
        node("tag-kind").performClick()
        waitFor("kind-pick-5")
        node("sheet-title").assertTextEquals("Kind of “sewing”")
        node("kind-pick-1").performClick()
        waitGone("kind-pick-5")
        compose.waitUntil(timeoutMillis = 5_000) {
            runCatching { node("tag-kind").assertTextContains("Kind: Project", substring = true) }.isSuccess
        }
        back()
        waitText("kind-group-0", "Project")
    }

    /**
     * Safeguards (owner, 2026-12-06): a kind changed shows the undo bar, whose Undo gives the kind back; removing a
     * kind no tag has still asks.
     */
    @Test
    fun undoAKindAndAskBeforeRemovingAnUnusedKind() {
        sewingSet()
        openTags()
        waitFor("tag-row-0")
        node("tag-row-0").performClick()
        waitFor("tag-kind")
        node("tag-kind").performScrollTo().performClick()
        waitFor("kind-pick-5")
        node("kind-pick-1").performClick()
        waitText("undo-text", "“sewing” now has the kind Project")
        node("undo").isTarget()
        node("undo").performClick()
        waitGone("undo-text")
        compose.waitUntil(timeoutMillis = 5_000) {
            runCatching { node("tag-kind").assertTextContains("Kind: Function", substring = true) }.isSuccess
        }
        back()

        // Season: no tag has it, and Remove still asks.
        node("kind-2").performScrollTo().assertTextContains("Season", substring = true)
        node("kind-2-delete").performClick()
        waitFor("kind-remove-body")
        node("kind-remove-body").assertTextEquals("No tag has it. This can’t be undone.")
        assertEquals(5, runBlocking { session.app.inventory.kinds() }.size)
    }

    /** Every size from the tokens: targets on the list, the page, a sheet and the question. */
    @Test
    fun sizesMatchTheDesign() {
        sewingSet()
        openTags()
        waitFor("tag-row-0")
        node("tags-back").isSquareTarget()
        node("tag-row-0").assertHeightIsAtLeast(target)
        node("tag-new").isTarget()
        node("kind-0").performScrollTo().isTarget()
        node("kind-0-edit").isSquareTarget()
        node("kind-0-delete").isSquareTarget()
        node("kind-new").performScrollTo().isTarget()

        node("tag-row-0").performScrollTo().performClick()
        waitFor("tag-items")
        node("tag-items").isTarget()
        node("subtag-row-0").assertHeightIsAtLeast(target)
        node("tag-new-sub").isTarget()
        node("tag-rename").isTarget()
        node("tag-move").isTarget()
        node("tag-kind").isTarget()
        node("tag-delete").performScrollTo().isTarget()

        node("tag-move").performScrollTo().performClick()
        waitFor("move-top")
        node("sheet-close").isSquareTarget()
        node("move-top").isTarget()
        node("move-field").isTarget()
        back()
        waitGone("move-top")

        node("tag-delete").performScrollTo().performClick()
        waitFor("delete-dialog")
        node("delete-keep").isTarget()
        node("delete-type").isTarget().assertIsFocused()
        node("delete-confirm").isTarget().assertTextEquals("Delete tag").assertIsNotEnabled()
        node("delete-type").performTextInput("DELETE")
        node("delete-confirm").assertIsEnabled()
        node("delete-body").assertTextEquals(
            "Its sub-tag “red skirt” moves up to the top level. 1 item loses this tag; nothing else changes. This can’t be undone.",
        )
        back()
        waitGone("delete-dialog")
    }

    /** tags.md A2: each row has its place under the tags, as in Search. */
    @Test
    fun pickingShowsEachItemsPlace() {
        runBlocking {
            val inv = session.app.inventory
            inv.addTag("gifts")
            inv.addItem("Candles", inv.addPlace("Drawer", inv.addPlace("Chest")))
            inv.addItem("Ribbon")
        }
        openTags()
        waitFor("tag-row-0")
        node("tag-row-0").performClick()
        waitFor("tag-add-items")
        node("tag-add-items").performScrollTo().performClick()
        waitFor("row-1")
        compose.onNodeWithTag("result-0-place", useUnmergedTree = true).assertTextEquals("Chest › Drawer")
        compose.onNodeWithTag("result-1-place", useUnmergedTree = true).assertTextEquals("Not placed")
    }

    /** Decision 5: a tag on nothing gets the plain question: no word, Keep it focused. */
    @Test
    fun aTagOnNothingIsDeletedWithoutTheWord() {
        runBlocking { session.app.inventory.addTag("gifts") }
        openTags()
        waitFor("tag-row-0")
        node("tag-row-0").performClick()
        waitText("tag-title", "gifts")
        compose.useKeyboard()
        node("tag-delete").performScrollTo().performClick()
        waitFor("delete-dialog")
        node("delete-body").assertTextEquals("This can’t be undone.")
        assertFalse(exists("delete-type"))
        compose.waitForIdle()
        node("delete-keep").assertIsFocused()
        node("delete-confirm").assertIsEnabled().performClick()
        waitGone("delete-dialog")
        // The list's title comes back once the tag is gone; the question closes before.
        waitFor("tags-title")
        assertEquals(emptyList<String>(), runBlocking { session.app.inventory.tags() }.map { it.name })
    }

    /** Back: from a sub-tag's page to its parent's, then to the list, then to Search. */
    @Test
    fun backGoesUpThenToTheListThenToSearch() {
        sewingSet()
        openTags()
        waitFor("tag-row-0")
        node("tag-row-0").performClick()
        waitFor("subtag-row-0")
        node("subtag-row-0").performClick()
        waitText("tag-title", "red skirt")
        node("tag-path").assertTextEquals("Under sewing")
        node("subtags-none").assertTextEquals("None yet.")
        back()
        waitText("tag-title", "sewing")
        node("tags-back").performClick()
        waitFor("tags-title")
        back()
        waitFor("search-field")
        assertEquals(listOf<Route>(Route.Search), session.nav.stack.value)
    }

    /** Back from a tag's page, the list is where it was left. */
    @Test
    fun backFromATagKeepsThePlaceInTheList() {
        runBlocking { for (n in 1..40) session.app.inventory.addTag("tag %02d".format(n)) }
        openTags()
        val name = "tag 35"
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodes(hasText(name), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        fun row() = compose.onNode(hasText(name) and hasClickAction())
        row().performScrollTo()
        val at = row().getUnclippedBoundsInRoot().top
        row().performClick()
        waitText("tag-title", name)
        back()
        waitFor("tags-title")
        compose.waitForIdle()
        assertEquals(at, row().getUnclippedBoundsInRoot().top)
        row().assertIsDisplayed()
    }
}
