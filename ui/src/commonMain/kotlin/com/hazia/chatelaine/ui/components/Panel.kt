package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/**
 * Windows' panel under a button, the phone sheet's counterpart: [width] wide (`size-panel`), a `colour-edge` outline,
 * its [title] in `name` type (`pop-title`) with a close ✕ (`pop-close`, its key as the tooltip [closeTip]), then
 * [content], which scrolls by itself, and a [foot] that stays in view under it. The screen places it and closes it on
 * Esc or a click outside. [titleTag] as the phone sheet's.
 */
@Composable
fun Panel(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = sizeToken("panel"),
    closeTip: String? = null,
    titleTag: String = "pop-title",
    foot: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalPalette.current
    val shape = shapeToken("control")
    Column(
        modifier
            .width(width)
            .clip(shape)
            .background(p.bg)
            .border(sizeToken("rule"), p.edge, shape)
            .padding(start = spaceToken("l"), end = spaceToken("l"), top = spaceToken("m"), bottom = spaceToken("l")),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(top = spaceToken("xs"), bottom = spaceToken("s")),
            horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(title, Modifier.testTag(titleTag).weight(1f).semantics { heading() }, style = type("name", p.ink))
            Tip(closeTip) { IconButton(LineIcons.x, LocalStrings.current.close, onClose, testTag = "pop-close") }
        }
        content()
        if (foot != null) {
            Box(Modifier.fillMaxWidth().topRule(sizeToken("rule"), p.rule).padding(top = spaceToken("s"))) { foot() }
        }
    }
}
