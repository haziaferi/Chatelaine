package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
 * On the phone it sits under the list with the actions on a row of their own, below a `size-rule-strong` ink rule;
 * [wide] (Windows) is one row above the list over the same rule, the primary at least `size-primary-min` wide, and
 * "Select all" and clear carry their keys as tooltips ([selectAllTip], [clearTip]).
 */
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

    val selection: @Composable RowScope.() -> Unit = {
        BasicText(s.selectedCount(count), Modifier.testTag("sel-count").weight(1f), style = type("meta-strong", p.ink))
        Tip(selectAllTip) {
            ActionButton(s.selectAll(resultCount), onSelectAll, testTag = "select-all", kind = ButtonKind.Ghost, icon = LineIcons.selectAll)
        }
        Tip(clearTip) { IconButton(LineIcons.x, s.clearSelection, onClear, testTag = "select-clear") }
    }

    @Composable
    fun action(a: ToolbarAction, mod: Modifier) = ActionButton(
        a.label, a.onClick, testTag = a.testTag, modifier = mod,
        kind = if (a === primary) ButtonKind.Primary else ButtonKind.Secondary,
    )

    if (wide) {
        Row(
            modifier.fillMaxWidth().background(p.bg).bottomRule(rule, p.ink)
                .padding(horizontal = spaceToken("gutter"), vertical = spaceToken("s")),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            selection()
            actions.forEach { a ->
                action(a, if (a === primary) Modifier.widthIn(min = sizeToken("primary-min")) else Modifier)
            }
        }
    } else {
        Column(
            modifier.fillMaxWidth().background(p.bg).topRule(rule, p.ink)
                .padding(start = spaceToken("gutter"), end = spaceToken("gutter"), top = spaceToken("s"), bottom = spaceToken("l")),
            verticalArrangement = Arrangement.spacedBy(spaceToken("s")),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
                verticalAlignment = Alignment.CenterVertically,
                content = selection,
            )
            if (actions.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spaceToken("s"))) {
                    actions.forEach { a -> action(a, Modifier.weight(1f)) }
                }
            }
        }
    }
}
