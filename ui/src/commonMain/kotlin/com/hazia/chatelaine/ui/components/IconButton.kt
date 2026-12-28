package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * A `size-target` square button holding one icon (`select-clear`, `sheet-close`); pressed: `colour-selected`. The icon
 * is ink, or [tint] (the Item page's tag ✕ in `colour-sub`).
 */
@Composable
fun IconButton(
    icon: LineIcon,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color? = null,
) {
    val p = LocalPalette.current
    val source = rememberSource()
    val pressed by source.collectIsPressedAsState()
    Box(
        modifier
            .then(LocalKeyboard.current.remembers(testTag))
            .testTag(testTag)
            .size(sizeToken("target"))
            .clip(shapeToken("control"))
            .background(if (pressed && enabled) p.selected else Color.Transparent)
            .focusRing(source, shapeToken("control"))
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, color = if (enabled) tint ?: p.ink else p.sub)
    }
}
