package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.data.Tag
import com.hazia.chatelaine.data.TagCount
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.i18n.ItStrings
import com.hazia.chatelaine.ui.search.PlaceLine
import com.hazia.chatelaine.ui.theme.ChatelaineTheme
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.theme.Tokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The shared components at their token sizes (the Windows layout, as the desktop draws it), docs/design/search.md. */
@OptIn(ExperimentalTestApi::class)
class ComponentsTest {

    private val target = Tokens.size.getValue("target")
    private val targetMin = Tokens.size.getValue("target-min")

    private fun SemanticsNodeInteraction.isTarget() = assertHeightIsEqualTo(target)
    private fun SemanticsNodeInteraction.isSquareTarget() = assertHeightIsEqualTo(target).assertWidthIsEqualTo(target)

    private fun tag(id: String, name: String) = Tag(id, name, null, null, false, null, null)

    private fun show(
        content: @Composable () -> Unit,
        dark: Boolean = false,
        check: androidx.compose.ui.test.ComposeUiTest.() -> Unit,
    ) =
        runComposeUiTest {
            setContent { ChatelaineTheme(AppLanguage.EN, dark = dark) { content() } }
            waitForIdle()
            check()
        }

    @Test
    fun eachComponentHasItsTokenSize() {
        val sewing = tag("t1", "sewing")
        val red = tag("t2", "red skirt")
        show({
            // Scrollable, so the components below the window's height are measured at their own height too.
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SearchField("", {})
                Row {
                    NavButton("Tags", LineIcons.tag, {}, testTag = "nav-tags")
                    NavButton("Settings", LineIcons.gear, {}, testTag = "nav-settings")
                    ActionButton("New item", {}, testTag = "quick-add", kind = ButtonKind.Secondary, icon = LineIcons.plus)
                    ActionButton("Clear search", {}, testTag = "clear-search", kind = ButtonKind.Ghost, icon = LineIcons.x)
                    IconButton(LineIcons.x, "Close", {}, testTag = "icon")
                }
                Row {
                    TagChip("sewing", {})
                    ToggleChip("Not placed · 3", on = false, onToggle = {})
                }
                ItemRow(
                    name = "Pins", tags = listOf("sewing", "red skirt"), notPlaced = true, onClick = {}, testTag = "row-0",
                    selecting = true, selected = true, wide = true, open = true,
                )
                SelectionToolbar(
                    count = 2,
                    actions = listOf(
                        ToolbarAction("tag-remove", "Remove tag", destructive = false) {},
                        ToolbarAction("tag-add", "Add tag", destructive = false) {},
                    ),
                    onSelectAll = {}, onClear = {}, resultCount = 6, wide = true,
                )
                Panel("Add a tag to 2 items", {}) {
                    TagPicker(
                        mode = TagPickerMode.Add, selectedCount = 2, tags = listOf(TagCount(red, 1)), onPick = {},
                        text = "red", fieldTestTag = "pop-field",
                    )
                }
                TagPicker(
                    mode = TagPickerMode.Remove, selectedCount = 2, tags = listOf(TagCount(sewing, 2), TagCount(red, 1)),
                    onPick = {},
                )
                UndoBar("Removed “sewing” from 2 items", {})
                EmptyState("No items yet", "Add your first one by name with New item.")
                Notice({})
            }
        }) {
            onNodeWithTag("search-field").isTarget()
            onNodeWithTag("nav-tags").isTarget()
            onNodeWithTag("nav-settings").isTarget()
            onNodeWithTag("quick-add").isTarget()
            onNodeWithTag("clear-search").isTarget()
            onNodeWithTag("icon").isSquareTarget()
            onNodeWithTag("filter-tag").assertHeightIsEqualTo(targetMin)
            onNodeWithTag("filter-not-placed").assertHeightIsEqualTo(targetMin)
            onNodeWithTag("row-0").assertExists()
            onNodeWithTag("row-0-select").isSquareTarget()
            onNodeWithTag("sel-count").assertExists()
            onNodeWithTag("select-all").isTarget()
            onNodeWithTag("select-clear").isSquareTarget()
            onNodeWithTag("tag-remove").isTarget()
            onNodeWithTag("tag-add").isTarget().assertWidthIsAtLeast(Tokens.size.getValue("primary-min"))
            onNodeWithTag("pop-title").assertExists()
            onNodeWithTag("pop-close").isSquareTarget()
            onNodeWithTag("pop-field").isTarget()
            onNodeWithTag("pick-0").isTarget()
            onNodeWithTag("pick-new").isTarget()
            onNodeWithTag("remove-0").isTarget()
            onNodeWithTag("remove-1").isTarget()
            onNodeWithTag("undo-text").assertExists()
            onNodeWithTag("undo").isTarget()
            onNodeWithTag("empty-title").assertExists()
            onNodeWithTag("empty-body").assertExists()
            onNodeWithTag("recovery-note").assertExists()
            onNodeWithTag("recovery-settings").isTarget()
        }
        // The phone's sheet: its title and a square close.
        show({ Sheet("Add a tag to 2 items", {}) { EmptyState("t", "b") } }) {
            onNodeWithTag("sheet-title").assertExists()
            onNodeWithTag("sheet-close").isSquareTarget()
        }
    }

    @Test
    fun toolbarHiddenWithNothingSelected() = show({
        Box(Modifier.testTag("host")) {
            SelectionToolbar(
                count = 0, actions = listOf(ToolbarAction("tag-add", "Add tag", destructive = false) {}),
                onSelectAll = {}, onClear = {}, resultCount = 6,
            )
        }
    }) {
        onNodeWithTag("host").assertHeightIsEqualTo(0.dp)
        onNodeWithTag("sel-count").assertDoesNotExist()
        onNodeWithTag("select-all").assertDoesNotExist()
        onNodeWithTag("tag-add").assertDoesNotExist()
    }

    /** The brief's state rule: a disabled primary has no fill, so it does not read as the one thing to press. */
    @Test
    fun disabledPrimaryHasNoAccentFill() {
        show({
            Column(Modifier.background(LocalPalette.current.bg)) {
                ActionButton("Add tag", {}, testTag = "on", kind = ButtonKind.Primary, modifier = Modifier.width(200.dp))
                ActionButton(
                    "Add tag", {}, testTag = "off", kind = ButtonKind.Primary, enabled = false, modifier = Modifier.width(200.dp),
                )
            }
        }) {
            val inset = (8 * density.density).toInt()
            fun fill(tag: String) = onNodeWithTag(tag).captureToImage().toPixelMap().let { it[inset, it.height / 2] }
            assertEquals(Tokens.light.accent, fill("on"))
            assertNotEquals(Tokens.light.accent, fill("off"))
            assertEquals(Tokens.light.bg, fill("off"))
        }
    }

    /** The phone's toolbar and rows at their token sizes; R95: no check box on a row until selecting starts. */
    @Test
    fun phoneToolbarAndRowsHaveTheirTokenSizes() = show({
        Column(Modifier.verticalScroll(rememberScrollState())) {
            ItemRow("Pins", listOf("sewing"), notPlaced = true, onClick = {}, testTag = "row-0", selecting = true, selected = true)
            ItemRow("Zip", listOf("sewing › red skirt"), notPlaced = false, onClick = {}, testTag = "row-1")
            ItemRow("Buttons", emptyList(), notPlaced = true, onClick = {}, testTag = "row-2", wide = true)
            SelectionToolbar(
                count = 2,
                actions = listOf(
                    ToolbarAction("tag-remove", "Remove tag", destructive = false) {},
                    ToolbarAction("tag-add", "Add tag", destructive = false) {},
                ),
                onSelectAll = {}, onClear = {}, resultCount = 6,
            )
        }
    }) {
        onNodeWithTag("row-0-select").isSquareTarget()
        onNodeWithTag("row-1-select").assertDoesNotExist()
        onNodeWithTag("row-2-select").assertDoesNotExist()
        onNodeWithTag("sel-count").assertExists()
        onNodeWithTag("select-all").isTarget()
        onNodeWithTag("select-clear").isSquareTarget()
        onNodeWithTag("tag-remove").isTarget()
        onNodeWithTag("tag-add").isTarget()
    }

    /**
     * The count on a row (owner, 2026-12-06): after the tags, before "–" for no place, "≈3" for an estimate and "×12" exact,
     * on the phone's row and the Windows grid; read out "about 3" and "12". No count, nothing added.
     */
    @Test
    fun aRowShowsItsCount() = show({
        Column {
            ItemRow("Pins", listOf("sewing"), notPlaced = true, onClick = {}, testTag = "row-0", count = 3, approx = true)
            ItemRow("Zip", emptyList(), notPlaced = false, onClick = {}, testTag = "row-1", count = 12, wide = true)
            ItemRow("Thimble", listOf("sewing"), notPlaced = false, onClick = {}, testTag = "row-2")
        }
    }) {
        // A reader gets the row as its name and the meta line, the count in words.
        onNodeWithTag("row-0").assertTextEquals("Pins", "sewing · about 3 · not placed")
        onNodeWithTag("row-1").assertTextEquals("Zip", "12")
        onNodeWithTag("row-2").assertTextEquals("Thimble", "sewing")
        assertEquals("≈3", countShown(3, approx = true))
        assertEquals("×12", countShown(12, approx = false))
    }

    /** A row without a place line (Quick add, a tag's picking screen) shows "–" for no place and reads out "not placed". */
    @Test
    fun aRowWithoutAPlaceLineShowsADash() = show({
        Column {
            for ((i, wide) in listOf(false, true).withIndex()) {
                ItemRow("Pins", listOf("sewing"), notPlaced = true, onClick = {}, testTag = "row-$i", wide = wide, notes = listOf("note"))
                ItemRow("Pins", listOf("sewing", "–"), notPlaced = false, onClick = {}, testTag = "same-$i", wide = wide, notes = listOf("note"))
            }
        }
    }) {
        for (i in 0..1) {
            onNodeWithTag("row-$i").assertTextEquals("Pins", "sewing · not placed · note")
            val (shown, dash) = listOf("row-$i", "same-$i").map { onNodeWithTag(it).captureToImage().toPixelMap() }
            // Without the › at the end: its edge is smoothed a little differently at another height.
            val differ = (0 until shown.height).sumOf { y -> (0 until shown.width * 9 / 10).count { x -> shown[x, y] != dash[x, y] } }
            assertEquals(0, differ, "pixels of row $i that are not the dash's")
        }
    }

    /** The place on a phone's row (S5) is in `colour-ink`, light and dark; the tags, and Windows' Place column, in `colour-sub`. */
    @Test
    fun aRowsPlaceIsDarkerThanItsTags() {
        for ((dark, palette) in listOf(false to Tokens.light, true to Tokens.dark)) {
            show({
                Column {
                    ItemRow("Pins", listOf("sewing"), notPlaced = false, onClick = {}, testTag = "row-0", place = PlaceLine(listOf("Bathroom", "Cabinet")))
                    ItemRow("Tent", emptyList(), notPlaced = false, onClick = {}, testTag = "row-1", place = PlaceLine(away = true))
                    ItemRow("Thread", emptyList(), notPlaced = false, onClick = {}, testTag = "row-2", place = PlaceLine(listOf("Attic")), wide = true)
                }
            }, dark) {
                fun colour(text: String): Color {
                    val results = mutableListOf<TextLayoutResult>()
                    onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
                        .config[SemanticsActions.GetTextLayoutResult].action!!(results)
                    return results.single().layoutInput.style.color
                }
                assertEquals(palette.sub, colour("sewing"), "the tags, dark = $dark")
                for (place in listOf("Bathroom › Cabinet", "Taken out")) assertEquals(palette.ink, colour(place), "$place, dark = $dark")
                assertEquals(palette.sub, colour("Attic"), "Windows, dark = $dark")
            }
        }
    }

    /** An item with no place shows "–" in its row, on the phone and in Windows' Place column; a reader hears "Not placed". */
    @Test
    fun aRowWithoutAPlaceShowsADash() = show({
        Column {
            ItemRow("Zip", listOf("sewing"), notPlaced = true, onClick = {}, testTag = "row-0", place = PlaceLine())
            ItemRow("Thread", listOf("sewing"), notPlaced = true, onClick = {}, testTag = "row-1", place = PlaceLine(), wide = true)
        }
    }) {
        for (s in listOf(EnStrings, ItStrings)) assertEquals("–", placeShown(PlaceLine(), s))
        assertEquals("Taken out", placeShown(PlaceLine(away = true), EnStrings))
        onNodeWithTag("row-0").assertTextEquals("Zip", "sewing", "Not placed")
        onNodeWithTag("row-1").assertTextEquals("Thread", "sewing", "Not placed")
        onNodeWithTag("row-0-place", useUnmergedTree = true).assertTextEquals("Not placed")
    }

    /** A focused control shows a `size-rule-strong` ring in `colour-accent` along its edge. */
    @Test
    fun aFocusedControlShowsItsFocusRing() = show({
        Column(Modifier.background(LocalPalette.current.bg)) {
            ActionButton("Remove tag", {}, testTag = "second", kind = ButtonKind.Secondary, modifier = Modifier.width(200.dp))
            ActionButton("Add tag", {}, testTag = "primary", kind = ButtonKind.Primary, modifier = Modifier.width(200.dp))
            ItemRow("Pins", emptyList(), notPlaced = false, onClick = {}, testTag = "row-0")
        }
    }) {
        // Inside the ring's 2 dp, outside the 1 dp edge.
        val x = (1.5f * density.density).toInt()
        fun edge(tag: String) = onNodeWithTag(tag).captureToImage().toPixelMap().let { it[x, it.height / 2] }
        assertEquals(Tokens.light.surface, edge("second"))
        assertEquals(Tokens.light.bg, edge("row-0"))

        onNodeWithTag("second").performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        assertEquals(Tokens.light.accent, edge("second"))

        onNodeWithTag("primary").performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        assertEquals(Tokens.light.surface, edge("second"), "the ring left with the focus")

        onNodeWithTag("row-0").performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        assertEquals(Tokens.light.accent, edge("row-0"))
    }

    /** Quick add's decision 10, Search's 13: the text field shows the same ring while it has the focus. */
    @Test
    fun aFocusedFieldShowsTheFocusRing() = show({
        Column(Modifier.background(LocalPalette.current.bg).width(300.dp)) {
            SearchField("", {})
            SearchField("", {}, testTag = "quick-field", icon = null, placeholder = "Item name", label = "New item")
        }
    }) {
        val x = (1.5f * density.density).toInt()
        fun edge(tag: String) = onNodeWithTag(tag).captureToImage().toPixelMap().let { it[x, it.height / 2] }
        assertEquals(Tokens.light.bg, edge("search-field"))
        onNodeWithTag("search-field").performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        assertEquals(Tokens.light.accent, edge("search-field"))
        onNodeWithTag("quick-field").performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        assertEquals(Tokens.light.bg, edge("search-field"), "the ring left with the focus")
        assertEquals(Tokens.light.accent, edge("quick-field"))
        onNodeWithTag("quick-field").assert(hasContentDescription("New item"))
    }

    /**
     * Windows' "New item" while the pane holds Quick add: pressed (`colour-selected` fill, ink edge), read as on; the
     * failure bar: a `colour-error` edge (look.md, "Status colours"), unlike the undo bar's `colour-edge`, and read
     * out at once.
     */
    @Test
    fun thePressedNewItemAndTheFailureBar() = show({
        Column(Modifier.background(LocalPalette.current.bg).width(300.dp)) {
            ActionButton("New item", {}, testTag = "quick-add", kind = ButtonKind.Secondary, on = true)
            ActionButton("New item", {}, testTag = "quick-add-off", kind = ButtonKind.Secondary, on = false)
            FailureBar("Couldn’t save “Thimble”. Press Enter to try again.", Modifier.testTag("fail"))
            UndoBar("Added “Thimble”", {}, Modifier.testTag("undo-bar"))
        }
    }) {
        fun at(tag: String, dp: Float) = onNodeWithTag(tag).captureToImage().toPixelMap()
            .let { it[(dp * density.density).toInt(), it.height / 2] }
        val p = Tokens.light
        assertEquals(listOf(p.ink, p.selected), listOf(at("quick-add", 0.5f), at("quick-add", 4f)))
        assertEquals(listOf(p.edge, p.surface), listOf(at("quick-add-off", 0.5f), at("quick-add-off", 4f)))
        onNodeWithTag("quick-add").assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
        onNodeWithTag("quick-add-off").assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off))
        assertEquals(p.error, at("fail", 0.5f))
        assertEquals(p.edge, at("undo-bar", 0.5f))
        onNodeWithTag("fail").assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Assertive))
        onNodeWithTag("save-failed-text").assertIsDisplayed()
    }

    /** Decision 12's bar: the warning icon at `size-icon`, padding `space-m` above and below, `space-l` at the sides. */
    @Test
    fun theFailureBarsSizes() = show({
        Column(Modifier.background(LocalPalette.current.bg).width(300.dp)) {
            FailureBar("Couldn’t save “Thimble”.", Modifier.testTag("fail"))
        }
    }) {
        val icon = Tokens.size.getValue("icon")
        val m = Tokens.space.getValue("m")
        val l = Tokens.space.getValue("l")
        val bar = onNodeWithTag("fail").getUnclippedBoundsInRoot()
        val mark = onNodeWithTag("save-failed-icon").getUnclippedBoundsInRoot()
        val text = onNodeWithTag("save-failed-text").getUnclippedBoundsInRoot()
        onNodeWithTag("save-failed-icon").assertWidthIsEqualTo(icon).assertHeightIsEqualTo(icon)
        val values = "bar $bar icon $mark text $text"
        assertEquals(l, mark.left - bar.left, "the start padding; $values")
        // From the taller of the two (the icon, where the text's line measures a little less).
        assertEquals(m, minOf(mark.top, text.top) - bar.top, "the top padding; $values")
        assertEquals(m, bar.bottom - maxOf(mark.bottom, text.bottom), "the bottom padding; $values")
        assertEquals(l, bar.right - text.right, "the end padding; $values")
    }

    /** The failure bar with a button (Search's unsaved notice): the button as the undo bar's, `size-target` tall. */
    @Test
    fun theFailureBarsButton() {
        var opened = 0
        show({
            Column(Modifier.background(LocalPalette.current.bg).width(300.dp)) {
                FailureBar("Couldn’t save changes to “Pins”.", actionLabel = "Open", onAction = { opened++ }, actionTag = "open")
            }
        }) {
            onNodeWithTag("open").assertHeightIsEqualTo(Tokens.size.getValue("target"))
            onNodeWithTag("save-failed-icon").assertExists()
            onNodeWithTag("open").performClick()
            waitForIdle()
            assertEquals(1, opened)
        }
    }

    /**
     * On the primary the ring cannot be the accent, which is its fill. It is a `colour-on-accent` line drawn
     * `size-rule-strong` inside an accent frame: accent at the very edge, then the line, then the accent fill again. So
     * a focused primary keeps its outline instead of looking 2 dp smaller. (`colour-on-accent` is the page colour in
     * this look, so the line is told apart by this pattern, not by a colour of its own.)
     */
    @Test
    fun theFocusedPrimaryKeepsAnAccentFrameOutsideItsRing() = primaryFrameLineFill(dark = false)

    @Test
    fun theFocusedPrimaryKeepsAnAccentFrameOutsideItsRingInTheDark() = primaryFrameLineFill(dark = true)

    private fun primaryFrameLineFill(dark: Boolean) = show({
        Column(Modifier.background(LocalPalette.current.bg)) {
            ActionButton("Add tag", {}, testTag = "primary", kind = ButtonKind.Primary, modifier = Modifier.width(200.dp))
        }
    }, dark = dark) {
        val p = if (dark) Tokens.dark else Tokens.light
        fun at(dp: Float) = onNodeWithTag("primary").captureToImage().toPixelMap()
            .let { it[(dp * density.density).toInt(), it.height / 2] }
        val outer = 0.5f // the outermost pixel
        val ring = 3f // in the line, 2 to 4 dp in
        val fill = 5f // past the line
        assertEquals(listOf(p.accent, p.accent, p.accent), listOf(at(outer), at(ring), at(fill)))

        onNodeWithTag("primary").performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()

        assertEquals(p.accent, at(outer), "the primary keeps its accent frame")
        assertEquals(p.onAccent, at(ring), "the ring")
        assertNotEquals(at(fill), at(ring), "the ring differs from the fill beside it")
        assertEquals(p.accent, at(fill), "the fill goes on inside the ring")
    }

    /**
     * The ring draws above each control's own border: focused, the full `size-rule-strong` accent line shows at the
     * outer edge (0.5 dp and 1.5 dp in from the straight side), on the chips, a secondary and a ghost alike.
     */
    @Test
    fun theRingDrawsAboveEachControlsBorder() = show({
        Column(Modifier.background(LocalPalette.current.bg)) {
            TagChip("sewing", {})
            ToggleChip("Not placed · 3", on = false, onToggle = {})
            ToggleChip("Not placed · 3", on = true, onToggle = {}, testTag = "filter-on")
            ActionButton("Remove tag", {}, testTag = "second", kind = ButtonKind.Secondary, modifier = Modifier.width(200.dp))
            ActionButton("Select all 6", {}, testTag = "ghost", kind = ButtonKind.Ghost, modifier = Modifier.width(200.dp))
        }
    }) {
        fun at(tag: String, dp: Float) = onNodeWithTag(tag).captureToImage().toPixelMap()
            .let { it[(dp * density.density).toInt(), it.height / 2] }
        // The filter chip's own edge is as strong as the ring and nearly as dark: its ring is drawn inside it.
        onNodeWithTag("filter-tag").performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        assertEquals(listOf(Tokens.light.ink, Tokens.light.accent), listOf(at("filter-tag", 1f), at("filter-tag", 3f)))
        for (tag in listOf("filter-not-placed", "filter-on", "second", "ghost")) {
            onNodeWithTag(tag).performSemanticsAction(SemanticsActions.RequestFocus)
            waitForIdle()
            assertEquals(Tokens.light.accent, at(tag, 0.5f), "$tag: the ring's outer half")
            assertEquals(Tokens.light.accent, at(tag, 1.5f), "$tag: the ring's inner half")
        }
    }

    /** search.md decision 10: with the tag on already, Done puts nothing on and hides the phone's keyboard. */
    @Test
    fun doneWithNothingToPutOnHidesTheKeyboard() {
        val sewing = tag("t1", "sewing")
        var hidden = 0
        val asked = mutableListOf<String>()
        val keyboard = object : SoftwareKeyboardController {
            override fun show() = Unit
            override fun hide() {
                hidden++
            }
        }
        show({
            CompositionLocalProvider(LocalSoftwareKeyboardController provides keyboard) {
                TagPicker(
                    mode = TagPickerMode.Add, selectedCount = 1, tags = emptyList(), onPick = { asked += it.name },
                    text = "Sewing", onNewTag = { asked += "new $it" }, fieldTestTag = "sheet-field",
                    allTags = listOf(sewing), on = setOf(sewing.id),
                )
            }
        }) {
            onNodeWithTag("sheet-field").performImeAction()
            waitForIdle()
            assertEquals(1, hidden)
            assertEquals(emptyList(), asked)
        }
    }

    /** The sheet scrolls: the last of 40 tags can be brought into view. */
    @Test
    fun aLongSheetScrollsToItsLastRow() {
        val tags = (0 until 40).map { TagCount(tag("t$it", "tag $it"), 1) }
        show({
            Sheet("Remove a tag from 2 items", {}) {
                TagPicker(mode = TagPickerMode.Remove, selectedCount = 2, tags = tags, onPick = {})
            }
        }) {
            onNodeWithTag("sheet-title").assertIsDisplayed()
            onNodeWithTag("remove-39").performScrollTo().assertIsDisplayed().isTarget()
        }
    }

    @Test
    fun componentsSayWhatTheyAre() = show({
        Column {
            TagChip("sewing", {})
            ToggleChip("Not placed · 3", on = false, onToggle = {})
            ItemRow("Pins", emptyList(), notPlaced = false, onClick = {}, testTag = "row-0", selecting = true, selected = true)
            ItemRow("Zip", emptyList(), notPlaced = false, onClick = {}, testTag = "row-1", selecting = true)
            ItemRow("Buttons", emptyList(), notPlaced = false, onClick = {}, testTag = "row-2")
            UndoBar("Removed “sewing” from 2 items", {})
        }
    }) {
        // Outside selecting, a row has no selected state to read out ("not selected" on every row).
        onNodeWithTag("row-2").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
        // The chip reads once: "Remove filter sewing", not that and its label again.
        onNodeWithTag("filter-tag").assert(hasContentDescription("Remove filter sewing")).assert(!hasText("sewing"))
        onNodeWithTag("filter-not-placed")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off))
            .assert(!SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        onNodeWithTag("row-0").assertIsSelected()
        onNodeWithTag("row-1").assertIsNotSelected()
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)).assertExists()
    }

    /** Stage 4's slot (accept, delete): a destructive action is never the primary; the last other one is. */
    @Test
    fun theLastNonDestructiveActionIsThePrimary() = show({
        Box(Modifier.background(LocalPalette.current.bg)) {
            SelectionToolbar(
                count = 2,
                actions = listOf(
                    ToolbarAction("accept", "Accept", destructive = false) {},
                    ToolbarAction("delete", "Delete", destructive = true) {},
                ),
                onSelectAll = {}, onClear = {}, resultCount = 6, wide = true,
            )
        }
    }) {
        val inset = (8 * density.density).toInt()
        fun fill(tag: String) = onNodeWithTag(tag).captureToImage().toPixelMap().let { it[inset, it.height / 2] }
        assertEquals(Tokens.light.accent, fill("accept"))
        assertEquals(Tokens.light.surface, fill("delete"))
    }

    @Test
    fun theSheetNamesItsPane() = show({ Sheet("Add a tag to 2 items", {}) { EmptyState("t", "b") } }) {
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Add a tag to 2 items")).assertExists()
    }

    /**
     * search.md: the phone toolbar's buttons are at least 120 dp wide and go to their own line where they do not fit, so
     * no label is cut, in Italian and English, on narrow phones and at larger text.
     */
    @Test
    fun noLabelIsCutInThePhonesToolbar() {
        for (s in listOf(ItStrings, EnStrings)) for (width in listOf(360.dp, 393.dp, 412.dp)) for (scale in listOf(1f, 1.3f, 2f)) {
            show({
                CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                    Box(Modifier.requiredWidth(width).testTag("phone")) {
                        SelectionToolbar(
                            count = 2,
                            actions = listOf("move" to s.moveMany, "add" to s.tagAdd, "remove" to s.tagRemove)
                                .map { (tag, label) -> ToolbarAction(tag, label, destructive = false) {} },
                            outlined = true, onSelectAll = {}, onClear = {}, resultCount = 6,
                        )
                    }
                }
            }) {
                val phone = onNodeWithTag("phone").getUnclippedBoundsInRoot()
                for (tag in listOf("move", "add", "remove")) {
                    val at = "$tag at $width, ×$scale"
                    val results = mutableListOf<TextLayoutResult>()
                    onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(results)
                    val text = results.single()
                    assertTrue((0 until text.lineCount).none(text::isLineEllipsized), "“${text.layoutInput.text}” is cut: $at")
                    val box = onNodeWithTag(tag).assertHeightIsAtLeast(target).assertWidthIsAtLeast(120.dp).getUnclippedBoundsInRoot()
                    assertTrue(box.left >= phone.left && box.right <= phone.right, "inside the screen: $at")
                }
            }
        }
    }

    /** A screen reader steps from title to title: a sheet's and a panel's are headings, as a screen's. */
    @Test
    fun sheetAndPanelTitlesAreHeadings() {
        show({ Sheet("Add a tag", {}) {} }) { onNodeWithTag("sheet-title").assert(isHeading()) }
        show({ Panel("Add a tag", {}) {} }) { onNodeWithTag("pop-title").assert(isHeading()) }
    }

    /** R95: the long press that starts selecting has a name for a screen reader; a row without one has none. */
    @Test
    fun theLongPressSaysWhatItDoes() = show({
        Column {
            ItemRow("Pins", emptyList(), notPlaced = false, onClick = {}, testTag = "row-0", onLongPress = {})
            ItemRow("Zip", emptyList(), notPlaced = false, onClick = {}, testTag = "row-1")
        }
    }) {
        assertEquals("Select Pins", onNodeWithTag("row-0").fetchSemanticsNode().config[SemanticsActions.OnLongClick].label)
        assertTrue(SemanticsActions.OnLongClick !in onNodeWithTag("row-1").fetchSemanticsNode().config)
    }
}
