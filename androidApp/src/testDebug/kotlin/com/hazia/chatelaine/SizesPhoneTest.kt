package com.hazia.chatelaine

import android.view.View
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.io.bytesSource
import com.hazia.chatelaine.ui.AppSession
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.theme.Tokens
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
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The sizes of the screens of places, fields, photos and the trash on a narrow phone (R96, docs/design/look.md):
 * everything that can be tapped is `size-target-min` at least both ways, and what the design records draw at
 * `size-target` has that height. A mark on a photo is as large as the thing it frames, so it is left out.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SizesPhoneTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val target = Tokens.size.getValue("target")

    private val session: AppSession by lazy {
        val app = ApplicationProvider.getApplicationContext<ChatelaineApplication>()
        runBlocking { withTimeout(10_000) { app.session.filterNotNull().first() } }
    }

    private class Seed(val cabinet: String, val bleach: String, val choice: String)

    /** A cabinet in a house, its photo marked and outdated, with an item, an inner place, a tag and fields; one trashed item. */
    private fun seed(): Seed = runBlocking {
        val app = session.app
        val inv = app.inventory
        val home = inv.addPlace("Home", isSite = true)
        val cabinet = inv.addPlace("Cabinet", home)
        inv.addPlace("Top shelf", cabinet)
        val bleach = inv.addItem("Bleach", cabinet)
        val photo = app.photos.add(null, cabinet, picture(3))
        inv.addRegion(photo, 0.3, 0.3, 0.4, 0.4, bleach)
        inv.setPhotoOutdated(cabinet, true)
        app.photos.add(bleach, null, picture(5))
        inv.setPhotoOutdated(bleach, true)
        val damp = inv.addTag("damp")
        inv.tagPlace(cabinet, damp)
        val finish = app.fields.define("Finish", FieldType.CHOICE, options = listOf("Oak", "White"))
        val width = app.fields.define("Width", FieldType.NUMBER, unit = "cm")
        val manual = app.fields.define("Manual", FieldType.WEB_LINK)
        val locked = app.fields.define("Locked", FieldType.CHECKBOX)
        val link = app.fields.define("Goes with", FieldType.LINK)
        for (field in listOf(finish, width, manual, locked, link)) app.fields.attachToPlace(field, cabinet)
        app.fields.set(cabinet, manual, FieldInput.Web("https://example.org"))
        app.fields.addLink(cabinet, link, bleach)
        app.fields.attachToTag(finish, damp)
        inv.trashItem(inv.addItem("Pins"))
        Seed(cabinet, bleach, finish)
    }

    private fun picture(seed: Int) = bytesSource(ByteArray(3000) { (it * seed).toByte() })

    private fun exists(tag: String) = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun waitGone(tag: String) = compose.waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun node(tag: String) = compose.onNodeWithTag(tag)
    private fun open(route: Route) = compose.runOnUiThread { session.nav.open(route) }
    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    /** Opens what [tag]'s button opens, and waits for [shows]. */
    private fun press(tag: String, shows: String) {
        waitFor(tag)
        val scrolls = compose.onAllNodes(hasTestTag(tag) and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()
        if (scrolls) node(tag).performScrollTo()
        node(tag).performClick()
        waitFor(shows)
    }

    private fun SemanticsNodeInteraction.isSquare() = assertHeightIsEqualTo(target).assertWidthIsEqualTo(target)

    /** Everything on [screen] that can be tapped is large enough; the [targets] are `size-target` high. */
    private fun assertSizes(screen: String, vararg targets: String) {
        compose.waitForIdle()
        val least = with(compose.density) { Tokens.size.getValue("target-min").toPx() } - 0.5f
        val tapped = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().filterNot { MARK.containsMatchIn(it.name()) }
        assertTrue("nothing to tap on $screen", tapped.isNotEmpty())
        val small = tapped.filter { it.size.width < least || it.size.height < least }
        assertEquals("too small on $screen", emptyList<String>(), small.map { "${it.name()} ${it.size.width}x${it.size.height}" })
        val high = with(compose.density) { target.roundToPx() }
        val others = targets.associateWith { node(it).fetchSemanticsNode().size.height }.filterValues { it != high }
        assertEquals("not size-target high on $screen", emptyMap<String, Int>(), others)
    }

    private fun SemanticsNode.name(): String = config.getOrNull(SemanticsProperties.TestTag)
        ?: config.getOrNull(SemanticsProperties.Text)?.joinToString()
        ?: config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() ?: "a node without a name"

    @Test
    fun places() {
        seed()
        open(Route.Places)
        waitFor("place-row-home")
        node("places-back").isSquare()
        assertSizes("Places", "place-new", "places-find")
        press("place-new", shows = "new-place-add")
        node("sheet-close").isSquare()
        assertSizes("New place", "new-place-add", "new-place-field")
    }

    @Test
    fun aPlaceAndItsQuestions() {
        val it = seed()
        open(Route.Place(it.cabinet))
        waitFor("place-photo-mark")
        waitFor("field-3")
        node("place-back").isSquare()
        assertSizes(
            "a place", "place-move", "place-photo-mark", "place-child-add", "place-item-add", "tag-add", "field-add", "place-delete",
            "place-flag-new", "place-flag-clear",
        )
        press("place-move", shows = "move-confirm")
        assertSizes("Move place", "move-confirm", "move-field")
        node("sheet-close").isSquare().performClick()
        waitGone("move-confirm")
        node("link-1-0-remove").performScrollTo().isSquare()
        press("link-change-1", shows = "link-pick-0")
        assertSizes("Link to", "link-confirm", "link-find")
        node("sheet-close").performClick()
        waitGone("link-confirm")
        press("place-delete", shows = "delete-confirm")
        assertSizes("Delete place", "delete-keep", "delete-confirm")
    }

    @Test
    fun markingAPhoto() {
        val it = seed()
        open(Route.Regions(it.cabinet))
        waitFor("marked-0")
        node("regions-back").isSquare()
        node("marked-0-remove").isSquare()
        // space-s above and below the ✕; the rule is drawn inside.
        node("marked-0").assertHeightIsEqualTo(64.dp)
        assertSizes("Mark items")
    }

    /** The words of [tag] are all drawn, on one line or two. */
    private fun assertWhole(tag: String, at: String) {
        val results = mutableListOf<TextLayoutResult>()
        compose.runOnUiThread { node(tag).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(results) }
        val text = results.single()
        // Not hasVisualOverflow: true for any centred label narrower than the room it was given.
        val cut = text.didOverflowHeight || (0 until text.lineCount).any { line ->
            text.isLineEllipsized(line) || text.getLineRight(line) > text.layoutInput.constraints.maxWidth
        }
        assertFalse("“${text.layoutInput.text}” is cut $at", cut)
    }

    /** The Italian labels, longer than the English, are whole on a narrow phone, at twice the text size too (R154). */
    @Test
    fun italianLabelsAreWhole() {
        val cabinet = runBlocking {
            val inv = session.app.inventory
            val cabinet = inv.addPlace("Mobiletto")
            val bleach = inv.addItem("Candeggina", cabinet)
            inv.addRegion(session.app.photos.add(null, cabinet, picture(3)), 0.3, 0.3, 0.4, 0.4, bleach)
            val link = session.app.fields.define("Collegati", FieldType.LINK, multi = true)
            session.app.fields.attachToPlace(link, cabinet)
            session.app.fields.addLink(cabinet, link, bleach)
            session.settings.update { it.copy(language = "it") }
            cabinet
        }
        for (width in listOf(320, 360)) for (scale in listOf(1f, 1.3f, 2f)) {
            val at = "at $width dp, ×$scale"
            RuntimeEnvironment.setQualifiers("w${width}dp-h800dp")
            RuntimeEnvironment.setFontScale(scale)
            compose.activityRule.scenario.recreate()
            open(Route.Place(cabinet))
            waitFor("place-photo-mark")
            for (tag in listOf("place-photo-mark", "place-child-add", "place-item-add", "tag-add", "link-add-0")) assertWhole(tag, at)
            open(Route.Regions(cabinet))
            waitFor("region-0")
            node("region-0").performClick()
            waitFor("region-selected")
            for (tag in listOf("region-selected-name", "region-open", "region-remove")) assertWhole(tag, at)
            // The first Back drops the selection, the second leaves.
            back()
            waitGone("region-selected")
            back()
            waitGone("regions-screen")
        }
    }

    /** S3 at twice the text size, long names, a small phone: the question scrolls, and Search keeps its field and New item (R154). */
    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h640dp")
    fun aLongPhotoQuestionLeavesSearchItsField() {
        val (sink, scarf, hat) = runBlocking {
            val inv = session.app.inventory
            val (camera, drawers, sink) = listOf("Armadio della camera", "Cassettiera", "Mobile sotto il lavello").mapIndexed { i, name ->
                inv.addPlace(name).also { session.app.photos.add(null, it, picture(3 + i)) }
            }
            session.settings.update { it.copy(language = "it") }
            listOf(sink, inv.addItem("Sciarpa", camera), inv.addItem("Cappello", drawers))
        }
        RuntimeEnvironment.setFontScale(2f)
        compose.activityRule.scenario.recreate()
        // A new visit to Search, in which those photos are not new.
        open(Route.Places)
        waitFor("place-new")
        back()
        waitFor("quick-add")
        val selection = session.search.selection
        runBlocking {
            selection.toggle(scarf)
            selection.toggle(hat)
            selection.moveTo(sink)
        }
        selection.toggle(scarf) // ends Undo
        selection.toggle(scarf)
        waitFor("outdated")
        for (tag in listOf("search-field", "quick-add")) node(tag).assertIsDisplayed().assertHeightIsAtLeast(target)
        for (tag in listOf("outdated-close", "outdated-keep", "outdated-raise")) {
            node(tag).performScrollTo().assertIsDisplayed()
            assertWhole(if (tag == "outdated-close") "outdated-text" else tag, "at 320 dp, ×2")
        }
    }

    /** A phone held sideways: a tag taken off or put on keeps the selection, and its Undo shows whole beside the toolbar. */
    @Test
    @Config(sdk = [36], qualifiers = "w800dp-h360dp-land")
    fun undoShowsBesideTheToolbar() {
        val seeded = seed()
        waitFor("row-0")
        val selection = session.search.selection
        val tag = runBlocking { session.app.inventory.tags().first().id.also { session.app.inventory.tag(listOf(seeded.bleach), it) } }
        compose.runOnIdle { selection.toggle(seeded.bleach) }
        waitFor("search-move")
        fun undoIsWhole() {
            waitFor("undo")
            compose.wholeInView("undo-text")
            compose.wholeInView("undo")
            for (name in listOf("search-field", "tag-remove")) node(name).assertIsDisplayed()
        }
        runBlocking { selection.removeTag(tag) }
        undoIsWhole()
        compose.runOnIdle { selection.undoShown() }
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodes(hasTestTag("undo")).fetchSemanticsNodes().isEmpty() }
        runBlocking { selection.addNewTag("for the winter") }
        undoIsWhole()
    }

    /** A phone held sideways, the keyboard up: what Item here just added leaves the field for the next name in view. */
    @Test
    @Config(sdk = [36], qualifiers = "w900dp-h411dp-land")
    fun theNextNameShowsBesideWhatWasAdded() {
        val seeded = seed()
        open(Route.Place(seeded.cabinet))
        press("place-item-add", shows = "new-here-field")
        compose.runOnUiThread {
            val high = with(compose.density) { 200.dp.roundToPx() }
            val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, high))
                .setVisible(WindowInsetsCompat.Type.ime(), true).build()
            ViewCompat.dispatchApplyWindowInsets(compose.activity.findViewById<View>(android.R.id.content), insets)
        }
        compose.waitForIdle()
        node("new-here-field").performTextInput("Soap")
        node("new-here-field").performImeAction()
        waitFor("added-undo")
        compose.waitForIdle()
        for (name in listOf("new-here-field", "added-text", "added-undo", "sheet-close")) compose.wholeInView(name)
        val field = node("new-here-field").getUnclippedBoundsInRoot()
        assertTrue("the field is at $field, the keyboard from 211 dp", field.bottom <= 211.dp)
    }

    @Test
    fun aPhotoInFull() {
        val it = seed()
        open(Route.Item(it.bleach))
        press("item-photo-0", shows = "photo-view")
        node("photo-back").isSquare()
        assertSizes("the photo", "photo-delete", "photo-flag-new", "photo-flag-clear")
        press("photo-delete", shows = "photo-delete-confirm")
        assertSizes("Delete photo", "photo-delete-keep", "photo-delete-confirm")
    }

    @Test
    fun fields() {
        val it = seed()
        open(Route.Fields)
        waitFor("field-row-0")
        node("fields-back").isSquare()
        assertSizes("Fields", "field-new")
        press("field-new", shows = "field-new-title")
        node("sheet-close").isSquare()
        assertSizes("New field", "field-add-confirm", "field-name")
        back()
        waitGone("field-new-title")
        compose.runOnUiThread { session.fields.open(it.choice) }
        waitFor("field-choice-1")
        node("field-choice-0-remove").isSquare()
        assertSizes("a field", "field-name", "field-choice-add", "field-tag-add", "field-delete")
    }

    @Test
    fun trash() {
        seed()
        open(Route.Trash)
        waitFor("trash-row-0")
        node("trash-back").isSquare()
        assertSizes("Trash", "trash-restore-0", "trash-empty")
        press("trash-empty", shows = "empty-trash-confirm")
        assertSizes("Empty trash", "empty-trash-keep", "empty-trash-confirm")
        node("empty-trash-keep").performClick()
        waitGone("empty-trash-confirm")
        press("trash-restore-0", shows = "restored-open")
        assertSizes("Trash, after a restore", "restored-open")
    }

    private companion object {
        /** A mark's frame on a photo: on the full photo, on a place's page and on the marking screen. */
        val MARK = Regex("^(photo-region|place-region|region)-\\d+$")
    }
}
