package com.hazia.chatelaine.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextLayoutResult
import kotlin.test.Test
import kotlin.test.assertEquals

/** What R154 asks of every Windows screen, checked on each stop of [windowsTour]. */
@OptIn(ExperimentalTestApi::class)
class AccessibilityWindowsTest {

    private val every = SemanticsMatcher("every node") { true }

    private fun SemanticsNode.name(): String = config.getOrNull(SemanticsProperties.TestTag)
        ?: config.getOrNull(SemanticsProperties.Text)?.joinToString()
        ?: config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() ?: "a node without a name"

    /** What a stop shows: all of it, or what is in [over], open over the screen; the screen behind has a stop of its own. */
    private fun shown(over: String?): SemanticsMatcher = if (over == null) every else hasAnyAncestor(hasTestTag(over))

    /** Every text a stop shows, with how it is laid out; an empty field's is left out. */
    private fun SkikoComposeUiTest.texts(over: String?): List<Pair<SemanticsNode, TextLayoutResult>> =
        onAllNodes(shown(over), useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { node ->
            val results = mutableListOf<TextLayoutResult>()
            node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
            results.firstOrNull()?.takeIf { it.layoutInput.text.isNotBlank() }?.let { node to it }
        }

    /** The stops of the tour in [language] at [scale], with the texts each cuts or breaks inside a word. */
    private fun cutTexts(language: String, scale: Float): List<String> {
        val faults = linkedSetOf<String>()
        windowsTour(language, scale) { stop, over ->
            for ((_, text) in texts(over)) text.fault()?.let { faults += "$stop: “${text.layoutInput.text}” $it" }
        }
        return faults.toList()
    }

    @Test
    fun italianIsWholeAtTwiceTheTextSize() = assertEquals(emptyList(), cutTexts("it", 2f))

    @Test
    fun englishIsWholeAtTwiceTheTextSize() = assertEquals(emptyList(), cutTexts("en", 2f))

    /** Every text against the colour behind it, as drawn, 4.5:1 at least. */
    private fun faintTexts(dark: Boolean): List<String> {
        val faults = linkedSetOf<String>()
        windowsTour("it", dark = dark) { stop, over ->
            val picture = captureToImage().toPixelMap()
            val window = Rect(0f, 0f, picture.width.toFloat(), picture.height.toFloat())
            for ((node, text) in texts(over)) {
                val box = node.boundsInRoot.intersect(window)
                // Not what is scrolled out of sight, nor a button that is off.
                if (box.width < 2f || box.height < 2f || node.disabled()) continue
                val ratio = contrast(text.layoutInput.style.color, picture.behind(box))
                if (ratio < 4.5) faults += "$stop: “${text.layoutInput.text}” ${"%.1f".format(ratio)}"
            }
        }
        return faults.toList()
    }

    private fun SemanticsNode.disabled(): Boolean =
        generateSequence(this) { it.parent }.any { it.config.contains(SemanticsProperties.Disabled) }

    /** The commonest colour of [box]: what its text stands on. */
    private fun PixelMap.behind(box: Rect): Color {
        val seen = HashMap<Color, Int>()
        for (y in box.top.toInt() until box.bottom.toInt()) for (x in box.left.toInt() until box.right.toInt()) seen.merge(this[x, y], 1, Int::plus)
        return seen.maxBy { it.value }.key
    }

    private fun contrast(a: Color, b: Color): Double {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05) / (dark + 0.05)
    }

    @Test
    fun textStandsOutInTheLightTheme() = assertEquals(emptyList(), faintTexts(dark = false))

    @Test
    fun textStandsOutInTheDarkTheme() = assertEquals(emptyList(), faintTexts(dark = true))

    /** Everything that can be clicked says what it is. */
    @Test
    fun everyControlHasAName() {
        val faults = linkedSetOf<String>()
        windowsTour("it") { stop, _ ->
            for (node in onAllNodes(hasClickAction()).fetchSemanticsNodes()) {
                val said = node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                    node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                if (said.all(String::isBlank)) faults += "$stop: ${node.name()}"
            }
        }
        assertEquals(emptyList(), faults.toList())
    }

    /**
     * Tab reaches everything that can be clicked, and only that: inside a panel, a question or the photo view while one
     * is open. A mark's frame on a photo is reached from the list of marks beside it, and a suggested tag with ↓ from the
     * field, where Tab moves on.
     */
    @Test
    fun tabReachesEveryControl() {
        val faults = linkedSetOf<String>()
        windowsTour("en") { stop, over ->
            val ids = onAllNodes(hasClickAction() and isEnabled() and shown(over)).fetchSemanticsNodes()
                .filterNot { OTHERWISE.matches(it.name()) }.associate { it.id to it.name() }
            for (back in listOf(false, true)) {
                val reached = mutableSetOf<Int>()
                val strays = linkedSetOf<String>()
                // Once round, with room for the stops that are no control: the screen itself, a panel's start.
                repeat(ids.size + 12) {
                    // Not onRoot(): a tooltip is a root of its own.
                    onAllNodes(isRoot()).onFirst().performKeyInput {
                        if (back) keyDown(Key.ShiftLeft)
                        pressKey(Key.Tab)
                        if (back) keyUp(Key.ShiftLeft)
                    }
                    waitForIdle()
                    val on = onAllNodes(isFocused()).fetchSemanticsNodes().lastOrNull()
                    if (on != null) reached += on.id
                    if (over != null && (on == null || generateSequence(on) { it.parent }.none { it.name() == over })) {
                        strays += on?.name() ?: "nowhere"
                    }
                }
                val way = if (back) "Shift+Tab" else "Tab"
                val missed = ids.filterKeys { it !in reached }.values
                if (missed.isNotEmpty()) faults += "$stop: $way misses $missed"
                if (strays.isNotEmpty()) faults += "$stop: $way leaves for $strays"
            }
        }
        assertEquals(emptyList(), faults.toList())
    }

    private companion object {
        val OTHERWISE = Regex("^(photo-region|place-region|region|suggest-tag)-\\d+$")
    }
}

/** What is wrong with how this text is drawn: words cut off, or broken in two; null when it is whole. */
internal fun TextLayoutResult.fault(): String? {
    val words = layoutInput.text.text
    val lines = 0 until lineCount
    // Not hasVisualOverflow: true for any centred label narrower than the room it was given.
    val cut = didOverflowHeight || lines.any { isLineEllipsized(it) || getLineRight(it) > layoutInput.constraints.maxWidth + 0.5f }
    val broken = lines.any { line -> getLineEnd(line).let { it in 1 until words.length && words[it - 1].isLetter() && words[it].isLetter() } }
    return if (cut) "is cut" else if (broken) "is broken in a word" else null
}
