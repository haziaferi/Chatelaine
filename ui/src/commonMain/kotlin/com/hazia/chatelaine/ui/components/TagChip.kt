package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.ui.i18n.LocalStrings
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * A picked tag filter (`filter-tag`): its name and an ✕, on `colour-selected` inside a `size-rule-strong` ink edge,
 * `size-target-min` tall. A tap drops the filter; [removeLabel] is what a reader hears for it (a field's tag: "Take
 * it off clothes").
 */
@Composable
fun TagChip(
    label: String,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "filter-tag",
    removeLabel: String = LocalStrings.current.removeFilter(label),
) {
    val p = LocalPalette.current
    val remove = removeLabel
    val shape = shapeToken("chip")
    val source = rememberSource()
    Row(
        modifier
            .testTag(testTag)
            .heightIn(min = sizeToken("target-min"))
            .clip(shape)
            // Before the border: an outer modifier draws after what it wraps, so the ring lands on top of the edge.
            // Inside its own ink edge, which is as wide: over it the ring would hardly show.
            .focusRing(source, shape, inset = true)
            .background(p.selected)
            .border(sizeToken("rule-strong"), p.ink, shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onRemove)
            .semantics { contentDescription = remove }
            .padding(horizontal = spaceToken("m"), vertical = spaceToken("xs")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Read once: the chip says "Remove filter sewing", so its label is not read again.
        BasicText(label, Modifier.weight(1f, fill = false).clearAndSetSemantics {}, style = type("meta", p.ink))
        Icon(LineIcons.x, size = sizeToken("icon-small"))
    }
}
