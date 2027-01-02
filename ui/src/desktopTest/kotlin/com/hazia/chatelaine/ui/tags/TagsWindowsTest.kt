package com.hazia.chatelaine.ui.tags

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.ChatelaineApp
import com.hazia.chatelaine.ui.components.BUTTON_MIN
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

/** The Tags screen on Windows (docs/design/tags.md, W1 to W5), in the app over a real database. */
@OptIn(ExperimentalTestApi::class)
class TagsWindowsTest {

    private val size = Tokens.size
    private val target = size.getValue("target")

    private class Fixture(val app: LocalAppData, val session: AppSession)

    private fun withSession(seed: suspend (LocalAppData) -> Unit = {}, check: suspend ComposeUiTest.(Fixture) -> Unit) {
        val dir = testDir()
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            runBlocking { seed(app) }
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            val session = AppSession(app, settings, scope, deviceTag = "en-GB")
            runComposeUiTest {
                setContent { ChatelaineApp(session) }
                waitFor("nav-tags")
                onNodeWithTag("nav-tags").performClick()
                waitFor("tags-screen")
                check(Fixture(app, session))
            }
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            app.close()
            dir.deleteRecursively()
        }
    }

    /** sewing (Function) with red skirt under it, gifts with no kind; Pins and Hem tape on red skirt, Thimble on sewing. */
    private suspend fun sewingSet(app: LocalAppData) {
        val inv = app.inventory
        val function = inv.kinds().first().id
        val sewing = inv.addTag("sewing", kindId = function)
        val skirt = inv.addTag("red skirt", sewing, kindId = function)
        inv.addTag("gifts")
        val ids = listOf("Pins", "Hem tape", "Thimble").map { inv.addItem(it) }
        inv.tag(ids.take(2), skirt)
        inv.tag(ids.drop(2), sewing)
    }

    private fun ComposeUiTest.exists(tag: String) = onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.waitFor(tag: String) = waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun ComposeUiTest.waitGone(tag: String) = waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun ComposeUiTest.waitText(tag: String, text: String) = waitUntil(timeoutMillis = 5_000) {
        exists(tag) && runCatching { onNodeWithTag(tag).assertTextEquals(text) }.isSuccess
    }

    private fun ComposeUiTest.keys(tag: String = "tags-screen", block: androidx.compose.ui.test.KeyInjectionScope.() -> Unit) =
        onNodeWithTag(tag).performKeyInput(block)

    private fun ComposeUiTest.withKey(modifier: Key, key: Key, tag: String = "tags-screen") = keys(tag) {
        keyDown(modifier)
        pressKey(key)
        keyUp(modifier)
    }

    private fun SemanticsNodeInteraction.isTarget() = assertHeightIsEqualTo(target)
    private fun SemanticsNodeInteraction.isSquareTarget() = assertHeightIsEqualTo(target).assertWidthIsEqualTo(target)

    /** Add on a new tag's panel, once it can be used: the tags are read first, for a name already taken. */
    private fun ComposeUiTest.addNewTag() {
        waitUntil(timeoutMillis = 5_000) { runCatching { onNodeWithTag("new-tag-add").assertIsEnabled() }.isSuccess }
        onNodeWithTag("new-tag-add").performClick()
    }

    /** A row of the list by its tag's name. */
    private fun ComposeUiTest.rowOf(name: String): String {
        waitUntil(timeoutMillis = 5_000) { exists("tag-row-0") }
        var i = 0
        while (exists("tag-row-$i")) {
            if (runCatching { onNodeWithTag("tag-row-$i").assertTextContains(name, substring = true) }.isSuccess) return "tag-row-$i"
            i++
        }
        error("no row for $name")
    }

    /** R34, R81: New tag, New sub-tag under it, then the parent's "Show its items" lists its sub-tag's items in Search. */
    @Test
    fun nestAndOpenATag() = withSession { f ->
        onNodeWithTag("tag-new").performClick()
        waitFor("new-tag-field")
        onNodeWithTag("tags-panel").assertExists()
        onNodeWithTag("new-tag-where").assertTextEquals("A top-level tag, with no kind. Move it or give it a kind from its page.")
        onNodeWithTag("new-tag-add").assertIsNotEnabled()
        onNodeWithTag("new-tag-field").performTextInput("sewing")
        addNewTag()
        waitGone("tags-panel")
        waitText("kind-group-0", "No kind")
        onNodeWithTag(rowOf("sewing")).performClick()
        waitText("tag-title", "sewing")
        onNodeWithTag("tag-path").assertTextEquals("Top level")
        onNodeWithTag("tag-count").assertTextEquals("No items carry it yet.")
        assertTrue(!exists("tag-items"))
        onNodeWithTag("subtags-none").assertTextEquals("None yet.")

        onNodeWithTag("tag-new-sub").performClick()
        waitFor("new-tag-field")
        onNodeWithTag("new-tag-where").assertTextEquals("Under “sewing”, with its kind.")
        onNodeWithTag("new-tag-field").performTextInput("red skirt")
        addNewTag()
        waitFor("subtag-row-0")
        onNodeWithTag("subtag-row-0").assertTextContains("red skirt", substring = true)

        // Items on red skirt only: sewing shows them through its sub-tag.
        val inv = f.app.inventory
        val sewing = runBlocking { inv.tags() }.single { it.name == "sewing" }.id
        val skirt = runBlocking { inv.tags() }.single { it.name == "red skirt" }.id
        runBlocking {
            val ids = listOf("Pins", "Hem tape").map { inv.addItem(it) }
            inv.addItem("Scarf")
            inv.tag(ids, skirt)
        }
        waitText("tag-items", "Show its 2 items")
        onNodeWithTag("tag-count").assertTextEquals("0 carry “sewing”, 2 more through its sub-tags")
        onNodeWithTag("tag-items").performClick()
        waitFor("search-field")
        assertEquals(listOf<Route>(Route.Search), f.session.nav.stack.value)
        val s = f.session.search.state
        waitUntil(timeoutMillis = 5_000) { s.value.filters.map { it.id } == listOf(sewing) && s.value.results.size == 2 }
        assertEquals(setOf("Pins", "Hem tape"), s.value.results.map { it.name }.toSet())
        assertEquals("", s.value.text)

        // Back on Tags: the list, with no tag open in the pane.
        onNodeWithTag("nav-tags").performClick()
        waitFor("tag-row-0")
        assertTrue(!exists("tag-pane"))
    }

    /** R37, decision 1: a kind is a heading over its top-level tags, "No kind" last; Kind: … changes it at once. */
    @Test
    fun kindShowsAsTheRecordSays() = withSession(::sewingSet) {
        waitText("kind-group-0", "Function")
        onNodeWithTag("kind-group-1").assertTextEquals("No kind")
        onNodeWithTag("tag-row-0").assertTextContains("sewing", substring = true)
        onNodeWithTag("tag-row-0").assertTextContains("1 item · 1 sub-tag", substring = true)
        onNodeWithTag("tag-row-1").assertTextContains("gifts", substring = true)
        onNodeWithTag("kind-0").assertTextContains("Function", substring = true)

        onNodeWithTag("tag-row-0").performClick()
        waitFor("tag-kind")
        onNodeWithTag("tag-kind").assertTextContains("Kind: Function", substring = true)
        onNodeWithTag("tag-kind").performClick()
        waitFor("kind-pick-5")
        onNodeWithTag("kind-pick-5").assertTextEquals("No kind")
        onNodeWithTag("kind-pick-1").performClick()
        waitGone("tags-panel")
        waitText("kind-group-0", "Project")
        onNodeWithTag("tag-kind").assertTextContains("Kind: Project", substring = true)
    }

    /** Every size from the tokens: targets, the pane, the panel and the question. */
    @Test
    fun sizesMatchTheDesign() = withSession(::sewingSet) {
        waitFor("tag-row-0")
        onNodeWithTag("tags-back").isSquareTarget()
        onNodeWithTag("tag-new").isTarget()
        onNodeWithTag("tag-row-0").assertHeightIsAtLeast(target)
        onNodeWithTag("kind-0").isTarget()
        onNodeWithTag("kind-0-edit").isSquareTarget()
        onNodeWithTag("kind-0-delete").isSquareTarget()
        onNodeWithTag("kind-new").isTarget()

        onNodeWithTag("tag-row-0").performClick()
        waitFor("tag-pane")
        onNodeWithTag("tag-pane").assertWidthIsEqualTo(size.getValue("pane"))
        // The open tag's row has a `size-rule-strong` ink edge at its start, the other rows none; Edit kinds sits under
        // a `size-rule-strong` ink rule, `space-l` below the list. The palette is the system's (light or dark).
        fun at(tag: String, xDp: Float, yDp: Float? = null) = onNodeWithTag(tag).captureToImage().toPixelMap()
            .let { it[(xDp * density.density).toInt(), yDp?.let { y -> (y * density.density).toInt() } ?: (it.height / 2)] }
        waitUntil(timeoutMillis = 5_000) { at("tag-row-0", 0.5f) != at("tag-row-1", 0.5f) }
        val p = listOf(Tokens.light, Tokens.dark).single { it.bg == at("tag-row-1", 0.5f) }
        val strong = size.getValue("rule-strong").value
        assertEquals(listOf(p.ink, p.ink, p.bg), listOf(at("tag-row-0", 0.5f), at("tag-row-0", strong - 0.5f), at("tag-row-0", strong + 0.5f)))
        val l = Tokens.space.getValue("l").value
        assertEquals(
            listOf(p.bg, p.ink, p.ink, p.bg),
            listOf(at("kinds-heading", 2f, l - 0.5f), at("kinds-heading", 2f, l + 0.5f), at("kinds-heading", 2f, l + strong - 0.5f),
                at("kinds-heading", 2f, l + strong + 0.5f)),
        )
        onNodeWithTag("tag-close").isSquareTarget()
        onNodeWithTag("tag-rename").isTarget()
        onNodeWithTag("tag-move").isTarget()
        onNodeWithTag("tag-kind").isTarget()
        onNodeWithTag("tag-delete").isTarget()
        onNodeWithTag("tag-items").isTarget()
        onNodeWithTag("subtag-row-0").assertHeightIsAtLeast(target)
        onNodeWithTag("tag-new-sub").isTarget()

        onNodeWithTag("tag-move").performClick()
        waitFor("move-top")
        onNodeWithTag("tags-panel").assertWidthIsEqualTo(size.getValue("panel"))
        onNodeWithTag("pop-close").isSquareTarget()
        onNodeWithTag("move-top").isTarget().assertIsNotEnabled()
        onNodeWithTag("move-field").isTarget()
        keys("move-field") { pressKey(Key.Escape) }
        waitGone("tags-panel")

        onNodeWithTag("tag-delete").performClick()
        waitFor("delete-dialog")
        onNodeWithTag("delete-dialog").assertWidthIsEqualTo(size.getValue("panel-wide"))
        onNodeWithTag("delete-keep").isTarget().assertWidthIsAtLeast(BUTTON_MIN)
        // R152 as changed 2026-12-12: the word is asked for, its field focused; "Delete tag" waits for it.
        onNodeWithTag("delete-type-label").assertTextEquals("Type DELETE to go ahead.")
        onNodeWithTag("delete-type").isTarget().assertIsFocused()
        onNodeWithTag("delete-confirm").isTarget().assertTextEquals("Delete tag").assertIsNotEnabled()
        onNodeWithTag("delete-body").assertTextEquals(
            "Its sub-tag “red skirt” moves up to the top level. 1 item loses this tag; nothing else changes. This can’t be undone.",
        )
    }

    /** W5: Ctrl+N, the arrows, F2, Ctrl+M, Delete asks, Alt+Left, and Esc's order (panel, pane, then Search). */
    @Test
    fun keysWork() = withSession(::sewingSet) { f ->
        waitFor("tag-row-1")
        withKey(Key.CtrlLeft, Key.N)
        waitFor("new-tag-field")
        keys("new-tag-field") { pressKey(Key.Escape) }
        waitGone("tags-panel")

        // The arrows show the list's tags in the pane: sewing (Function), then gifts (No kind).
        keys { pressKey(Key.DirectionDown) }
        waitText("tag-title", "sewing")
        keys { pressKey(Key.DirectionDown) }
        waitText("tag-title", "gifts")
        keys { pressKey(Key.DirectionUp) }
        waitText("tag-title", "sewing")

        keys { pressKey(Key.F2) }
        waitFor("rename-field")
        onNodeWithTag("rename-title").assertTextEquals("Rename “sewing”")
        keys("rename-field") { pressKey(Key.Escape) }
        waitGone("tags-panel")
        assertTrue(exists("tag-pane"))

        withKey(Key.CtrlLeft, Key.M)
        waitFor("move-field")
        keys("move-field") { pressKey(Key.Escape) }
        waitGone("tags-panel")

        keys { pressKey(Key.Delete) }
        waitFor("delete-dialog")
        keys("delete-keep") { pressKey(Key.Escape) }
        waitGone("delete-dialog")
        assertEquals(3, runBlocking { f.app.inventory.tags() }.size)

        // A sub-tag: the back arrow, and Alt+Left to its parent.
        onNodeWithTag("subtag-row-0").performClick()
        waitText("tag-title", "red skirt")
        onNodeWithTag("tag-path").assertTextEquals("Under sewing")
        onNodeWithTag("tag-up").isSquareTarget()
        withKey(Key.AltLeft, Key.DirectionLeft)
        waitText("tag-title", "sewing")
        assertTrue(!exists("tag-up"))

        // Esc: the pane, then back to Search.
        keys { pressKey(Key.Escape) }
        waitGone("tag-pane")
        assertEquals(Route.Tags, f.session.nav.stack.value.last())
        keys { pressKey(Key.Escape) }
        waitFor("search-field")
        assertEquals(listOf<Route>(Route.Search), f.session.nav.stack.value)
    }

    /** Whether [tag] stays away for half a second (a question asked in the background would show by then). */
    private fun ComposeUiTest.staysAway(tag: String) = runCatching { waitUntil(timeoutMillis = 500) { exists(tag) } }.isFailure

    /** W5: Delete asks about the open tag only: with no pane open, or typed in a panel's field (F2's), it does nothing. */
    @Test
    fun deleteIsTheOpenTagsOnly() = withSession(::sewingSet) { f ->
        waitFor("tag-row-0")
        keys { pressKey(Key.Delete) }
        assertTrue(staysAway("delete-dialog"))

        onNodeWithTag("tag-row-0").performClick()
        waitFor("tag-pane")
        keys { pressKey(Key.F2) }
        waitFor("rename-field")
        keys("rename-field") { pressKey(Key.Delete) }
        assertTrue(staysAway("delete-dialog"))
        assertTrue(exists("rename-field"))
        assertEquals(3, runBlocking { f.app.inventory.tags() }.size)
    }

    /** R152, decision 4 on Windows: Delete… asks, says the rename, and the pane closes after the delete. */
    @Test
    fun deleteAsksAndSaysTheRename() = withSession({ app ->
        val inv = app.inventory
        val fabric = inv.addTag("fabric")
        inv.addTag("red", fabric)
        inv.addTag("red")
    }) { f ->
        onNodeWithTag(rowOf("fabric")).performClick()
        waitFor("tag-delete")
        onNodeWithTag("tag-delete").performClick()
        waitFor("delete-body")
        onNodeWithTag("delete-title").assertTextEquals("Delete “fabric”?")
        onNodeWithTag("delete-body").assertTextEquals(
            "Its sub-tag “red” moves up to the top level, renamed “red (fabric)” because a top-level “red” is already " +
                "there. This can’t be undone.",
        )
        onNodeWithTag("delete-confirm").assertIsNotEnabled()
        // Enter before the word is in does nothing; once it is in, Enter deletes.
        keys("delete-type") { pressKey(Key.Enter) }
        onNodeWithTag("delete-dialog").assertExists()
        onNodeWithTag("delete-type").performTextInput("delete")
        onNodeWithTag("delete-confirm").assertIsEnabled()
        keys("delete-type") { pressKey(Key.Enter) }
        waitGone("tag-pane")
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.tags() }.map { it.name }.toSet() == setOf("red", "red (fabric)") }
        assertNull(f.session.tags.state.value.openId)
    }

    /** Decision 5 on Windows: a tag on nothing gets the plain question, Keep it focused; Delete tag deletes it. */
    @Test
    fun aTagOnNothingIsDeletedWithoutTheWord() = withSession(::sewingSet) { f ->
        onNodeWithTag(rowOf("gifts")).performClick()
        waitText("tag-title", "gifts")
        onNodeWithTag("tag-delete").performClick()
        waitFor("delete-dialog")
        onNodeWithTag("delete-body").assertTextEquals("This can’t be undone.")
        assertTrue(!exists("delete-type"))
        onNodeWithTag("delete-keep").assertIsFocused()
        keys("delete-keep") { pressKey(Key.Enter) }
        waitGone("delete-dialog")
        assertEquals(3, runBlocking { f.app.inventory.tags() }.size)

        onNodeWithTag("tag-delete").performClick()
        waitFor("delete-dialog")
        onNodeWithTag("delete-confirm").assertIsEnabled().performClick()
        waitGone("tag-pane")
        assertEquals(setOf("sewing", "red skirt"), runBlocking { f.app.inventory.tags() }.map { it.name }.toSet())
    }

    /** The back arrow closes the open tag as Esc does, so the next visit to Tags shows the list with no pane. */
    @Test
    fun backArrowClosesTheOpenTag() = withSession(::sewingSet) { f ->
        onNodeWithTag(rowOf("sewing")).performClick()
        waitFor("tag-pane")
        // It reads as Settings' does (M9): where it goes, not just "Back".
        onNodeWithTag("tags-back").assert(hasContentDescription("Back to Search"))
        onNodeWithTag("tags-back").performClick()
        waitFor("search-field")
        assertEquals(listOf<Route>(Route.Search), f.session.nav.stack.value)
        assertNull(f.session.tags.state.value.openId)
        onNodeWithTag("nav-tags").performClick()
        waitFor("tag-row-0")
        assertTrue(!exists("tag-pane"))
    }

    /**
     * Decision 6 on Windows: removing a kind that has tags asks, Keep it focused; Remove removes it and its tags go to No
     * kind. Decision 9: Rename refuses a sibling's name in another case, quoting the sibling's stored name.
     */
    @Test
    fun removeAKindWithTagsAndRenameToATakenName() = withSession({ app ->
        val inv = app.inventory
        val season = inv.kinds().single { it.name == "season" }.id
        inv.addTag("fabric", kindId = season)
        inv.addTag("wool", kindId = season)
        inv.addTag("gifts")
    }) { f ->
        waitText("kind-group-0", "Season")
        onNodeWithTag("kind-2").assertTextContains("Season", substring = true)
        onNodeWithTag("kind-2-delete").performClick()
        waitFor("kind-remove-dialog")
        onNodeWithTag("kind-remove-title").assertTextEquals("Remove the kind “Season”?")
        onNodeWithTag("kind-remove-body").assertTextEquals("Its 2 tags move to No kind. The tags and their items stay. This can’t be undone.")
        waitUntil(timeoutMillis = 5_000) { runCatching { onNodeWithTag("kind-remove-keep").assertIsFocused() }.isSuccess }
        assertEquals(5, runBlocking { f.app.inventory.kinds() }.size)
        onNodeWithTag("kind-remove-confirm").performClick()
        waitGone("kind-remove-dialog")
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.kinds() }.size == 4 }
        assertTrue(runBlocking { f.app.inventory.tags() }.all { it.kind == null })
        waitText("kind-group-0", "No kind")
        assertTrue(!exists("kind-group-1"))

        // Rename "fabric" to "WOOL": the message quotes "wool" as stored, and Save stays off.
        onNodeWithTag(rowOf("fabric")).performClick()
        waitFor("tag-rename")
        onNodeWithTag("tag-rename").performClick()
        waitFor("rename-field")
        onNodeWithTag("rename-field").performTextReplacement("WOOL")
        waitFor("rename-error")
        waitText("rename-error-text", "A top-level tag called “wool” exists already.")
        onNodeWithTag("rename-save").assertIsNotEnabled()
    }

    /**
     * Safeguards (owner, 2026-12-06): a rename shows the undo bar, and Ctrl+Z takes it back as the bar's Undo does;
     * removing a kind no tag has still asks.
     */
    @Test
    fun undoARenameAndAskBeforeRemovingAnUnusedKind() = withSession(::sewingSet) { f ->
        onNodeWithTag(rowOf("sewing")).performClick()
        waitFor("tag-rename")
        onNodeWithTag("tag-rename").performClick()
        waitFor("rename-field")
        onNodeWithTag("rename-field").performTextReplacement("stitching")
        onNodeWithTag("rename-save").performClick()
        waitText("undo-text", "Renamed “sewing” to “stitching”")
        waitText("tag-title", "stitching")
        withKey(Key.CtrlLeft, Key.Z)
        waitGone("undo-text")
        waitText("tag-title", "sewing")
        assertTrue(runBlocking { f.app.inventory.tags() }.any { it.name == "sewing" })

        // Again, with the bar's Undo.
        onNodeWithTag("tag-rename").performClick()
        waitFor("rename-field")
        onNodeWithTag("rename-field").performTextReplacement("stitching")
        onNodeWithTag("rename-save").performClick()
        waitFor("undo")
        onNodeWithTag("undo").performClick()
        waitGone("undo-text")
        waitText("tag-title", "sewing")

        // Season: no tag has it, and Remove still asks.
        onNodeWithTag("kind-2").assertTextContains("Season", substring = true)
        onNodeWithTag("kind-2-delete").performClick()
        waitFor("kind-remove-dialog")
        onNodeWithTag("kind-remove-body").assertTextEquals("No tag has it. This can’t be undone.")
        assertEquals(5, runBlocking { f.app.inventory.kinds() }.size)
        onNodeWithTag("kind-remove-confirm").performClick()
        waitGone("kind-remove-dialog")
        waitUntil(timeoutMillis = 5_000) { runBlocking { f.app.inventory.kinds() }.size == 4 }
    }

    /** tags.md A2: each row has its place under "Place", as in Search, and stands under the heads though it has no ›. */
    @Test
    fun pickingShowsEachItemsPlace() = withSession(::sewingSet) { f ->
        runBlocking {
            val inv = f.app.inventory
            inv.addItem("Zip", inv.addPlace("Drawer", inv.addPlace("Chest")))
        }
        onNodeWithTag(rowOf("sewing")).performClick()
        waitText("tag-title", "sewing")
        onNodeWithTag("tag-add-items").performClick()
        waitUntil(timeoutMillis = 5_000) { exists("row-3") }
        onNodeWithTag("result-3-place", useUnmergedTree = true).assertTextEquals("Chest › Drawer")
        onNodeWithTag("result-0-place", useUnmergedTree = true).assertTextEquals("Not placed")
        for ((head, cell) in listOf("Tags" to "sewing", "Place" to "Chest › Drawer")) {
            fun left(text: String) = onAllNodes(hasText(text), useUnmergedTree = true).let { all ->
                all.fetchSemanticsNodes().indices.map { all[it].getUnclippedBoundsInRoot() }.maxBy { it.top }.left
            }
            assertEquals(left(head), left(cell), "$cell stands under $head")
        }
    }

    /** search.md S4: a word found is bold in the tags, not in the note that names the same tag, which is not searched. */
    @Test
    fun theNoteOfARowIsNotBold() = withSession(::sewingSet) {
        onNodeWithTag(rowOf("sewing")).performClick()
        waitText("tag-title", "sewing")
        onNodeWithTag("tag-add-items").performClick()
        waitUntil(timeoutMillis = 5_000) { exists("row-2") }
        onNodeWithTag("search-field").performTextInput("red")
        val line = hasText("through “red skirt”", substring = true)
        // Pins and Hem tape; Thimble, on sewing itself, goes.
        waitUntil(timeoutMillis = 5_000) { onAllNodes(line, useUnmergedTree = true).fetchSemanticsNodes().size == 2 && !exists("row-2") }
        val results = mutableListOf<TextLayoutResult>()
        onAllNodes(line, useUnmergedTree = true)[0].fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(results)
        val text = results.single().layoutInput.text
        assertEquals(listOf("red"), text.spanStyles.map { text.text.substring(it.start, it.end) }, text.text)
    }

    /**
     * "Add items…" on "red skirt" (owner, 2026-12-06): its carriers show ticked; a pick made under a search stays when
     * Esc brings the whole list back; the next Esc asks before leaving (Esc keeps picking); the save tags in one write
     * and goes back to the tag.
     */
    @Test
    fun addItemsFromATag() = withSession(::sewingSet) { f ->
        onNodeWithTag(rowOf("sewing")).performClick()
        waitFor("subtag-row-0")
        onNodeWithTag("subtag-row-0").performClick()
        waitText("tag-title", "red skirt")
        onNodeWithTag("tag-add-items").assertTextEquals("Add items…").isTarget()
        onNodeWithTag("tag-add-items").performClick()

        waitText("tag-items-title", "Add items to “red skirt”")
        onNodeWithTag("picked-count").assertTextEquals("Tick the items to tag")
        onNodeWithTag("tag-items-save").assertIsNotEnabled()
        waitUntil(timeoutMillis = 5_000) { exists("row-2") }
        onNodeWithTag("row-0-select").assert(androidx.compose.ui.test.isOn()) // Hem tape carries it

        onNodeWithTag("search-field").performTextInput("thim")
        waitUntil(timeoutMillis = 5_000) { exists("row-0") && !exists("row-1") }
        onNodeWithTag("row-0").performClick()
        waitText("picked-count", "1 picked")

        keys("search-field") { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = 5_000) { exists("row-2") }
        assertEquals("", f.session.nav.stack.value.last().let { f.session.tagItems((it as Route.TagItems).tagId).search.state.value.text })
        onNodeWithTag("picked-count").assertTextEquals("1 picked")

        keys("search-field") { pressKey(Key.Escape) }
        waitFor("leave-dialog")
        onNodeWithTag("leave-body").assertTextEquals("The item you picked won’t be tagged “red skirt”.")
        waitUntil(timeoutMillis = 5_000) { runCatching { onNodeWithTag("leave-keep").assertIsFocused() }.isSuccess }
        keys("leave-keep") { pressKey(Key.Escape) }
        waitGone("leave-dialog")

        // The keys work again after the question: the field has the focus back, and Ctrl+S saves.
        waitUntil(timeoutMillis = 5_000) { runCatching { onNodeWithTag("search-field").assertIsFocused() }.isSuccess }
        onNodeWithTag("tag-items-save").assertTextEquals("Add to 1 item")
        keys("search-field") { keyDown(Key.CtrlLeft); pressKey(Key.S); keyUp(Key.CtrlLeft) }
        waitText("tag-title", "red skirt")
        val skirt = runBlocking { f.app.inventory.tags() }.single { it.name == "red skirt" }.id
        assertEquals(setOf("Pins", "Hem tape", "Thimble"), runBlocking { f.app.inventory.itemsWith(skirt) }.map { it.name }.toSet())
        waitText("tag-items", "Show its 3 items")
    }
}
