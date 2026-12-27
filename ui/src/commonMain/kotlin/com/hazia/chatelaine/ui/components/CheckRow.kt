package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * A check box with its words (`field-multi`, `field-hide`, `new-place-site`), `size-target` tall: one control, the
 * whole row, on or off; the box in it is only drawn.
 */
@Composable
internal fun CheckRow(label: String, checked: Boolean, onToggle: () -> Unit, testTag: String, modifier: Modifier = Modifier) {
    val source = rememberSource()
    Row(
        modifier.testTag(testTag).fillMaxWidth().heightIn(min = sizeToken("target"))
            .focusRing(source, RectangleShape)
            .toggleable(checked, source, indication = null, role = Role.Checkbox, onValueChange = { onToggle() }),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("xs")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CheckMark(checked)
        BasicText(label, Modifier.weight(1f), style = type("body", LocalPalette.current.ink))
    }
}
