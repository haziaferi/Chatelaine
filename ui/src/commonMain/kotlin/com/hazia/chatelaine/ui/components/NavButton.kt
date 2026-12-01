package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import com.hazia.chatelaine.ui.theme.LocalPalette

/** A way to another screen as an icon and a word (`nav-tags`, `nav-settings`, `recovery-settings`); no outline. */
@Composable
fun NavButton(
    label: String,
    icon: LineIcon,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    val source = rememberSource()
    val pressed by source.collectIsPressedAsState()
    Row(
        modifier
            .testTag(testTag)
            .heightIn(min = sizeToken("target"))
            .clip(shapeToken("control"))
            .background(if (pressed) p.selected else Color.Transparent)
            .focusRing(source, shapeToken("control"))
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = spaceToken("m")),
        horizontalArrangement = Arrangement.spacedBy(spaceToken("s")),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon)
        BasicText(label, style = type("body", p.ink), maxLines = 1)
    }
}
