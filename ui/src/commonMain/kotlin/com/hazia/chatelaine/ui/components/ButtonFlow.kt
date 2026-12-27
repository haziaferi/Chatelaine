package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/**
 * A button of a row that wraps is at least this wide, a question's on Windows too: the approved pages' 120, not a token
 * on purpose (docs/design/search.md).
 */
internal val BUTTON_MIN = 120.dp

/**
 * A row of buttons that never cuts a label (the approved pages' `flex: 1 1 120px`): those that fit side by side, each at
 * least [BUTTON_MIN] or its words' width, share the row in equal parts, one whose words need more taking more; the rest
 * go to the next row. [atEnd] (a question on Windows) keeps each as wide as its words, at the row's end.
 *
 * Each button fills the width it is given ([Modifier.fillMaxWidth]).
 */
@Composable
internal fun ButtonFlow(modifier: Modifier = Modifier, atEnd: Boolean = false, buttons: @Composable () -> Unit) {
    val space = spaceToken("s")
    Layout(buttons, modifier.fillMaxWidth()) { measurables, constraints ->
        val gap = space.roundToPx()
        val all = constraints.maxWidth
        val needs = measurables.map { maxOf(it.maxIntrinsicWidth(Constraints.Infinity), BUTTON_MIN.roundToPx()).coerceAtMost(all) }
        val rows = mutableListOf<MutableList<Int>>()
        var used = 0
        for (i in measurables.indices) {
            if (rows.isEmpty() || used + gap + needs[i] > all) {
                rows += mutableListOf(i)
                used = needs[i]
            } else {
                rows.last() += i
                used += gap + needs[i]
            }
        }
        val widths = needs.toMutableList()
        if (!atEnd) for (row in rows) {
            var left = all - gap * (row.size - 1)
            var equal: List<Int> = row
            while (true) {
                val share = left / equal.size
                val (wider, rest) = equal.partition { needs[it] > share }
                if (wider.isEmpty()) {
                    equal.forEach { widths[it] = share }
                    break
                }
                left -= wider.sumOf { needs[it] }
                equal = rest
                if (rest.isEmpty()) break
            }
        }
        val placed = measurables.mapIndexed { i, m -> m.measure(Constraints(maxWidth = widths[i])) }
        val heights = rows.map { row -> row.maxOf { placed[it].height } }
        layout(all, heights.sum() + gap * (rows.size - 1).coerceAtLeast(0)) {
            var y = 0
            rows.forEachIndexed { r, row ->
                var x = if (atEnd) all - row.sumOf { placed[it].width } - gap * (row.size - 1) else 0
                for (i in row) {
                    placed[i].placeRelative(x, y)
                    x += placed[i].width + gap
                }
                y += heights[r] + gap
            }
        }
    }
}
