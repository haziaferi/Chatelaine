package com.hazia.chatelaine.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * [content] with [end] (a count, a reason, a button) after it, centred on it, [space] apart. Where that would leave
 * [content] less than its longest word at a large text size, [end] goes under it: no word is broken. A text field gives
 * its [least] width instead, which does not change with what is typed. Beside, [end] sits at [height]; under, at the
 * [under] side: a row's ✕ stays below the other rows' ones.
 */
@Composable
internal fun WithEnd(
    end: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    space: Dp = spaceToken("m"),
    least: Dp? = null,
    height: Alignment.Vertical = Alignment.CenterVertically,
    under: Alignment.Horizontal = Alignment.Start,
    content: @Composable () -> Unit,
) {
    Layout(listOf(content, end ?: {}), modifier) { (body, ends), constraints ->
        val all = constraints.maxWidth
        val last = ends.firstOrNull()?.measure(Constraints(maxWidth = all))
        val left = if (last == null) all else all - last.width - space.roundToPx()
        val beside = last == null || left >= (least?.roundToPx() ?: body.first().minIntrinsicWidth(Constraints.Infinity))
        val width = if (beside) left else all
        val main = body.first().measure(Constraints(minWidth = width, maxWidth = width))
        val tall = if (beside) maxOf(main.height, last?.height ?: 0) else main.height + last.height
        val top = (constraints.minHeight - tall).coerceAtLeast(0) / 2
        layout(all, maxOf(tall, constraints.minHeight)) {
            main.placeRelative(0, top + if (beside) height.align(main.height, tall) else 0)
            if (last != null) {
                val x = if (beside) all - last.width else under.align(last.width, all, LayoutDirection.Ltr)
                last.placeRelative(x, top + if (beside) height.align(last.height, tall) else main.height)
            }
        }
    }
}

/**
 * A page's or a sheet's [title] beside its [button]: the back arrow before it ([atStart]), or the ✕ after it. Where that
 * would leave the title less than its longest word at a large text size, the button goes over it, at its own side.
 */
@Composable
internal fun TitleRow(
    button: @Composable () -> Unit,
    atStart: Boolean,
    modifier: Modifier = Modifier,
    space: Dp = spaceToken("xs"),
    title: @Composable () -> Unit,
) {
    // Under the arrow the title starts where the page does.
    val inset = if (atStart) spaceToken("gutter") - spaceToken("s") else 0.dp
    Layout(listOf(button, title), modifier) { (buttons, titles), constraints ->
        val all = constraints.maxWidth
        val key = buttons.first().measure(Constraints(maxWidth = all))
        val left = all - key.width - space.roundToPx()
        val beside = left >= titles.first().minIntrinsicWidth(Constraints.Infinity)
        val width = if (beside) left else all - inset.roundToPx()
        val words = titles.first().measure(Constraints(minWidth = width, maxWidth = width))
        val tall = if (beside) maxOf(words.height, key.height) else key.height + words.height
        val top = (constraints.minHeight - tall).coerceAtLeast(0) / 2
        layout(all, maxOf(tall, constraints.minHeight)) {
            val before = key.width + space.roundToPx()
            key.placeRelative(if (atStart) 0 else all - key.width, top + if (beside) (tall - key.height) / 2 else 0)
            words.placeRelative(
                if (!atStart) 0 else if (beside) before else inset.roundToPx(),
                top + if (beside) (tall - words.height) / 2 else key.height,
            )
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
