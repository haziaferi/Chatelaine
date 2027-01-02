package com.hazia.chatelaine.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.data.FieldInput
import com.hazia.chatelaine.data.FieldType
import com.hazia.chatelaine.data.app.FileSettingsStore
import com.hazia.chatelaine.data.app.LOCAL_DIR
import com.hazia.chatelaine.data.app.LocalAppData
import com.hazia.chatelaine.data.io.bytesSource
import com.hazia.chatelaine.ui.nav.Route
import com.hazia.chatelaine.ui.photo.PhotoFakeFiles
import com.hazia.chatelaine.ui.theme.Tokens
import kotlin.test.assertFalse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The sizes of the screens of places, fields, photos and the trash on Windows (R96, docs/design/look.md), as
 * `SizesPhoneTest` holds the phone's: everything that can be clicked is `size-target-min` at least both ways, and what
 * the design records draw at `size-target` has that height; a pane and a panel have their own widths. A mark on a photo
 * is as large as the thing it frames, so it is left out.
 */
@OptIn(ExperimentalTestApi::class)
class SizesWindowsTest {

    private val target = Tokens.size.getValue("target")

    private class Seed(val cabinet: String, val bleach: String, val choice: String)

    private fun withSession(
        language: String? = null,
        fontScale: Float = 1f,
        check: suspend ComposeUiTest.(AppSession, Seed) -> Unit,
    ) {
        val dir = testDir()
        val app = testApp(dir)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val seed = runBlocking { seed(app) }
            val settings = FileSettingsStore(File(dir, "$LOCAL_DIR/settings.json"))
            if (language != null) runBlocking { settings.update { it.copy(language = language) } }
            val session = AppSession(app, settings, scope, deviceTag = "en-GB", files = PhotoFakeFiles())
            runComposeUiTest {
                setContent {
                    val d = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) { ChatelaineApp(session) }
                }
                waitFor("nav-places")
                check(session, seed)
            }
        } finally {
            runBlocking { scope.coroutineContext.job.cancelAndJoin() }
            app.close()
            dir.deleteRecursively()
        }
    }

    /** A cabinet in a house, its photo marked and outdated, with an item, an inner place, a tag and fields; one trashed item. */
    private suspend fun seed(app: LocalAppData): Seed {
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
        return Seed(cabinet, bleach, finish)
    }

    private fun picture(seed: Int) = bytesSource(ByteArray(3000) { (it * seed).toByte() })

    private fun ComposeUiTest.exists(tag: String) =
        onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.waitFor(tag: String) = waitUntil(timeoutMillis = 5_000) { exists(tag) }
    private fun ComposeUiTest.waitGone(tag: String) = waitUntil(timeoutMillis = 5_000) { !exists(tag) }
    private fun ComposeUiTest.open(session: AppSession, route: Route) = runOnIdle { session.nav.open(route) }

    /** Opens what [tag]'s button opens, and waits for [shows]. */
    private fun ComposeUiTest.press(tag: String, shows: String) {
        onNodeWithTag(tag).performClick()
        waitFor(shows)
    }

    private fun SemanticsNodeInteraction.isSquare() = assertHeightIsEqualTo(target).assertWidthIsEqualTo(target)

    /** Everything on [screen] that can be clicked is large enough; the [targets] are `size-target` high. */
    private fun ComposeUiTest.assertSizes(screen: String, vararg targets: String) {
        waitForIdle()
        val least = with(density) { Tokens.size.getValue("target-min").toPx() } - 0.5f
        val clicked = onAllNodes(hasClickAction()).fetchSemanticsNodes().filterNot { MARK.containsMatchIn(it.name()) }
        assertTrue(clicked.isNotEmpty(), "nothing to click on $screen")
        val small = clicked.filter { it.size.width < least || it.size.height < least }
        assertEquals(emptyList(), small.map { "${it.name()} ${it.size.width}x${it.size.height}" }, "too small on $screen")
        val high = with(density) { target.roundToPx() }
        val others = targets.associateWith { onNodeWithTag(it).fetchSemanticsNode().size.height }.filterValues { it != high }
        assertEquals(emptyMap(), others, "not size-target high on $screen")
    }

    private fun SemanticsNode.name(): String = config.getOrNull(SemanticsProperties.TestTag)
        ?: config.getOrNull(SemanticsProperties.Text)?.joinToString()
        ?: config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() ?: "a node without a name"

    @Test
    fun places() = withSession { session, _ ->
        open(session, Route.Places)
        waitFor("place-row-home")
        onNodeWithTag("places-back").isSquare()
        assertSizes("Places", "place-new", "places-find")
        press("place-new", shows = "new-place-add")
        onNodeWithTag("places-panel").assertWidthIsEqualTo(Tokens.size.getValue("panel"))
        onNodeWithTag("pop-close").isSquare()
        assertSizes("New place", "new-place-add", "new-place-field")
    }

    @Test
    fun aPlaceAndItsQuestions() = withSession { session, it ->
        open(session, Route.Places)
        waitFor("place-row-home")
        open(session, Route.Place(it.cabinet))
        waitFor("place-photo-mark")
        waitFor("field-3")
        onNodeWithTag("place-pane").assertWidthIsEqualTo(Tokens.size.getValue("pane"))
        onNodeWithTag("place-close").isSquare()
        assertSizes(
            "a place", "place-move", "place-child-add", "place-item-add", "tag-add", "field-add", "place-flag-new", "place-flag-clear",
        )
        onNodeWithTag("place-move").performScrollTo()
        press("place-move", shows = "move-confirm")
        onNodeWithTag("place-panel").assertWidthIsEqualTo(Tokens.size.getValue("panel"))
        assertSizes("Move place", "move-confirm", "move-field")
        onNodeWithTag("pop-close").isSquare().performClick()
        waitGone("move-confirm")
        onNodeWithTag("link-1-0-remove").performScrollTo().isSquare()
        onNodeWithTag("link-change-1").performScrollTo()
        press("link-change-1", shows = "link-pick-0")
        assertSizes("Link to", "link-confirm", "link-find")
        onNodeWithTag("pop-close").performClick()
        waitGone("link-confirm")
        press("place-delete", shows = "delete-confirm")
        assertSizes("Delete place", "delete-keep", "delete-confirm")
    }

    @Test
    fun markingAPhoto() = withSession { session, it ->
        open(session, Route.Regions(it.cabinet))
        waitFor("marked-0")
        onNodeWithTag("regions-back").isSquare()
        onNodeWithTag("marked-0-remove").isSquare()
        // space-s above and below the ✕; the rule is drawn inside.
        onNodeWithTag("marked-0").assertHeightIsEqualTo(64.dp)
        assertSizes("Mark items")
    }

    /** [tag]'s button says [words], all of them drawn, none broken in two. */
    private fun ComposeUiTest.assertWhole(tag: String, words: String) {
        val results = mutableListOf<TextLayoutResult>()
        onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(results)
        val text = results.single()
        assertEquals(words, text.layoutInput.text.text)
        assertFalse(text.didOverflowHeight, "“$words” is cut")
        for (line in 0 until text.lineCount) {
            assertTrue(!text.isLineEllipsized(line) && text.getLineRight(line) <= text.layoutInput.constraints.maxWidth, "“$words” is cut")
            val end = text.getLineEnd(line)
            assertTrue(end == words.length || words[end - 1] == ' ', "“$words” is broken in a word")
        }
    }

    /** The commands of a place and of a selected mark, longer in Italian, are whole at twice the text size too (R154). */
    @Test
    fun italianCommandsAreWhole() {
        for (scale in listOf(1f, 2f)) withSession("it", scale) { session, it ->
            open(session, Route.Places)
            waitFor("place-row-home")
            open(session, Route.Place(it.cabinet))
            waitFor("place-photo-mark")
            assertWhole("place-photo-mark", "Evidenzia oggetti")
            assertWhole("place-delete", "Elimina…")
            assertWhole("link-change-1", "Cambia…")
            open(session, Route.Regions(it.cabinet))
            waitFor("region-0")
            onNodeWithTag("region-0").performClick()
            waitFor("region-selected")
            assertWhole("region-open", "Apri")
            assertWhole("region-remove", "Rimuovi il riquadro")
        }
    }

    @Test
    fun aPhotoInFull() = withSession { session, it ->
        open(session, Route.Item(it.bleach))
        waitFor("item-photo-0")
        onNodeWithTag("item-photo-0").performScrollTo()
        press("item-photo-0", shows = "photo-view")
        onNodeWithTag("photo-close").isSquare()
        assertSizes("the photo", "photo-delete", "photo-flag-new", "photo-flag-clear")
        press("photo-delete", shows = "photo-delete-confirm")
        assertSizes("Delete photo", "photo-delete-keep", "photo-delete-confirm")
    }

    @Test
    fun fields() = withSession { session, it ->
        open(session, Route.Fields)
        waitFor("field-row-0")
        onNodeWithTag("fields-back").isSquare()
        assertSizes("Fields", "field-new")
        press("field-new", shows = "field-new-title")
        onNodeWithTag("field-new-close").isSquare()
        assertSizes("New field", "field-add-confirm", "field-name")
        runOnIdle { session.fields.open(it.choice) }
        waitFor("field-choice-1")
        onNodeWithTag("field-pane").assertWidthIsEqualTo(Tokens.size.getValue("pane"))
        onNodeWithTag("field-choice-0-remove").isSquare()
        assertSizes("a field", "field-name", "field-choice-add", "field-tag-add", "field-delete")
    }

    @Test
    fun trash() = withSession { session, _ ->
        open(session, Route.Trash)
        waitFor("trash-row-0")
        onNodeWithTag("trash-back").isSquare()
        assertSizes("Trash", "trash-restore-0", "trash-empty")
        press("trash-empty", shows = "empty-trash-confirm")
        assertSizes("Empty trash", "empty-trash-keep", "empty-trash-confirm")
        onNodeWithTag("empty-trash-keep").performClick()
        waitGone("empty-trash-confirm")
        press("trash-restore-0", shows = "restored-open")
        assertSizes("Trash, after a restore", "restored-open")
    }

    private companion object {
        /** A mark's frame on a photo: on the full photo, on a place's page and on the marking screen. */
        val MARK = Regex("^(photo-region|place-region|region)-\\d+$")
    }
}
