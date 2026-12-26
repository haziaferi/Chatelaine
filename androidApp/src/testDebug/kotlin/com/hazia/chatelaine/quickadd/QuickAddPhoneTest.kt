package com.hazia.chatelaine.quickadd

import com.hazia.chatelaine.FailingAppData
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.hazia.chatelaine.ChatelaineApplication
import com.hazia.chatelaine.MainActivity
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.quickadd.QUICK_ADD_MIN_WIDTH_PHONE
import com.hazia.chatelaine.ui.quickadd.QuickAddModel
import com.hazia.chatelaine.ui.theme.Tokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Quick add, the phone layout (docs/design/quick-add.md), in the app as it starts: the application's session and MainActivity. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
// Real text measuring: the legacy mode's made-up font metrics would give text another height than the phone's.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QuickAddPhoneTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val target = Tokens.size.getValue("target")

    private val session: AppSession by lazy {
        val app = ApplicationProvider.getApplicationContext<ChatelaineApplication>()
        runBlocking { withTimeout(10_000) { app.session.filterNotNull().first() } }
    }

    private fun exists(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { exists(tag) }

    private fun waitGone(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { !exists(tag) }

    private fun node(tag: String) = compose.onNodeWithTag(tag)

    private fun focused(tag: String) =
        node(tag).fetchSemanticsNode().config.getOrElse(SemanticsProperties.Focused) { false }

    private fun SemanticsNodeInteraction.isTarget() = assertHeightIsEqualTo(target)

    /** From Search's "New item" to Quick add, its field focused. */
    private fun openQuickAdd() {
        session
        waitFor("quick-add")
        node("quick-add").performClick()
        waitFor("quick-field")
        compose.waitUntil(timeoutMillis = 5_000) { focused("quick-field") }
    }

    /** Types [name] and presses the keyboard's action key; waits for its row. */
    private fun addByKeyboard(name: String) {
        node("quick-field").performTextInput(name)
        node("quick-field").performImeAction()
        compose.waitUntil(timeoutMillis = 5_000) {
            exists("added-0") && runCatching { node("added-0").assertTextContains(name, substring = true) }.isSuccess
        }
    }

    @Test
    fun threeNamesInARow() {
        openQuickAdd()
        node("quick-empty-title").assertTextEquals("Add items by name")
        node("quick-empty-body").assertTextEquals("Tap Add after each name. New items go to Not placed until they have a place.")
        listOf("Seam ripper", "Pins", "Chalk pencil").forEach(::addByKeyboard)
        waitFor("added-2")
        node("added-count").assertTextEquals("Added just now · 3")
        node("added-0").assertTextContains("Chalk pencil", substring = true)
        node("added-2").assertTextContains("Seam ripper", substring = true)
        (0..2).forEach { node("added-$it").assertTextContains("not placed", substring = true) }

        // Decision 7: back on Search as it was left, the new items in "Not placed".
        node("quick-close").performClick()
        waitFor("filter-not-placed")
        compose.waitUntil(timeoutMillis = 5_000) {
            runCatching { node("filter-not-placed").assertTextEquals("Not placed · 3") }.isSuccess
        }
        assertEquals(listOf<Route>(Route.Search), session.nav.stack.value)
        // The visit has ended: the next one starts empty.
        assertNull(session.quickAddOpen.value)
        node("quick-add").performClick()
        waitFor("quick-empty-title")
    }

    @Test
    fun sizesMatchTheDesign() {
        openQuickAdd()
        node("quick-close").isTarget().assertWidthIsEqualTo(target)
        node("quick-field").isTarget()
        node("quick-add-item").isTarget().assertWidthIsAtLeast(QUICK_ADD_MIN_WIDTH_PHONE).assertIsNotEnabled()
        node("quick-field").performTextInput("Thimble")
        node("quick-add-item").assertIsEnabled()
        node("quick-add-item").performClick()
        waitFor("added-0")
        node("undo").isTarget()
        node("undo-text").assertTextEquals("Added “Thimble”")
    }

    @Test
    fun focusStaysInTheFieldAfterAnAdd() {
        openQuickAdd()
        // Decision 11: the title names the field.
        node("quick-field").assert(hasContentDescription("New item"))
        addByKeyboard("Pins")
        assertTrue(focused("quick-field"))
        node("quick-field").performTextInput("Thimble")
        node("quick-add-item").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            runCatching { node("added-0").assertTextContains("Thimble", substring = true) }.isSuccess
        }
        assertTrue(focused("quick-field"))
    }

    @Test
    fun undoDeletesTheItemAndItsRow() {
        openQuickAdd()
        addByKeyboard("Pins")
        addByKeyboard("Thimble")
        node("undo").performClick()
        waitGone("undo-text")
        compose.waitUntil(timeoutMillis = 5_000) { !exists("added-1") }
        node("added-0").assertTextContains("Pins", substring = true)
        compose.waitUntil(timeoutMillis = 5_000) {
            runBlocking { session.app.inventory.items() }.map { it.name } == listOf("Pins")
        }
    }

    // ---- Device walk ----

    /** Decision 1: after each add the newest row is fully in view under the heading, past a screenful; Undo too. */
    @Test
    fun theNewestRowStaysInViewUnderTheHeading() {
        openQuickAdd()
        val model = session.quickAddOpen.value!!
        fun newestInView(name: String) {
            compose.waitUntil(timeoutMillis = 5_000) { model.state.value.added.firstOrNull()?.name == name }
            compose.waitForIdle()
            assertTrue("$name: the newest row is composed", exists("added-0"))
            node("added-0").assertIsDisplayed().assertTextContains(name, substring = true)
            val heading = node("added-count").getUnclippedBoundsInRoot()
            val row = node("added-0").getUnclippedBoundsInRoot()
            assertTrue("$name: the row starts under the heading ($row, $heading)", row.top >= heading.bottom)
            assertTrue("$name: the whole row shows", row.bottom - row.top >= target)
        }
        (1..14).forEach { i ->
            node("quick-field").performTextInput("A$i")
            node("quick-field").performImeAction()
            newestInView("A$i")
        }
        node("undo").performClick()
        newestInView("A13")
    }

    // ---- Fix round 1 ----

    @Test
    fun rotationKeepsTheFieldTextAndTheList() {
        openQuickAdd()
        addByKeyboard("Pins")
        node("quick-field").performTextInput("Thimb")

        RuntimeEnvironment.setQualifiers("+land")
        compose.activityRule.scenario.recreate()

        waitFor("added-0")
        node("added-0").assertTextContains("Pins", substring = true)
        node("quick-field").assertTextContains("Thimb")
        node("added-count").assertTextEquals("Added just now · 1")
    }

    /** A failure whose bar was seen is no reason for Quick add to come back once it is left. */
    @Test
    fun aFailureSeenDoesNotBringQuickAddBack() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val app = FailingAppData(session.app)
            waitFor("quick-add")
            session.startQuickAdd(QuickAddModel(app, scope))
            compose.runOnUiThread { session.nav.open(Route.QuickAdd) }
            waitFor("quick-field")
            node("quick-field").performTextInput("Thimble")
            app.failing = true
            node("quick-add-item").performClick()
            waitFor("save-failed-text")
            compose.runOnUiThread { session.nav.back() }
            waitGone("quick-field")
            compose.waitForIdle()
            assertNull(session.quickAddOpen.value)
            assertEquals(listOf<Route>(Route.Search), session.nav.stack.value)
        } finally {
            scope.cancel()
        }
    }

    /** Decision 12 on the phone: the name stays, the bar says "Tap Add", and Add tries again. */
    @Test
    fun aFailedSaveKeepsTheTextAndShowsTheBar() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val app = FailingAppData(session.app)
            waitFor("quick-add")
            // The visit the phone screen uses, over a write that fails on demand.
            session.startQuickAdd(QuickAddModel(app, scope))
            compose.runOnUiThread { session.nav.open(Route.QuickAdd) }
            waitFor("quick-field")
            node("quick-field").performTextInput("Thimble")
            app.failing = true
            node("quick-add-item").performClick()
            waitFor("save-failed-text")
            node("save-failed-text").assertTextEquals("Couldn’t save “Thimble”. Tap Add to try again.")
            node("quick-field").assertTextContains("Thimble")
            assertTrue(!exists("undo"))

            app.failing = false
            node("quick-add-item").performClick()
            waitFor("added-0")
            waitGone("save-failed-text")
            waitFor("undo-text")
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun aRowOpensItsItemPageAndBackKeepsTheVisit() {
        openQuickAdd()
        addByKeyboard("Thimble")
        node("added-0").performClick()
        waitFor("item-screen")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor("added-0")
        node("added-0").assertTextContains("Thimble", substring = true)
    }

    /** Decision 5: opening the last add's item from the list ends its undo bar; back on Quick add, no Undo for it. */
    @Test
    fun openingTheAddedItemEndsItsUndo() {
        openQuickAdd()
        addByKeyboard("Thimble")
        waitFor("undo")
        node("added-0").performClick()
        waitFor("item-screen")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor("added-0")
        assertTrue(!exists("undo") && !exists("undo-text"))
    }

    /** The language changes at once, without a restart, while Quick add is open; an item's name is not translated. */
    @Test
    fun languageSwitchesQuickAddAtOnce() {
        openQuickAdd()
        addByKeyboard("Thimble")
        node("quick-title").assertTextEquals("New item")
        runBlocking { session.settings.update { it.copy(language = "it") } }
        compose.waitUntil(timeoutMillis = 5_000) { runCatching { node("quick-title").assertTextEquals("Nuovo oggetto") }.isSuccess }
        node("undo-text").assertTextEquals("Aggiunto «Thimble»")
        node("added-count").assertTextEquals("Aggiunti ora · 1")
        node("added-0").assertTextContains("Thimble", substring = true)
        node("added-0").assertTextContains("senza posto", substring = true)
    }

    /** Item decision 7: an item opened from the list and deleted there: back on Quick add, which says so. */
    @Test
    fun deletingAnAddedItemSaysSoOnQuickAdd() {
        openQuickAdd()
        addByKeyboard("Thimble")
        node("added-0").performClick()
        waitFor("item-delete")
        node("item-delete").performScrollTo()
        node("item-delete").performClick()
        waitFor("delete-confirm")
        node("delete-confirm").performClick()
        waitFor("quick-field")
        waitFor("undo-text")
        node("undo-text").assertTextEquals("Deleted “Thimble”")
        assertTrue(!exists("undo"))
        assertTrue(!exists("added-0"))
        assertEquals(Route.QuickAdd, session.nav.stack.value.last())
    }

    /**
     * Decision 5: the most recent event wins the foot bar. Add Pins, add Thimble, open Pins from the list and delete
     * it: back on Quick add, "Deleted “Pins”" shows, not Thimble's older undo bar; the next add shows its own.
     */
    @Test
    fun aDeleteAfterAnAddShowsItsLineNotTheOlderUndo() {
        openQuickAdd()
        addByKeyboard("Pins")
        addByKeyboard("Thimble")
        waitFor("undo")
        node("added-1").assertTextContains("Pins", substring = true)
        node("added-1").performClick()
        waitFor("item-delete")
        node("item-delete").performScrollTo()
        node("item-delete").performClick()
        waitFor("delete-confirm")
        node("delete-confirm").performClick()
        waitFor("quick-field")
        compose.waitUntil(timeoutMillis = 5_000) {
            exists("undo-text") && runCatching { node("undo-text").assertTextEquals("Deleted “Pins”") }.isSuccess
        }
        assertTrue(!exists("undo"))
        assertNull(session.quickAddOpen.value?.state?.value?.lastAdd)

        addByKeyboard("Chalk pencil")
        compose.waitUntil(timeoutMillis = 5_000) {
            runCatching { node("undo-text").assertTextEquals("Added “Chalk pencil”") }.isSuccess
        }
        assertTrue(exists("undo"))
    }

    /** Decision 3: a typed name is not lost by one press of ✕: it is added, with its Undo; the next ✕ leaves. */
    @Test
    fun closeKeepsATypedName() {
        openQuickAdd()
        node("quick-field").performTextInput("Thimble")
        node("quick-close").performClick()
        waitFor("added-0")
        node("undo-text").assertTextEquals("Added “Thimble”")
        node("quick-close").performClick()
        waitFor("search-field")
        assertEquals(listOf("Thimble"), runBlocking { session.app.inventory.items() }.map { it.name })
    }
}
