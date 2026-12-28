package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.Role
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * A filter that is on or off, such as "Not placed · 3" (`filter-not-placed`): [icon] at `size-icon-small` and
 * [label], `size-target-min` tall, a `colour-edge` outline; on: `colour-selected` fill and an ink edge. The Item page's
 * About (`qty-about`) is [minHeight] `size-target` tall, with [icon] (a check mark) only while on.
 */
@Composable
fun ToggleChip(
    label: String,
    on: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "filter-not-placed",
    icon: LineIcon? = LineIcons.pin,
    minHeight: Dp = sizeToken("target-min"),
) {
    val p = LocalPalette.current
    val shape = shapeToken("chip")
    val source = rememberSource()
    Row(
        modifier
            .testTag(testTag)
            .heightIn(min = minHeight)
            // A one-letter unit is as easy to hit as the rest.
            .widthIn(min = sizeToken("target-min"))
            .clip(shape)
            // Before the border: an outer modifier draws after what it wraps, so the ring lands on top of the edge.
            .focusRing(source, shape)
            .background(if (on) p.selected else Color.Transparent)
            .border(sizeToken("rule"), if (on) p.ink else p.edge, shape)
            // A pressed-or-not button (aria-pressed): a button role with its on/off state, not a switch.
            .toggleable(value = on, interactionSource = source, indication = null, role = Role.Button, onValueChange = onToggle)
            .padding(horizontal = spaceToken("m"), vertical = spaceToken("xs")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("xs"), Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, size = sizeToken("icon-small"))
        BasicText(label, Modifier.weight(1f, fill = false), style = type("meta", p.ink))
    }
}
