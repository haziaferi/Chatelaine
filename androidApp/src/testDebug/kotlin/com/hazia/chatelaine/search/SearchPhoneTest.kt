package com.hazia.chatelaine.search

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.text.TextLayoutResult
import com.hazia.chatelaine.FailingAppData
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.hazia.chatelaine.ChatelaineApplication
import com.hazia.chatelaine.MainActivity
import androidx.activity.compose.setContent
import com.hazia.chatelaine.reachedByTalkBack
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
import com.hazia.chatelaine.ui.theme.Tokens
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.compose.ui.unit.dp

/**
 * Search and results, the phone layout (docs/design/search.md, decisions 1 to 6), in the app as it starts: the
 * session the application opens, and MainActivity.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
// Real text measuring: the legacy mode's made-up font metrics would give text another height than the phone's.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SearchPhoneTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val target = Tokens.size.getValue("target")
    private val targetMin = Tokens.size.getValue("target-min")

    private val session: AppSession by lazy {
        val app = ApplicationProvider.getApplicationContext<ChatelaineApplication>()
        runBlocking { withTimeout(10_000) { app.session.filterNotNull().first() } }
    }

    /** Four sewing things and two others, none placed. */
    private fun sewingSet() = runBlocking {
        val inv = session.app.inventory
        val sewing = inv.addTag("sewing")
        val ids = listOf("Fabric scissors", "Pins", "Thread spool", "Zip").map { inv.addItem(it) }
        inv.tag(ids, sewing)
        inv.addItem("Tape measure")
        inv.addItem("Hammer")
    }

    private fun exists(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { exists(tag) }

    private fun waitGone(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { !exists(tag) }

    private fun rowCount(): Int {
        var n = 0
        while (exists("row-$n")) n++
        return n
    }

    private fun waitRows(n: Int) = compose.waitUntil(timeoutMillis = 5_000) { rowCount() == n }

    private fun node(tag: String) = compose.onNodeWithTag(tag)

    private fun SemanticsNodeInteraction.isTarget() = assertHeightIsEqualTo(target)
    private fun SemanticsNodeInteraction.isSquareTarget() = assertHeightIsEqualTo(target).assertWidthIsEqualTo(target)

    private fun SemanticsNodeInteraction.has(name: String): Boolean = try {
        assertTextContains(name)
        true
    } catch (_: AssertionError) {
        false
    }

    private fun selected(): Set<String> = session.search.selection.state.value.selected

    /**
     * On a 360 dp phone the title keeps its one line and what does not fit of Places, Tags and Settings goes to a
     * second line, as the approved bar wraps (search3 pages), instead of squeezing the title a syllable per line.
     */
    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun theTopBarWrapsOnANarrowPhone() {
        waitFor("top-title")
        val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        node("top-title").fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
        assertEquals("the title stays on one line", 1, results.single().lineCount)
        val width = compose.onRoot().fetchSemanticsNode().boundsInRoot.right
        for (tag in listOf("nav-places", "nav-tags", "nav-settings")) {
            node(tag).isTarget()
            assertTrue("$tag is whole on the screen", node(tag).fetchSemanticsNode().boundsInRoot.right <= width)
        }
    }

    /** R156: "scale" typed, the row says where the scale remover is, its item not opened. */
    @Test
    fun findByName() {
        runBlocking {
            val inv = session.app.inventory
            val bathroom = inv.addPlace("Bathroom", inv.addPlace("Home", isSite = true))
            inv.addItem("Scale remover", inv.addPlace("Cabinet under the sink", bathroom))
            inv.addItem("Bleach", bathroom)
        }
        waitRows(2)
        node("search-field").performTextInput("scale")
        waitRows(1)
        node("row-0").assertTextContains("Scale remover", substring = true)
        node("row-0").assertTextContains("Bathroom › Cabinet under the sink", substring = true)
    }

    @Test
    fun projectFromATag() {
        sewingSet()
        waitRows(6)
        node("search-field").performTextInput("sewing")
        waitRows(4)

        // Decision 2: a long press starts selecting; then a tap toggles.
        node("row-0").performTouchInput { longClick() }
        waitFor("sel-count")
        node("row-1").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { selected().size == 2 }
        node("sel-count").assertTextEquals("2 selected")
        val names = runBlocking { selected().map { session.app.inventory.getItem(it)!!.name } }.toSet()

        node("tag-add").performClick()
        waitFor("sheet-field")
        node("sheet-title").assertTextEquals("Add a tag to 2 items")
        node("sheet-field").performTextInput("red skirt")
        waitFor("pick-new")
        node("pick-new").performClick()
        waitGone("sheet-field")

        node("search-field").performTextReplacement("red skirt")
        waitRows(2)
        val shown = (0..1).map { i -> names.first { node("row-$i").has(it) } }.toSet()
        assertEquals(names, shown)
    }

    /**
     * The count on a row (owner, 2026-12-06): an estimate set on the Item page shows "≈3" after the tags and before
     * "not placed", read out "about 3"; an exact count shows "×12".
     */
    @Test
    fun aRowShowsTheItemsCount() {
        sewingSet()
        waitRows(6)
        val inv = session.app.inventory
        runBlocking {
            val items = inv.items()
            inv.setQuantity(items.single { it.name == "Pins" }.id, 3, approx = true)
            inv.setQuantity(items.single { it.name == "Hammer" }.id, 12, approx = false)
        }
        // Shown "≈3" and "×12"; a reader gets the count in words (the shown form: ComponentsTest). Two writes: the list
        // can show the first before it has read the second.
        fun waitText(text: String) =
            compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
        waitText("sewing · about 3")
        waitText("12")
        // search.md S5: "Not placed" is the row's place line now, not part of the tags line.
        assertTrue(compose.onAllNodes(hasText("Not placed"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun sizesMatchTheDesign() {
        sewingSet()
        waitRows(6)
        node("nav-tags").isTarget()
        node("nav-settings").isTarget()
        node("search-field").isTarget()
        node("quick-add").isTarget()
        node("filter-not-placed").assertHeightIsEqualTo(targetMin)

        node("search-field").performTextInput("sew")
        waitFor("suggest-tag-0")
        node("suggest-tag-0").isTarget()
        node("suggest-tag-0").performClick()
        waitFor("filter-tag")
        node("filter-tag").assertHeightIsEqualTo(targetMin)

        waitRows(4)
        node("row-0").performTouchInput { longClick() }
        waitFor("sel-count")
        node("row-0-select").isSquareTarget()
        node("select-all").isTarget()
        node("select-clear").isSquareTarget()
        node("tag-remove").isTarget()
        node("tag-add").isTarget()

        node("tag-add").performClick()
        waitFor("sheet-field")
        node("sheet-field").isTarget()
        node("sheet-close").isSquareTarget()
        node("sheet-field").performTextInput("sew")
        waitFor("pick-0")
        node("pick-0").isTarget()
        node("sheet-close").performClick()
        waitGone("sheet-field")

        node("tag-remove").performClick()
        waitFor("remove-0")
        node("remove-0").isTarget()
        node("remove-0").performClick()
        waitFor("undo")
        node("undo").isTarget()
    }

    @Test
    fun queryAndSelectionSurviveRotation() {
        sewingSet()
        waitRows(6)
        node("filter-not-placed").performClick()
        node("search-field").performTextInput("sew")
        waitFor("suggest-tag-0")
        node("suggest-tag-0").performClick()
        waitFor("filter-tag")
        node("search-field").performTextInput("pins")
        waitRows(1)
        node("row-0").performTouchInput { longClick() }
        waitFor("sel-count")

        RuntimeEnvironment.setQualifiers("+land")
        compose.activityRule.scenario.recreate()

        waitRows(1)
        node("search-field").assertTextContains("pins")
        node("filter-tag").assertExists()
        node("filter-not-placed").assertIsOn()
        node("sel-count").assertTextEquals("1 selected")
        assertEquals(1, selected().size)
    }

    @Test
    fun longPressStartsSelectingAndShowsTheBoxes() {
        sewingSet()
        waitRows(6)
        // R95: no boxes until selecting starts.
        assertFalse(exists("row-0-select"))
        node("row-0").performTouchInput { longClick() }
        waitFor("sel-count")
        waitFor("row-5-select")
        node("sel-count").assertTextEquals("1 selected")
    }

    @Test
    fun aTapOpensTheItemWhenNotSelecting() {
        sewingSet()
        waitRows(6)
        node("row-0").performClick()
        waitFor("item-screen")
        assertEquals(com.hazia.chatelaine.ui.nav.Route.Item::class, session.nav.stack.value.last()::class)
    }

    @Test
    fun backClearsTheSelectionFirst() {
        sewingSet()
        waitRows(6)
        node("row-0").performTouchInput { longClick() }
        waitFor("sel-count")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitGone("sel-count")
        assertEquals(0, selected().size)
        assertFalse(compose.activity.isFinishing)
    }

    /** With nothing selected, back drops the text, the tag filters and "Not placed" before it leaves. */
    @Test
    fun backClearsANarrowedSearchBeforeLeaving() {
        sewingSet()
        waitRows(6)
        node("search-field").performTextInput("sew")
        waitFor("suggest-tag-0")
        node("suggest-tag-0").performClick()
        waitFor("filter-tag")
        node("filter-not-placed").performClick()
        waitRows(4)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitRows(6)
        val s = session.search.state.value
        assertTrue(s.text.isEmpty() && s.filters.isEmpty() && !s.unplacedOnly)
        assertFalse(compose.activity.isFinishing)
    }

    @Test
    fun theAddTagSheetFocusesItsField() {
        sewingSet()
        waitRows(6)
        node("row-0").performTouchInput { longClick() }
        waitFor("tag-add")
        node("tag-add").performClick()
        waitFor("sheet-field")
        // The field has the focus, so the keyboard comes up with the sheet.
        compose.waitUntil(timeoutMillis = 5_000) {
            node("sheet-field").fetchSemanticsNode().config.getOrElse(SemanticsProperties.Focused) { false }
        }
    }

    /** The language changes at once, without a restart; a tag's name, the person's own word, is not translated. */
    @Test
    fun languageSwitchesWithoutRestart() {
        sewingSet()
        waitRows(6)
        node("top-title").assertTextEquals("Search")
        runBlocking { session.settings.update { it.copy(language = "it") } }
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("top-title").assertTextEquals("Cerca") }.isSuccess }
        node("result-count").assertTextEquals("6 oggetti")
        val pins = (0..5).first { node("row-$it").has("Pins") }
        node("row-$pins").assertTextContains("sewing", substring = true)
        node("row-$pins").assertTextContains("Senza posto", substring = true)
    }

    /**
     * A name a tag has already offers no new tag, at once: before the matches catch up with the typing (150 ms), and
     * after, when the tag is listed. Case and outer spaces do not make another name.
     */
    @Test
    fun aTakenNameOffersNoNewTag() {
        sewingSet()
        waitRows(6)
        // Hammer, which has no tag.
        val hammer = (0..5).first { node("row-$it").has("Hammer") }
        node("row-$hammer").performTouchInput { longClick() }
        waitFor("tag-add")
        node("tag-add").performClick()
        waitFor("sheet-field")
        node("sheet-field").performTextInput("Sewing ")
        assertFalse(exists("pick-new"))
        waitFor("pick-0")
        assertFalse(exists("pick-new"))
        node("pick-0").performClick()
        waitGone("sheet-field")
        val id = selected().single()
        compose.waitUntil(timeoutMillis = 5_000) {
            runBlocking { session.app.inventory.tagsOf(id) }.map { it.name } == listOf("sewing")
        }
        assertEquals(1, runBlocking { session.app.inventory.tags() }.size)
    }

    /** A tag write that fails: the sheet closes, and the failure bar says so where the undo bar sits. */
    @Test
    fun aFailedTagWriteShowsTheFailureBar() {
        sewingSet()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val app = FailingAppData(session.app)
            val mine = AppSession(app, session.settings, scope, deviceTag = "en-GB")
            compose.runOnUiThread { compose.activity.setContent { ChatelaineApp(mine) } }
            waitRows(6)
            node("row-0").performTouchInput { longClick() }
            waitFor("tag-add")
            node("tag-add").performClick()
            waitFor("sheet-field")
            node("sheet-field").performTextInput("red skirt")
            waitFor("pick-new")
            app.failing = true
            node("pick-new").performClick()
            waitGone("sheet-field")
            waitFor("search-failed-text")
            node("search-failed-text").assertTextEquals("Couldn’t save this change. Try again.")
            node("search-failed-icon").assertExists()
            assertFalse(exists("undo"))
            app.failing = false
            assertTrue(runBlocking { session.app.inventory.tags() }.none { it.name == "red skirt" })
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
        }
    }

    /**
     * Two sub-tags named "red" under different parents: the type-ahead shows each one's path, and the filter chip of
     * the one picked shows its path too.
     */
    @Test
    fun theTypeAheadAndTheFilterChipShowPaths() {
        sewingSet()
        runBlocking {
            val inv = session.app.inventory
            inv.addTag("red", parentId = inv.addTag("fabric"))
            inv.addTag("red", parentId = inv.addTag("paint"))
        }
        waitRows(6)
        node("search-field").performTextInput("red")
        waitFor("suggest-tag-1")
        val shown = (0..1).map { i -> node("suggest-tag-$i").fetchSemanticsNode().config }
            .map { c -> c.getOrElse(SemanticsProperties.Text) { emptyList() }.joinToString(" ") }
        assertTrue("$shown", shown.any { "fabric › red" in it } && shown.any { "paint › red" in it })
        val paintAt = shown.indexOfFirst { "paint › red" in it }
        node("suggest-tag-$paintAt").performClick()
        waitFor("filter-tag")
        node("filter-tag").assert(hasContentDescription("Remove filter paint › red"))
    }

    @Test
    fun removingATagShowsTheUndoBar() {
        sewingSet()
        waitRows(6)
        node("search-field").performTextInput("sewing")
        waitRows(4)
        node("row-0").performTouchInput { longClick() }
        waitFor("sel-count")
        node("row-1").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { selected().size == 2 }
        val picked = selected().toList()

        node("tag-remove").performClick()
        waitFor("remove-0")
        node("remove-0").performClick()
        waitFor("undo-text")
        node("undo-text").assertTextEquals("Removed “sewing” from 2 items")

        node("undo").performClick()
        waitGone("undo-text")
        compose.waitUntil(timeoutMillis = 5_000) {
            runBlocking { session.app.inventory.tagsOfItems(picked).values.all { tags -> tags.any { it.name == "sewing" } } }
        }
    }

    /** search.md S7: a new tag put on two items leaves the undo bar, and Undo takes it off them. */
    @Test
    fun addingATagShowsTheUndoBar() {
        sewingSet()
        waitRows(6)
        node("row-0").performTouchInput { longClick() }
        waitFor("sel-count")
        node("row-1").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { selected().size == 2 }
        node("tag-add").performClick()
        waitFor("sheet-field")
        node("sheet-field").performTextInput("red skirt")
        waitFor("pick-new")
        node("pick-new").performClick()
        waitGone("sheet-field")
        waitFor("undo-text")
        node("undo-text").assertTextEquals("Added “red skirt” to 2 items")
        fun carriers() = runBlocking {
            val inv = session.app.inventory
            inv.itemsWith(inv.tags().single { it.name == "red skirt" }.id).size
        }
        assertEquals(2, carriers())

        node("undo").performClick()
        waitGone("undo-text")
        compose.waitUntil(timeoutMillis = 5_000) { carriers() == 0 }
    }

    /** search.md S1, S2: Move… opens the place picker as a sheet; Move here moves the selection and leaves the undo bar. */
    @Test
    fun moveSeveralItemsFromTheToolbar() {
        sewingSet()
        runBlocking { session.app.inventory.addPlace("Sewing box") }
        waitRows(6)
        node("row-0").performTouchInput { longClick() }
        node("row-1").performClick()
        waitFor("search-move")
        node("search-move").performClick()
        waitFor("move-0")
        node("sheet-title").assertTextEquals("Move 2 items to…")
        node("move-0").performClick()
        node("move-confirm").performClick()
        waitFor("undo-text")
        node("undo-text").assertTextContains("Moved 2 items to Sewing box", substring = true)
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("Sewing box"), useUnmergedTree = true).fetchSemanticsNodes().size >= 2
        }
    }

    /** Back from an item, the list is where it was, not at its top again. */
    @Test
    fun backKeepsThePlaceInTheList() {
        runBlocking { for (n in 1..80) session.app.inventory.addItem("Item %02d".format(n)) }
        waitFor("row-0")
        compose.waitUntil(timeoutMillis = 5_000) { session.search.state.value.results.size == 80 }
        compose.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToIndex(60)
        node("row-60").assertIsDisplayed().performClick()
        waitFor("item-name")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor("search-field")
        waitFor("row-60")
        node("row-60").assertIsDisplayed()
        assertFalse(exists("row-0"))
    }

    /** R05: the suggested tags never push the field being typed in, or the results, off a short screen. */
    /** Another search starts at its first result, not at the one the last search showed. */
    @Test
    fun anotherSearchStartsAtItsTop() {
        val late = runBlocking {
            val inv = session.app.inventory
            val ids = (10..69).map { inv.addItem("Box $it") }
            inv.addTag("late").also { inv.tag(listOf(ids[50]), it) }
        }
        val search = session.search
        fun results(n: Int) {
            compose.waitUntil(timeoutMillis = 5_000) { search.state.value.results.size == n }
            compose.waitForIdle()
            compose.onNodeWithTag("row-0").assertIsDisplayed()
        }
        results(60)
        search.addTagFilter(late)
        results(1)
        search.removeTagFilter(late)
        results(60)
        search.setText("Box 60")
        results(1)
        search.setText("")
        results(60)
    }

    @Test
    @Config(qualifiers = "w360dp-h500dp")
    fun manySuggestionsLeaveTheFieldAndTheResults() {
        runBlocking {
            val inv = session.app.inventory
            for (n in 1..8) inv.addTag("sample $n")
            for (n in 1..3) inv.addItem("sample item $n")
        }
        waitFor("search-field")
        node("search-field").performTextInput("sample")
        waitFor("suggest-tag-0")
        node("search-field").assertIsDisplayed().assertHeightIsEqualTo(target)
        node("row-0").assertIsDisplayed()
        // The rest are a scroll away.
        node("suggest-tag-7").performScrollTo().assertIsDisplayed()
    }

    /** search.md S2: Move here stays at the sheet's foot, under the places that scroll. */
    @Test
    fun bulkMoveHereStaysInViewWithManyPlaces() {
        sewingSet()
        runBlocking { for (n in 1..40) session.app.inventory.addPlace("Place %02d".format(n)) }
        waitRows(6)
        node("row-0").performTouchInput { longClick() }
        waitFor("search-move")
        node("search-move").performClick()
        waitFor("move-0")
        node("move-confirm").assertIsDisplayed()
        node("move-39").performScrollTo().performClick()
        node("move-confirm").assertIsDisplayed().performClick()
        waitFor("undo-text")
        node("undo-text").assertTextContains("Place 40", substring = true)
    }

    /** search.md: a field narrower than 176 dp has its own line, "Nuovo oggetto" under it, at any text size. */
    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun theDocksFieldKeepsItsWidth() {
        runBlocking { session.settings.update { it.copy(language = "it") } }
        for (scale in listOf(1f, 1.3f, 2f)) {
            RuntimeEnvironment.setFontScale(scale)
            compose.activityRule.scenario.recreate()
            waitFor("search-field")
            node("search-field").assertWidthIsAtLeast(176.dp)
            node("quick-add").assertIsDisplayed()
        }
    }

    /** search.md: the field's hint is never cut beside "Nuovo oggetto", which goes under the field instead. */
    @Test
    fun theDocksHintIsWhole() {
        runBlocking { session.settings.update { it.copy(language = "it") } }
        for (width in listOf(360, 384, 390, 412)) for (scale in listOf(1f, 1.15f, 1.3f)) {
            RuntimeEnvironment.setQualifiers("w${width}dp-h800dp")
            RuntimeEnvironment.setFontScale(scale)
            compose.activityRule.scenario.recreate()
            waitFor("search-field")
            val hint = mutableListOf<TextLayoutResult>()
            val words = compose.onNodeWithText("Cerca oggetti, posti…", useUnmergedTree = true)
            compose.runOnUiThread { words.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(hint) }
            assertFalse("the hint is cut at $width dp, ×$scale", hint.single().isLineEllipsized(0))
            node("quick-add").assertIsDisplayed()
        }
    }

    /** A screen reader finds the open sheet, and nothing of the page behind it. */
    @Test
    fun aSheetHidesThePageFromTalkBack() {
        sewingSet()
        waitRows(6)
        node("row-0").performTouchInput { longClick() }
        waitFor("tag-add")
        assertTrue(compose.reachedByTalkBack("search-field"))
        node("tag-add").performClick()
        waitFor("sheet-title")
        compose.waitForIdle()
        assertTrue(compose.reachedByTalkBack("sheet-title"))
        assertTrue(compose.reachedByTalkBack("sheet-close"))
        for (tag in listOf("search-field", "row-1", "tag-remove")) assertFalse(tag, compose.reachedByTalkBack(tag))
    }

    /** search.md S2: the last places used on this device, and a new one made of the name typed. */
    @Test
    fun recentAndNewPlacesInTheBulkMove() {
        sewingSet()
        runBlocking {
            val inv = session.app.inventory
            inv.placeItem(inv.addItem("Lamp"), inv.addPlace("Sewing box"))
        }
        waitRows(7)
        node("row-0").performTouchInput { longClick() }
        waitFor("search-move")
        node("search-move").performClick()
        waitFor("move-earlier-0")
        node("move-earlier-heading").assertTextEquals("Recent places")
        node("move-field").performTextInput("Attic")
        waitFor("move-new")
        node("move-new").performClick()
        waitGone("move-new")
        node("move-confirm").assertIsEnabled().performClick()
        waitFor("undo-text")
        node("undo-text").assertTextContains("Moved 1 item to Attic", substring = true)
    }

    /** search.md "States": a new place not saved says so in the sheet, which stays open to try again, and not at the foot too. */
    @Test
    fun aNewPlaceNotSavedSaysSoInTheSheet() {
        sewingSet()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val app = FailingAppData(session.app)
            val mine = AppSession(app, session.settings, scope, deviceTag = "en-GB")
            compose.runOnUiThread { compose.activity.setContent { ChatelaineApp(mine) } }
            waitRows(6)
            node("row-0").performTouchInput { longClick() }
            waitFor("search-move")
            node("search-move").performClick()
            waitFor("move-field")
            node("move-field").performTextInput("Attic")
            waitFor("move-new")
            app.failing = true
            node("move-new").performClick()
            waitFor("search-failed-text")
            val bars = compose.onAllNodes(hasTestTag("search-failed-text")).fetchSemanticsNodes()
            assertEquals(1, bars.size)
            val sheetTop = node("sheet-title").fetchSemanticsNode().boundsInRoot.bottom
            val field = node("move-field").fetchSemanticsNode().boundsInRoot.top
            assertTrue("between the title and the field", bars.single().boundsInRoot.let { it.top >= sheetTop && it.bottom <= field })
            app.failing = false
            node("move-new").performClick()
            waitGone("move-new")
            node("move-confirm").assertIsEnabled()
            assertFalse(exists("search-failed-text"))
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
        }
    }
}
