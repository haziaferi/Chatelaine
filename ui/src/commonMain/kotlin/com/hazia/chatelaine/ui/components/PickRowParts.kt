package com.hazia.chatelaine.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/**
 * [content] with [end] (a count, a reason, a button) after it, centred on it, [space] apart. Where that would leave
 * [content] less than its longest word at a large text size, [end] goes under it: no word is broken. A text field gives
 * its [least] width instead, which does not change with what is typed.
 */
@Composable
internal fun WithEnd(
    end: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    space: Dp = spaceToken("m"),
    least: Dp? = null,
    content: @Composable () -> Unit,
) {
    Layout(listOf(content, end ?: {}), modifier) { (body, ends), constraints ->
        val all = constraints.maxWidth
        val last = ends.firstOrNull()?.measure(Constraints(maxWidth = all))
        val left = if (last == null) all else all - last.width - space.roundToPx()
        val beside = last == null || left >= (least?.roundToPx() ?: body.first().minIntrinsicWidth(Constraints.Infinity))
        val width = if (beside) left else all
        val main = body.first().measure(Constraints(minWidth = width, maxWidth = width))
        val height = if (beside) maxOf(main.height, last?.height ?: 0) else main.height + last.height
        val top = (constraints.minHeight - height).coerceAtLeast(0) / 2
        layout(all, maxOf(height, constraints.minHeight)) {
            main.placeRelative(0, top + if (beside) (height - main.height) / 2 else 0)
            last?.placeRelative(if (beside) all - last.width else 0, top + if (beside) (height - last.height) / 2 else main.height)
        }
    }
}

/** What a screen reader says for each of a tree's [rows], in order: the path that its indent ([depth]) shows. */
internal fun <T> treePaths(rows: List<T>, depth: (T) -> Int, label: (T) -> String): List<String> {
    val path = mutableListOf<String>()
    return rows.map { row ->
        while (path.size > depth(row)) path.removeAt(path.lastIndex)
        path += label(row)
        path.joinToString(", ")
    }
}
