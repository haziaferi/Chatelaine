package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hazia.chatelaine.ui.i18n.AppLanguage
import com.hazia.chatelaine.ui.i18n.EnStrings
import com.hazia.chatelaine.ui.i18n.ItStrings
import com.hazia.chatelaine.ui.theme.ChatelaineTheme
import com.hazia.chatelaine.ui.theme.Tokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The one question frame: its two buttons stay whole and in view, and the focus stays inside it. */
@OptIn(ExperimentalTestApi::class)
class QuestionTest {

    private val target = Tokens.size.getValue("target")

    /** Every question's two buttons, keep first, as the screens pass them. */
    private val pairs = listOf(ItStrings, EnStrings).flatMap { s ->
        listOf(
            s.keepIt to s.delete, s.keepIt to s.deletePlaceConfirm, s.keepIt to s.deleteField, s.keepIt to s.remove,
            s.keepTag to s.deleteTagConfirm, s.keepTag to s.remove, s.keepTag to s.deletePhoto,
            s.keepTag to s.replacePhotoConfirm, s.keepThem to s.emptyTrash, s.keepWaiting to s.startBackups,
            s.keepPicking to s.leave,
        )
    }.distinct()

    private fun ComposeUiTest.isWhole(tag: String) {
        val results = mutableListOf<TextLayoutResult>()
        onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(results)
        val text = results.single()
        val whole = !text.didOverflowHeight && (0 until text.lineCount).all { !text.isLineEllipsized(it) && text.getLineRight(it) - text.getLineLeft(it) <= text.size.width + 0.5f }
        assertTrue(whole, "“${text.layoutInput.text}” is cut")
    }

    private fun question(
        width: Dp,
        height: Dp,
        scale: Float = 1f,
        wide: Boolean = false,
        body: String = ItStrings.deletePlaceBody(4, 1, "Bagno"),
        buttons: Pair<String, String> = ItStrings.keepIt to ItStrings.delete,
        behind: @Composable () -> Unit = {},
        check: ComposeUiTest.() -> Unit,
    ) = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                ChatelaineTheme(AppLanguage.IT, dark = false) {
                    Box(Modifier.requiredSize(width, height).testTag("window")) {
                        behind()
                        QuestionDialog("ask", ItStrings.deleteTitle("Mobile sotto il lavandino"), body, buttons.first, buttons.second, {}, {}, wide)
                    }
                }
            }
        }
        waitForIdle()
        check()
    }

    /** R18, R93: no button's words are cut on a narrow phone, at normal and at larger text; equal halves only if both fit. */
    @Test
    fun noButtonIsCutOnAPhone() = pairs.forEach { pair ->
        listOf(1f, 1.3f, 2f).forEach { scale ->
            question(360.dp, 800.dp, scale, buttons = pair) {
                isWhole("ask-keep")
                isWhole("ask-confirm")
                onNodeWithTag("ask-keep").assertHeightIsAtLeast(target)
                onNodeWithTag("ask-confirm").assertHeightIsAtLeast(target)
            }
        }
    }

    /** Two short labels share the row, in halves; a long one puts each button on its own line, Keep first. */
    @Test
    fun aLongLabelPutsTheButtonsOnTheirOwnLines() {
        question(412.dp, 800.dp) {
            val keep = onNodeWithTag("ask-keep").getUnclippedBoundsInRoot()
            val confirm = onNodeWithTag("ask-confirm").getUnclippedBoundsInRoot()
            assertEquals(keep.top, confirm.top)
            assertEquals(keep.right - keep.left, confirm.right - confirm.left)
        }
        question(412.dp, 800.dp, scale = 2f, buttons = ItStrings.keepTag to ItStrings.deleteTagConfirm) {
            val keep = onNodeWithTag("ask-keep").getUnclippedBoundsInRoot()
            val confirm = onNodeWithTag("ask-confirm").getUnclippedBoundsInRoot()
            assertTrue(keep.bottom < confirm.top, "Keep is above the other")
            assertEquals(keep.left to keep.right, confirm.left to confirm.right)
        }
    }

    /** R152: with little room (a small phone with its keyboard up) both buttons keep their height, inside the window. */
    @Test
    fun theButtonsStayInViewWithLittleRoom() {
        listOf(500.dp to 1f, 300.dp to 1f, 420.dp to 1.3f, 500.dp to 2f).forEach { (height, scale) ->
            question(360.dp, height, scale, body = ItStrings.deletePlaceBody(12, 3, "Casa al mare")) {
                onNodeWithTag("ask-keep").assertHeightIsAtLeast(target)
                val confirm = onNodeWithTag("ask-confirm").assertHeightIsAtLeast(target).getUnclippedBoundsInRoot()
                val window = onNodeWithTag("window").getUnclippedBoundsInRoot()
                val card = onNodeWithTag("ask-dialog").getUnclippedBoundsInRoot()
                assertTrue(confirm.bottom <= card.bottom && card.bottom <= window.bottom, "at $height, ×$scale")
                assertTrue(card.top >= window.top)
            }
        }
    }

    /** With room it sits 30 % down the window, as the approved pages draw it. */
    @Test
    fun itSitsThirtyPerCentDown() = question(412.dp, 900.dp) {
        val window = onNodeWithTag("window").getUnclippedBoundsInRoot()
        assertEquals(270f, (onNodeWithTag("ask-dialog").getUnclippedBoundsInRoot().top - window.top).value, 1f)
    }

    /** search.md "dimmed and inert": Tab and the arrows go round the question's own controls, never to what is behind. */
    @Test
    fun theFocusStaysInside() = question(
        800.dp, 700.dp, wide = true,
        behind = { Column { repeat(3) { ActionButton("Behind $it", {}, testTag = "behind-$it", kind = ButtonKind.Secondary) } } },
    ) {
        fun focused(tag: String) = onAllNodes(isFocused() and hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
        fun press(key: Key, shift: Boolean = false) {
            val at = onAllNodes(isFocused()).fetchSemanticsNodes().size
            assertEquals(1, at, "one control has the focus")
            onNode(isFocused()).performKeyInput { if (shift) withKeyDown(Key.ShiftLeft) { pressKey(key) } else pressKey(key) }
            waitForIdle()
        }
        onNodeWithTag("ask-keep").assertIsFocused()
        listOf("ask-confirm", "ask-keep", "ask-confirm").forEach { press(Key.Tab); assertTrue(focused(it), "Tab: $it") }
        listOf("ask-keep", "ask-confirm", "ask-keep").forEach { press(Key.Tab, shift = true); assertTrue(focused(it), "Shift+Tab: $it") }
        listOf(Key.DirectionUp, Key.DirectionLeft, Key.DirectionDown, Key.DirectionRight, Key.DirectionUp).forEach {
            press(it)
            assertTrue(focused("ask-keep") || focused("ask-confirm"), "the arrows stay inside")
        }
    }

    /** On Windows the buttons are at the right, as wide as their words and at least 120 dp. */
    @Test
    fun onWindowsTheButtonsAreAtTheRight() = question(1000.dp, 700.dp, wide = true) {
        val card = onNodeWithTag("ask-dialog").getUnclippedBoundsInRoot()
        val confirm = onNodeWithTag("ask-confirm").assertHeightIsEqualTo(target).getUnclippedBoundsInRoot()
        assertEquals(Tokens.size.getValue("panel-wide"), card.right - card.left)
        assertEquals(Tokens.space.getValue("l").value, (card.right - confirm.right).value, 1f)
        assertTrue(confirm.right - confirm.left >= 120.dp)
    }
}
