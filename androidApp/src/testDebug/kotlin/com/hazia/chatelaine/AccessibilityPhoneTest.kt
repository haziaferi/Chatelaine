package com.hazia.chatelaine

import android.view.View
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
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
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * What R154 asks of the phone's screens, in Italian at twice the text size on a small phone ([AccessibilityWidePhoneTest]:
 * on a usual one), with the keyboard up where
 * one types: every text whole, every control named and as large as it should be, and what does not scroll in view. And
 * what a screen reader reaches.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w320dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
open class AccessibilityPhoneTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val session: AppSession by lazy {
        val app = ApplicationProvider.getApplicationContext<ChatelaineApplication>()
        runBlocking { withTimeout(10_000) { app.session.filterNotNull().first() } }
    }

    private val faults = linkedSetOf<String>()
    private lateinit var wardrobe: String
    private lateinit var scarf: String
    private lateinit var sewing: String

    @Before
    fun seed() {
        runBlocking {
            val app = session.app
            val inv = app.inventory
            val home = inv.addPlace("Casa di Bologna", isSite = true)
            val room = inv.addPlace("Camera da letto", home)
            wardrobe = inv.addPlace("Armadio della camera", room)
            val sink = inv.addPlace("Mobile sotto il lavello", home)
            inv.addPlace("Ripiano in alto", wardrobe)
            scarf = inv.addItem("Asciugacapelli", wardrobe)
            inv.rename(scarf, "Sciarpa di lana")
            inv.setNotes(scarf, "Lavare")
            inv.setNotes(scarf, "Lavare a mano")
            inv.setQuantity(scarf, 1, approx = false)
            inv.setQuantity(scarf, 2, approx = true)
            val buttons = inv.addItem("Bottoni di madreperla", wardrobe)
            inv.addItem("Candeggina delicata", sink)
            inv.addItem("Spille")
            sewing = inv.addTag("cucito")
            val bits = inv.addTag("bottoni di madreperla", sewing)
            inv.addTag("cucina")
            val winter = inv.addTag("inverno", inv.addTag("abbigliamento"))
            inv.tag(listOf(scarf, buttons), bits)
            inv.tag(listOf(scarf), winter)
            inv.tagPlace(wardrobe, winter)
            inv.addRegion(app.photos.add(null, wardrobe, picture(3)), 0.3, 0.3, 0.4, 0.4, buttons)
            inv.setPhotoOutdated(wardrobe, true)
            app.photos.add(scarf, null, picture(5))
            val care = app.fields.define("Lavaggio", FieldType.CHOICE, options = listOf("Da portare in lavanderia", "A mano"))
            // A straight apostrophe: at a curly one Java, which measures words here, splits a word that Android keeps whole.
            val width = app.fields.define("Larghezza dell'apertura", FieldType.NUMBER, unit = "cm")
            val manual = app.fields.define("Istruzioni", FieldType.WEB_LINK)
            val link = app.fields.define("Collegati", FieldType.LINK, multi = true)
            for (field in listOf(care, width, manual, link)) {
                app.fields.attachToPlace(field, wardrobe)
                app.fields.attachToItem(field, scarf)
            }
            app.fields.set(scarf, width, FieldInput.Number(10.0, "cm"))
            app.fields.set(scarf, width, FieldInput.Number(12.0, "cm"))
            for (owner in listOf(wardrobe, scarf)) {
                app.fields.set(owner, manual, FieldInput.Web("https://example.org"))
                app.fields.addLink(owner, link, buttons)
                app.fields.addLink(owner, link, sink)
            }
            app.fields.attachToTag(care, winter)
            val lost = inv.addPlace("Scatola rossa", home)
            inv.trashItem(inv.addItem("Asciugabiancheria pieghevole"))
            val needles = inv.addItem("Aghi da cucito", lost)
            inv.trashItem(needles)
            inv.deletePlace(lost)
            session.settings.update { it.copy(language = "it") }
        }
        RuntimeEnvironment.setFontScale(2f)
        compose.activityRule.scenario.recreate()
        waitFor("row-0")
    }

    @After
    fun nothingWrong() = assertEquals(emptyList<String>(), faults.toList())

    private fun picture(seed: Int) = bytesSource(
        ByteArrayOutputStream().also { out ->
            val image = android.graphics.Bitmap.createBitmap(400, 300, android.graphics.Bitmap.Config.ARGB_8888)
            image.eraseColor(0xFF000000.toInt() or seed * 0x222222)
            image.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
        }.toByteArray(),
    )

    private fun exists(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(tag: String, there: Boolean = true) = try {
        compose.waitUntil(timeoutMillis = 5_000) { exists(tag) == there }
    } catch (e: Throwable) {
        throw AssertionError("waited for $tag (there: $there); so far $faults", e)
    }

    private fun open(route: Route) = compose.runOnUiThread { session.nav.open(route) }
    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun tap(tag: String) {
        waitFor(tag)
        val node = compose.onNodeWithTag(tag)
        if (compose.onAllNodes(hasTestTag(tag) and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()) node.performScrollTo()
        node.performClick()
    }

    /** Opens what [tag]'s button opens, looks at it, and closes it again with Back. */
    private fun sheet(name: String, tag: String, shows: String = "sheet-title", keyboard: Boolean = false) {
        tap(tag)
        waitFor(shows)
        look(name, keyboard)
        back()
        waitFor(shows, there = false)
    }

    /** The keyboard, as the system tells the app of it: 280 dp from the foot of the screen, or gone. */
    private fun keyboard(up: Boolean) {
        val high = if (up) with(compose.density) { 280.dp.roundToPx() } else 0
        compose.runOnUiThread {
            val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, high))
                .setVisible(WindowInsetsCompat.Type.ime(), up).build()
            ViewCompat.dispatchApplyWindowInsets(compose.activity.findViewById<View>(android.R.id.content), insets)
        }
        compose.waitForIdle()
    }

    private fun SemanticsNode.name(): String = config.getOrNull(SemanticsProperties.TestTag)
        ?: config.getOrNull(SemanticsProperties.Text)?.joinToString() ?: "a node without a name"

    private fun SemanticsNode.scrolls() = generateSequence(this) { it.parent }.any { it.config.contains(SemanticsActions.ScrollBy) }

    /** Looks at what shows now, with the keyboard up too when one types there. */
    private fun look(stop: String, keyboard: Boolean = false) {
        compose.waitForIdle()
        val height = compose.activity.resources.configuration.screenHeightDp.toFloat()
        check(stop, height)
        if (!keyboard) return
        keyboard(up = true)
        check("$stop, typing", height - 280f)
        keyboard(up = false)
    }

    private fun check(stop: String, height: Float) = with(compose.density) {
        val screen = Rect(0f, 0f, compose.activity.resources.configuration.screenWidthDp.dp.toPx(), height.dp.toPx())
        val every = SemanticsMatcher("every node") { true }
        for (node in compose.onAllNodes(every, useUnmergedTree = true).fetchSemanticsNodes()) {
            // A mark's name keeps its size on the photo (camera.md), and may be shortened.
            if (MARK.containsMatchIn(node.name())) continue
            val results = mutableListOf<TextLayoutResult>()
            compose.runOnUiThread { node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results) }
            val text = results.firstOrNull()?.takeIf { it.layoutInput.text.isNotBlank() } ?: continue
            text.fault()?.let { faults += "$stop: “${text.layoutInput.text}” $it" }
            // A text laid out whole but given less room than it needs by what holds it.
            if (!node.scrolls() && node.size.height > 0) {
                val seen = node.boundsInRoot
                if (seen.height < node.size.height - 1 || seen.bottom > screen.bottom + 1) faults += "$stop: “${text.layoutInput.text}” is out of view"
            }
        }
        for (node in compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()) {
            if (MARK.containsMatchIn(node.name())) continue
            val said = node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            if (said.all(String::isBlank)) faults += "$stop: ${node.name()} says nothing"
            val least = Tokens.size.getValue("target-min").toPx() - 0.5f
            if (node.size.width < least || node.size.height < least) {
                faults += "$stop: ${node.name()} is ${node.size.width.toDp()} × ${node.size.height.toDp()}"
            } else if (!node.scrolls()) {
                val seen = node.boundsInRoot
                if (seen.height < least || seen.width < least || seen.bottom > screen.bottom + 1) faults += "$stop: ${node.name()} is out of view"
            }
        }
    }

    @Test
    fun searchAndItsSheets() {
        val search = session.search
        look("Search", keyboard = true)
        compose.onNodeWithTag("search-field").performTextInput("cuci")
        waitFor("suggest-tag-1")
        look("Search, tags suggested", keyboard = true)
        resultShowsWhileTyping()
        compose.runOnIdle { search.setText("zzz") }
        waitFor("empty-title")
        look("Search, nothing found", keyboard = true)
        compose.runOnIdle { search.setText("") }
        waitFor("row-0")
        val winter = runBlocking { session.app.inventory.tags().first { it.name == "inverno" } }
        compose.runOnIdle { search.addTagFilter(winter.id) }
        waitFor("filter-tag")
        look("Search, a tag filter", keyboard = true)
        compose.runOnIdle { search.removeTagFilter(winter.id) }
        waitFor("row-0")
        val all = runBlocking { session.app.inventory.items().map { it.id } }
        compose.runOnIdle { search.selection.selectAll(all) }
        waitFor("search-move")
        look("Search, selecting")
        sheet("Move several", "search-move", keyboard = true)
        sheet("Add tag to several", "tag-add", keyboard = true)
        sheet("Remove tag from several", "tag-remove")
        // The selection stays, with its toolbar, and Undo has its room beside it.
        compose.runOnIdle { runBlocking { search.selection.removeTag(winter.id) } }
        waitFor("undo-text")
        look("Search, tag removed")
        compose.wholeInView("undo-text")
        compose.wholeInView("undo")
        compose.runOnIdle { search.selection.clearWithUndo() }
        compose.waitUntil(timeoutMillis = 5_000) { !exists("search-move") }
        waitFor("undo-text")
        look("Search, selection cleared")
    }

    /** With the keyboard up a result shows under the head, however many tags are suggested. */
    private fun resultShowsWhileTyping() {
        keyboard(up = true)
        val seen = compose.onAllNodes(SemanticsMatcher("a result") { it.name().matches(Regex("row-\\d+")) }).fetchSemanticsNodes()
        assertTrue("no result shows", seen.any { it.boundsInRoot.height >= with(compose.density) { 24.dp.toPx() } })
        keyboard(up = false)
    }

    @Test
    fun quickAdd() {
        open(Route.QuickAdd)
        waitFor("quick-field")
        look("Quick add", keyboard = true)
        compose.onNodeWithTag("quick-field").performTextInput("Candeggina profumata")
        compose.onNodeWithTag("quick-field").performImeAction()
        waitFor("undo-text")
        look("Quick add, one added", keyboard = true)
    }

    @Test
    fun anItem() {
        open(Route.Item(scarf))
        waitFor("field-3-label")
        look("An item", keyboard = true)
        sheet("Move an item", "item-move", keyboard = true)
        sheet("Add tag", "item-tag-add", keyboard = true)
        sheet("Earlier names", "name-earlier")
        sheet("Earlier notes", "notes-earlier")
        sheet("Link to", "link-add-0", keyboard = true)
        sheet("A field's earlier values", "field-2-earlier")
        sheet("Delete an item", "item-delete", shows = "delete-confirm")
        sheet("An item's photo", "item-photo-0", shows = "photo-title")
    }

    @Test
    fun placesAndAPlace() {
        open(Route.Places)
        waitFor("place-new")
        look("Places")
        sheet("New place", "place-new", keyboard = true)
        open(Route.Place(wardrobe))
        waitFor("field-3-label")
        look("A place", keyboard = true)
        sheet("Move a place", "place-move", keyboard = true)
        sheet("Tag a place", "tag-add", keyboard = true)
        sheet("New place inside", "place-child-add", keyboard = true)
        sheet("New item inside", "place-item-add", keyboard = true)
        sheet("Delete a place", "place-delete", shows = "delete-confirm", keyboard = true)
    }

    @Test
    fun tagsAndTheirItems() {
        open(Route.Tags)
        waitFor("tag-row-0")
        look("Tags")
        sheet("New tag", "tag-new", keyboard = true)
        tap("tag-row-1")
        waitFor("tag-title")
        look("A tag")
        sheet("Rename a tag", "tag-rename", shows = "rename-title", keyboard = true)
        sheet("Move a tag", "tag-move", keyboard = true)
        sheet("A tag's kind", "tag-kind", keyboard = true)
        open(Route.TagItems(sewing))
        waitFor("tag-items-save")
        look("Add items to a tag", keyboard = true)
        compose.onNodeWithTag("search-field").performTextInput("cuci")
        waitFor("suggest-tag-0")
        look("Add items to a tag, tags suggested", keyboard = true)
        resultShowsWhileTyping()
    }

    @Test
    fun theFields() {
        open(Route.Fields)
        waitFor("field-row-0")
        look("Fields")
        tap("field-new")
        waitFor("field-type-0")
        look("New field", keyboard = true)
        compose.onNodeWithTag("field-type-0").performScrollTo()
        back()
        waitFor("field-type-0", there = false)
        val rows = compose.onAllNodes(SemanticsMatcher("a field's row") { it.name().matches(Regex("field-row-\\d+")) }).fetchSemanticsNodes()
        for (row in rows.map { it.name() }) {
            tap(row)
            waitFor("field-name-label")
            look("A field, $row", keyboard = true)
            back()
            waitFor(row)
        }
    }

    @Test
    fun trashAndSettings() {
        open(Route.Settings)
        waitFor("settings-title")
        look("Settings")
        open(Route.Trash)
        waitFor("trash-row-1")
        look("The trash")
        tap("trash-restore-0")
        waitFor("trash-row-1", there = false)
        look("The trash, one restored")
        tap("trash-empty")
        waitFor("empty-trash-confirm")
        look("Empty the trash")
    }

    /** The place page behind its photo, and the marking screen behind its picker, are not there for a screen reader. */
    @Test
    fun whatIsCoveredIsNotReached() {
        open(Route.Place(wardrobe))
        waitFor("place-photo-mark")
        assertTrue(compose.reachedByTalkBack("place-back"))
        // Beside the mark, which would open its item.
        compose.onNodeWithTag("place-photo").performScrollTo().performTouchInput { click(Offset(width * 0.05f, height * 0.5f)) }
        waitFor("photo-title")
        compose.waitForIdle()
        assertTrue(compose.reachedByTalkBack("photo-delete"))
        for (tag in listOf("place-back", "place-photo-mark")) assertFalse(tag, compose.reachedByTalkBack(tag))
        back()
        waitFor("photo-title", there = false)
        openPicker()
        assertTrue(compose.reachedByTalkBack("region-confirm"))
        for (tag in listOf("regions-back", "marked-0-remove")) assertFalse(tag, compose.reachedByTalkBack(tag))
    }

    /** Marking an item on the wardrobe's photo, up to the question which item it is. */
    private fun openPicker() {
        open(Route.Regions(wardrobe))
        waitFor("region-0")
        look("Marking a photo")
        compose.onNodeWithTag("regions-photo").performTouchInput {
            down(Offset(width * 0.05f, height * 0.05f))
            for (i in 1..4) moveTo(Offset(width * (0.05f + 0.05f * i), height * (0.05f + 0.05f * i)))
            up()
        }
        waitFor("region-confirm")
        compose.waitForIdle()
    }

    @Test
    fun markingAndTheCamera() {
        openPicker()
        look("Which item is this?", keyboard = true)
        val camera = Route.Camera(scarf, null)
        open(camera)
        waitFor("camera-screen")
        session.camera(camera).refused()
        waitFor("camera-denied-title")
        look("The camera is off")
    }

    /** What each Restore says, and the row it is in: which one it is, once, and never a whole note again. */
    @Test
    fun restoreIsReadOnce() {
        open(Route.Item(scarf))
        for ((opener, words) in listOf("name-earlier" to listOf("Ripristina Asciugacapelli"), "notes-earlier" to listOf("Ripristina"))) {
            tap(opener)
            waitFor("earlier-0-restore")
            assertEquals(opener, words, compose.saidByTalkBack("earlier-0-restore"))
            back()
            waitFor("earlier-0-restore", there = false)
        }
        open(Route.Trash)
        waitFor("trash-restore-0")
        assertEquals(1, compose.saidByTalkBack("trash-restore-0").size)
    }

    private companion object {
        val MARK = Regex("^(photo-region|place-region|region)-\\d+(-name)?$")
    }
}

@Config(sdk = [36], qualifiers = "w412dp-h892dp")
class AccessibilityWidePhoneTest : AccessibilityPhoneTest()

/** What is wrong with how this text is drawn: words cut off, or broken in two; null when it is whole. */
private fun TextLayoutResult.fault(): String? {
    val words = layoutInput.text.text
    val lines = 0 until lineCount
    // Not hasVisualOverflow: true for any centred label narrower than the room it was given.
    val cut = didOverflowHeight || lines.any { isLineEllipsized(it) || getLineRight(it) > layoutInput.constraints.maxWidth + 0.5f }
    val broken = lines.any { line -> getLineEnd(line).let { it in 1 until words.length && words[it - 1].isLetter() && words[it].isLetter() } }
    return if (cut) "is cut" else if (broken) "is broken in a word" else null
}
