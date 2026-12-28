package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * One action in the selection toolbar's slot (docs/design/search.md, "The selection toolbar, one component"). In stage
 * 2 the slot holds "Remove tag" and "Add tag"; stage 4's photo proposals put accept and delete there.
 */
data class ToolbarAction(val testTag: String, val label: String, val destructive: Boolean, val onClick: () -> Unit)

/**
 * The selection toolbar: hidden (it draws nothing) while [count] is 0. With [count] selected: the count (`sel-count`),
 * "Select all M" over the [resultCount] results (`select-all`), clear (`select-clear`) and the [actions]. The last
 * action that is not destructive is the primary, in the accent; the others, destructive ones included, are secondary
 * (design register, "Sheet and toolbar rules"). [outlined] draws every action outlined, none primary (Search's three
 * equal buttons, search.md S1).
 *
 * On the phone it sits under the list with the actions on a row of their own, below a `size-rule-strong` ink rule, a
 * button that does not fit going to the next row ([ButtonFlow]);
 * [wide] (Windows) is one row above the list over the same rule, the primary at least `size-primary-min` wide, and
 * "Select all" and clear carry their keys as tooltips ([selectAllTip], [clearTip]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelectionToolbar(
    count: Int,
    actions: List<ToolbarAction>,
    onSelectAll: () -> Unit,
    onClear: () -> Unit,
    resultCount: Int,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    selectAllTip: String? = null,
    clearTip: String? = null,
    outlined: Boolean = false,
) {
    if (count <= 0) return
    val p = LocalPalette.current
    val s = LocalStrings.current
    val primary = if (outlined) null else actions.lastOrNull { !it.destructive }
    val rule = sizeToken("rule-strong")

    val words = @Composable { BasicText(s.selectedCount(count), Modifier.testTag("sel-count"), style = type("meta-strong", p.ink)) }
    val all = @Composable {
        Tip(selectAllTip) {
            ActionButton(s.selectAll(resultCount), onSelectAll, testTag = "select-all", kind = ButtonKind.Ghost, icon = LineIcons.selectAll)
        }
    }
    val clear = @Composable { Tip(clearTip) { IconButton(LineIcons.x, s.clearSelection, onClear, testTag = "select-clear") } }

    @Composable
    fun action(a: ToolbarAction, mod: Modifier) = ActionButton(
        a.label, a.onClick, testTag = a.testTag, modifier = mod,
        kind = if (a === primary) ButtonKind.Primary else ButtonKind.Secondary,
    )

    if (wide) {
        ToolbarParts(
            words, all, clear,
            modifier.fillMaxWidth().background(p.bg).bottomRule(rule, p.ink)
                .padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spaceToken("s"), Alignment.End),
                verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
            ) {
                actions.forEach { a ->
                    action(a, if (a === primary) Modifier.widthIn(min = sizeToken("primary-min")) else Modifier)
                }
            }
        }
    } else {
        Column(
            modifier.fillMaxWidth().background(p.bg).topRule(rule, p.ink)
                .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("s"), bottom = spaceToken("l")),
            verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
        ) {
            ToolbarParts(words, all, clear, Modifier.fillMaxWidth())
            if (actions.isNotEmpty()) {
                ButtonFlow { actions.forEach { a -> action(a, Modifier.fillMaxWidth()) } }
            }
        }
    }
}

/**
 * The toolbar's parts in one row, the count at its start and the rest at its end, while they fit; else the [actions]
 * under them, and [all] on a line of its own too, so that no word is broken and nothing is squeezed.
 */
@Composable
private fun ToolbarParts(
    count: @Composable () -> Unit,
    all: @Composable () -> Unit,
    clear: @Composable () -> Unit,
    modifier: Modifier,
    actions: @Composable () -> Unit = {},
) {
    val space = spaceToken("s")
    Layout(listOf(count, all, clear, actions), modifier) { parts, constraints ->
        val gap = space.roundToPx()
        val width = constraints.maxWidth
        val loose = Constraints(maxWidth = width)
        val allP = parts[1].first().measure(loose)
        val clearP = parts[2].first().measure(loose)
        val actionsP = parts[3].firstOrNull()?.measure(loose)
        val words = parts[0].first()
        val head = words.maxIntrinsicWidth(Constraints.Infinity) + gap + allP.width + gap + clearP.width
        val inOne = actionsP == null || head + gap + actionsP.width <= width
        val allBeside = head <= width
        val countP = words.measure(Constraints(maxWidth = (width - gap - clearP.width).coerceAtLeast(0)))
        val first = maxOf(countP.height, clearP.height, if (allBeside) allP.height else 0, if (inOne) actionsP?.height ?: 0 else 0)
        val second = if (allBeside) 0 else gap + allP.height
        val third = if (inOne) 0 else gap + actionsP.height
        layout(width, first + second + third) {
            fun middle(height: Int) = (first - height) / 2
            countP.placeRelative(0, middle(countP.height))
            var end = width
            if (inOne && actionsP != null) {
                actionsP.placeRelative(end - actionsP.width, middle(actionsP.height))
                end -= actionsP.width + gap
            }
            clearP.placeRelative(end - clearP.width, middle(clearP.height))
            if (allBeside) {
                allP.placeRelative(end - clearP.width - gap - allP.width, middle(allP.height))
            } else {
                allP.placeRelative(0, first + gap)
            }
            if (!inOne) actionsP.placeRelative(width - actionsP.width, first + second + gap)
        }
    }
}
