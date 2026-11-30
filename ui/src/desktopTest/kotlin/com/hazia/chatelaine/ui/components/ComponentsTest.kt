package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.data.Tag
import com.hazia.chatelaine.data.TagCount
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.theme.ChatelaineTheme
import com.hazia.chatelaine.ui.theme.LocalPalette
import com.hazia.chatelaine.ui.theme.Tokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** The shared components at their token sizes (the Windows layout, as the desktop draws it), docs/design/search.md. */
@OptIn(ExperimentalTestApi::class)
class ComponentsTest {

    private val target = Tokens.size.getValue("target")
    private val targetMin = Tokens.size.getValue("target-min")

    private fun SemanticsNodeInteraction.isTarget() = assertHeightIsEqualTo(target)
    private fun SemanticsNodeInteraction.isSquareTarget() = assertHeightIsEqualTo(target).assertWidthIsEqualTo(target)

    private fun tag(id: String, name: String) = Tag(id, name, null, null, false, null, null)

    private fun show(content: @Composable () -> Unit, check: androidx.compose.ui.test.ComposeUiTest.() -> Unit) =
        runComposeUiTest {
            setContent { ChatelaineTheme(AppLanguage.EN, dark = false) { content() } }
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
                ActionButton("Add tag", {}, testTag = "on", modifier = Modifier.width(200.dp))
                ActionButton("Add tag", {}, testTag = "off", enabled = false, modifier = Modifier.width(200.dp))
            }
        }) {
            val inset = (8 * density.density).toInt()
            fun fill(tag: String) = onNodeWithTag(tag).captureToImage().toPixelMap().let { it[inset, it.height / 2] }
            assertEquals(Tokens.light.accent, fill("on"))
            assertNotEquals(Tokens.light.accent, fill("off"))
            assertEquals(Tokens.light.bg, fill("off"))
        }
    }
}
